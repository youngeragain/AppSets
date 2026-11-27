//
//  Screen.swift
//  AppSets
//
//  Created by caiju Xu on 2023/12/25.
//

import SwiftUI
import AVKit
import UIKit

struct Screen: View {
    
    let screenInfo: ScreenInfo
    
    let onBioClickListener: (any Bio) -> Void

    let onMediaClick: ((ScreenMediaFileUrl, [ScreenMediaFileUrl]) -> Void)?
    
    init(
        screenInfo: ScreenInfo,
        onBioClick: @escaping (any Bio) -> Void,
        onMediaClick: ((ScreenMediaFileUrl, [ScreenMediaFileUrl]) -> Void)? = nil
    ) {
        self.screenInfo = screenInfo
        self.onBioClickListener = onBioClick
        self.onMediaClick = onMediaClick
    }
    
    private var medias: [ScreenMediaFileUrl] {
        screenInfo.mediaFileUrls ?? []
    }
    
    private var isContentEmpty: Bool {
        medias.isEmpty
            && String.isNullOrEmpty(screenInfo.screenContent)
            && String.isNullOrEmpty(screenInfo.associateTopics)
            && String.isNullOrEmpty(screenInfo.associateUsers)
    }
    
    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            if isContentEmpty {
                Text("An empty status")
                    .font(.system(size: 14))
                    .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                    .frame(maxWidth: .infinity, minHeight: 120, maxHeight: 120)
            } else {
                if !medias.isEmpty {
                    mediaCountChips
                    mediaCarousel
                }
                if let content = screenInfo.screenContent, !content.isEmpty {
                    Text(content)
                        .font(.system(size: 14))
                        .frame(
                            maxWidth: .infinity,
                            minHeight: 68,
                            maxHeight: 350,
                            alignment: .topLeading
                        )
                        .lineLimit(8)
                }
                if let topics = screenInfo.associateTopics, !topics.isEmpty {
                    Text(topics)
                        .font(.system(size: 12))
                        .lineLimit(1)
                        .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                }
                if let users = screenInfo.associateUsers, !users.isEmpty {
                    Text(users)
                        .font(.system(size: 12))
                        .lineLimit(1)
                        .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                }
            }
            userPart
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
    
    private var mediaCountChips: some View {
        let videoCount = medias.filter { $0.mediaType == ScreenMediaFileUrl.MEDIA_TYPE_VIDEO }.count
        let pictureCount = medias.count - videoCount
        return HStack(spacing: 6) {
            if videoCount > 0 {
                mediaCountChip(videoCount == 1 ? "1 video" : "\(videoCount) videos")
            }
            if pictureCount > 0 {
                mediaCountChip(pictureCount == 1 ? "1 picture" : "\(pictureCount) pictures")
            }
        }
    }
    
    private func mediaCountChip(_ text: String) -> some View {
        Text(text)
            .font(.system(size: 12))
            .foregroundColor(Theme.colorSchema.onSurface)
            .padding(.horizontal, 12)
            .padding(.vertical, 6)
            .overlay(
                Capsule().stroke(Theme.colorSchema.outline, lineWidth: 1)
            )
    }
    
    private var mediaCarousel: some View {
        ScrollView(.horizontal) {
            HStack(spacing: 8) {
                ForEach(medias.indices, id: \.self) { index in
                    mediaCard(medias[index])
                }
            }
        }
        .scrollIndicators(.hidden)
    }
    
    private func mediaCard(_ media: ScreenMediaFileUrl) -> some View {
        let isVideo = media.mediaType == ScreenMediaFileUrl.MEDIA_TYPE_VIDEO
        let rawUrl = isVideo
            ? (media.mediaFileCompanionUrl ?? media.mediaFileUrl)
            : media.mediaFileUrl
        return AppSetsAsyncImage(
            url: URL(string: rawUrl),
            content: { image in
                image
                    .resizable()
                    .scaledToFill()
            },
            placeholder: {
                Rectangle().fill(Theme.colorSchema.outline)
            }
        )
        .frame(width: 250, height: 200)
        .clipped()
        .clipShape(RoundedRectangle(cornerRadius: 16))
        .overlay {
            if isVideo {
                ZStack {
                    Circle()
                        .fill(Theme.colorSchema.primaryContainer)
                        .frame(width: 52, height: 52)
                    Image(systemName: "play.fill")
                        .font(.system(size: 22))
                        .foregroundColor(Theme.colorSchema.onPrimaryContainer)
                }
            }
        }
        .contentShape(Rectangle())
        .onTapGesture {
            onMediaClick?(media, medias)
        }
    }
    
    private var userPart: some View {
        HStack(spacing: 8) {
            Text(screenInfo.postTime ?? "")
                .font(.system(size: 11))
                .foregroundColor(Theme.colorSchema.onSurfaceVariant)
            Spacer()
            if let userInfo = screenInfo.userInfo {
                Text(userInfo.name ?? "")
                    .font(.system(size: 12))
                    .foregroundColor(Theme.colorSchema.onSurface)
                AppSetsAsyncImage(
                    url: URL(string: userInfo.avatarUrl ?? ""),
                    content: { image in
                        image
                            .resizable()
                            .scaledToFill()
                            .frame(width: 24, height: 24)
                            .clipShape(Circle())
                    },
                    placeholder: {
                        Circle()
                            .fill(Theme.colorSchema.outline)
                            .frame(width: 24, height: 24)
                    }
                )
            }
        }
        .padding(.top, 12)
        .padding(.bottom, 6)
        .contentShape(Rectangle())
        .onTapGesture {
            if let userInfo = screenInfo.userInfo {
                onBioClickListener(userInfo)
            }
        }
    }
}

struct ScreenPictures: View {
    let pictures: [ScreenMediaFileUrl]
    
    var body: some View {
        ScrollView(.horizontal) {
            HStack(spacing: 8) {
                ForEach(pictures.indices, id: \.self) { index in
                    AppSetsAsyncImage(
                        url: URL(string: pictures[index].mediaFileUrl),
                        content: { image in
                            image
                                .resizable()
                                .scaledToFill()
                                .frame(width: 250, height: 200)
                                .clipShape(RoundedRectangle(cornerRadius: 16))
                        },
                        placeholder: {
                            RoundedRectangle(cornerRadius: 16)
                                .frame(width: 250, height: 200)
                                .foregroundColor(Theme.colorSchema.outline)
                        }
                    )
                }
            }
        }
        .scrollIndicators(.hidden)
    }
}

#Preview {
    Text("screen")
}
final class AppImageCache {
    static let shared = AppImageCache()

    private let memoryCache = NSCache<NSString, UIImage>()
    private let lock = NSLock()
    private var inFlightTasks: [String: Task<UIImage?, Never>] = [:]

    private init() {
        memoryCache.countLimit = 300
        memoryCache.totalCostLimit = 200 * 1024 * 1024
    }

    func cachedImage(for key: String) -> UIImage? {
        return memoryCache.object(forKey: key as NSString)
    }

    func loadImage(key: String, url: URL) async -> UIImage? {
        if let cached = cachedImage(for: key) {
            return cached
        }

        lock.lock()
        if let task = inFlightTasks[key] {
            lock.unlock()
            return await task.value
        }

        let task = Task<UIImage?, Never> {
            if url.isFileURL {
                return UIImage(contentsOfFile: url.path)
            }
            var request = URLRequest(url: url)
            request.cachePolicy = .returnCacheDataElseLoad
            do {
                let (data, response) = try await URLSession.shared.data(for: request)
                if let httpResponse = response as? HTTPURLResponse,
                   !(200..<300).contains(httpResponse.statusCode) {
                    return nil
                }
                return UIImage(data: data)
            } catch {
                return nil
            }
        }
        inFlightTasks[key] = task
        lock.unlock()

        let image = await task.value

        lock.lock()
        inFlightTasks.removeValue(forKey: key)
        lock.unlock()

        if let image = image {
            let cost = Int(image.size.width * image.size.height * 4)
            memoryCache.setObject(image, forKey: key as NSString, cost: cost)
        }
        return image
    }

    func clear() {
        memoryCache.removeAllObjects()
    }
}

struct AppSetsAsyncImage<Content: View, Placeholder: View>: View {
    let rawUrl: URL?

    let content: (Image) -> Content

    let placeholder: () -> Placeholder

    @State private var image: UIImage?

    init(
        url: URL?,
        @ViewBuilder content: @escaping (Image) -> Content,
        @ViewBuilder placeholder: @escaping () -> Placeholder
    ) {
        self.rawUrl = url
        self.content = content
        self.placeholder = placeholder
        let rawKey = url?.absoluteString ?? ""
        _image = State(initialValue: AppImageCache.shared.cachedImage(for: rawKey))
    }

    var body: some View {
        Group {
            if let image = image {
                content(Image(uiImage: image))
            } else {
                placeholder()
            }
        }
        .task(id: rawUrl?.absoluteString) {
            await loadIfNeeded()
        }
    }

    private func loadIfNeeded() async {
        guard let rawUrl = rawUrl else {
            return
        }
        let rawKey = rawUrl.absoluteString
        if let cached = AppImageCache.shared.cachedImage(for: rawKey) {
            await MainActor.run {
                image = cached
            }
            return
        }
        guard let resolvedUrl = await resolveAppSetsImageUrl(rawUrl) else {
            return
        }
        let loaded = await AppImageCache.shared.loadImage(key: rawKey, url: resolvedUrl)
        await MainActor.run {
            image = loaded
        }
    }
}

struct AppSetsAsyncImagePhase<Content: View>: View {
    let rawUrl: URL?

    let content: (AsyncImagePhase) -> Content

    @State private var image: UIImage?
    @State private var didFail: Bool = false

    init(
        url: URL?,
        @ViewBuilder content: @escaping (AsyncImagePhase) -> Content
    ) {
        self.rawUrl = url
        self.content = content
        let rawKey = url?.absoluteString ?? ""
        _image = State(initialValue: AppImageCache.shared.cachedImage(for: rawKey))
    }

    var body: some View {
        Group {
            if let image = image {
                content(.success(Image(uiImage: image)))
            } else if didFail {
                content(.failure(URLError(.badServerResponse)))
            } else {
                content(.empty)
            }
        }
        .task(id: rawUrl?.absoluteString) {
            await loadIfNeeded()
        }
    }

    private func loadIfNeeded() async {
        guard let rawUrl = rawUrl else {
            return
        }
        let rawKey = rawUrl.absoluteString
        if let cached = AppImageCache.shared.cachedImage(for: rawKey) {
            await MainActor.run {
                image = cached
            }
            return
        }
        guard let resolvedUrl = await resolveAppSetsImageUrl(rawUrl) else {
            await MainActor.run { didFail = true }
            return
        }
        let loaded = await AppImageCache.shared.loadImage(key: rawKey, url: resolvedUrl)
        await MainActor.run {
            image = loaded
            didFail = loaded == nil
        }
    }
}

private func resolveAppSetsImageUrl(_ rawUrl: URL?) async -> URL? {
    guard let rawUrl = rawUrl else {
        return nil
    }
    let rawString = rawUrl.absoluteString
    guard !rawString.isEmpty else {
        return nil
    }
    if rawUrl.scheme != nil {
        return rawUrl
    }
    if let cachedPreSign = CosFileIO.shared.cachedPreSign(rawString),
       let cachedUrl = URL(string: cachedPreSign),
       cachedUrl.scheme != nil {
        return cachedUrl
    }
    var resolvedUrl: URL? = nil
    for attempt in 0..<3 {
        resolvedUrl = await CosFileIO.shared.resolveURL(rawString)
        if let resolvedUrl = resolvedUrl, resolvedUrl.scheme != nil {
            return resolvedUrl
        }
        if attempt < 2 {
            try? await Task.sleep(nanoseconds: 600_000_000)
        }
    }
    return resolvedUrl
}

struct ScreenMediaViewer: View {
    let medias: [ScreenMediaFileUrl]
    let initialIndex: Int

    @Environment(\.dismiss) private var dismiss
    @State private var currentIndex: Int

    init(medias: [ScreenMediaFileUrl], initialIndex: Int) {
        self.medias = medias
        self.initialIndex = initialIndex
        _currentIndex = State(initialValue: initialIndex)
    }

    var body: some View {
        ZStack(alignment: .topTrailing) {
            Color.black
                .ignoresSafeArea()

            if medias.isEmpty {
                Text("no_screenshot")
                    .font(.system(size: 14))
                    .foregroundColor(.white.opacity(0.7))
            } else {
                TabView(selection: $currentIndex) {
                    ForEach(medias.indices, id: \.self) { index in
                        ScreenMediaViewerItem(media: medias[index])
                            .tag(index)
                    }
                }
                .tabViewStyle(.page(indexDisplayMode: .never))

                Text("\(currentIndex + 1)/\(medias.count)")
                    .font(.system(size: 12))
                    .foregroundColor(.white)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 6)
                    .background(Color.black.opacity(0.45).clipShape(Capsule()))
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottom)
                    .padding(.bottom, 40)
                    .allowsHitTesting(false)
            }

            Button(action: {
                dismiss()
            }) {
                Image(systemName: "xmark")
                    .font(.system(size: 16, weight: .bold))
                    .foregroundColor(.white)
                    .frame(width: 40, height: 40)
                    .background(Color.black.opacity(0.45))
                    .clipShape(Circle())
            }
            .padding(.top, DesignTopSafeAreaInset + 12)
            .padding(.trailing, 16)
        }
    }
}

private struct ScreenMediaViewerItem: View {
    let media: ScreenMediaFileUrl

    private var isVideo: Bool {
        media.mediaType == ScreenMediaFileUrl.MEDIA_TYPE_VIDEO
    }

    var body: some View {
        if isVideo {
            ScreenVideoPlayer(media: media)
        } else {
            AppSetsAsyncImagePhase(url: URL(string: media.mediaFileUrl)) { phase in
                switch phase {
                case .success(let image):
                    image
                        .resizable()
                        .scaledToFit()
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                case .failure:
                    Text("no_screenshot")
                        .font(.system(size: 14))
                        .foregroundColor(.white.opacity(0.7))
                case .empty:
                    ProgressView()
                        .tint(.white)
                @unknown default:
                    EmptyView()
                }
            }
        }
    }
}

private struct ScreenVideoPlayer: View {
    let media: ScreenMediaFileUrl

    @State private var player: AVPlayer? = nil

    var body: some View {
        ZStack {
            if let player = player {
                VideoPlayer(player: player)
                    .onAppear {
                        player.play()
                    }
            } else {
                ProgressView()
                    .tint(.white)
            }
        }
        .task {
            let rawUrl = media.mediaFileUrl
            let resolvedUrl = await CosFileIO.shared.resolveURL(rawUrl) ?? URL(string: rawUrl)
            if let resolvedUrl = resolvedUrl {
                player = AVPlayer(url: resolvedUrl)
            }
        }
        .onDisappear {
            player?.pause()
        }
    }
}
