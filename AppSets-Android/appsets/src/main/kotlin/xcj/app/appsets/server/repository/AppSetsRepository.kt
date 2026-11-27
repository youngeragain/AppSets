package xcj.app.appsets.server.repository

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import xcj.app.appsets.account.LocalAccountManager
import xcj.app.appsets.server.api.ApiProvider
import xcj.app.appsets.server.api.AppSetsApi
import xcj.app.appsets.server.model.Application
import xcj.app.appsets.server.model.AppsWithCategory
import xcj.app.appsets.server.model.MediaContent
import xcj.app.appsets.server.model.SpotLight
import xcj.app.appsets.server.model.UpdateCheckResult
import xcj.app.appsets.settings.ModuleConfig
import xcj.app.appsets.ui.model.ApplicationForCreate
import xcj.app.appsets.util.PictureUrlMapper
import xcj.app.io.components.LocalFileIO
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.foundation.http.DesignResponse
import java.util.UUID

class AppSetsRepository(
    private val appSetsApi: AppSetsApi
) {

    suspend fun getAppToken(): DesignResponse<String> = withContext(Dispatchers.IO) {
        PurpleLogger.current.d(TAG, "getAppToken, thread:${Thread.currentThread()}")
        val appTokenRes =
            appSetsApi.getAppToken(mapOf("appSetsAppId" to ModuleConfig.moduleConfiguration.appsetsAppId))
        return@withContext appTokenRes
    }

    suspend fun getIndexApplications(): DesignResponse<List<AppsWithCategory>> =
        withContext(Dispatchers.IO) {
            PurpleLogger.current.d(TAG, "getIndexApplications, thread:${Thread.currentThread()}")
            val indexApplications = appSetsApi.getIndexApplications()
            val appsWithCategories = indexApplications.data

            val applications = appsWithCategories?.flatMap {
                it.applications
            }
            PictureUrlMapper.mapPictureUrl(applications)
            return@withContext indexApplications
        }

    suspend fun getSpotLight(): DesignResponse<SpotLight> = withContext(Dispatchers.IO) {
        PurpleLogger.current.d(TAG, "getSpotLight, thread:${Thread.currentThread()}")
        return@withContext appSetsApi.getSpotLight()
    }

    suspend fun checkUpdate(versionCode: Int): DesignResponse<UpdateCheckResult> =
        withContext(Dispatchers.IO) {
            PurpleLogger.current.d(TAG, "checkUpdate, thread:${Thread.currentThread()}")
            return@withContext appSetsApi.checkUpdate(versionCode, "android")
        }

    suspend fun getUpdateHistory(): DesignResponse<List<UpdateCheckResult>> =
        withContext(Dispatchers.IO) {
            PurpleLogger.current.d(TAG, "checkUpdate, thread:${Thread.currentThread()}")
            return@withContext appSetsApi.getUpdateHistory(null, "android")
        }

    suspend fun createApplicationPreCheck(appName: String): DesignResponse<Boolean> =
        withContext(Dispatchers.IO) {
            PurpleLogger.current.d(
                TAG, "createApplicationPreCheck, thread:${Thread.currentThread()}"
            )
            return@withContext appSetsApi.createApplicationPreCheck(appName)
        }

    suspend fun createApplication(
        context: Context,
        applicationForCreate: ApplicationForCreate
    ): DesignResponse<Boolean> = withContext(Dispatchers.IO) {
        PurpleLogger.current.d(TAG, "createApplication, thread:${Thread.currentThread()}")
        val uid = LocalAccountManager.userInfo.uid
        val currentTimeMills = System.currentTimeMillis().toString()
        val app = hashMapOf<String, Any?>()
        val uploadUrlEndpoints = mutableListOf<String>()
        val uploadUriList = mutableListOf<Uri>()

        val appIconUrlEndpoint = UUID.randomUUID().toString()
        val appIconUri = applicationForCreate.iconUriProvider.value?.provideUri()
        if (appIconUri != null) {
            uploadUrlEndpoints.add(appIconUrlEndpoint)
            uploadUriList.add(appIconUri)
        }

        val appBannerUrlEndpoint = UUID.randomUUID().toString()
        val appBannerUri = applicationForCreate.bannerUriProvider.value?.provideUri()
        if (appBannerUri != null) {
            uploadUrlEndpoints.add(appBannerUrlEndpoint)
            uploadUriList.add(appBannerUri)
        }

        with(app) {
            put("icon_url", appIconUrlEndpoint)
            put("banner_url", appBannerUrlEndpoint)
            put("name", applicationForCreate.name.value)
            put("category", applicationForCreate.category.value)
            put("website", applicationForCreate.website.value)
            put("developer_info", applicationForCreate.developerInfo.value)
            put("price", applicationForCreate.price.value)
            put("price_unit", applicationForCreate.priceUnit.value)
            put("create_uid", uid)
            put("update_uid", uid)
            put("create_time", currentTimeMills)
            put("update_time", currentTimeMills)
            put("app_id", applicationForCreate.appId)
        }
        if (applicationForCreate.platformForCreates.isNotEmpty()) {
            val platforms = mutableListOf<HashMap<String, Any?>>()
            app["platforms"] = platforms
            applicationForCreate.platformForCreates.forEach { platformForCreate ->
                val platform = hashMapOf<String, Any?>()
                platforms.add(platform)
                with(platform) {
                    put("id", platformForCreate.id)
                    put("name", platformForCreate.name.value)
                    put("package_name", platformForCreate.packageName.value)
                    put("introduction", platformForCreate.introduction.value)
                }
                if (platformForCreate.versionInfoForCreates.isNotEmpty()) {
                    val versionInfos = mutableListOf<HashMap<String, Any?>>()
                    platform["version_infos"] = versionInfos
                    platformForCreate.versionInfoForCreates.forEach { versionInfoForCreate ->
                        val appVersionIconUrlEndpoint = UUID.randomUUID().toString()
                        val appVersionIconUri =
                            versionInfoForCreate.versionIconUriProvider.value?.provideUri()
                        if (appVersionIconUri != null) {
                            uploadUrlEndpoints.add(appVersionIconUrlEndpoint)
                            uploadUriList.add(appVersionIconUri)
                        }

                        val appVersionBannerUrlEndpoint = UUID.randomUUID().toString()
                        val appVersionBannerUri =
                            versionInfoForCreate.versionBannerUriProvider.value?.provideUri()
                        if (appVersionBannerUri != null) {
                            uploadUrlEndpoints.add(appVersionBannerUrlEndpoint)
                            uploadUriList.add(appVersionBannerUri)
                        }

                        val versionInfo = hashMapOf<String, Any?>()
                        versionInfos.add(versionInfo)
                        with(versionInfo) {
                            put("version_icon_url", appVersionIconUrlEndpoint)
                            put("version_banner_url", appVersionIconUrlEndpoint)
                            put("version", versionInfoForCreate.version.value)
                            put("version_code", versionInfoForCreate.versionCode.value)
                            put("changes", versionInfoForCreate.changes.value)
                            put("package_size", versionInfoForCreate.packageSize.value)
                            put("privacy_url", versionInfoForCreate.privacyPolicyUrl.value)
                            put("create_time", currentTimeMills)
                            put("update_time", currentTimeMills)
                            put("create_uid", uid)
                            put("id", versionInfoForCreate.id)
                        }
                        if (versionInfoForCreate.screenshotInfoForCreates.isNotEmpty()) {
                            val screenShotInfos = mutableListOf<HashMap<String, Any?>>()
                            versionInfo["screenshot_infos"] = screenShotInfos
                            versionInfoForCreate.screenshotInfoForCreates.forEach { screenshotInfoForCreate ->
                                val screenshotUrlEndpoint = UUID.randomUUID().toString()
                                val screenshotUri =
                                    screenshotInfoForCreate.pictureUriProvider.value?.provideUri()
                                if (screenshotUri != null) {
                                    uploadUrlEndpoints.add(screenshotUrlEndpoint)
                                    uploadUriList.add(screenshotUri)
                                }

                                val screenShotInfo = hashMapOf<String, Any?>()
                                screenShotInfos.add(screenShotInfo)
                                with(screenShotInfo) {
                                    put("url", screenshotUrlEndpoint)
                                    put("type", "picture")
                                    put("content_type", "image/*")
                                    put("create_uid", uid)
                                    put("update_uid", uid)
                                    put("id", screenshotInfoForCreate.id)
                                    put("create_time", currentTimeMills)
                                    put("update_time", currentTimeMills)
                                }
                            }
                        }
                        if (versionInfoForCreate.downloadInfoForCreates.isNotEmpty()) {
                            val downloadInfos = mutableListOf<HashMap<String, Any?>>()
                            versionInfo["download_infos"] = downloadInfos
                            versionInfoForCreate.downloadInfoForCreates.forEach { downloadInfoForCreate ->
                                val downloadInfo = hashMapOf<String, Any?>()
                                downloadInfos.add(downloadInfo)
                                with(downloadInfo) {
                                    put("create_uid", uid)
                                    put("update_uid", uid)
                                    put("create_time", currentTimeMills)
                                    put("update_time", currentTimeMills)
                                    put("download_times", 0)
                                    put("url", downloadInfoForCreate.url.value)
                                    put("id", downloadInfoForCreate.id)
                                }
                            }
                        }
                    }
                }
            }
        }
        LocalFileIO.current.uploadWithMultiUri(context, uploadUriList, uploadUrlEndpoints)
        return@withContext appSetsApi.createApplication(app)
    }

    suspend fun getApplicationsByUser(uid: String): DesignResponse<List<Application>> =
        withContext(Dispatchers.IO) {
            PurpleLogger.current.d(TAG, "getApplicationsByUser, thread:${Thread.currentThread()}")
            val designResponse = appSetsApi.getUsersApplications(uid)
            PictureUrlMapper.mapPictureUrl(designResponse.data)
            return@withContext designResponse
        }

    suspend fun getMediaContent(
        contentType: String, page: Int, pageSize: Int
    ): DesignResponse<List<MediaContent>> = withContext(Dispatchers.IO) {
        PurpleLogger.current.d(TAG, "getMediaContent, thread:${Thread.currentThread()}")
        val designResponse = appSetsApi.getMediaContent(contentType, page, pageSize)
        PictureUrlMapper.mapPictureUrl(designResponse.data)
        return@withContext designResponse
    }

    suspend fun getIMBrokerProperties(): DesignResponse<String> = withContext(Dispatchers.IO) {
        PurpleLogger.current.d(TAG, "getIMBrokerProperties, thread:${Thread.currentThread()}")
        return@withContext appSetsApi.getIMBrokerProperties()
    }

    companion object {

        private const val TAG = "AppSetsRepository"

        private var INSTANCE: AppSetsRepository? = null

        @Synchronized
        fun getInstance(): AppSetsRepository {
            if (INSTANCE == null) {
                val api = ApiProvider.provide(AppSetsApi::class.java)
                val appSetsRepository = AppSetsRepository(api)
                INSTANCE = appSetsRepository
            }

            return INSTANCE!!
        }
    }
}