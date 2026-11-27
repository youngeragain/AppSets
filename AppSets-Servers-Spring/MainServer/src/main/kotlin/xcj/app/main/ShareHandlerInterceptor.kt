package xcj.app.main

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.stereotype.Component
import org.springframework.web.method.HandlerMethod
import org.springframework.web.servlet.HandlerInterceptor
import xcj.app.ApiDesignCode
import xcj.app.ApiDesignKeys
import xcj.app.ApiDesignPermission
import xcj.app.ApiDesignPermissionException
import xcj.app.main.dao.mongo.AppTokenDao
import xcj.app.main.model.redis.TokenInRedisWrapper
import xcj.app.main.service.UserRoleService
import xcj.app.main.util.TokenHelper

/**
 * 统一处理 [ApiDesignPermission] 系列注解。
 *
 * 设计原则：
 * 1. 权限判断自包含：AdministratorRequired / UserRoleRequired 即使没有同时标注 LoginRequired，
 *    也必须完成 token 签名 + Redis 会话 + 过期状态校验；
 * 2. token 只解析一次，避免每个注解分支重复查 Redis；
 * 3. 同时支持方法级和类级注解；
 * 4. 未实现的注解直接拒绝，而不是静默放行。
 */
@Component
class ShareHandlerInterceptor(
    private val tokenHelper: TokenHelper,
    private val userRoleService: UserRoleService,
    private val appTokenDao: AppTokenDao,
) : HandlerInterceptor {

    override fun preHandle(request: HttpServletRequest, response: HttpServletResponse, handler: Any): Boolean {
        val handlerMethod = handler as? HandlerMethod ?: return true

        if (handlerMethod.hasAnnotation(ApiDesignPermission.CombineRequired::class.java)) {
            throw ApiDesignPermissionException(
                "Please add processing logic for Annotation Class of 'CombineRequired'!"
            )
        }

        val method = handlerMethod.method

        // ---------- 版本校验 ----------
        val versionRequired = handlerMethod.findAnnotation(ApiDesignPermission.VersionRequired::class.java)
        if (versionRequired != null) {
            val version = try {
                request.getIntHeader(ApiDesignKeys.VERSION_MD5)
            } catch (e: NumberFormatException) {
                throw ApiDesignPermissionException("Version should be a number!", ApiDesignCode.ERROR_CODE_INVALID_PARAMS)
            }
            if (version < 0) {
                throw ApiDesignPermissionException(
                    "Version is null or empty or blank!",
                    ApiDesignCode.ERROR_CODE_INVALID_PARAMS
                )
            }
            if (version < versionRequired.leastVersionCode) {
                throw ApiDesignPermissionException(
                    "Your version is less than the server definition's version! Least version:${versionRequired.leastVersionCode}"
                )
            }
        }

        // ---------- 时间窗口 / 弃用 ----------
        handlerMethod.findAnnotation(ApiDesignPermission.BeforeTimeRequired::class.java)?.let {
            if (System.currentTimeMillis() > it.time) {
                throw ApiDesignPermissionException("This API is no longer available before the specified time!")
            }
        }
        handlerMethod.findAnnotation(ApiDesignPermission.AfterTimeRequired::class.java)?.let {
            if (System.currentTimeMillis() < it.time) {
                throw ApiDesignPermissionException("This API is not available yet!")
            }
        }
        handlerMethod.findAnnotation(ApiDesignPermission.Deprecated::class.java)?.let {
            throw ApiDesignPermissionException(
                "This API is deprecated! ${it.message} Alternative: ${it.alternative}"
            )
        }

        // ---------- 特殊 header 校验 ----------
        val specialRequiredList = handlerMethod.specialRequiredAnnotations()
        specialRequiredList.forEach { specialRequired ->
            val headerValue = request.getHeader(specialRequired.keyCode)
            if (headerValue.isNullOrBlank()) {
                throw ApiDesignPermissionException(
                    "SpecialRequired, but no value founded for header:${specialRequired.keyCode}!",
                    ApiDesignCode.ERROR_CODE_FORBIDDEN
                )
            }
            // appToken 必须是服务端签发且签名正确的 token，而不是“header 非空即可”。
            if (specialRequired.keyCode == ApiDesignKeys.APP_TOKEN_MD5 ||
                specialRequired.keyCode == ApiDesignKeys.APP_TOKEN_MD5_FIRST_UPPERCASE
            ) {
                if (tokenHelper.verifyAppToken(headerValue) == null &&
                    !appTokenDao.isAppTokenExist(headerValue)
                ) {
                    throw ApiDesignPermissionException(
                        "AppToken is invalid!",
                        ApiDesignCode.ERROR_CODE_TOKEN_INVALID
                    )
                }
            }
        }

        // ---------- 登录 / 角色 / 管理员 ----------
        val loginRequired = handlerMethod.findAnnotation(ApiDesignPermission.LoginRequired::class.java)
        val administratorRequired = handlerMethod.findAnnotation(ApiDesignPermission.AdministratorRequired::class.java)
        val userRoleRequired = handlerMethod.findAnnotation(ApiDesignPermission.UserRoleRequired::class.java)
        val tokenRequired = loginRequired != null || administratorRequired != null || userRoleRequired != null

        var token: String? = null
        if (tokenRequired) {
            token = request.getHeader(ApiDesignKeys.TOKEN_MD5)
            if (token.isNullOrBlank()) {
                throw ApiDesignPermissionException(
                    "Token is null or empty or blank!",
                    ApiDesignCode.ERROR_CODE_TOKEN_MISSING
                )
            }
            val tokenWrapper = requireSession(token)
            val tokenState = loginRequired?.tokenState
                ?: ApiDesignPermission.LoginRequired.TOKEN_STATE_VALID_BUT_NOT_EXPIRED
            when (tokenState) {
                ApiDesignPermission.LoginRequired.TOKEN_STATE_VALID_HAS_EXPIRED -> {
                    if (!tokenWrapper.isExpire) {
                        throw ApiDesignPermissionException(
                            "Token not expired!",
                            ApiDesignCode.ERROR_CODE_TOKEN_NOT_EXPIRED
                        )
                    }
                }

                else -> {
                    if (tokenWrapper.isExpire) {
                        throw ApiDesignPermissionException(
                            "Token expired!",
                            ApiDesignCode.ERROR_CODE_TOKEN_EXPIRED
                        )
                    }
                    if (tokenHelper.isIdleExpired(tokenWrapper)) {
                        throw ApiDesignPermissionException(
                            "Session expired due to inactivity!",
                            ApiDesignCode.ERROR_CODE_TOKEN_EXPIRED
                        )
                    }
                }
            }

            if (tokenState != ApiDesignPermission.LoginRequired.TOKEN_STATE_VALID_HAS_EXPIRED) {
                // 节流更新 lastSeenAt；写失败不影响本次请求。
                tokenHelper.touchToken(token)
            }

            // 角色/管理员接口不允许使用过期 token，即使没有显式标注 LoginRequired。
            if ((administratorRequired != null || userRoleRequired != null) && tokenWrapper.isExpire) {
                throw ApiDesignPermissionException(
                    "Token expired!",
                    ApiDesignCode.ERROR_CODE_TOKEN_EXPIRED
                )
            }
        }

        if (administratorRequired != null) {
            val safeToken = token ?: throw ApiDesignPermissionException(
                "Token is missing!",
                ApiDesignCode.ERROR_CODE_TOKEN_MISSING
            )
            if (!userRoleService.userRoleIsAdminByToken(safeToken)) {
                throw ApiDesignPermissionException(
                    "You does not have role:Administrator!",
                    ApiDesignCode.ERROR_CODE_FORBIDDEN
                )
            }
        }

        if (userRoleRequired != null) {
            val safeToken = token ?: throw ApiDesignPermissionException(
                "Token is missing!",
                ApiDesignCode.ERROR_CODE_TOKEN_MISSING
            )
            val andRoles = userRoleRequired.andRoles
            val orRoles = userRoleRequired.orRoles
            if (andRoles.isEmpty() && orRoles.isEmpty()) {
                throw ApiDesignPermissionException(
                    "UserRoleRequired must define andRoles or orRoles!",
                    ApiDesignCode.ERROR_CODE_FORBIDDEN
                )
            }
            val andRolesSatisfied = andRoles.isEmpty() || userRoleService.userHasThoseRolesStrict(safeToken, andRoles)
            val orRolesSatisfied = orRoles.isEmpty() || userRoleService.userHasThoseRolesNotStrict(safeToken, orRoles)
            // 两者同时配置时语义为：必须拥有全部 andRoles，且至少拥有一个 orRoles。
            if (!andRolesSatisfied || !orRolesSatisfied) {
                throw ApiDesignPermissionException(
                    "You does not have required roles! andRoles:${andRoles.toList()}, orRoles:${orRoles.toList()}",
                    ApiDesignCode.ERROR_CODE_FORBIDDEN
                )
            }
        }

        return true
    }

    private fun requireSession(token: String): TokenInRedisWrapper {
        // 先验签，防止伪造 uid claim 的 JWT 进入业务层。
        val uid = tokenHelper.getUidByToken(token)
        RequestContext.setUid(uid)
        return tokenHelper.getTokenInRedisWrapper(token)
            ?: throw ApiDesignPermissionException(
                "Token not found!",
                ApiDesignCode.ERROR_CODE_TOKEN_NOT_FOUND
            )
    }

    private fun <A : Annotation> HandlerMethod.findAnnotation(annotationClass: Class<A>): A? {
        return method.getAnnotation(annotationClass) ?: beanType.getAnnotation(annotationClass)
    }

    private fun HandlerMethod.hasAnnotation(annotationClass: Class<out Annotation>): Boolean {
        return method.isAnnotationPresent(annotationClass) || beanType.isAnnotationPresent(annotationClass)
    }

    private fun HandlerMethod.specialRequiredAnnotations(): List<ApiDesignPermission.SpecialRequired> {
        return method.getAnnotationsByType(ApiDesignPermission.SpecialRequired::class.java).toList() +
                beanType.getAnnotationsByType(ApiDesignPermission.SpecialRequired::class.java).toList()
    }
}
