import Foundation

class UserRepository {
    private static let TAG = "UserRepository"

    static let Instance = UserRepository()

    private let userApi: UserApi = UserApiImpl(ApiResponseProvider.INSTANCE, ApiBaseUrlProvider.INSTANCE)

    func login(account: String, password: String) async -> String? {
        PurpleLogger.current.d(UserRepository.TAG, "login, account:\(account)")
        let response = await userApi.login(account: account, password: password)
        return response.data
    }

    func signUp(params: [String: Any]) async -> Bool {
        PurpleLogger.current.d(UserRepository.TAG, "signUp")
        let response = await userApi.signUp(params: params)
        return response.data ?? false
    }

    func preSignUp(account: String) async -> Bool {
        PurpleLogger.current.d(UserRepository.TAG, "preSignUp, account:\(account)")
        let response = await userApi.preSignUp(account: account)
        return response.data ?? false
    }

    func getLoggedUseInfo() async -> UserInfo? {
        PurpleLogger.current.d(UserRepository.TAG, "getLoggedUseInfo")
        let response = await userApi.getLoggedUseInfo()
        return response.data
    }

    /// Full response variant used to detect an invalidated session.
    func getLoggedUseInfoResponse() async -> DesignResponse<UserInfo> {
        PurpleLogger.current.d(UserRepository.TAG, "getLoggedUseInfoResponse")
        return await userApi.getLoggedUseInfo()
    }

    func updateUserInfo(params: [String: String?]) async -> Bool {
        PurpleLogger.current.d(UserRepository.TAG, "updateUserInfo")
        let response = await userApi.updateUserInfo(params: params)
        return response.data ?? false
    }

    func getUserInfoByUid(_ uid: String) async -> UserInfo? {
        PurpleLogger.current.d(UserRepository.TAG, "getUserInfoByUid, uid:\(uid)")
        let response = await userApi.getUserInfoByUid(uid)
        return response.data
    }

    func signOut() async -> Bool {
        PurpleLogger.current.d(UserRepository.TAG, "signOut")
        let response = await userApi.signOut()
        return response.data ?? false
    }

    func getFriends() async -> [UserInfo]? {
        PurpleLogger.current.d(UserRepository.TAG, "getFriends")
        let response = await userApi.getFriends()
        return response.data
    }

    func getChatGrups() async -> [GroupInfo]? {
        PurpleLogger.current.d(UserRepository.TAG, "getChatGrups")
        let response = await userApi.getChatGroupInfoList()
        return response.data
    }

    func createChatGroup(name: String, introduction: String?, iconUrl: String? = nil) async -> Bool {
        PurpleLogger.current.d(UserRepository.TAG, "createChatGroup, name:\(name)")
        let response = await userApi.createChatGroup(
            name: name,
            introduction: introduction,
            iconUrl: iconUrl
        )
        return response.data ?? false
    }

    func createChatGroupPreCheck(name: String) async -> Bool {
        PurpleLogger.current.d(UserRepository.TAG, "createChatGroupPreCheck, name:\(name)")
        let response = await userApi.createChatGroupPreCheck(name: name)
        return response.data ?? false
    }

    func requestAddFriend(targetUid: String) async -> String? {
        PurpleLogger.current.d(UserRepository.TAG, "requestAddFriend, targetUid:\(targetUid)")
        let response = await userApi.requestAddFriend(targetUid: targetUid)
        return response.data
    }

    func requestAddFriendFeedback(requestId: String, accepted: Bool) async -> Bool {
        let response = await userApi.requestAddFriendFeedback(requestId: requestId, accepted: accepted)
        return response.data ?? false
    }

    func requestJoinGroup(groupId: String) async -> String? {
        let response = await userApi.requestJoinGroup(groupId: groupId)
        return response.data
    }

    func requestJoinGroupFeedback(requestId: String, accepted: Bool) async -> Bool {
        let response = await userApi.requestJoinGroupFeedback(requestId: requestId, accepted: accepted)
        return response.data ?? false
    }

    func getGroupInfoById(_ groupId: String) async -> GroupInfo? {
        let response = await userApi.getGroupInfoById(groupId)
        return response.data
    }

    func addScreen(params: AddUserScreenParams) async -> Bool {
        PurpleLogger.current.d(UserRepository.TAG, "addScreen")
        let response = await userApi.addScreen(params: params)
        return response.data ?? false
    }

    func getScreenReviews(screenId: String) async -> [ScreenReview]? {
        let response = await userApi.getScreenReviews(screenId: screenId)
        return response.data
    }

    func addScreenReview(screenId: String, content: String) async -> Bool {
        let response = await userApi.addScreenReview(screenId: screenId, content: content)
        return response.data ?? false
    }

    func screenViewedByUser(screenId: String) async -> Bool {
        let response = await userApi.screenViewedByUser(screenId: screenId)
        return response.data ?? false
    }

    func getScreenViewCount(screenId: String) async -> Int {
        let response = await userApi.getScreenViewCount(screenId: screenId)
        return response.data ?? 0
    }

    func screenIsCollectByUser(screenId: String) async -> Bool {
        let response = await userApi.screenIsCollectByUser(screenId: screenId)
        return response.data ?? false
    }

    func screenLikeItByUser(screenId: String, count: Int) async -> Bool {
        let response = await userApi.screenLikeItByUser(screenId: screenId, count: count)
        return response.data ?? false
    }

    func getScreenLikedCount(screenId: String) async -> Int {
        let response = await userApi.getScreenLikedCount(screenId: screenId)
        return response.data ?? 0
    }

    func screenCollectByUser(screenId: String, category: String?) async -> Bool {
        let response = await userApi.screenCollectByUser(screenId: screenId, category: category)
        return response.data ?? false
    }

    func removeCollectedScreen(screenId: String) async -> Bool {
        let response = await userApi.removeCollectedScreen(screenId: screenId)
        return response.data ?? false
    }

    func flipFollowToUserState(uid: String) async -> Bool {
        let response = await userApi.flipFollowToUserState(uid: uid)
        return response.data ?? false
    }

    func getFollowersByUser(uid: String) async -> [String: [UserInfo]?]? {
        let response = await userApi.getFollowersByUser(uid: uid)
        return response.data
    }

    func getMyFollowedThisUser(uid: String) async -> Bool {
        let response = await userApi.getMyFollowedThisUser(uid: uid)
        return response.data ?? false
    }
}
