//
//  UserInfoUseCase.swift
//  AppSets
//
//  Created by caiju Xu on 2024/7/10.
//

import Foundation

@Observable
class UserInfoUseCase {
    
    var currentUserInfo: UserInfo = LocalAccountManager.Instance.userInfo
    
    func updateCurrentUserInfoByUid(_ uid: String, requestOnlyUserInfo: Bool = false) {
        if String.isNullOrEmpty(uid) {
            currentUserInfo = LocalAccountManager.Instance.userInfo
            return
        }
        Task {
            if let userInfo = await UserRepository.Instance.getUserInfoByUid(uid) {
                DispatchQueue.main.async {
                    self.currentUserInfo = userInfo
                    LocalAccountManager.Instance.updateUserInfo(userInfo)
                }
            }
        }
    }
    
    func updateCurrentUserInfo(_ userInfo: UserInfo) {
        self.currentUserInfo = userInfo
    }
    
}
