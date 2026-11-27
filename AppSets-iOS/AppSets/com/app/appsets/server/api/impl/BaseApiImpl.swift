//
//  BaseApiImpl.swift
//  AppSets
//
//  Created by caiju Xu on 2024/7/15.
//

import Alamofire
import Foundation

class BaseApiImpl {
    private static let TAG = "BaseApiImpl"

    let defaultReponseProvider: DefaultResponseProvider
    let baseUrlProvider: BaseUrlProvider

    init(_ defaultReponseProvider: DefaultResponseProvider, _ baseUrlProvider: BaseUrlProvider) {
        self.defaultReponseProvider = defaultReponseProvider
        self.baseUrlProvider = baseUrlProvider
    }

    private func contactApi(_ api: String) -> String {
        return "\(baseUrlProvider.provideUrl())\(api)"
    }

    func getResponse<D:Codable, T: DesignResponse<D>>(
        _ t: T.Type = T.self,
        _ d: D.Type = D.self,
        api: String,
        method: HTTPMethod = .get,
        params: Parameters? = nil,
        headers: HTTPHeaders? = nil
    ) async -> T {
        let url = contactApi(api)
        do {
            let overrideHeaders = headers ?? DesignHttp.provideHeaders(url)
            let data = try await DesignHttp.requestData(
                url: url,
                method: method.rawValue,
                params: params,
                headers: overrideHeaders
            )
            let response = try JSONDecoder().decode(T.self, from: data)
            return response
        } catch let error {
            PurpleLogger.current.d(
                BaseApiImpl.TAG,
                """
                getResponse, error:\(error),
                url: \(url)
                """
            )
            // Error responses (401/403) still carry a DesignResponse body.
            // Decode it so callers can react to the business code (for
            // example an invalidated login session).
            let nsError = error as NSError
            if let body = nsError.userInfo["body"] as? String,
               let bodyData = body.data(using: .utf8),
               let response = try? JSONDecoder().decode(T.self, from: bodyData) {
                return response
            }
        }
        return defaultReponseProvider.provideResponse(d) as! T
    }

    func getDownloadResponse(
        api: String,
        method: HTTPMethod = .get,
        params: Parameters? = nil,
        headers: HTTPHeaders? = nil
    ) -> HTTPURLResponse? {
        let url = contactApi(api)
        let overrideHeaders = headers ?? DesignHttp.provideHeaders(url)

        let response = DesignHttp.session
            .download(
                url,
                method: method,
                parameters: params,
                encoding: JSONEncoding.default,
                headers: overrideHeaders
            )
            .response
        return response
    }
}
