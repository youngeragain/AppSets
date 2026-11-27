import Foundation
import Alamofire

class AppSetsApiImpl : BaseApiImpl, AppSetsApi {
    
    private static let TAG = "AppSetsApiImpl"
    
    override init(_ defaultReponseProvider: any DefaultResponseProvider, _ baseUrlProvider: any BaseUrlProvider) {
        super.init(defaultReponseProvider, baseUrlProvider)
    }
    
    func getAppToken() async -> DesignResponse<String> {
        PurpleLogger.current.d(AppSetsApiImpl.TAG, "getAppToken")
        let appConfig = AppConfig.Instance.appConfiguration
        let params:[String:String] = [
            "appSetsAppId" : appConfig.appSetsAppId
        ]
        return await getResponse(
            api: APISuffix.API_GET_APP_TOKEN,
            method: .post,
            params: params
        )
    }
    
    func getIMBrokerProperties() async -> DesignResponse<String> {
        PurpleLogger.current.d(AppSetsApiImpl.TAG, "getIMBrokerProperties")
        return await getResponse(
            api: APISuffix.API_GET_APPSETS_APP_IM_BROKER_PROPERTIES,
            method: .get
        )
    }
    
    func getIndexApplications() async -> DesignResponse<[AppWithCategory]> {
        PurpleLogger.current.d(AppSetsApiImpl.TAG, "getIndexApplications")
        return await getResponse(
            api: APISuffix.API_GET_INDEX_APPLICATIONS,
            method: .post
        )
    }
    
    func getSpotLight() async -> DesignResponse<SpotLight> {
        PurpleLogger.current.d(AppSetsApiImpl.TAG, "getSpotLight")
        return await getResponse(
            api: APISuffix.API_GET_SPOTLIGHT
        )
    }
    
    func getUsersApplications(uid: String) async -> DesignResponse<[Application]> {
        PurpleLogger.current.d(AppSetsApiImpl.TAG, "getUsersApplications, uid:\(uid)")
        return await getResponse(
            api: "\(APISuffix.API_USER_APPLICATIONS)\(uid)"
        )
    }
    
    func createApplicationPreCheck(appName: String) async -> DesignResponse<Bool> {
        PurpleLogger.current.d(AppSetsApiImpl.TAG, "createApplicationPreCheck, appName:\(appName)")
        return await getResponse(
            api: "\(APISuffix.API_APP_CREATE_PRECHECK)?appName=\(appName)"
        )
    }
    
    func createApplication(params: [String: Any]) async -> DesignResponse<Bool> {
        PurpleLogger.current.d(AppSetsApiImpl.TAG, "createApplication")
        return await getResponse(
            api: APISuffix.API_APP_CREATE,
            method: .post,
            params: params
        )
    }
    
    func getGenerateContent() async -> DesignResponse<String> {
        PurpleLogger.current.d(AppSetsApiImpl.TAG, "getGenerateContent")
        return await getResponse(
            api: APISuffix.API_GENAI_CONTENT
        )
    }
    
    func getMediaFallContents(page: Int, pageSize: Int) async -> DesignResponse<PagedContent<[MediaFallDataObject]>> {
        PurpleLogger.current.d(AppSetsApiImpl.TAG, "getMediaFallContents, page:\(page)")
        return await getResponse(
            api: "\(APISuffix.API_MEDIA_FALL)?page=\(page)&pageSize=\(pageSize)"
        )
    }
    
    func getMediaContent(type: String, page: Int, pageSize: Int) async -> DesignResponse<[MediaContent]> {
        PurpleLogger.current.d(AppSetsApiImpl.TAG, "getMediaContent, type:\(type)")
        return await getResponse(
            api: "\(APISuffix.API_MEDIA_CONTENT)\(type)?page=\(page)&size=\(pageSize)"
        )
    }

    func getTencentCosSTS() async -> DesignResponse<TencentCosSTS> {
        PurpleLogger.current.d(AppSetsApiImpl.TAG, "getTencentCosSTS")
        return await getResponse(
            api: APISuffix.API_THIRD_PART_COS_STS
        )
    }

    func getTencentCosRegionBucket() async -> DesignResponse<TencentCosRegionBucket> {
        PurpleLogger.current.d(AppSetsApiImpl.TAG, "getTencentCosRegionBucket")
        return await getResponse(
            api: APISuffix.API_THIRD_PART_COS_REGION_BUCKET
        )
    }
}
