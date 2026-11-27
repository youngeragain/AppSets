//
//  AppDetailsPage.swift
//  AppSets
//
//  Created by caiju Xu on 2024/7/11.
//

import SwiftUI
import UIKit

struct AppDetailsPage: View {
    @Environment(MainViewModel.self) var viewModel: MainViewModel

    let application: Application?

    let onBackClickListener: () -> Void

    let onShowApplicationCreatorClickLister: (String?) -> Void

    let onJoinToChatClickLister: (Application) -> Void

    @State private var currentPlatformIndex = 0
    @State private var currentVersionIndex = 0
    @State private var showDownloadSheet = false

    init(application: Application?,
         onBackClick: @escaping () -> Void,
         onShowApplicationCreatorClick: @escaping (String?) -> Void,
         onJoinToChatClick: @escaping (Application) -> Void
    ) {
        self.application = application
        onBackClickListener = onBackClick
        onShowApplicationCreatorClickLister = onShowApplicationCreatorClick
        onJoinToChatClickLister = onJoinToChatClick
    }

    private var selectedPlatform: Platform? {
        guard let platforms = application?.platforms,
              currentPlatformIndex >= 0,
              currentPlatformIndex < platforms.count else {
            return nil
        }
        return platforms[currentPlatformIndex]
    }

    private var selectedVersion: VersionInfo? {
        guard let versions = selectedPlatform?.versionInfos,
              currentVersionIndex >= 0,
              currentVersionIndex < versions.count else {
            return nil
        }
        return versions[currentVersionIndex]
    }

    private var selectedDownloads: [DownloadInfo] {
        selectedVersion?.downloadInfo ?? []
    }

    var body: some View {
        VStack(spacing: 0) {
            if let application = application {
                ScrollView {
                    VStack(alignment: .leading, spacing: 12) {
                        AppHeader(application: application)

                        HStack(spacing: 6) {
                            SuggestionChip(
                                text: "creator_information",
                                onClick: {
                                    onShowApplicationCreatorClickLister(application.createUid)
                                }
                            )
                            SuggestionChip(
                                text: "chat",
                                onClick: {
                                    onJoinToChatClickLister(application)
                                }
                            )
                        }

                        AppBaseInformation(application: application)

                        PlatformInformation(
                            platform: selectedPlatform,
                            maxPlatformIndex: max((application.platforms?.count ?? 1) - 1, 0),
                            currentPlatformIndex: $currentPlatformIndex,
                            currentVersionIndex: $currentVersionIndex,
                            onDownloadClick: {
                                showDownloadSheet = true
                            }
                        )

                        Spacer().frame(height: 80)
                    }
                    .padding(.horizontal, 12)
                    .padding(.top, 12)
                }
                .scrollIndicators(.hidden)
                .safeAreaInset(edge: .top, spacing: 0) {
                    BackActionTopBar(
                        backText: nil,
                        onBackClick: onBackClickListener
                    )
                }
            } else {
                Spacer()
                Text("no_corresponding_application_found")
                    .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                Spacer()
                BackActionTopBar(
                    backText: nil,
                    onBackClick: onBackClickListener
                )
            }
        }
        .frame(minWidth: 0, maxWidth: .infinity, minHeight: 0, maxHeight: .infinity)
        .edgesIgnoringSafeArea(.all)
        .sheet(isPresented: $showDownloadSheet) {
            DownloadSheet(
                application: application,
                downloads: selectedDownloads
            )
            .presentationDetents([.medium, .large])
        }
    }

    @ViewBuilder
    private func AppHeader(application: Application) -> some View {
        VStack(spacing: 16) {
            AppSetsAsyncImage(
                url: URL(string: application.bioUrl ?? application.iconUrl ?? ""),
                content: { image in
                    image
                        .resizable()
                        .scaledToFit()
                        .frame(width: 250, height: 250)
                        .clipShape(RoundedRectangle(cornerRadius: 68))
                },
                placeholder: {
                    RoundedRectangle(cornerRadius: 68)
                        .frame(width: 250, height: 250)
                        .foregroundColor(Theme.colorSchema.outline)
                }
            )
            .overlay(
                RoundedRectangle(cornerRadius: 68)
                    .stroke(Theme.colorSchema.outline, lineWidth: 1)
            )

            Text(application.name ?? "")
                .font(.system(size: 20, weight: .bold))
                .foregroundColor(Theme.colorSchema.onSurface)

            if !selectedDownloads.isEmpty {
                let priceText = String.isNullOrEmpty(application.price)
                    ? "get"
                    : "get_x".replacingOccurrences(
                        of: "%s",
                        with: "\(application.price ?? "") \(application.priceUnit ?? "")"
                    )
                Button(action: {
                    showDownloadSheet = true
                }) {
                    Text(priceText)
                        .font(.system(size: 12))
                        .tint(Theme.colorSchema.onSecondaryContainer)
                        .padding(.horizontal, 18)
                        .padding(.vertical, 10)
                        .background(
                            RoundedRectangle(cornerRadius: 24)
                                .foregroundColor(Theme.colorSchema.secondaryContainer)
                        )
                }
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.top, 12)
    }
}

private struct SuggestionChip: View {
    let text: String
    let onClick: () -> Void

    var body: some View {
        Button(action: onClick) {
            Text(text)
                .font(.system(size: 13))
                .foregroundColor(Theme.colorSchema.onSurface)
                .padding(.horizontal, 14)
                .padding(.vertical, 8)
                .overlay(
                    RoundedRectangle(cornerRadius: 18)
                        .stroke(Theme.colorSchema.outline, lineWidth: 1)
                )
        }
    }
}

private struct AppBaseInformation: View {
    let application: Application

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            InformationRow(title: "category", value: application.category)
            InformationRow(title: "website", value: application.website)
            InformationRow(title: "developer_information", value: application.developerInfo)
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .overlay(
            RoundedRectangle(cornerRadius: 24)
                .stroke(Theme.colorSchema.outline, lineWidth: 1)
        )
    }
}

private struct InformationRow: View {
    let title: String
    let value: String?

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title)
                .font(.system(size: 14, weight: .bold))
                .foregroundColor(Theme.colorSchema.onSurface)
            Text(String.isNullOrEmpty(value) ? "not_offered" : (value ?? ""))
                .font(.system(size: 12))
                .foregroundColor(Theme.colorSchema.onSurfaceVariant)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.vertical, 4)
    }
}

private struct PlatformInformation: View {
    let platform: Platform?
    let maxPlatformIndex: Int
    @Binding var currentPlatformIndex: Int
    @Binding var currentVersionIndex: Int
    let onDownloadClick: () -> Void

    private var version: VersionInfo? {
        guard let versions = platform?.versionInfos,
              currentVersionIndex >= 0,
              currentVersionIndex < versions.count else {
            return nil
        }
        return versions[currentVersionIndex]
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("platform_information")
                .font(.system(size: 16, weight: .bold))
                .foregroundColor(Theme.colorSchema.onSurface)

            if let platform = platform {
                PreviousNext(
                    previousText: "previous_platform",
                    nextText: "next_platform",
                    currentPosition: currentPlatformIndex,
                    maxPosition: maxPlatformIndex
                ) {
                    previousPlatform()
                } onNext: {
                    nextPlatform()
                }

                Text(platform.name ?? "")
                    .font(.system(size: 14))
                    .foregroundColor(Theme.colorSchema.onSurface)

                Text("application_package_name")
                    .font(.system(size: 16, weight: .bold))
                    .foregroundColor(Theme.colorSchema.onSurface)
                Text(platform.packageName ?? "")
                    .font(.system(size: 14))
                    .foregroundColor(Theme.colorSchema.onSurfaceVariant)

                Text("application_introduction")
                    .font(.system(size: 16, weight: .bold))
                    .foregroundColor(Theme.colorSchema.onSurface)
                Text(platform.introduction ?? "")
                    .font(.system(size: 14))
                    .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                    .lineLimit(8)

                if let versions = platform.versionInfos, !versions.isEmpty {
                    Text("version_information")
                        .font(.system(size: 16, weight: .bold))
                        .foregroundColor(Theme.colorSchema.onSurface)

                    if versions.count > 1 {
                        PreviousNext(
                            previousText: "previous_version",
                            nextText: "next_version",
                            currentPosition: currentVersionIndex,
                            maxPosition: versions.count - 1
                        ) {
                            if currentVersionIndex > 0 {
                                currentVersionIndex -= 1
                            }
                        } onNext: {
                            if currentVersionIndex < versions.count - 1 {
                                currentVersionIndex += 1
                            }
                        }
                    }

                    if let version = version {
                        VersionInformation(
                            version: version,
                            downloads: version.downloadInfo ?? [],
                            onDownloadClick: onDownloadClick
                        )
                    }
                }
            } else {
                Text("not_offered")
                    .font(.system(size: 14))
                    .foregroundColor(Theme.colorSchema.onSurfaceVariant)
            }
        }
        .padding(.top, 8)
    }

    private func previousPlatform() {
        if currentPlatformIndex > 0 {
            currentPlatformIndex -= 1
            currentVersionIndex = 0
        }
    }

    private func nextPlatform() {
        if currentPlatformIndex >= 0 {
            currentPlatformIndex += 1
            currentVersionIndex = 0
        }
    }
}

private struct VersionInformation: View {
    let version: VersionInfo
    let downloads: [DownloadInfo]
    let onDownloadClick: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            VStack(alignment: .leading, spacing: 12) {
                Text("version_x".replacingOccurrences(of: "%s", with: version.version ?? ""))
                Text("version_code_x".replacingOccurrences(of: "%s", with: version.versionCode ?? ""))
                Text("version_changes_x".replacingOccurrences(of: "%s", with: version.changes ?? ""))
                Text("version_package_size_x".replacingOccurrences(of: "%s", with: version.packageSize ?? ""))
            }
            .font(.system(size: 13))
            .foregroundColor(Theme.colorSchema.onSurface)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(12)
            .overlay(
                RoundedRectangle(cornerRadius: 24)
                    .stroke(Theme.colorSchema.outline, lineWidth: 1)
            )

            Text("screenshots")
                .font(.system(size: 16, weight: .bold))
                .foregroundColor(Theme.colorSchema.onSurface)

            if let screenshots = version.screenshotInfos, !screenshots.isEmpty {
                ScrollView(.horizontal) {
                    HStack(spacing: 12) {
                        ForEach(screenshots.indices, id: \.self) { index in
                            AppSetsAsyncImage(
                                url: URL(string: screenshots[index].url ?? ""),
                                content: { image in
                                    image
                                        .resizable()
                                        .scaledToFit()
                                        .frame(width: 200, height: 200)
                                        .clipShape(RoundedRectangle(cornerRadius: 12))
                                },
                                placeholder: {
                                    RoundedRectangle(cornerRadius: 12)
                                        .frame(width: 200, height: 200)
                                        .foregroundColor(Theme.colorSchema.outline)
                                }
                            )
                        }
                    }
                }
                .scrollIndicators(.hidden)
            } else {
                Text("no_screenshot")
                    .font(.system(size: 14))
                    .foregroundColor(Theme.colorSchema.onSurfaceVariant)
            }

            Text("download_information_x".replacingOccurrences(of: "%s", with: "\(downloads.count)"))
                .font(.system(size: 16, weight: .bold))
                .foregroundColor(Theme.colorSchema.onSurface)

            if downloads.isEmpty {
                Text("no_download_link_provided")
                    .font(.system(size: 14))
                    .foregroundColor(Theme.colorSchema.onSurfaceVariant)
            } else {
                ForEach(downloads.indices, id: \.self) { index in
                    let download = downloads[index]
                    HStack(alignment: .center, spacing: 12) {
                        VStack(alignment: .leading, spacing: 4) {
                            Text(download.description ?? "not_offered")
                                .font(.system(size: 12))
                                .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                            Text(download.size ?? "not_offered")
                                .font(.system(size: 12))
                                .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                            Text(download.architectures?.joined(separator: ", ") ?? "not_offered")
                                .font(.system(size: 12))
                                .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                        }
                        Spacer()
                        Button(action: {
                            onDownloadClick()
                        }) {
                            Text("download")
                                .font(.system(size: 12))
                                .tint(Theme.colorSchema.onSecondaryContainer)
                                .padding(.horizontal, 14)
                                .padding(.vertical, 8)
                                .background(
                                    RoundedRectangle(cornerRadius: 20)
                                        .foregroundColor(Theme.colorSchema.secondaryContainer)
                                )
                        }
                    }
                    Divider().foregroundColor(Theme.colorSchema.outline)
                }
            }
        }
    }
}

private struct PreviousNext: View {
    let previousText: String
    let nextText: String
    let currentPosition: Int
    let maxPosition: Int
    let onPrevious: () -> Void
    let onNext: () -> Void

    init(
        previousText: String,
        nextText: String,
        currentPosition: Int,
        maxPosition: Int,
        onPrevious: @escaping () -> Void,
        onNext: @escaping () -> Void
    ) {
        self.previousText = previousText
        self.nextText = nextText
        self.currentPosition = currentPosition
        self.maxPosition = maxPosition
        self.onPrevious = onPrevious
        self.onNext = onNext
    }

    var body: some View {
        HStack {
            Spacer()
            if currentPosition > 0 {
                Button(action: onPrevious) {
                    HStack(spacing: 2) {
                        Image(systemName: "chevron.left")
                        Text(previousText)
                    }
                    .font(.system(size: 13))
                    .foregroundColor(Theme.colorSchema.onSecondaryContainer)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 6)
                    .background(
                        RoundedRectangle(cornerRadius: 20)
                            .foregroundColor(Theme.colorSchema.secondaryContainer)
                    )
                }
            }
            if currentPosition < maxPosition {
                Button(action: onNext) {
                    HStack(spacing: 2) {
                        Text(nextText)
                        Image(systemName: "chevron.right")
                    }
                    .font(.system(size: 13))
                    .foregroundColor(Theme.colorSchema.onSecondaryContainer)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 6)
                    .background(
                        RoundedRectangle(cornerRadius: 20)
                            .foregroundColor(Theme.colorSchema.secondaryContainer)
                    )
                }
            }
        }
    }
}

private struct DownloadSheet: View {
    let application: Application?
    let downloads: [DownloadInfo]

    @Environment(\.dismiss) private var dismiss

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Spacer()
                AppSetsAsyncImage(
                    url: URL(string: application?.bioUrl ?? application?.iconUrl ?? ""),
                    content: { image in
                        image
                            .resizable()
                            .scaledToFit()
                            .frame(width: 24, height: 24)
                            .clipShape(RoundedRectangle(cornerRadius: 16))
                    },
                    placeholder: {
                        RoundedRectangle(cornerRadius: 16)
                            .frame(width: 24, height: 24)
                            .foregroundColor(Theme.colorSchema.outline)
                    }
                )
                Text(application?.name ?? "")
                    .font(.system(size: 16, weight: .medium))
                Spacer()
            }
            .padding(.top, 16)

            if downloads.isEmpty {
                Text("no_download_link_provided")
                    .font(.system(size: 14))
                    .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                    .frame(maxWidth: .infinity)
                    .padding(.top, 24)
            } else {
                ScrollView {
                    VStack(spacing: 12) {
                        ForEach(downloads.indices, id: \.self) { index in
                            let download = downloads[index]
                            HStack {
                                VStack(alignment: .leading, spacing: 4) {
                                    Text(download.description ?? "not_offered")
                                        .font(.system(size: 13))
                                    Text(download.size ?? "not_offered")
                                        .font(.system(size: 12))
                                        .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                                }
                                Spacer()
                                Button(action: {
                                    openDownload(download)
                                }) {
                                    Text("download")
                                        .font(.system(size: 12))
                                        .tint(Theme.colorSchema.onSecondaryContainer)
                                        .padding(.horizontal, 14)
                                        .padding(.vertical, 8)
                                        .background(
                                            RoundedRectangle(cornerRadius: 20)
                                                .foregroundColor(Theme.colorSchema.secondaryContainer)
                                        )
                                }
                            }
                            Divider().foregroundColor(Theme.colorSchema.outline)
                        }
                    }
                }
            }
        }
        .padding(.horizontal, 12)
    }

    private func openDownload(_ download: DownloadInfo) {
        guard let urlString = download.url,
              let url = URL(string: urlString) else {
            return
        }
        UIApplication.shared.open(url)
        dismiss()
    }
}

#Preview {
    AppDetailsPage(
        application: Application(),
        onBackClick: {},
        onShowApplicationCreatorClick: { _ in },
        onJoinToChatClick: { _ in }
    )
}
