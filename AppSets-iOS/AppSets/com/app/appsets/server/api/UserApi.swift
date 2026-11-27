//
//  UserApi.swift
//  AppSets
//
//  Created by caiju Xu on 2024/7/9.
//

import Foundation

protocol UserApi {
    
    func login(account:String, password:String) async -> DesignResponse<String>
    
    func signUp(params: [String: Any]) async -> DesignResponse<Bool>
    
    func preSignUp(account: String) async -> DesignResponse<Bool>
    
    func getLoggedUseInfo() async -> DesignResponse<UserInfo>
    
    func updateUserInfo(params: [String: String?]) async -> DesignResponse<Bool>
    
    func getUserInfoByUid(_ uid: String) async -> DesignResponse<UserInfo>
    
    func signOut() async -> DesignResponse<Bool>
    
    func getFriends() async -> DesignResponse<[UserInfo]>
    
    func getChatGroupInfoList() async -> DesignResponse<[GroupInfo]>
    
    func createChatGroup(name: String, introduction: String?, iconUrl: String?) async -> DesignResponse<Bool>
    
    func createChatGroupPreCheck(name: String) async -> DesignResponse<Bool>
    
    func requestAddFriend(targetUid: String) async -> DesignResponse<String>
    
    func requestAddFriendFeedback(requestId: String, accepted: Bool) async -> DesignResponse<Bool>
    
    func requestJoinGroup(groupId: String) async -> DesignResponse<String>
    
    func requestJoinGroupFeedback(requestId: String, accepted: Bool) async -> DesignResponse<Bool>
    
    func getGroupInfoById(_ groupId: String) async -> DesignResponse<GroupInfo>
    
    func getIndexRecommendScreens(page: Int, pageSize: Int) async -> DesignResponse<[ScreenInfo]>
    
    func getScreensByUid(_ uid: String, page: Int, pageSize: Int) async-> DesignResponse<[ScreenInfo]>
    
    func addScreen(params: AddUserScreenParams) async -> DesignResponse<Bool>
    
    func getScreenReviews(screenId: String) async -> DesignResponse<[ScreenReview]>
    
    func addScreenReview(screenId: String, content: String) async -> DesignResponse<Bool>
    
    func screenViewedByUser(screenId: String) async -> DesignResponse<Bool>
    
    func getScreenViewCount(screenId: String) async -> DesignResponse<Int>
    
    func screenLikeItByUser(screenId: String, count: Int) async -> DesignResponse<Bool>
    
    func getScreenLikedCount(screenId: String) async -> DesignResponse<Int>
    
    func screenCollectByUser(screenId: String, category: String?) async -> DesignResponse<Bool>
    
    func removeCollectedScreen(screenId: String) async -> DesignResponse<Bool>
    
    func screenIsCollectByUser(screenId: String) async -> DesignResponse<Bool>
    
    func changeScreenPublicState(screenId: String, isPublic: Bool) async -> DesignResponse<Bool>
    
    func flipFollowToUserState(uid: String) async -> DesignResponse<Bool>
    
    func getFollowersByUser(uid: String) async -> DesignResponse<[String: [UserInfo]?]>
    
    func getMyFollowedThisUser(uid: String) async -> DesignResponse<Bool>
}
