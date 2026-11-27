//
//  PurpleHttp.swift
//  AppSets
//
//  Created by caiju Xu on 2024/7/9.
//

import Foundation
import Alamofire
import AsyncHTTPClient
import NIOCore
import NIOHTTP1

class HttpEventMonitor: EventMonitor {
    
    private static let TAG = "HttpEventMonitor"
    
    func requestDidFinish(_ request: Request) {
        let url = request.request?.url?.absoluteString ?? "未知 URL"
        let duration = request.metrics?.taskInterval.duration ?? 0
        PurpleLogger.current.d(HttpEventMonitor.TAG, "请求完成：\(url)，耗时：\(duration) 秒")
    }

    func request(_ request: Request, didFailTask task: URLSessionTask, with error: Error) {
        let url = request.request?.url?.absoluteString ?? "未知 URL"
        PurpleLogger.current.d(HttpEventMonitor.TAG, "请求失败：\(url)，错误：\(error)")
    }

    func urlSession(_ session: URLSession, dataTask: URLSessionDataTask, didReceive data: Foundation.Data) {
        if(data.count>32){
            PurpleLogger.current.d(HttpEventMonitor.TAG, "收到数据：<数据过长，已折叠>")
            return
        }
        if let str = String(data:data, encoding: .utf8){
            PurpleLogger.current.d(HttpEventMonitor.TAG, "收到数据：\(str)")
        }
    }
}


struct DesignHttp {
    public static let TAG = "DesignHttp"
   
    public static let session: Alamofire.Session = setupSession()

    private static let apiClient: HTTPClient = {
        let configuration = HTTPClient.Configuration(certificateVerification: .none)
        return HTTPClient(
            eventLoopGroupProvider: .singleton,
            configuration: configuration
        )
    }()

    static func requestData(
        url: String,
        method: String,
        params: Parameters?,
        headers: Alamofire.HTTPHeaders?
    ) async throws -> Data {
        var request = HTTPClientRequest(url: url)
        request.method = NIOHTTP1.HTTPMethod(rawValue: method.uppercased()) ?? .GET
        if let headers = headers {
            for header in headers {
                request.headers.add(name: header.name, value: header.value)
            }
        }
        if let params = params {
            let sanitized = sanitizeJsonObject(params)
            guard JSONSerialization.isValidJSONObject(sanitized) else {
                throw NSError(
                    domain: "DesignHttp",
                    code: -1,
                    userInfo: [NSLocalizedDescriptionKey: "Invalid JSON parameters"]
                )
            }
            let body = try JSONSerialization.data(withJSONObject: sanitized)
            request.headers.replaceOrAdd(name: "Content-Type", value: "application/json")
            request.body = .bytes([UInt8](body))
        }
        let response = try await apiClient.execute(request, timeout: .seconds(30))
        var buffer = try await response.body.collect(upTo: 20 * 1024 * 1024)
        let bytes = buffer.readBytes(length: buffer.readableBytes) ?? []
        let data = Data(bytes)
        guard (200..<300).contains(Int(response.status.code)) else {
            throw NSError(
                domain: "DesignHttp",
                code: Int(response.status.code),
                userInfo: [
                    NSLocalizedDescriptionKey: "HTTP \(response.status.code)",
                    "body": String(data: data, encoding: .utf8) ?? ""
                ]
            )
        }
        return data
    }

    private static func sanitizeJsonObject(_ value: Any) -> Any {
        let mirror = Mirror(reflecting: value)
        if mirror.displayStyle == .optional {
            if let child = mirror.children.first {
                return sanitizeJsonObject(child.value)
            }
            return NSNull()
        }
        if let dictionary = value as? [String: Any] {
            var result: [String: Any] = [:]
            for (key, item) in dictionary {
                let mirror = Mirror(reflecting: item)
                if mirror.displayStyle == .optional && mirror.children.isEmpty {
                    continue
                }
                result[key] = sanitizeJsonObject(item)
            }
            return result
        }
        if let array = value as? [Any] {
            return array.map { sanitizeJsonObject($0) }
        }
        return value
    }
    
    public static func setupSession() -> Alamofire.Session {
        let appConfig = AppConfig.Instance.appConfiguration
        let host = if(String.isNullOrEmpty(appConfig.apiUrl)){
            appConfig.apiHost
        }else{
            appConfig.apiUrl
        }
        let manager = ServerTrustManager(evaluators: [host: DisabledTrustEvaluator()])
        let httpEventMonitor = HttpEventMonitor()
        let session = Alamofire.Session(
            configuration: URLSessionConfiguration.default,
            serverTrustManager: manager,
            eventMonitors: [httpEventMonitor]
        )
        
        return session
    }
    
    public static func provideHeaders(_ url:String) -> Alamofire.HTTPHeaders {
        let appConfig = AppConfig.Instance.appConfiguration
        let apptoken = LocalAccountManager.Instance.provideAppToken() ?? ""
        PurpleLogger.current.d(TAG, "provideHeaders, url:\(url), apptoken:\(apptoken)")
        let headers: Alamofire.HTTPHeaders = [
            "appSetsAppId": appConfig.appSetsAppId,
            ApiDesignEncodeStr.platformStrToMd5: "ios",
            ApiDesignEncodeStr.versionStrToMd5: "300",
            ApiDesignEncodeStr.appTokenStrToMd5: apptoken,
            ApiDesignEncodeStr.tokenStrToMd5: LocalAccountManager.Instance.token ?? ""
        ]
        return headers
    }
    
}
