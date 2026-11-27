import Foundation
import QCloudCore

struct TencentCosSTS: Codable {
    let tmpSecretId: String
    let tmpSecretKey: String
    let sessionToken: String
    let duration: Int
    let serverTimeMills: Int64

    func isOutOfDate() -> Bool {
        return (serverTimeMills / 1000 + Int64(duration)) < (Int64(Date().timeIntervalSince1970))
    }
}

struct TencentCosRegionBucket: Codable {
    var region: String
    var bucketName: String
    var filePathPrefix: String

    private var isDecoded: Bool = false

    enum CodingKeys: String, CodingKey {
        case region
        case bucketName
        case filePathPrefix
    }

    mutating func decode() -> TencentCosRegionBucket {
        if isDecoded {
            return self
        }
        region = TencentCosRegionBucket.decodeBase64(region)
        bucketName = TencentCosRegionBucket.decodeBase64(bucketName)
        filePathPrefix = TencentCosRegionBucket.decodeBase64(filePathPrefix)
        isDecoded = true
        return self
    }

    private static func decodeBase64(_ value: String) -> String {
        guard let data = Data(base64Encoded: value),
              let decoded = String(data: data, encoding: .utf8) else {
            return value
        }
        return decoded
    }
}

class AppSetsRepository {
    private static let TAG = "AppSetsRepository"

    static let Instance = AppSetsRepository()

    private let appSestApi: AppSetsApi = AppSetsApiImpl(ApiResponseProvider.INSTANCE, ApiBaseUrlProvider.INSTANCE)

    func getAppToken() async -> Bool {
        let response = await appSestApi.getAppToken()
        let appToken = response.data
        if String.isNullOrEmpty(appToken) {
            PurpleLogger.current.d(AppSetsRepository.TAG, "getAppToken, token isNullOrEmpty")
            return false
        }
        LocalAccountManager.Instance.saveAppToken(appToken)
        PurpleLogger.current.d(AppSetsRepository.TAG, "getAppToken, token is:\(appToken ?? "")")
        return true
    }

    func getIMBrokerProperties() async -> String? {
        let response = await appSestApi.getIMBrokerProperties()
        let properties = response.data
        PurpleLogger.current.d(AppSetsRepository.TAG, "getIMBrokerProperties, properties is:\(properties ?? "")")
        return properties
    }

    func getIndexApplications(_ context: Context) async -> [AppWithCategory]? {
        let response = await appSestApi.getIndexApplications()
        return response.data
    }

    func getSpotLight() async -> SpotLight? {
        let response = await appSestApi.getSpotLight()
        return response.data
    }

    func getUsersApplications(uid: String) async -> [Application]? {
        PurpleLogger.current.d(AppSetsRepository.TAG, "getUsersApplications, uid:\(uid)")
        let response = await appSestApi.getUsersApplications(uid: uid)
        return response.data
    }

    func createApplicationPreCheck(appName: String) async -> Bool {
        let response = await appSestApi.createApplicationPreCheck(appName: appName)
        return response.data ?? false
    }

    func createApplication(params: [String: Any]) async -> Bool {
        PurpleLogger.current.d(AppSetsRepository.TAG, "createApplication")
        let response = await appSestApi.createApplication(params: params)
        return response.data ?? false
    }

    func getGenerateContent() async -> String? {
        let response = await appSestApi.getGenerateContent()
        return response.data
    }

    func getMediaFallContents(page: Int = 1, pageSize: Int = 20) async -> [MediaFallDataObject]? {
        let response = await appSestApi.getMediaFallContents(page: page, pageSize: pageSize)
        return response.data?.content
    }

    func getTencentCosSTS() async -> TencentCosSTS? {
        let response = await appSestApi.getTencentCosSTS()
        return response.data
    }

    func getTencentCosRegionBucket() async -> TencentCosRegionBucket? {
        let response = await appSestApi.getTencentCosRegionBucket()
        return response.data
    }
}

class CosFileIO {
    private static let TAG = "CosFileIO"

    static let shared = CosFileIO()

    private let repository = AppSetsRepository.Instance

    private let lock = NSLock()

    private var tencentCosSTS: TencentCosSTS? = nil

    private var tencentCosRegionBucket: TencentCosRegionBucket? = nil

    private var lastStsRequestTimeMills: Int64 = 0

    private var signedUrlCache: [String: (url: String, expiration: Date)] = [:]

    private static let DEFAULT_SIGN_DURATION: Int = 43200

    private static let STS_REQUEST_INTERVAL_MILLS: Int64 = 10 * 60 * 1000

    private static let pathAllowed: CharacterSet = {
        var allowed = CharacterSet.urlPathAllowed
        allowed.remove(charactersIn: "?#%")
        return allowed
    }()

    private static let queryValueAllowed: CharacterSet = {
        var allowed = CharacterSet.urlQueryAllowed
        allowed.remove(charactersIn: "&+=")
        return allowed
    }()

    private init() {
    }

    func resolveURL(_ rawUrl: String?) async -> URL? {
        guard let signedUrl = await generatePreSign(rawUrl) else {
            return nil
        }
        return URL(string: signedUrl)
    }

    func cachedPreSign(
        _ urlEndpoint: String?,
        infixPath: String? = nil,
        method: String = "GET"
    ) -> String? {
        guard let rawEndpoint = urlEndpoint else {
            return nil
        }
        let endpoint = rawEndpoint.trimmingCharacters(in: .whitespacesAndNewlines)
        if endpoint.isEmpty {
            return nil
        }
        let lowercased = endpoint.lowercased()
        if lowercased.hasPrefix("http://") || lowercased.hasPrefix("https://") {
            return endpoint
        }
        let cacheKey = "\(method.uppercased())|\(infixPath ?? "")|\(endpoint)"
        return getCachedUrl(cacheKey)
    }

    func generatePreSign(
        _ urlEndpoint: String?,
        infixPath: String? = nil,
        method: String = "GET"
    ) async -> String? {
        guard let rawEndpoint = urlEndpoint else {
            return nil
        }
        let endpoint = rawEndpoint.trimmingCharacters(in: .whitespacesAndNewlines)
        if endpoint.isEmpty {
            return nil
        }
        let lowercased = endpoint.lowercased()
        if lowercased.hasPrefix("http://") || lowercased.hasPrefix("https://") {
            return endpoint
        }

        let httpMethod = method.uppercased()
        let cacheKey = "\(httpMethod)|\(infixPath ?? "")|\(endpoint)"
        if let cached = getCachedUrl(cacheKey) {
            return cached
        }

        guard let regionBucket = await getRegionBucket(),
              let sts = await getTencentCosSTS() else {
            return endpoint
        }

        let pathPrefix = regionBucket.filePathPrefix
        let infix = infixPath ?? ""
        let cosPath = "\(pathPrefix)\(infix)\(endpoint)"
        guard let signedUrl = signUrl(
            bucketName: regionBucket.bucketName,
            region: regionBucket.region,
            cosPath: cosPath,
            sts: sts,
            method: httpMethod,
            cacheKey: cacheKey
        ) else {
            return endpoint
        }
        return signedUrl
    }

    func upload(
        data: Data,
        urlEndpoint: String,
        contentType: String? = nil,
        infixPath: String? = nil
    ) async -> Bool {
        guard let uploadUrl = await generatePreSign(
            urlEndpoint,
            infixPath: infixPath,
            method: "PUT"
        ), let url = URL(string: uploadUrl) else {
            PurpleLogger.current.d(CosFileIO.TAG, "upload, generate upload url failed")
            return false
        }
        var request = URLRequest(url: url)
        request.httpMethod = "PUT"
        if let contentType = contentType, !contentType.isEmpty {
            request.setValue(contentType, forHTTPHeaderField: "Content-Type")
        }
        do {
            let (_, response) = try await URLSession.shared.upload(for: request, from: data)
            guard let httpResponse = response as? HTTPURLResponse else {
                return false
            }
            let success = (200..<300).contains(httpResponse.statusCode)
            PurpleLogger.current.d(
                CosFileIO.TAG,
                "upload, endpoint:\(urlEndpoint), statusCode:\(httpResponse.statusCode), success:\(success)"
            )
            return success
        } catch {
            PurpleLogger.current.d(CosFileIO.TAG, "upload failed, error:\(error)")
            return false
        }
    }

    func upload(
        fileUrl: URL,
        urlEndpoint: String,
        contentType: String? = nil,
        infixPath: String? = nil
    ) async -> Bool {
        guard let uploadUrl = await generatePreSign(
            urlEndpoint,
            infixPath: infixPath,
            method: "PUT"
        ), let url = URL(string: uploadUrl) else {
            PurpleLogger.current.d(CosFileIO.TAG, "upload, generate upload url failed")
            return false
        }
        var request = URLRequest(url: url)
        request.httpMethod = "PUT"
        if let contentType = contentType, !contentType.isEmpty {
            request.setValue(contentType, forHTTPHeaderField: "Content-Type")
        }
        do {
            let (_, response) = try await URLSession.shared.upload(for: request, fromFile: fileUrl)
            guard let httpResponse = response as? HTTPURLResponse else {
                return false
            }
            let success = (200..<300).contains(httpResponse.statusCode)
            PurpleLogger.current.d(
                CosFileIO.TAG,
                "upload, endpoint:\(urlEndpoint), statusCode:\(httpResponse.statusCode), success:\(success)"
            )
            return success
        } catch {
            PurpleLogger.current.d(CosFileIO.TAG, "upload failed, error:\(error)")
            return false
        }
    }

    private func getRegionBucket() async -> TencentCosRegionBucket? {
        lock.lock()
        let cached = tencentCosRegionBucket
        lock.unlock()
        if let cached = cached {
            return cached
        }
        guard var fetched = await repository.getTencentCosRegionBucket() else {
            PurpleLogger.current.d(CosFileIO.TAG, "getRegionBucket, fetched is null")
            return nil
        }
        fetched = fetched.decode()
        lock.lock()
        tencentCosRegionBucket = fetched
        lock.unlock()
        return fetched
    }

    private func getTencentCosSTS() async -> TencentCosSTS? {
        lock.lock()
        let cached = tencentCosSTS
        let lastRequestTime = lastStsRequestTimeMills
        lock.unlock()

        if let cached = cached, !cached.isOutOfDate() {
            return cached
        }

        let now = Int64(Date().timeIntervalSince1970 * 1000)
        if now - lastRequestTime < CosFileIO.STS_REQUEST_INTERVAL_MILLS {
            PurpleLogger.current.d(CosFileIO.TAG, "getTencentCosSTS, request too frequently")
            return cached
        }

        var waitCount = 0
        while String.isNullOrEmpty(LocalAccountManager.Instance.provideAppToken()) && waitCount < 10 {
            try? await Task.sleep(nanoseconds: 300_000_000)
            waitCount += 1
        }

        lock.lock()
        lastStsRequestTimeMills = now
        lock.unlock()

        let fetched = await repository.getTencentCosSTS()
        lock.lock()
        if let fetched = fetched {
            tencentCosSTS = fetched
        } else {
            lastStsRequestTimeMills = 0
        }
        lock.unlock()
        PurpleLogger.current.d(CosFileIO.TAG, "getTencentCosSTS, fetched:\(String(describing: fetched))")
        return fetched
    }

    private func signUrl(
        bucketName: String,
        region: String,
        cosPath: String,
        sts: TencentCosSTS,
        method: String,
        cacheKey: String
    ) -> String? {
        let host = "\(bucketName).cos.\(region).myqcloud.com"
        guard let encodedPath = encodePath(cosPath),
              let url = URL(string: "https://\(host)\(encodedPath)") else {
            return nil
        }

        let credential = QCloudCredential()
        credential.secretID = sts.tmpSecretId
        credential.secretKey = sts.tmpSecretKey
        credential.token = nil

        let startSeconds = sts.serverTimeMills > 0
            ? TimeInterval(sts.serverTimeMills / 1000)
            : Date().timeIntervalSince1970
        let signDuration = min(max(sts.duration, 60), CosFileIO.DEFAULT_SIGN_DURATION)
        credential.startDate = Date(timeIntervalSince1970: startSeconds)
        credential.expirationDate = Date(timeIntervalSince1970: startSeconds + TimeInterval(signDuration))

        guard let creator = QCloudAuthentationV5Creator(credential: credential) else {
            PurpleLogger.current.d(CosFileIO.TAG, "signUrl, creator is null")
            return nil
        }
        creator.shouldSignedList = []
        let request = NSMutableURLRequest(url: url)
        request.httpMethod = method

        guard let signature = creator.signature(forData: request),
              let signatureString = signature.signature,
              let encodedSignature = signatureString.addingPercentEncoding(
                withAllowedCharacters: CosFileIO.queryValueAllowed
              ) else {
            PurpleLogger.current.d(CosFileIO.TAG, "signUrl, signature failed")
            return nil
        }

        var signedUrl = "https://\(host)\(encodedPath)?sign=\(encodedSignature)"
        if !sts.sessionToken.isEmpty,
           let encodedToken = sts.sessionToken.addingPercentEncoding(
            withAllowedCharacters: CosFileIO.queryValueAllowed
           ) {
            signedUrl += "&x-cos-security-token=\(encodedToken)"
        }

        let expiration = Date(timeIntervalSince1970: startSeconds + TimeInterval(signDuration) - 60)
        lock.lock()
        signedUrlCache[cacheKey] = (signedUrl, expiration)
        lock.unlock()
        return signedUrl
    }

    private func getCachedUrl(_ cacheKey: String) -> String? {
        lock.lock()
        defer { lock.unlock() }
        guard let cached = signedUrlCache[cacheKey] else {
            return nil
        }
        if cached.expiration <= Date() {
            signedUrlCache.removeValue(forKey: cacheKey)
            return nil
        }
        return cached.url
    }

    private func encodePath(_ cosPath: String) -> String? {
        let path = cosPath.hasPrefix("/") ? cosPath : "/\(cosPath)"
        let encodedSegments = path.split(separator: "/", omittingEmptySubsequences: false).map { segment -> String in
            let value = String(segment)
            return value.addingPercentEncoding(withAllowedCharacters: CosFileIO.pathAllowed) ?? value
        }
        return encodedSegments.joined(separator: "/")
    }
}
