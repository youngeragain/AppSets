//
//  CreateAppPage.swift
//  AppSets
//
//  Created by caiju Xu on 2024/7/11.
//

import SwiftUI
import PhotosUI

private struct AppDownloadForm: Identifiable {
    let id: UUID
    var url: String

    init(id: UUID = UUID(), url: String = "") {
        self.id = id
        self.url = url
    }
}

private struct AppVersionForm: Identifiable {
    let id: UUID
    var version: String
    var versionCode: String
    var changes: String
    var packageSize: String
    var privacyUrl: String
    var downloads: [AppDownloadForm]
    var iconImage: UIImage?
    var bannerImage: UIImage?
    var screenshotImages: [UIImage]

    init(
        id: UUID = UUID(),
        version: String = "",
        versionCode: String = "",
        changes: String = "",
        packageSize: String = "",
        privacyUrl: String = "",
        downloads: [AppDownloadForm] = [],
        iconImage: UIImage? = nil,
        bannerImage: UIImage? = nil,
        screenshotImages: [UIImage] = []
    ) {
        self.id = id
        self.version = version
        self.versionCode = versionCode
        self.changes = changes
        self.packageSize = packageSize
        self.privacyUrl = privacyUrl
        self.downloads = downloads
        self.iconImage = iconImage
        self.bannerImage = bannerImage
        self.screenshotImages = screenshotImages
    }
}

private struct AppPlatformForm: Identifiable {
    let id: UUID
    var name: String
    var packageName: String
    var introduction: String
    var versions: [AppVersionForm]

    init(
        id: UUID = UUID(),
        name: String,
        packageName: String = "",
        introduction: String = "",
        versions: [AppVersionForm] = []
    ) {
        self.id = id
        self.name = name
        self.packageName = packageName
        self.introduction = introduction
        self.versions = versions
    }
}

struct CreateAppPage: View {
    let onBackClickListener: () -> Void
    let onAppCreatedListener: (() -> Void)?

    @Environment(MainViewModel.self) private var viewModel: MainViewModel

    @State private var appName: String = ""
    @State private var category: String = ""
    @State private var website: String = ""
    @State private var developerInfo: String = ""
    @State private var isFree: Bool = true
    @State private var price: String = ""
    @State private var priceUnit: String = "RMB"
    @State private var platforms: [AppPlatformForm] = []
    @State private var customPlatformName: String = ""
    @State private var isCreating: Bool = false
    @State private var errorMessage: String? = nil
    @State private var showSuccessAlert: Bool = false
    @State private var appIconImage: UIImage? = nil
    @State private var appBannerImage: UIImage? = nil

    private let defaultPlatformNames = [
        "Android",
        "iOS",
        "Windows",
        "Linux",
        "Chrome OS",
        "Mac OS",
        "Harmony OS",
        "Kai OS",
        "Sailfish OS",
        "Tizen OS",
        "Wear OS",
        "Ubuntu Touch",
    ]

    init(onBackClick: @escaping () -> Void, onAppCreated: (() -> Void)? = nil) {
        onBackClickListener = onBackClick
        onAppCreatedListener = onAppCreated
    }

    var body: some View {
        ZStack {
            VStack(spacing: 0) {
                BackActionTopBar(
                    backText: "create_app",
                    onBackClick: onBackClickListener,
                    customEndView: {
                        Button(action: createApplication) {
                            Text("ok")
                                .tint(.white)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 8)
                                .background(
                                    RoundedRectangle(cornerRadius: 16)
                                        .foregroundColor(Theme.colorSchema.primary)
                                )
                        }
                        .disabled(isCreating)
                    }
                )
                .padding(.bottom, -DesignTopBarHeight)

                ScrollView {
                    VStack(alignment: .leading, spacing: 20) {
                        Spacer().frame(height: DesignTopBarHeight)
                        if let errorMessage {
                            Text(errorMessage)
                                .font(.system(size: 12))
                                .foregroundColor(Theme.colorSchema.error)
                                .frame(maxWidth: .infinity, alignment: .leading)
                        }
                        basicInformationSection
                        Divider().foregroundColor(Theme.colorSchema.outline)
                        platformsSection
                        Spacer().frame(height: 32)
                    }
                    .padding(.horizontal, 24)
                    .padding(.top, 16)
                }
            }

            if isCreating {
                ZStack {
                    Color.black.opacity(0.3)
                        .ignoresSafeArea()

                    VStack(spacing: 12) {
                        ProgressView()
                            .tint(Theme.colorSchema.primary)
                        Text("processing")
                            .font(.system(size: 12))
                            .foregroundColor(Theme.colorSchema.onSurface)
                    }
                    .padding(.vertical, 24)
                    .padding(.horizontal, 32)
                    .background(Theme.colorSchema.surface)
                    .clipShape(RoundedRectangle(cornerRadius: 16))
                    .overlay(
                        RoundedRectangle(cornerRadius: 16)
                            .stroke(Theme.colorSchema.outline, lineWidth: 1)
                    )
                }
            }
        }
        .frame(minWidth: 0, maxWidth: .infinity, minHeight: 0, maxHeight: .infinity)
        .edgesIgnoringSafeArea(.all)
        .alert("create_application_success", isPresented: $showSuccessAlert) {
            Button("ok") {
                onCreated()
            }
        } message: {
            Text("The application has been created successfully.")
        }
    }

    private var availablePlatformNames: [String] {
        var names = defaultPlatformNames
        for platform in platforms where !names.contains(platform.name) {
            names.append(platform.name)
        }
        return names
    }

    private var basicInformationSection: some View {
        VStack(alignment: .leading, spacing: 16) {
            Text("application_information")
                .font(.system(size: 16, weight: .semibold))
                .foregroundColor(Theme.colorSchema.onSurface)

            HStack(spacing: 16) {
                AppImagePicker(
                    title: "icon",
                    systemImage: "app.dashed",
                    width: 100,
                    height: 100,
                    image: $appIconImage
                )
                AppImagePicker(
                    title: "banner",
                    systemImage: "photo",
                    width: 200,
                    height: 100,
                    image: $appBannerImage
                )
            }
            .frame(maxWidth: .infinity, alignment: .center)

            formField("application_name", text: $appName, placeholder: "Application name")
            formField("app_types", text: $category, placeholder: "Example: tools, social")
            formField(
                "website",
                text: $website,
                placeholder: "https://example.com",
                keyboardType: .URL
            )
            formField(
                "developer_information",
                text: $developerInfo,
                placeholder: "Developer information",
                axis: .vertical
            )

            VStack(alignment: .leading, spacing: 8) {
                Text("pricing")
                    .font(.system(size: 14, weight: .medium))
                    .foregroundColor(Theme.colorSchema.onSurface)

                HStack(spacing: 12) {
                    choiceChip("free", selected: isFree) {
                        isFree = true
                        price = ""
                        priceUnit = ""
                    }
                    choiceChip("paid", selected: !isFree) {
                        isFree = false
                        if priceUnit.isEmpty {
                            priceUnit = "RMB"
                        }
                    }
                }
            }

            if !isFree {
                formField(
                    "single_product_price",
                    text: $price,
                    placeholder: "0.00",
                    keyboardType: .decimalPad
                )

                HStack(spacing: 12) {
                    choiceChip("RMB", selected: priceUnit == "RMB") {
                        priceUnit = "RMB"
                    }
                    choiceChip("USD", selected: priceUnit == "USD") {
                        priceUnit = "USD"
                    }
                }
            }
        }
    }

    private var platformsSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Platforms")
                .font(.system(size: 16, weight: .semibold))
                .foregroundColor(Theme.colorSchema.onSurface)

            Text("Select the platforms that this application supports.")
                .font(.system(size: 12))
                .foregroundColor(Theme.colorSchema.onSurfaceVariant)

            LazyVGrid(
                columns: [GridItem(.adaptive(minimum: 96), spacing: 8)],
                alignment: .leading,
                spacing: 8
            ) {
                ForEach(availablePlatformNames, id: \.self) { platformName in
                    choiceChip(
                        platformName,
                        selected: platforms.contains(where: { $0.name == platformName })
                    ) {
                        togglePlatform(platformName)
                    }
                }
            }

            HStack(spacing: 8) {
                TextField("Custom platform name", text: $customPlatformName)
                    .font(.system(size: 14))
                    .padding(12)
                    .overlay(
                        RoundedRectangle(cornerRadius: 12)
                            .stroke(Theme.colorSchema.outline, lineWidth: 1)
                    )

                Button(action: addCustomPlatform) {
                    Text("add")
                        .tint(.white)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 12)
                        .background(
                            RoundedRectangle(cornerRadius: 12)
                                .foregroundColor(Theme.colorSchema.primary)
                        )
                }
            }

            ForEach($platforms) { platform in
                platformSection(platform)
            }

            if platforms.isEmpty {
                Text("Click a platform above to add platform information.")
                    .font(.system(size: 12))
                    .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                    .frame(maxWidth: .infinity, alignment: .center)
                    .padding(.vertical, 12)
            }
        }
    }

    private func platformSection(_ platform: Binding<AppPlatformForm>) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text("For \(platform.wrappedValue.name)")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(Theme.colorSchema.onSurface)
                Spacer()
                Button(action: {
                    platforms.removeAll { $0.id == platform.wrappedValue.id }
                }) {
                    Image(systemName: "trash")
                        .foregroundColor(Theme.colorSchema.error)
                }
                .buttonStyle(.plain)
            }

            formField(
                "package_name",
                text: platform.packageName,
                placeholder: "com.example.application"
            )
            formField(
                "application_introduction",
                text: platform.introduction,
                placeholder: "Application introduction",
                axis: .vertical
            )

            HStack {
                Text("Versions (\(platform.wrappedValue.versions.count))")
                    .font(.system(size: 14, weight: .medium))
                    .foregroundColor(Theme.colorSchema.onSurface)
                Spacer()
                Button(action: {
                    addVersion(to: platform)
                }) {
                    Label("add_version", systemImage: "plus.circle")
                        .font(.system(size: 13))
                        .foregroundColor(Theme.colorSchema.primary)
                }
                .buttonStyle(.plain)
            }

            ForEach(platform.versions) { version in
                versionSection(version, platformName: platform.wrappedValue.name)
            }

            if platform.wrappedValue.versions.isEmpty {
                Text("no_version_information")
                    .font(.system(size: 12))
                    .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                    .frame(maxWidth: .infinity, alignment: .center)
                    .padding(.vertical, 12)
            }
        }
        .padding(16)
        .background(Theme.colorSchema.surfaceContainerLow)
        .clipShape(RoundedRectangle(cornerRadius: 16))
        .overlay(
            RoundedRectangle(cornerRadius: 16)
                .stroke(Theme.colorSchema.outline, lineWidth: 1)
        )
    }

    private func versionSection(
        _ version: Binding<AppVersionForm>,
        platformName: String
    ) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Divider().foregroundColor(Theme.colorSchema.outline)

            HStack {
                Text("Version")
                    .font(.system(size: 14, weight: .medium))
                    .foregroundColor(Theme.colorSchema.onSurface)
                Spacer()
                Button(action: {
                    removeVersion(version.wrappedValue, fromPlatformNamed: platformName)
                }) {
                    Image(systemName: "minus.circle")
                        .foregroundColor(Theme.colorSchema.error)
                }
                .buttonStyle(.plain)
            }

            formField("version", text: version.version, placeholder: "1.0.0")
            formField(
                "version_code",
                text: version.versionCode,
                placeholder: "1",
                keyboardType: .numberPad
            )
            formField(
                "version_changes",
                text: version.changes,
                placeholder: "Changes in this version",
                axis: .vertical
            )
            formField(
                "package_size_of_version",
                text: version.packageSize,
                placeholder: "Example: 25MB"
            )
            formField(
                "privacy_link_url",
                text: version.privacyUrl,
                placeholder: "https://example.com/privacy",
                keyboardType: .URL
            )

            HStack(spacing: 16) {
                AppImagePicker(
                    title: "icon",
                    systemImage: "app.dashed",
                    width: 80,
                    height: 80,
                    image: version.iconImage
                )
                AppImagePicker(
                    title: "banner",
                    systemImage: "photo",
                    width: 160,
                    height: 80,
                    image: version.bannerImage
                )
            }
            .frame(maxWidth: .infinity, alignment: .center)

            AppScreenshotsPicker(images: version.screenshotImages)

            HStack {
                Text("download_link_url (\(version.wrappedValue.downloads.count))")
                    .font(.system(size: 14, weight: .medium))
                    .foregroundColor(Theme.colorSchema.onSurface)
                Spacer()
                Button(action: {
                    addDownload(to: version)
                }) {
                    Label("add", systemImage: "plus.circle")
                        .font(.system(size: 13))
                        .foregroundColor(Theme.colorSchema.primary)
                }
                .buttonStyle(.plain)
            }

            ForEach(version.downloads) { download in
                HStack(spacing: 8) {
                    TextField("Download link", text: download.url)
                        .font(.system(size: 14))
                        .keyboardType(.URL)
                        .padding(12)
                        .overlay(
                            RoundedRectangle(cornerRadius: 12)
                                .stroke(Theme.colorSchema.outline, lineWidth: 1)
                        )

                    Button(action: {
                        removeDownload(download.wrappedValue, from: version)
                    }) {
                        Image(systemName: "trash")
                            .foregroundColor(Theme.colorSchema.error)
                    }
                    .buttonStyle(.plain)
                }
            }

            if version.wrappedValue.downloads.isEmpty {
                Text("add_link_information")
                    .font(.system(size: 12))
                    .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                    .frame(maxWidth: .infinity, alignment: .center)
                    .padding(.vertical, 8)
            }
        }
        .padding(.top, 4)
    }

    @ViewBuilder
    private func mediaPlaceholder(
        title: String,
        systemImage: String,
        width: CGFloat,
        height: CGFloat
    ) -> some View {
        VStack(spacing: 8) {
            RoundedRectangle(cornerRadius: 16)
                .stroke(
                    Theme.colorSchema.outline,
                    style: StrokeStyle(lineWidth: 1, dash: [4])
                )
                .frame(width: width, height: height)
                .overlay {
                    Image(systemName: systemImage)
                        .font(.system(size: 28))
                        .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                }
            Text(title)
                .font(.system(size: 12))
                .foregroundColor(Theme.colorSchema.onSurfaceVariant)
        }
    }

    private func formField(
        _ title: String,
        text: Binding<String>,
        placeholder: String,
        axis: Axis = .horizontal,
        keyboardType: UIKeyboardType = .default
    ) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title)
                .font(.system(size: 14, weight: .medium))
                .foregroundColor(Theme.colorSchema.onSurface)

            TextField(placeholder, text: text, axis: axis)
                .font(.system(size: 14))
                .keyboardType(keyboardType)
                .lineLimit(axis == .vertical ? 3 ... 6 : 1 ... 1)
                .padding(12)
                .overlay(
                    RoundedRectangle(cornerRadius: 12)
                        .stroke(Theme.colorSchema.outline, lineWidth: 1)
                )
        }
    }

    private func choiceChip(
        _ title: String,
        selected: Bool,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            HStack(spacing: 4) {
                if selected {
                    Image(systemName: "checkmark")
                        .font(.system(size: 11))
                }
                Text(title)
                    .font(.system(size: 13))
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 8)
            .background(selected ? Theme.colorSchema.secondaryContainer : Color.clear)
            .clipShape(Capsule())
            .overlay(Capsule().stroke(Theme.colorSchema.outline, lineWidth: 1))
        }
        .foregroundColor(Theme.colorSchema.onSurface)
        .buttonStyle(.plain)
    }

    private func togglePlatform(_ platformName: String) {
        if let index = platforms.firstIndex(where: { $0.name == platformName }) {
            platforms.remove(at: index)
        } else {
            platforms.append(AppPlatformForm(name: platformName))
        }
    }

    private func addCustomPlatform() {
        let trimmedName = trimmed(customPlatformName)
        if trimmedName.isEmpty {
            errorMessage = "Please input the custom platform name"
            return
        }
        if trimmedName.range(of: "^[A-Za-z0-9]+$", options: .regularExpression) == nil {
            errorMessage = "Platform name should contain letters or numbers only"
            return
        }
        if !platforms.contains(where: { $0.name == trimmedName }) {
            platforms.append(AppPlatformForm(name: trimmedName))
        }
        customPlatformName = ""
        errorMessage = nil
    }

    private func addVersion(to platform: Binding<AppPlatformForm>) {
        var updated = platform.wrappedValue
        updated.versions.append(AppVersionForm())
        platform.wrappedValue = updated
    }

    private func removeVersion(_ version: AppVersionForm, fromPlatformNamed platformName: String) {
        guard let platformIndex = platforms.firstIndex(where: { $0.name == platformName }) else {
            return
        }
        platforms[platformIndex].versions.removeAll { $0.id == version.id }
    }

    private func addDownload(to version: Binding<AppVersionForm>) {
        var updated = version.wrappedValue
        updated.downloads.append(AppDownloadForm())
        version.wrappedValue = updated
    }

    private func removeDownload(
        _ download: AppDownloadForm,
        from version: Binding<AppVersionForm>
    ) {
        var updated = version.wrappedValue
        updated.downloads.removeAll { $0.id == download.id }
        version.wrappedValue = updated
    }

    private func createApplication() {
        guard !isCreating else {
            return
        }

        if let validationError = validate() {
            errorMessage = validationError
            return
        }

        errorMessage = nil
        isCreating = true

        Task {
            let preCheckPassed = await AppSetsRepository.Instance.createApplicationPreCheck(
                appName: trimmed(appName)
            )
            guard preCheckPassed else {
                DispatchQueue.main.async {
                    isCreating = false
                    errorMessage = "This application name is already in use, please use another name"
                }
                return
            }

            guard let iconEndpoint = await uploadImage(appIconImage, label: "application icon") else {
                DispatchQueue.main.async {
                    isCreating = false
                    errorMessage = "Application icon upload failed"
                }
                return
            }
            guard let bannerEndpoint = await uploadImage(appBannerImage, label: "application banner") else {
                DispatchQueue.main.async {
                    isCreating = false
                    errorMessage = "Application banner upload failed"
                }
                return
            }

            var versionIconEndpoints: [UUID: String] = [:]
            var versionBannerEndpoints: [UUID: String] = [:]
            var versionScreenshotEndpoints: [UUID: [String]] = [:]
            for platform in platforms {
                for version in platform.versions {
                    if version.iconImage != nil {
                        guard let endpoint = await uploadImage(
                            version.iconImage,
                            label: "\(platform.name) \(version.version) icon"
                        ) else {
                            DispatchQueue.main.async {
                                isCreating = false
                                errorMessage = "Version icon upload failed"
                            }
                            return
                        }
                        versionIconEndpoints[version.id] = endpoint
                    }
                    if version.bannerImage != nil {
                        guard let endpoint = await uploadImage(
                            version.bannerImage,
                            label: "\(platform.name) \(version.version) banner"
                        ) else {
                            DispatchQueue.main.async {
                                isCreating = false
                                errorMessage = "Version banner upload failed"
                            }
                            return
                        }
                        versionBannerEndpoints[version.id] = endpoint
                    }
                    if !version.screenshotImages.isEmpty {
                        var screenshotEndpoints: [String] = []
                        for screenshot in version.screenshotImages {
                            guard let endpoint = await uploadImage(
                                screenshot,
                                label: "\(platform.name) \(version.version) screenshot"
                            ) else {
                                DispatchQueue.main.async {
                                    isCreating = false
                                    errorMessage = "Screenshot upload failed"
                                }
                                return
                            }
                            screenshotEndpoints.append(endpoint)
                        }
                        versionScreenshotEndpoints[version.id] = screenshotEndpoints
                    }
                }
            }

            let success = await AppSetsRepository.Instance.createApplication(
                params: buildApplicationParams(
                    iconEndpoint: iconEndpoint,
                    bannerEndpoint: bannerEndpoint,
                    versionIconEndpoints: versionIconEndpoints,
                    versionBannerEndpoints: versionBannerEndpoints,
                    versionScreenshotEndpoints: versionScreenshotEndpoints
                )
            )
            DispatchQueue.main.async {
                isCreating = false
                if success {
                    showSuccessAlert = true
                } else {
                    errorMessage = "Failed to create application"
                }
            }
        }
    }

    private func uploadImage(_ image: UIImage?, label: String) async -> String? {
        guard let image = image, let data = image.jpegData(compressionQuality: 0.9) else {
            PurpleLogger.current.d("CreateAppPage", "uploadImage, \(label) has no data")
            return nil
        }
        let endpoint = UUID().uuidString
        let uploaded = await CosFileIO.shared.upload(
            data: data,
            urlEndpoint: endpoint,
            contentType: "image/jpeg"
        )
        return uploaded ? endpoint : nil
    }

    private func validate() -> String? {
        if trimmed(appName).isEmpty {
            return "Please input the application name"
        }
        if trimmed(category).isEmpty {
            return "Please input the application category"
        }
        if appIconImage == nil {
            return "Please choose the application icon"
        }
        if appBannerImage == nil {
            return "Please choose the application banner"
        }

        let websiteValue = trimmed(website)
        if !websiteValue.isEmpty, !isHttpUrl(websiteValue) {
            return "Website should start with http:// or https://"
        }

        if !isFree, trimmed(price).isEmpty {
            return "Please input the price"
        }

        for platform in platforms {
            if trimmed(platform.packageName).isEmpty {
                return "Please input the package name for \(platform.name)"
            }
            if trimmed(platform.introduction).isEmpty {
                return "Please input the introduction for \(platform.name)"
            }
            for version in platform.versions {
                if trimmed(version.version).isEmpty {
                    return "Please input the version for \(platform.name)"
                }
                if trimmed(version.versionCode).isEmpty {
                    return "Please input the version code for \(platform.name)"
                }
                if trimmed(version.privacyUrl).isEmpty {
                    return "Please input the privacy policy URL for \(platform.name)"
                }
                for download in version.downloads {
                    let downloadUrl = trimmed(download.url)
                    if downloadUrl.isEmpty {
                        return "Please input the download link"
                    }
                    if !isHttpUrl(downloadUrl) {
                        return "Download link should start with http:// or https://"
                    }
                }
            }
        }

        return nil
    }

    private func buildApplicationParams(
        iconEndpoint: String,
        bannerEndpoint: String,
        versionIconEndpoints: [UUID: String],
        versionBannerEndpoints: [UUID: String],
        versionScreenshotEndpoints: [UUID: [String]]
    ) -> [String: Any] {
        let uid = LocalAccountManager.Instance.userInfo.uid
        let currentTimeMillis = String(Int64(Date().timeIntervalSince1970 * 1000))

        var params: [String: Any] = [:]
        params["icon_url"] = iconEndpoint
        params["banner_url"] = bannerEndpoint
        params["name"] = trimmed(appName)
        params["category"] = trimmed(category)
        params["website"] = trimmed(website)
        params["developer_info"] = trimmed(developerInfo)
        params["price"] = isFree ? "" : trimmed(price)
        params["price_unit"] = isFree ? "" : priceUnit
        params["create_uid"] = uid
        params["update_uid"] = uid
        params["create_time"] = currentTimeMillis
        params["update_time"] = currentTimeMillis
        params["app_id"] = UUID().uuidString

        if !platforms.isEmpty {
            params["platforms"] = platforms.map { platform -> [String: Any] in
                var platformParams: [String: Any] = [
                    "id": platform.id.uuidString,
                    "name": platform.name,
                    "package_name": trimmed(platform.packageName),
                    "introduction": trimmed(platform.introduction),
                ]

                if !platform.versions.isEmpty {
                    platformParams["version_infos"] = platform.versions.map { version -> [String: Any] in
                        var versionParams: [String: Any] = [
                            "version_icon_url": versionIconEndpoints[version.id] ?? iconEndpoint,
                            "version_banner_url": versionBannerEndpoints[version.id] ?? bannerEndpoint,
                            "version": trimmed(version.version),
                            "version_code": trimmed(version.versionCode),
                            "changes": trimmed(version.changes),
                            "package_size": trimmed(version.packageSize),
                            "privacy_url": trimmed(version.privacyUrl),
                            "create_time": currentTimeMillis,
                            "update_time": currentTimeMillis,
                            "create_uid": uid,
                            "id": version.id.uuidString,
                        ]

                        let screenshotEndpoints = versionScreenshotEndpoints[version.id] ?? []
                        if !screenshotEndpoints.isEmpty {
                            versionParams["screenshot_infos"] = screenshotEndpoints.map { endpoint -> [String: Any] in
                                [
                                    "url": endpoint,
                                    "type": "picture",
                                    "content_type": "image/*",
                                    "create_uid": uid,
                                    "update_uid": uid,
                                    "id": UUID().uuidString,
                                    "create_time": currentTimeMillis,
                                    "update_time": currentTimeMillis,
                                ]
                            }
                        }

                        if !version.downloads.isEmpty {
                            versionParams["download_infos"] = version.downloads.map { download -> [String: Any] in
                                [
                                    "url": trimmed(download.url),
                                    "description": "",
                                    "architectures": "",
                                    "size": "",
                                    "id": download.id.uuidString,
                                    "create_uid": uid,
                                    "update_uid": uid,
                                    "create_time": currentTimeMillis,
                                    "update_time": currentTimeMillis,
                                ]
                            }
                        }

                        return versionParams
                    }
                }

                return platformParams
            }
        }

        return params
    }

    private func onCreated() {
        if let onAppCreatedListener {
            onAppCreatedListener()
        } else {
            viewModel.navigationUseCase.navigationUp()
        }
    }

    private func trimmed(_ value: String) -> String {
        value.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private func isHttpUrl(_ value: String) -> Bool {
        let lowercased = value.lowercased()
        return lowercased.hasPrefix("http://") || lowercased.hasPrefix("https://")
    }
}

private struct AppScreenshotsPicker: View {
    @Binding var images: [UIImage]

    @State private var pickerItems: [PhotosPickerItem] = []

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("screenshots")
                    .font(.system(size: 14, weight: .medium))
                    .foregroundColor(Theme.colorSchema.onSurface)
                Spacer()
                PhotosPicker(
                    selection: $pickerItems,
                    maxSelectionCount: 5,
                    matching: .images
                ) {
                    Label("add", systemImage: "plus.circle")
                        .font(.system(size: 13))
                        .foregroundColor(Theme.colorSchema.primary)
                }
            }

            if images.isEmpty {
                Text("no_screenshot")
                    .font(.system(size: 12))
                    .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                    .frame(maxWidth: .infinity, alignment: .center)
                    .padding(.vertical, 8)
            } else {
                ScrollView(.horizontal) {
                    HStack(spacing: 8) {
                        ForEach(images.indices, id: \.self) { index in
                            Image(uiImage: images[index])
                                .resizable()
                                .scaledToFill()
                                .frame(width: 120, height: 120)
                                .clipShape(RoundedRectangle(cornerRadius: 12))
                                .overlay(alignment: .topTrailing) {
                                    Button(action: {
                                        images.remove(at: index)
                                    }) {
                                        Image(systemName: "xmark.circle.fill")
                                            .foregroundColor(.white)
                                            .background(Color.black.opacity(0.55).clipShape(Circle()))
                                    }
                                    .padding(4)
                                    .buttonStyle(.plain)
                                }
                        }
                    }
                }
                .scrollIndicators(.hidden)
            }
        }
        .onChange(of: pickerItems) { newItems in
            Task {
                var loadedImages: [UIImage] = []
                for item in newItems {
                    if let data = try? await item.loadTransferable(type: Data.self),
                       let image = UIImage(data: data) {
                        loadedImages.append(image)
                    }
                }
                await MainActor.run {
                    images.append(contentsOf: loadedImages)
                    pickerItems = []
                }
            }
        }
    }
}

private struct AppImagePicker: View {
    let title: String
    let systemImage: String
    let width: CGFloat
    let height: CGFloat
    @Binding var image: UIImage?

    @State private var pickerItem: PhotosPickerItem?

    var body: some View {
        VStack(spacing: 8) {
            PhotosPicker(selection: $pickerItem, matching: .images) {
                Group {
                    if let image = image {
                        Image(uiImage: image)
                            .resizable()
                            .scaledToFill()
                    } else {
                        ZStack {
                            RoundedRectangle(cornerRadius: 28)
                                .fill(Theme.colorSchema.surfaceContainerLow)
                            Image(systemName: systemImage)
                                .font(.system(size: 28))
                                .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                        }
                    }
                }
                .frame(width: width, height: height)
                .clipShape(RoundedRectangle(cornerRadius: 28))
                .overlay(
                    RoundedRectangle(cornerRadius: 28)
                        .stroke(
                            Theme.colorSchema.outline,
                            style: StrokeStyle(lineWidth: 1, dash: image == nil ? [4] : [])
                        )
                )
            }
            Text(title)
                .font(.system(size: 12))
                .foregroundColor(Theme.colorSchema.onSurfaceVariant)
        }
        .onChange(of: pickerItem) { newItem in
            Task {
                if let data = try? await newItem?.loadTransferable(type: Data.self),
                   let loadedImage = UIImage(data: data) {
                    await MainActor.run {
                        image = loadedImage
                    }
                }
            }
        }
    }
}

#Preview {
    VStack {
        let viewModel = MainViewModel()
        CreateAppPage(onBackClick: {
        }).environment(viewModel)
    }.onAppear(perform: {
        LocalContext.provide(t: ContextImpl())
    })
}
