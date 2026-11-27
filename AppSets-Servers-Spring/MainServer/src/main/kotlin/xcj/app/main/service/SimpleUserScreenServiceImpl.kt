package xcj.app.main.service

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import xcj.app.ApiDesignCode
import xcj.app.DesignResponse
import xcj.app.main.DesignContext
import xcj.app.main.dao.mongo.MediaContentDao
import xcj.app.main.dao.mysql.*
import xcj.app.main.model.req.AddScreenReviewParams
import xcj.app.main.model.req.AddUserScreenParams
import xcj.app.main.model.req.AdminReviewScreenParams
import xcj.app.main.model.req.DeleteUserScreenParams
import xcj.app.main.model.res.ScreenReviewRes
import xcj.app.main.model.res.UserScreenRes
import xcj.app.main.model.table.mysql.UserScreen
import xcj.app.main.util.ContentCheckChainHolder
import xcj.app.main.util.Helpers
import xcj.app.main.util.MediaFallHelper
import xcj.app.main.util.TokenHelper

@Service
class SimpleUserScreenServiceImpl(
    private val designContext: DesignContext,
    private val tokenHelper: TokenHelper,
    private val userScreenDao: UserScreenDao,
    private val screenReviewDao: ScreenReviewDao,
    private val screenMediaFileUrlDao: ScreenMediaFileUrlDao,
    private val reviewDao: UserScreenSystemReviewDao,
    private val redisTemplate: StringRedisTemplate,
    private val userDao: UserDao,
    private val userScreenCollectDao: UserScreenCollectDao,
    private val contentCheckChainHolder: ContentCheckChainHolder,
    private val mediaContentDao: MediaContentDao,
    private val screenMetricsService: ScreenMetricsService,
    private val authorizationService: AuthorizationService
) : UserScreenService {

    companion object {
        private const val TAG = "SimpleUserScreenServiceImpl"
        private const val KEY_SCREEN_VIEWED_BY_USER = "ScreenViewedByUser"
        private const val KEY_SCREEN_LIKE_BY_USER = "ScreenLikeItByUser"
    }

    private val listOps = redisTemplate.opsForList()

    private fun getUserScreenListByUid(
        uid: String,
        checkReviewResult: Boolean,
        page: Int?,
        pageSize: Int?
    ): DesignResponse<List<UserScreenRes>> {
        val limit = (pageSize ?: 10).coerceIn(1, 100)
        val offset = (((page ?: 1).coerceAtLeast(1)) - 1) * limit
        val screenPageListByUidPaged =
            userScreenDao.getScreenResPageListByUidPaged(uid, checkReviewResult, true, limit, offset)
        updateScreensViewCount(screenPageListByUidPaged)
        return DesignResponse(data = screenPageListByUidPaged.map { it.publicAuthorView() })
    }

    override fun getUserScreenListByUid(
        uid: String,
        page: Int?,
        pageSize: Int?
    ): DesignResponse<List<UserScreenRes>> {
        return getUserScreenListByUid(uid, true, page, pageSize)
    }

    override fun getUserScreenListByToken(
        token: String,
        page: Int?,
        pageSize: Int?
    ): DesignResponse<List<UserScreenRes>> {
        val uid = tokenHelper.getUidByToken(token)
        return getUserScreenListByUid(uid, false, page, pageSize)
    }

    override fun getIndexUserScreens(page: Int?, pageSize: Int?): DesignResponse<List<UserScreenRes>> {
        val limit = (pageSize ?: 10).coerceIn(1, 100)
        val offset = (((page ?: 1).coerceAtLeast(1)) - 1) * limit
        val indexRandomUserScreen =
            userScreenDao.getIndexRandomUserScreenRes(orderByTime = true, checkReviewResult = false, limit, offset)
        updateScreensViewCount(indexRandomUserScreen)
        return DesignResponse(data = indexRandomUserScreen.map { it.publicAuthorView() })
    }

    @Transactional
    override fun addUserScreen(token: String, addUseScreenParams: AddUserScreenParams): DesignResponse<Boolean> {
        val uid = tokenHelper.getUidByToken(token)
        val screenId = Helpers.generateScreenId()
        val contentCheckChain = contentCheckChainHolder.getContentCheckChain()
        val tempSystemReviewResult = if (addUseScreenParams.screenContent.isNullOrEmpty()) {
            1
        } else {
            val proceedResult = contentCheckChain.proceed<String, String>(addUseScreenParams.screenContent)
            if (proceedResult.isNullOrEmpty() || proceedResult != addUseScreenParams.screenContent)
                0
            else {
                1
            }
        }
        val tempAssociateTopics = if (addUseScreenParams.associateTopics.isNullOrEmpty()) {
            null
        } else {
            "#" + addUseScreenParams.associateTopics?.replace(",", "#,#") + "#"
        }
        val tempAssociateUsers = if (addUseScreenParams.associateUsers.isNullOrEmpty()) {
            null
        } else {
            "^" + addUseScreenParams.associateUsers?.replace(",", "^,^") + "^"
        }
        val addScreenResult = userScreenDao.addScreen(
            UserScreen(
                screenId,
                addUseScreenParams.screenContent,
                uid,
                tempAssociateTopics,
                tempAssociateUsers,
                if (addUseScreenParams.isPublic == true) {
                    1
                } else {
                    0
                },
                tempSystemReviewResult
            )
        )
        if (addScreenResult != 1) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_FATAL, data = false)
        }
        if (addUseScreenParams.mediaFileUrls.isNullOrEmpty()) {
            return DesignResponse(data = true)
        }
        addUseScreenParams.mediaFileUrls.forEach {
            it.x18Content = if (it.mediaDescription.isNullOrEmpty()) {
                0
            } else {
                val proceedResult = contentCheckChain.proceed<String, String>(it.mediaDescription)
                if (proceedResult.isNullOrEmpty() || proceedResult != it.mediaDescription) {
                    1
                } else {
                    0
                }
            }
        }
        val addScreenMediaFileUrlsResult =
            screenMediaFileUrlDao.addScreenMediaFileUrls(screenId, addUseScreenParams.mediaFileUrls)
        if (addScreenMediaFileUrlsResult != addUseScreenParams.mediaFileUrls.size) {
            // 抛异常触发事务回滚，避免只写入一半的 Screen/媒体数据。
            throw IllegalStateException("Add screen media files failed, expected:${addUseScreenParams.mediaFileUrls.size}, actual:$addScreenMediaFileUrlsResult")
        }
        // 必须在媒体文件落库之后再异步写 MediaFall，避免异步任务读不到数据。
        if (addUseScreenParams.addToMediaFall == true) {
            designContext.coroutineScope.launch(Dispatchers.IO) {
                MediaFallHelper.addMediaContentToFall(mediaContentDao, userDao, uid, addUseScreenParams, screenId)
            }
        }
        return DesignResponse(data = true)
    }

    @Transactional(rollbackFor = [Exception::class])
    override fun deleteUserScreen(
        token: String,
        deleteUserScreenParams: DeleteUserScreenParams
    ): DesignResponse<Boolean> {
        val screen = userScreenDao.getScreenByScreenId(deleteUserScreenParams.screenId)
            ?: return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Screen not found!", false)
        authorizationService.requireOwner(token, screen.uid, "Screen")
        val deleteScreenResult = userScreenDao.deleteScreen(deleteUserScreenParams.screenId)
        return if (deleteScreenResult == 1) {
            DesignResponse(info = "Delete screen successful!", data = true)
        } else {
            DesignResponse(ApiDesignCode.ERROR_CODE_FATAL, info = "Delete screen failed!", data = false)
        }
    }

    override fun deleteUserScreenLogic(
        token: String,
        deleteUserScreenParams: DeleteUserScreenParams
    ): DesignResponse<Boolean> {
        return DesignResponse.somethingWentWrong()
    }

    @Transactional(rollbackFor = [Exception::class])
    override fun reviewScreenByAdmin(
        token: String,
        adminReviewScreenParams: AdminReviewScreenParams
    ): DesignResponse<Boolean> {
        val uid = tokenHelper.getUidByToken(token)
        // 无论通过还是驳回，都必须更新 Screen 的审核状态；旧实现只在通过时更新。
        val updateAdminReviewResultResult = userScreenDao.updateAdminReviewResult(
            adminReviewScreenParams.screenId,
            adminReviewScreenParams.reviewResult
        )
        if (updateAdminReviewResultResult != 1) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_FATAL, "Your admin review failed!", false)
        }
        val addAdminReviewResult = reviewDao.addAdminReview(
            uid,
            adminReviewScreenParams.screenId,
            adminReviewScreenParams.reviewResult,
            adminReviewScreenParams.reviewMessage
        )
        return if (addAdminReviewResult == 1)
            DesignResponse(info = "Your admin review successful!", data = true)
        else {
            DesignResponse(code = ApiDesignCode.ERROR_CODE_FATAL, info = "Your admin review failed!", data = false)
        }
    }

    /**
     * 更改Screen的可见性
     * screen必须是token对应用户创建的
     */
    override fun flipScreenVisibility(token: String, screenId: String): DesignResponse<Boolean> {
        val screen = userScreenDao.getScreenByScreenId(screenId)
            ?: throw Exception("Screen not found when flip screen visibility!")
        authorizationService.requireOwner(token, screen.uid, "Screen")
        if (screen.isPublic == 1) {
            screen.isPublic = 0
            val count = userScreenDao.updateScreenPublicStatus(screen)
            return if (count != 1) {
                DesignResponse(
                    code = ApiDesignCode.ERROR_CODE_FATAL,
                    info = "Screen flip visibility failed!",
                    data = false
                )
            } else {
                DesignResponse(info = "Screen is now private!", data = true)
            }
        }
        // 旧实现从私有切回公开时只返回 true，并没有真正写库。
        if (screen.systemReviewResult != 1) {
            return DesignResponse(
                info = "Your screen is still under review and cannot be made public!",
                data = false
            )
        }
        screen.isPublic = 1
        val count = userScreenDao.updateScreenPublicStatus(screen)
        return if (count == 1) {
            DesignResponse(info = "Screen is now public!", data = true)
        } else {
            DesignResponse(ApiDesignCode.ERROR_CODE_FATAL, "Screen flip visibility failed!", false)
        }
    }

    override fun searchScreenByKeywords(
        token: String,
        keywords: String,
        page: Int?,
        pageSize: Int?
    ): DesignResponse<List<UserScreenRes>> {
        val limit = (pageSize ?: 20).coerceIn(1, 100)
        val offset = (((page ?: 1).coerceAtLeast(1)) - 1) * limit
        val screenInfoResList = userScreenDao.searchScreenResByKeywords(keywords, limit, offset)
        updateScreensViewCount(screenInfoResList)
        return DesignResponse(data = screenInfoResList.map { it.publicAuthorView() })
    }

    override fun getScreenReviewsByScreenId(
        screenId: String,
        page: Int?,
        pageSize: Int?
    ): DesignResponse<List<ScreenReviewRes>> {
        val limit = (pageSize ?: 30).coerceIn(1, 100)
        val offset = (((page ?: 1).coerceAtLeast(1)) - 1) * limit
        val screenReviews = screenReviewDao.getScreenReviewsByScreenId(
            screenId, true, true, limit, offset
        )
        return DesignResponse(data = screenReviews)
    }

    @Transactional(rollbackFor = [Exception::class])
    override fun addScreenReviews(
        token: String,
        addScreenReviewParams: AddScreenReviewParams
    ): DesignResponse<Boolean> {
        val reviewUid = tokenHelper.getUidByToken(token)
        val screen = userScreenDao.getScreenByScreenId(addScreenReviewParams.screenId)
            ?: return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Screen not found!", false)
        if (screen.isPublic != 1 && screen.uid != reviewUid) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_FORBIDDEN, "You cannot review a private Screen!", false)
        }
        val content = addScreenReviewParams.content
        if (content.isBlank() || content.length > 2000) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Review content is invalid!", false)
        }
        val contentCheckChain = contentCheckChainHolder.getContentCheckChain()
        val proceedResult = contentCheckChain.proceed<String, String>(content)
        val reviewPassed = if (proceedResult.isNullOrEmpty() || proceedResult != content) 0 else 1
        val reviewId = Helpers.generateReviewId()
        val result = screenReviewDao.addScreenReview(
            reviewId,
            content,
            addScreenReviewParams.screenReviewId,
            reviewUid,
            addScreenReviewParams.screenId,
            reviewPassed,
            if (addScreenReviewParams.isPublic) {
                1
            } else {
                0
            }
        )
        return if (result == 1) {
            DesignResponse(data = true)
        } else {
            DesignResponse(data = false)
        }
    }

    override fun screenViewedByUser(token: String?, screenId: String): DesignResponse<Boolean> {
        if (userScreenDao.getScreenByScreenId(screenId) == null) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Screen not found!", false)
        }
        updateScreenViewCount(screenId)
        return DesignResponse(data = true)
    }

    override fun getScreenViewCount(screenId: String): DesignResponse<Int> {
        return DesignResponse(data = screenMetricsService.getViewCount(screenId).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
    }

    /**
     * 点赞必须按用户去重，且不能由客户端传入增量（旧实现允许 count 任意值）。
     */
    override fun screenLikeItByUser(token: String, screenId: String): DesignResponse<Boolean> {
        val uid = tokenHelper.getUidByToken(token)
        val screen = userScreenDao.getScreenByScreenId(screenId)
            ?: return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Screen not found!", false)
        if (screen.uid == uid) {
            return DesignResponse(data = false, info = "You cannot like your own Screen!")
        }
        val likedUsersKey = "$KEY_SCREEN_LIKE_BY_USER:users:$screenId"
        val added = redisTemplate.opsForSet().add(likedUsersKey, uid)
        if (added != 1L) {
            return DesignResponse(data = false, info = "This Screen is already liked by this user!")
        }
        screenMetricsService.incrementLike(screenId)
        return DesignResponse(data = true)
    }

    override fun getScreenLikedCount(screenId: String): DesignResponse<Int> {
        return DesignResponse(data = screenMetricsService.getLikeCount(screenId).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
    }

    override fun screenCollectByUser(token: String, screenId: String, category: String?): DesignResponse<Boolean> {
        val uid = tokenHelper.getUidByToken(token)
        val userScreen = userScreenDao.getScreenByScreenId(screenId)
            ?: return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Screen not found!", false)
        if (userScreen.uid == uid) {
            return DesignResponse(data = false, info = "This Screen is your own!")
        }
        if (userScreen.isPublic != 1) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_FORBIDDEN, "You cannot collect a private Screen!", false)
        }
        val collected = userScreenCollectDao.isUserScreenCollectByUser(uid, screenId) == 1
        if (collected) {
            return DesignResponse(data = false, info = "This Screen is already collected by this user!")
        }
        val addCount = userScreenCollectDao.addUserScreenCollect(uid, screenId, category)
        return DesignResponse(data = addCount == 1)
    }

    override fun removeCollectedScreen(token: String, screenId: String): DesignResponse<Boolean> {
        val uid = tokenHelper.getUidByToken(token)
        val notCollected = userScreenCollectDao.isUserScreenCollectByUser(uid, screenId) == 0
        if (notCollected) {
            return DesignResponse(data = false, info = "This Screen was not originally collected!")
        }
        val userScreenCollect = userScreenCollectDao.getUserScreenCollectByUidAndScreenId(uid, screenId)
            ?: return DesignResponse(data = false, info = "This Screen was not originally collected!")
        if (System.currentTimeMillis() - userScreenCollect.collectTime.time <= 86_400_000) {
            return DesignResponse(data = false, info = "Cancelling favorites takes 1 day!")
        }
        val updateCount = userScreenCollectDao.removeCollectScreenByUidAndScreenId(uid, screenId)
        return DesignResponse(data = updateCount == 1)
    }

    override fun isScreenCollectByUser(token: String, screenId: String): DesignResponse<Boolean> {
        val uid = tokenHelper.getUidByToken(token)
        val queryCount = userScreenCollectDao.isUserScreenCollectByUser(uid, screenId)
        return DesignResponse(data = queryCount == 1)
    }

    override fun changeScreenPublicState(token: String, screenId: String, isPublic: Boolean): DesignResponse<Boolean> {
        val userScreen = userScreenDao.getScreenByScreenId(screenId)
            ?: return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Screen not found!", false)
        authorizationService.requireOwner(token, userScreen.uid, "Screen")
        val targetPublic = if (isPublic) 1 else 0
        if (userScreen.isPublic == targetPublic) {
            return DesignResponse(data = true, info = "This Screen is already in the requested state!")
        }
        if (targetPublic == 1 && userScreen.systemReviewResult != 1) {
            return DesignResponse(data = false, info = "This Screen is still under review!")
        }
        userScreen.isPublic = targetPublic
        val updateCount = userScreenDao.updateScreenPublicStatus(userScreen)
        return DesignResponse(data = updateCount == 1)
    }

    private fun updateScreensViewCount(userScreenRes: List<UserScreenRes>) {
        designContext.coroutineScope.launch(Dispatchers.IO) {
            userScreenRes.forEach {
                val screenId = it.screenId ?: return@forEach
                updateScreenViewCount(screenId)
            }
        }
    }

    private fun updateScreenViewCount(screenId: String) {
        // Redis 实时计数 + Mongo 定时快照；由 ScreenMetricsService 统一处理基线回填。
        screenMetricsService.incrementView(screenId)
    }

    private fun UserScreenRes.publicAuthorView(): UserScreenRes {
        return copy(userInfo = userInfo?.copy(email = null, phone = null, address = null))
    }
}

object ScreensResponseHooks {

}