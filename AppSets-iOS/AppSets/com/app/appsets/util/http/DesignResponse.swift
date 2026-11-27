//
//  DesignResponse.swift
//  AppSets
//
//  Created by caiju Xu on 2024/7/8.
//

import Foundation
import Hummingbird

class DesignResponse<D>: ResponseCodable where D : Codable {
    var code: Int

    var info: String?

    var data: D?
    
    init(code: Int, info: String? = nil, data: D? = nil) {
        self.code = code
        self.info = info
        self.data = data
    }
}

/// Business error codes returned by the AppSets server.
enum ApiErrorCode {
    static let tokenMissing = -2
    static let tokenNotFound = -3
    static let tokenExpired = -4
    static let tokenInvalid = -5
    static let tokenTradeInMismatch = -7

    /// The stored user session is no longer valid and a new login is required.
    ///
    /// `-5` is shared by an invalid user token and an invalid *app* token
    /// ("AppToken is invalid!"). The latter happens when a startup API races
    /// the app-token fetch and must not clear the user's login session.
    static func isAuthError(_ code: Int, info: String? = nil) -> Bool {
        switch code {
        case tokenMissing, tokenNotFound, tokenExpired, tokenTradeInMismatch:
            return true
        case tokenInvalid:
            return !(info?.localizedCaseInsensitiveContains("apptoken") ?? false)
        default:
            return false
        }
    }
}

struct DesignResponseStatic {
    public static func notFound<D:Codable>()->DesignResponse<D>{
        return DesignResponse<D>(code: 404, data: nil)
    }
    public static func badRequest<D:Codable>()->DesignResponse<D>{
        return DesignResponse<D>(code: 400, data: nil)
    }
}
