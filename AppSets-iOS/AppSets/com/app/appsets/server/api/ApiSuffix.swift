//
//  APISuffix.swift
//  AppSets
//
//  Created by caiju Xu on 2024/7/9.
//

import Foundation

struct APISuffix {
    
    public static let API_GET_APP_TOKEN = "/appsets/apptoken/get"
    public static let API_GET_APPSETS_APP_IM_BROKER_PROPERTIES = "/appsets/client_settings/im_broker_properties"
    public static let API_USER_LOGIN = "/user/login"
    public static let API_USER_SIGNUP = "/user/signup"
    public static let API_USER_SIGNUP_PRE = "/user/signup/pre"
    public static let API_USER_INFO = "/user/info/get"
    public static let API_USER_INFO_UPDATE = "/user/info/update"
    public static let API_USER_INFO_BY_UID = "/user/info/get/"
    public static let API_USER_SIGNOUT = "/user/signout"
    public static let API_USER_FRIENDS = "/user/friends"
    public static let API_USER_CHAT_GROUPS = "/user/chatgroups"
    public static let API_USER_CHAT_GROUP_CREATE = "/user/chatgroup"
    public static let API_USER_CHAT_GROUP_PRECHECK = "/user/chatgroup/precheck"
    public static let API_USER_FRIEND_REQUEST = "/user/friend/request"
    public static let API_USER_FRIEND_REQUEST_FEEDBACK = "/user/friend/request/feedback"
    public static let API_USER_CHAT_GROUP_REQUEST_JOIN = "/user/chatgroup/requestjoin"
    public static let API_USER_CHAT_GROUP_REQUEST_JOIN_FEEDBACK = "/user/chatgroup/requestjoin/feedback"
    public static let API_GET_INDEX_APPLICATIONS = "/appsets/apps/index/recommend"
    public static let API_GET_SPOTLIGHT = "/appsets/spotlight"
    public static let API_APP_GET_UPDATE = "/appsets/client/update"
    public static let API_APP_CREATE_PRECHECK = "/appsets/app/create/precheck"
    public static let API_APP_CREATE = "/appsets/app/create"
    public static let API_USER_APPLICATIONS = "/appsets/application/user/"
    public static let API_SCREEN_INDEX_RECOMMEND = "/user/screens/index/recommend"
    public static let API_SCREEN_USER = "/user/screens/"
    public static let API_SCREEN_ADD = "/user/screen"
    public static let API_SCREEN_REVIEWS = "/user/screen/reviews/"
    public static let API_SCREEN_REVIEW_ADD = "/user/screen/review"
    public static let API_SCREEN_VIEWED = "/user/screen/viewedbyuser/"
    public static let API_SCREEN_VIEW_COUNT = "/user/screen/viewcount/"
    public static let API_SCREEN_LIKE = "/user/screen/likeitbyuser/"
    public static let API_SCREEN_LIKE_COUNT = "/user/screen/likecount/"
    public static let API_SCREEN_COLLECT = "/user/screen/collectbyuser/"
    public static let API_SCREEN_COLLECT_REMOVE = "/user/screen/collectbyuser/remove/"
    public static let API_SCREEN_PUBLIC_STATE = "/user/screen/publicstate/"
    public static let API_FOLLOWER_FLIP = "/user/follower/state/flip/"
    public static let API_FOLLOWER_ACTIVE_PASSIVE = "/user/follower/active_passive/"
    public static let API_FOLLOWER_FOLLOWED = "/user/follower/followed/"
    public static let API_SEARCH_COMMON = "/search/common"
    public static let API_GENAI_CONTENT = "/appsets/genai/content"
    public static let API_MEDIA_FALL = "/appsets/mediafall/content"
    public static let API_MEDIA_CONTENT = "/appsets/media_content/"
    public static let API_QRCODE_GEN = "/login/qrcode_code/gen"
    public static let API_QRCODE_STATE = "/login/qrcode_code/state"
    public static let API_QRCODE_SCAN = "/login/qrcode_code/scan"
    public static let API_QRCODE_CONFIRM = "/login/qrcode_code/confirm"
    public static let API_THIRD_PART_COS_STS = "/appsets/thirdpart/tencent/cos/sts"
    public static let API_THIRD_PART_COS_REGION_BUCKET = "/appsets/thirdpart/tencent/cos/regionbucket"
    
    public static func apiBaseUrl() -> String {
        let appConfig = AppConfig.Instance.appConfiguration
        if(String.isNullOrEmpty(appConfig.apiUrl)){
            return "\(appConfig.apiSchema)://\(appConfig.apiHost):\(appConfig.apiPort)"
        }else{
            return "\(appConfig.apiSchema)://\(appConfig.apiUrl)"
        }
        
    }
}
