package xcj.app.main.service

import com.google.gson.Gson
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.dao.DuplicateKeyException
import org.springframework.data.mongodb.core.MongoTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import xcj.app.ApiDesignCode
import xcj.app.DesignResponse
import xcj.app.main.dao.mysql.GroupDao
import xcj.app.main.dao.mysql.LoginInfoDao
import xcj.app.main.dao.mysql.UserDao
import xcj.app.main.ktx.jsonStr
import xcj.app.main.model.req.ChangePasswordParams
import xcj.app.main.model.req.LoginByOtherDeviceParams
import xcj.app.main.model.req.LoginParams
import xcj.app.main.model.req.SignupParams
import xcj.app.main.model.req.TokenTradeInParams
import xcj.app.main.model.table.mongo.User
import xcj.app.main.model.table.mysql.LoginInfo
import xcj.app.main.util.Helpers
import xcj.app.util.PasswordHasher
import xcj.app.main.util.RateLimitService
import xcj.app.main.util.TokenHelper
import xcj.app.main.util.UserDataCleaner
import xcj.app.util.PurpleLogger
import java.security.MessageDigest
import java.util.*

@Service
class SimpleUserLoginServiceImpl(
    private val tokenHelper: TokenHelper,
    private val userDao: UserDao,
    private val groupDao: GroupDao,
    private val loginInfoDao: LoginInfoDao,
    private val userDataCleaner: UserDataCleaner,
    private val mongoTemplate: MongoTemplate,
    private val passwordHasher: PasswordHasher,
    private val rateLimitService: RateLimitService,
    private val userDeviceService: UserDeviceService,
    private val loginAuditService: LoginAuditService,
    private val twoFactorService: TwoFactorService,
    private val verificationCodeService: VerificationCodeService,
    @org.springframework.beans.factory.annotation.Value("\${appsets.auth.password-min-length:8}") private val signupPasswordMinLength: Int,
    @org.springframework.beans.factory.annotation.Value("\${appsets.auth.hide-account-existence:true}") private val hideAccountExistence: Boolean,
    @org.springframework.beans.factory.annotation.Value("\${appsets.auth.allow-login2:true}") private val allowLogin2: Boolean,
    @org.springframework.beans.factory.annotation.Value("\${appsets.auth.require-signup-verification:false}") private val requireSignupVerification: Boolean
) : UserLoginService {

    companion object {
        private const val TAG = "SimpleUserLoginServiceImpl"
        private const val MIN_ACCOUNT_LENGTH = 3
        private const val MAX_ACCOUNT_LENGTH = 64
        private const val MIN_PASSWORD_LENGTH = 6
        private const val MAX_PASSWORD_LENGTH = 128
    }

    private val gson = Gson()

    /**
     * 登录流程：
     * 1. 校验入参；
     * 2. 按账号查询用户；
     * 3. 用 salt + 客户端密码摘要计算服务端 hash，并使用常量时间比较；
     * 4. 写入登录审计；
     * 5. 生成 token（Redis 中不保存密码）。
     *
     * 注意：@Transactional 必须放在 public 方法上，旧实现标在 private 方法上会被 Spring 代理忽略。
     */
    @Transactional(rollbackFor = [Exception::class])
    override fun logIn(loginParams: LoginParams, clientIp: String): DesignResponse<String> {
        val account = loginParams.account
        val decision = rateLimitService.acquireLoginAttempt(account, clientIp)
        if (!decision.allowed) {
            loginAuditService.record(
                null, account, "LOGIN_BLOCKED", "FAILED",
                "rate limited, retryAfter=${decision.retryAfterSeconds}s",
                clientIp, loginParams.signInDeviceInfo
            )
            return DesignResponse(
                ApiDesignCode.ERROR_CODE_RATE_LIMITED,
                "Too many login attempts, please retry after ${decision.retryAfterSeconds} seconds!"
            )
        }
        val result = doLogIn(loginParams, clientIp)
        when (result.code) {
            ApiDesignCode.CODE_DEFAULT -> {
                rateLimitService.onLoginSucceeded(account, clientIp)
                loginAuditService.record(
                    null, account, "LOGIN_SUCCESS", "SUCCESS", null,
                    clientIp, loginParams.signInDeviceInfo
                )
            }
            ApiDesignCode.ERROR_CODE_ACCOUNT_DOES_NOT_EXIST -> {
                rateLimitService.onLoginFailed(account, clientIp)
                loginAuditService.record(
                    null, account, "LOGIN_FAILED", "FAILED", "account or password incorrect",
                    clientIp, loginParams.signInDeviceInfo
                )
            }
            ApiDesignCode.ERROR_CODE_2FA_REQUIRED,
            ApiDesignCode.ERROR_CODE_2FA_INVALID -> {
                loginAuditService.record(
                    null, account, "LOGIN_2FA_FAILED", "FAILED", result.info,
                    clientIp, loginParams.signInDeviceInfo
                )
            }
        }
        return result
    }

    private fun doLogIn(loginParams: LoginParams, clientIp: String): DesignResponse<String> {
        val account = loginParams.account?.trim().orEmpty()
        val password = loginParams.password
        if (account.isEmpty()) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Please provide account!")
        }
        if (account.length !in MIN_ACCOUNT_LENGTH..MAX_ACCOUNT_LENGTH) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Account length is invalid!")
        }
        if (password.isNullOrEmpty()) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Please provide password!")
        }
        if (password.length !in MIN_PASSWORD_LENGTH..MAX_PASSWORD_LENGTH) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Password length is invalid!")
        }
        val signInDeviceInfo = loginParams.signInDeviceInfo
            ?: return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Please provide a signInDeviceInfo!")

        val user = userDao.getUserByAccount(account)
            ?: return DesignResponse(ApiDesignCode.ERROR_CODE_ACCOUNT_DOES_NOT_EXIST, "Account or password is incorrect!")
        val storedHash = user.hash
        if (storedHash.isNullOrEmpty()) {
            PurpleLogger.current.d(TAG, "logIn, user:${user.uid} has no hash, reject login")
            return DesignResponse(ApiDesignCode.ERROR_CODE_ACCOUNT_DOES_NOT_EXIST, "Account or password is incorrect!")
        }

        if (passwordHasher.isArgon2(storedHash)) {
            if (!passwordHasher.verify(password, storedHash)) {
                return DesignResponse(ApiDesignCode.ERROR_CODE_ACCOUNT_DOES_NOT_EXIST, "Account or password is incorrect!")
            }
        } else {
            // 旧格式：sha256(sha256(password) + sha256(salt))，验证成功后无感升级为 Argon2id。
            val salt = user.salt
            if (salt.isNullOrEmpty()) {
                return DesignResponse(ApiDesignCode.ERROR_CODE_ACCOUNT_DOES_NOT_EXIST, "Account or password is incorrect!")
            }
            val clientPasswordHash = Helpers.sha256Hex(password)
            val expectedHash = Helpers.sha256Hex(clientPasswordHash + Helpers.sha256Hex(salt))
            if (!constantTimeEquals(expectedHash, storedHash)) {
                return DesignResponse(ApiDesignCode.ERROR_CODE_ACCOUNT_DOES_NOT_EXIST, "Account or password is incorrect!")
            }
            val upgradedHash = passwordHasher.hash(password)
            userDao.updateUserPasswordAndHash(
                uid = user.uid,
                password = "*",
                salt = UUID.randomUUID().toString(),
                hash = upgradedHash
            )
        }

        val twoFactorCheck = twoFactorService.verifyOnLogin(user.uid, loginParams.otpCode)
        if (!twoFactorCheck.allowed) {
            val code = if (twoFactorCheck.required) {
                ApiDesignCode.ERROR_CODE_2FA_REQUIRED
            } else {
                ApiDesignCode.ERROR_CODE_2FA_INVALID
            }
            return DesignResponse(code, twoFactorCheck.reason ?: "2FA verification failed!")
        }

        // 登录审计失败不应阻断登录，但必须记录日志。
        runCatching {
            val deviceInfo = if (signInDeviceInfo.allEmpty) {
                null
            } else {
                signInDeviceInfo.jsonStr(gson)
            }
            loginInfoDao.addLoginInfo(
                LoginInfo(
                    user.uid,
                    deviceInfo,
                    loginParams.signInLocation,
                    clientIp
                )
            )
        }.onFailure {
            PurpleLogger.current.d(TAG, "logIn, addLoginInfo failed:${it.message}")
        }

        val tokenLoginParams = loginParams.copy(account = account, password = null, otpCode = null)
        val generatedToken =
            tokenHelper.generateTokenAndSaveToRedis(user.uid, tokenLoginParams, user.canMultiOnline == 1)
        userDeviceService.recordLogin(user.uid, signInDeviceInfo, clientIp)
        return DesignResponse(data = generatedToken)
    }

    /**
     * 已登录设备给另一台设备签发 token。
     *
     * 旧实现把 Redis 中保存的 account/password 复制回来再走登录，但登录时已经把密码置空，
     * 导致该接口必然失败；同时也不应该从 Redis 复制密码。这里改为：
     * 当前 token 已完成身份认证，直接复用其 uid + 新设备信息生成 token。
     */
    override fun logInByOtherDevice(token: String, loginParams: LoginByOtherDeviceParams, clientIp: String): DesignResponse<String> {
        if (!allowLogin2) {
            return DesignResponse(
                ApiDesignCode.ERROR_CODE_FORBIDDEN,
                "login2 is disabled; use /user/device/authorize instead!"
            )
        }
        val tokenInRedisWrapper = tokenHelper.getTokenInRedisWrapper(token)
            ?: return DesignResponse(ApiDesignCode.ERROR_CODE_TOKEN_NOT_FOUND, "Can't find login session with this token!")
        val uid = tokenHelper.getUidByToken(token)
        val user = userDao.getUserByUid(uid)
            ?: return DesignResponse(ApiDesignCode.ERROR_CODE_ACCOUNT_DOES_NOT_EXIST, "Account does not exist!")
        val account = tokenInRedisWrapper.loginParams?.account ?: loginParams.account
        if (account.isNullOrBlank()) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Can't resolve account for this token!")
        }
        val signInDeviceInfo = loginParams.signInDeviceInfo
            ?: return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Please provide a signInDeviceInfo!")

        val tokenLoginParams = LoginParams(
            account = account,
            password = null,
            signInDeviceInfo = signInDeviceInfo,
            signInLocation = loginParams.signInLocation
        )
        val generatedToken =
            tokenHelper.generateTokenAndSaveToRedis(uid, tokenLoginParams, user.canMultiOnline == 1)
        userDeviceService.recordLogin(uid, signInDeviceInfo, clientIp)
        loginAuditService.record(uid, account, "DEVICE_LOGIN", "SUCCESS", null, clientIp, signInDeviceInfo)
        return DesignResponse(data = generatedToken)
    }

    /**
     * 注册。@Transactional 放在 public 方法上，保证 user_2022 与 user_info_2022 / 群组关系原子提交。
     */
    @Transactional(rollbackFor = [Exception::class])
    override fun signUp(signupParams: SignupParams, clientIp: String): DesignResponse<Boolean> {
        val decision = rateLimitService.acquireSignup(clientIp)
        if (!decision.allowed) {
            return DesignResponse(
                ApiDesignCode.ERROR_CODE_RATE_LIMITED,
                "Too many signup attempts, please retry after ${decision.retryAfterSeconds} seconds!",
                false
            )
        }
        val account = signupParams.account.trim()
        if (account.length !in MIN_ACCOUNT_LENGTH..MAX_ACCOUNT_LENGTH) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Account length is invalid!", false)
        }
        if (!signupParams.agreementAccepted) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Please accept the user agreement first!", false)
        }
        if (!isStrongPassword(signupParams.password)) {
            return DesignResponse(
                ApiDesignCode.ERROR_CODE_INVALID_PARAMS,
                "Password must be at least $signupPasswordMinLength characters and contain letters and digits!",
                false
            )
        }
        if (userDao.isUserAccountExist(account)) {
            return DesignResponse(
                ApiDesignCode.ERROR_CODE_FATAL,
                "This account has already been registered!",
                data = false
            )
        }
        if (requireSignupVerification) {
            val email = signupParams.email?.trim()
            val phone = signupParams.phone?.trim()
            val channel = when {
                !email.isNullOrEmpty() -> xcj.app.main.service.VerificationChannel.EMAIL
                !phone.isNullOrEmpty() -> xcj.app.main.service.VerificationChannel.SMS
                else -> return DesignResponse(
                    ApiDesignCode.ERROR_CODE_INVALID_PARAMS,
                    "Email or phone is required for signup verification!",
                    false
                )
            }
            val target = if (channel == xcj.app.main.service.VerificationChannel.EMAIL) email!! else phone!!
            if (!verificationCodeService.verify(channel, target, signupParams.verificationCode)) {
                return DesignResponse(
                    ApiDesignCode.ERROR_CODE_VERIFICATION_REQUIRED,
                    "Verification code is invalid or expired!",
                    false
                )
            }
        }
        val uid = Helpers.generateUserId()
        val argon2Hash = passwordHasher.hash(signupParams.password)
        // password 列保留为占位符，避免继续存储可被快速爆破的 sha256 密码。
        val addUserResult = try {
            userDao.addUser(
                uid = uid,
                account = account,
                password = "*",
                canMultiOnline = 1,
                salt = UUID.randomUUID().toString(),
                hash = argon2Hash
            )
        } catch (e: DuplicateKeyException) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_FATAL, "This account has already been registered!", false)
        } catch (e: DataIntegrityViolationException) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_FATAL, "This account has already been registered!", false)
        }
        if (addUserResult != 1) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_FATAL, "Registration failed!", data = false)
        }
        val addUserInfoResult = userDao.addUserInfo(
            uid = uid,
            name = signupParams.name,
            avatarUrl = signupParams.avatarUrl,
            introduction = signupParams.introduction,
            tags = signupParams.tags,
            sex = signupParams.sex,
            age = signupParams.age,
            phone = signupParams.phone,
            email = signupParams.email,
            area = signupParams.area,
            address = signupParams.address,
            website = signupParams.website
        )
        if (addUserInfoResult != 1) {
            // 抛异常触发事务回滚，避免出现只有账号没有资料的半成品用户。
            throw IllegalStateException("Add user info failed for uid:$uid")
        }

        val addGroupResult = runCatching {
            groupDao.addUsersInGroup(GroupDao.DEFAULT_GROUP_1_ID, listOf(uid))
        }.getOrElse {
            PurpleLogger.current.d(TAG, "signUp, add default group failed for uid:$uid, error:${it.message}")
            0
        }
        if (addGroupResult != 1) {
            // 默认群组不存在不应该导致注册失败，但需要在运维侧告警。
            PurpleLogger.current.d(TAG, "signUp, uid:$uid was not added to default group:${GroupDao.DEFAULT_GROUP_1_ID}")
        }
        return DesignResponse(info = "You have successfully registered, congratulations!", data = true)
    }

    /**
     * 注册时检测是否存在相同的账号。
     * 该接口天然可被用于账号枚举，生产环境应增加 IP/设备维度限流。
     */
    override fun preSignUp(account: String, clientIp: String): DesignResponse<Boolean> {
        val decision = rateLimitService.acquirePreSignup(clientIp)
        if (!decision.allowed) {
            return DesignResponse(
                ApiDesignCode.ERROR_CODE_RATE_LIMITED,
                "Too many requests, please retry after ${decision.retryAfterSeconds} seconds!",
                false
            )
        }
        val normalizedAccount = account.trim()
        if (normalizedAccount.length !in MIN_ACCOUNT_LENGTH..MAX_ACCOUNT_LENGTH) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Account length is invalid!", false)
        }
        if (hideAccountExistence) {
            // 避免账号枚举：真正的冲突在 signUp 阶段返回。
            return DesignResponse(data = true)
        }
        val accountExist = userDao.isUserAccountExist(normalizedAccount)
        return DesignResponse(data = !accountExist)
    }

    override fun signOut(token: String): DesignResponse<Boolean> {
        tokenHelper.deleteTokenInRedis(token)
        return DesignResponse(info = "Sign out!", data = true)
    }

    /**
     * @param deleteData true 表示删除账号及关联数据；false 表示只退出登录、保留数据。
     */
    @Transactional(rollbackFor = [Exception::class])
    override fun logOut(token: String, deleteData: Boolean): DesignResponse<String> {
        val uid = tokenHelper.getUidByToken(token)
        if (deleteData) {
            userDao.addDeleteUser(uid)
            userDataCleaner.cleanUpUserData(uid)
        }
        loginAuditService.record(uid, null, if (deleteData) "ACCOUNT_DELETE" else "LOGOUT", "SUCCESS", null, null, null)
        tokenHelper.deleteAllTokensOfUid(uid)
        val suffix = if (deleteData) {
            "Your personal data is deleted from server!"
        } else {
            "Your personal data will be saved!"
        }
        return DesignResponse(info = "Log out!, $suffix")
    }

    @Transactional(rollbackFor = [Exception::class])
    override fun logOutByUserId(userId: String, deleteData: Boolean): DesignResponse<String> {
        if (deleteData) {
            userDao.addDeleteUser(userId)
            userDataCleaner.cleanUpUserData(userId)
        }
        // 旧实现只清了数据库，没有清 token，被管理员下线的用户仍可继续访问。
        loginAuditService.record(userId, null, if (deleteData) "ADMIN_ACCOUNT_DELETE" else "ADMIN_LOGOUT", "SUCCESS", null, null, null)
        tokenHelper.deleteAllTokensOfUid(userId)
        val suffix = if (deleteData) {
            "This person with userId:$userId data is deleted from server!"
        } else {
            "This person with userId:$userId data will be saved!"
        }
        return DesignResponse(info = "User Log out!, $suffix")
    }

    override fun tokenTradeIn(token: String, tokenTradeInParams: TokenTradeInParams): DesignResponse<String> {
        val newToken = tokenHelper.tokenTradeIn(token, tokenTradeInParams)
        return DesignResponse(data = newToken)
    }

    /**
     * 仅用于本地数据迁移/调试，已在 Controller 上限制为管理员调用。
     */
    override fun addUserToMongo(user: User): DesignResponse<String> {
        val insert = mongoTemplate.insert(user)
        PurpleLogger.current.d(TAG, message = "Insert:$insert")
        return DesignResponse(info = "Insert mongo successful!")
    }


    @Transactional(rollbackFor = [Exception::class])
    override fun changePassword(token: String, params: ChangePasswordParams): DesignResponse<Boolean> {
        val uid = tokenHelper.getUidByToken(token)
        val user = userDao.getUserByUid(uid)
            ?: return DesignResponse(ApiDesignCode.ERROR_CODE_ACCOUNT_DOES_NOT_EXIST, "Account does not exist!", false)
        if (!verifyStoredPassword(user, params.oldPassword)) {
            loginAuditService.record(uid, user.account, "PASSWORD_CHANGE", "FAILED", "old password incorrect", null, null)
            return DesignResponse(ApiDesignCode.ERROR_CODE_ACCOUNT_DOES_NOT_EXIST, "Old password is incorrect!", false)
        }
        if (!isStrongPassword(params.newPassword)) {
            return DesignResponse(
                ApiDesignCode.ERROR_CODE_INVALID_PARAMS,
                "Password must be at least $signupPasswordMinLength characters and contain letters and digits!",
                false
            )
        }
        userDao.updateUserPasswordAndHash(
            uid = uid,
            password = "*",
            salt = UUID.randomUUID().toString(),
            hash = passwordHasher.hash(params.newPassword)
        )
        // 密码变更后撤销全部会话，要求所有设备重新登录。
        tokenHelper.deleteAllTokensOfUid(uid)
        loginAuditService.record(uid, user.account, "PASSWORD_CHANGE", "SUCCESS", null, null, null)
        return DesignResponse(info = "Password changed, please login again!", data = true)
    }

    private fun verifyStoredPassword(user: xcj.app.main.model.table.mysql.User, rawPassword: String): Boolean {
        val storedHash = user.hash ?: return false
        if (passwordHasher.isArgon2(storedHash)) {
            return passwordHasher.verify(rawPassword, storedHash)
        }
        val salt = user.salt ?: return false
        val expected = Helpers.sha256Hex(Helpers.sha256Hex(rawPassword) + Helpers.sha256Hex(salt))
        return constantTimeEquals(expected, storedHash)
    }

    private fun constantTimeEquals(left: String, right: String): Boolean {
        return MessageDigest.isEqual(left.toByteArray(Charsets.UTF_8), right.toByteArray(Charsets.UTF_8))
    }

    private fun isStrongPassword(password: String): Boolean {
        return password.length >= signupPasswordMinLength &&
                password.any { it.isLetter() } &&
                password.any { it.isDigit() }
    }
}
