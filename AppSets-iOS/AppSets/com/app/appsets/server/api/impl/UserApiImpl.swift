import Foundation
import Alamofire

class UserApiImpl : BaseApiImpl, UserApi {
    
    private static let TAG = "UserApiImpl"
    
    override init(_ defaultReponseProvider: any DefaultResponseProvider, _ baseUrlProvider: any BaseUrlProvider) {
        super.init(defaultReponseProvider, baseUrlProvider)
    }
    
    
    func login(account: String, password: String) async -> DesignResponse<String> {
        let params:[String: Any] = [
            "account": account,
            "password": password,
            "signInDeviceInfo": DeviceInfoProvider.provideInfo(),
            "signInLocation": "Si Chuan"
        ]
        return await getResponse(
            api: APISuffix.API_USER_LOGIN,
            method: .post,
            params: params
        )
    }
    
    func signUp(params: [String: Any]) async -> DesignResponse<Bool> {
        PurpleLogger.current.d(UserApiImpl.TAG, "signUp")
        return await getResponse(
            api: APISuffix.API_USER_SIGNUP,
            method: .post,
            params: params
        )
    }
    
    func preSignUp(account: String) async -> DesignResponse<Bool> {
        PurpleLogger.current.d(UserApiImpl.TAG, "preSignUp, account:\(account)")
        return await getResponse(
            api: "\(APISuffix.API_USER_SIGNUP_PRE)?ac=\(account)",
            method: .post
        )
    }
    
    func getLoggedUseInfo() async -> DesignResponse<UserInfo> {
        PurpleLogger.current.d(UserApiImpl.TAG, "getLoggedUseInfo")
        return await getResponse(
            api: APISuffix.API_USER_INFO
        )
    }
    
    func updateUserInfo(params: [String: String?]) async -> DesignResponse<Bool> {
        PurpleLogger.current.d(UserApiImpl.TAG, "updateUserInfo")
        return await getResponse(
            api: APISuffix.API_USER_INFO_UPDATE,
            method: .put,
            params: params
        )
    }
    
    func getUserInfoByUid(_ uid: String) async -> DesignResponse<UserInfo> {
        PurpleLogger.current.d(UserApiImpl.TAG, "getUserInfoByUid, uid:\(uid)")
        return await getResponse(
            api: "\(APISuffix.API_USER_INFO_BY_UID)\(uid)"
        )
    }
    
    func signOut() async -> DesignResponse<Bool> {
        PurpleLogger.current.d(UserApiImpl.TAG, "signOut")
        return await getResponse(
            api: APISuffix.API_USER_SIGNOUT
        )
    }
    
    func getFriends() async -> DesignResponse<[UserInfo]> {
        PurpleLogger.current.d(UserApiImpl.TAG, "getFriends")
        return await getResponse(
            api: APISuffix.API_USER_FRIENDS
        )
    }
    
    func getChatGroupInfoList() async -> DesignResponse<[GroupInfo]> {
        PurpleLogger.current.d(UserApiImpl.TAG, "getChatGrups")
        return await getResponse(
            api: APISuffix.API_USER_CHAT_GROUPS
        )
    }
    
    func createChatGroup(name: String, introduction: String?, iconUrl: String? = nil) async -> DesignResponse<Bool> {
        PurpleLogger.current.d(UserApiImpl.TAG, "createChatGroup, name:\(name)")
        var params: [String: Any] = ["name": name]
        if let introduction = introduction {
            params["introduction"] = introduction
        }
        if let iconUrl = iconUrl, !iconUrl.isEmpty {
            params["iconUrl"] = iconUrl
        }
        return await getResponse(
            api: APISuffix.API_USER_CHAT_GROUP_CREATE,
            method: .post,
            params: params
        )
    }
    
    func createChatGroupPreCheck(name: String) async -> DesignResponse<Bool> {
        PurpleLogger.current.d(UserApiImpl.TAG, "createChatGroupPreCheck, name:\(name)")
        return await getResponse(
            api: "\(APISuffix.API_USER_CHAT_GROUP_PRECHECK)?name=\(name)",
            method: .get
        )
    }
    
    func requestAddFriend(targetUid: String) async -> DesignResponse<String> {
        PurpleLogger.current.d(UserApiImpl.TAG, "requestAddFriend, targetUid:\(targetUid)")
        let params: [String: Any] = ["targetUid": targetUid]
        return await getResponse(
            api: APISuffix.API_USER_FRIEND_REQUEST,
            method: .post,
            params: params
        )
    }
    
    func requestAddFriendFeedback(requestId: String, accepted: Bool) async -> DesignResponse<Bool> {
        PurpleLogger.current.d(UserApiImpl.TAG, "requestAddFriendFeedback")
        let params: [String: Any] = [
            "requestId": requestId,
            "accepted": accepted
        ]
        return await getResponse(
            api: APISuffix.API_USER_FRIEND_REQUEST_FEEDBACK,
            method: .post,
            params: params
        )
    }
    
    func requestJoinGroup(groupId: String) async -> DesignResponse<String> {
        PurpleLogger.current.d(UserApiImpl.TAG, "requestJoinGroup, groupId:\(groupId)")
        let params: [String: Any] = ["groupId": groupId]
        return await getResponse(
            api: APISuffix.API_USER_CHAT_GROUP_REQUEST_JOIN,
            method: .post,
            params: params
        )
    }
    
    func requestJoinGroupFeedback(requestId: String, accepted: Bool) async -> DesignResponse<Bool> {
        PurpleLogger.current.d(UserApiImpl.TAG, "requestJoinGroupFeedback")
        let params: [String: Any] = [
            "requestId": requestId,
            "accepted": accepted
        ]
        return await getResponse(
            api: APISuffix.API_USER_CHAT_GROUP_REQUEST_JOIN_FEEDBACK,
            method: .post,
            params: params
        )
    }
    
    func getGroupInfoById(_ groupId: String) async -> DesignResponse<GroupInfo> {
        PurpleLogger.current.d(UserApiImpl.TAG, "getGroupInfoById, groupId:\(groupId)")
        return await getResponse(
            api: "\(APISuffix.API_USER_CHAT_GROUPS)/\(groupId)"
        )
    }
    
    func getIndexRecommendScreens(page: Int, pageSize: Int) async -> DesignResponse<[ScreenInfo]> {
        PurpleLogger.current.d(UserApiImpl.TAG, "getIndexRecommendScreens")
        return await getResponse(
            api: APISuffix.API_SCREEN_INDEX_RECOMMEND
        )
    }
    
    func getScreensByUid(_ uid: String, page: Int, pageSize: Int) async -> DesignResponse<[ScreenInfo]> {
        PurpleLogger.current.d(UserApiImpl.TAG, "getScreensByUid")
        return await getResponse(
            api: "\(APISuffix.API_SCREEN_USER)\(uid)"
        )
    }
    
    func addScreen(params: AddUserScreenParams) async -> DesignResponse<Bool> {
        PurpleLogger.current.d(UserApiImpl.TAG, "addScreen")
        let encoder = JSONEncoder()
        let data = try? encoder.encode(params)
        var dictParams: [String: Any]? = nil
        if let data = data {
            dictParams = try? JSONSerialization.jsonObject(with: data) as? [String: Any]
        }
        return await getResponse(
            api: APISuffix.API_SCREEN_ADD,
            method: .post,
            params: dictParams
        )
    }
    
    func getScreenReviews(screenId: String) async -> DesignResponse<[ScreenReview]> {
        PurpleLogger.current.d(UserApiImpl.TAG, "getScreenReviews, screenId:\(screenId)")
        return await getResponse(
            api: "\(APISuffix.API_SCREEN_REVIEWS)\(screenId)"
        )
    }
    
    func addScreenReview(screenId: String, content: String) async -> DesignResponse<Bool> {
        PurpleLogger.current.d(UserApiImpl.TAG, "addScreenReview, screenId:\(screenId)")
        let params: [String: Any] = [
            "screenId": screenId,
            "content": content
        ]
        return await getResponse(
            api: APISuffix.API_SCREEN_REVIEW_ADD,
            method: .post,
            params: params
        )
    }
    
    func screenViewedByUser(screenId: String) async -> DesignResponse<Bool> {
        return await getResponse(
            api: "\(APISuffix.API_SCREEN_VIEWED)\(screenId)",
            method: .post
        )
    }
    
    func getScreenViewCount(screenId: String) async -> DesignResponse<Int> {
        return await getResponse(
            api: "\(APISuffix.API_SCREEN_VIEW_COUNT)\(screenId)"
        )
    }
    
    func screenLikeItByUser(screenId: String, count: Int) async -> DesignResponse<Bool> {
        return await getResponse(
            api: "\(APISuffix.API_SCREEN_LIKE)\(screenId)?count=\(count)",
            method: .post
        )
    }
    
    func getScreenLikedCount(screenId: String) async -> DesignResponse<Int> {
        return await getResponse(
            api: "\(APISuffix.API_SCREEN_LIKE_COUNT)\(screenId)"
        )
    }
    
    func screenCollectByUser(screenId: String, category: String?) async -> DesignResponse<Bool> {
        var url = "\(APISuffix.API_SCREEN_COLLECT)\(screenId)"
        if let category = category {
            url += "?category=\(category)"
        }
        return await getResponse(
            api: url,
            method: .post
        )
    }
    
    func removeCollectedScreen(screenId: String) async -> DesignResponse<Bool> {
        return await getResponse(
            api: "\(APISuffix.API_SCREEN_COLLECT_REMOVE)\(screenId)",
            method: .post
        )
    }
    
    func screenIsCollectByUser(screenId: String) async -> DesignResponse<Bool> {
        return await getResponse(
            api: "\(APISuffix.API_SCREEN_COLLECT)\(screenId)"
        )
    }
    
    func changeScreenPublicState(screenId: String, isPublic: Bool) async -> DesignResponse<Bool> {
        return await getResponse(
            api: "\(APISuffix.API_SCREEN_PUBLIC_STATE)\(screenId)?public=\(isPublic)",
            method: .put
        )
    }
    
    func flipFollowToUserState(uid: String) async -> DesignResponse<Bool> {
        return await getResponse(
            api: "\(APISuffix.API_FOLLOWER_FLIP)\(uid)"
        )
    }
    
    func getFollowersByUser(uid: String) async -> DesignResponse<[String: [UserInfo]?]> {
        return await getResponse(
            api: "\(APISuffix.API_FOLLOWER_ACTIVE_PASSIVE)\(uid)"
        )
    }
    
    func getMyFollowedThisUser(uid: String) async -> DesignResponse<Bool> {
        return await getResponse(
            api: "\(APISuffix.API_FOLLOWER_FOLLOWED)\(uid)"
        )
    }
}
