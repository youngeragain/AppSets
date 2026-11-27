//
//  MediaFallComponent.swift
//  AppSets
//
//  Created by caiju Xu on 2023/12/24.
//

import SwiftUI
import AVKit

struct MediaPage: View {

    @Environment(MainViewModel.self) var viewModel: MainViewModel

    @State private var items: [MediaFallDataObject] = []
    @State private var isLoading = false
    @State private var isLoadingMore = false
    @State private var errorMessage: String?
    @State private var didLoad = false
    @State private var nextPage = 2
    @State private var hasMore = true
    @State private var selectedMedia: MediaFallDataObject?

    var body: some View {
        VStack(spacing: 0) {
            header
            content
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Theme.colorSchema.background)
        .onAppear {
            if !didLoad {
                didLoad = true
                Task { await loadInitial() }
            }
        }
        .sheet(
            isPresented: Binding(
                get: { selectedMedia != nil },
                set: { isPresented in
                    if !isPresented {
                        selectedMedia = nil
                    }
                }
            )
        ) {
            if let media = selectedMedia {
                MediaPreviewSheet(media: media)
            }
        }
    }

    private var header: some View {
        HStack(alignment: .center, spacing: 12) {
            Button(action: {
                viewModel.navigationUseCase.navigationUp()
            }) {
                SwiftUI.Image(systemName: "chevron.left")
                    .font(.system(size: 18, weight: .thin))
                    .foregroundColor(Theme.colorSchema.onBackground)
            }
            Text("Media")
                .font(.system(size: 20, weight: .bold))
                .foregroundColor(Theme.colorSchema.onBackground)
            Spacer()
            if isLoading {
                ProgressView()
            }
        }
        .padding(.horizontal, 16)
        .padding(.top, DesignTopSafeAreaInset)
        .padding(.bottom, 12)
        .background(Theme.colorSchema.background)
    }

    @ViewBuilder
    private var content: some View {
        if isLoading && items.isEmpty {
            Spacer()
            ProgressView()
            Spacer()
        } else if items.isEmpty, let errorMessage {
            Spacer()
            statusView(message: errorMessage, showsRetry: true)
            Spacer()
        } else if items.isEmpty {
            Spacer()
            statusView(message: "No media yet", showsRetry: false)
            Spacer()
        } else {
            ScrollView(.vertical) {
                LazyVStack(spacing: 12) {
                    ForEach(Array(items.enumerated()), id: \.offset) { index, media in
                        MediaListRow(media: media)
                            .contentShape(Rectangle())
                            .onTapGesture {
                                selectedMedia = media
                            }
                            .onAppear {
                                if index >= items.count - 3 {
                                    Task { await loadMore() }
                                }
                            }
                    }
                    if isLoadingMore {
                        ProgressView()
                            .padding(.vertical, 12)
                    }
                }
                .padding(.horizontal, 16)
                .padding(.top, 4)
                .padding(.bottom, 88)
            }
            .scrollIndicators(.hidden)
        }
    }

    private func statusView(message: String, showsRetry: Bool) -> some View {
        VStack(spacing: 16) {
            Text(message)
                .font(.system(size: 14))
                .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                .multilineTextAlignment(.center)
            if showsRetry {
                Button(action: {
                    Task { await loadInitial() }
                }) {
                    Text("Retry")
                        .font(.system(size: 14, weight: .medium))
                        .foregroundColor(Theme.colorSchema.onPrimary)
                        .padding(.horizontal, 20)
                        .padding(.vertical, 10)
                        .background(Theme.colorSchema.primary.clipShape(Capsule()))
                }
            }
        }
        .padding(32)
    }

    @MainActor
    private func loadInitial() async {
        guard !isLoading else { return }
        isLoading = true
        errorMessage = nil

        let result = await AppSetsRepository.Instance.getMediaFallContents(page: 1)

        if let result {
            items = result
            nextPage = 2
            hasMore = !result.isEmpty
        } else {
            items = []
            hasMore = false
            errorMessage = "Unable to load media"
        }

        isLoading = false
    }

    @MainActor
    private func loadMore() async {
        guard !isLoading, !isLoadingMore, hasMore, !items.isEmpty else { return }
        isLoadingMore = true

        let page = nextPage
        let result = await AppSetsRepository.Instance.getMediaFallContents(page: page)

        if let result, !result.isEmpty {
            items.append(contentsOf: result)
            nextPage = page + 1
        } else {
            hasMore = false
        }

        isLoadingMore = false
    }
}

private struct MediaListRow: View {

    let media: MediaFallDataObject

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            thumbnail
            VStack(alignment: .leading, spacing: 6) {
                if let title = media.title, !title.isEmpty {
                    Text(title)
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(Theme.colorSchema.onSurface)
                        .lineLimit(2)
                }
                if let description = media.description, !description.isEmpty {
                    Text(description)
                        .font(.system(size: 12))
                        .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                        .lineLimit(3)
                }
                if let fromUrl = media.fromUrl, !fromUrl.isEmpty {
                    Text(fromUrl)
                        .font(.system(size: 10))
                        .foregroundColor(Theme.colorSchema.onSurfaceVariant.opacity(0.8))
                        .lineLimit(1)
                }
            }
            Spacer(minLength: 0)
            if isVideo {
                Image(systemName: "play.circle.fill")
                    .font(.system(size: 22))
                    .foregroundColor(Theme.colorSchema.primary)
            }
        }
        .padding(12)
        .background(Theme.colorSchema.surfaceContainerLow)
        .clipShape(RoundedRectangle(cornerRadius: 16))
        .overlay(
            RoundedRectangle(cornerRadius: 16)
                .stroke(Theme.colorSchema.outline, lineWidth: 1)
        )
    }

    private var thumbnail: some View {
        AppSetsAsyncImagePhase(url: thumbnailURL) { phase in
            switch phase {
            case .success(let image):
                image
                    .resizable()
                    .scaledToFill()
            case .failure:
                thumbnailPlaceholder
            case .empty:
                ZStack {
                    Theme.colorSchema.outline
                    ProgressView()
                        .tint(Theme.colorSchema.onSurface)
                }
            @unknown default:
                thumbnailPlaceholder
            }
        }
        .frame(width: 88, height: 88)
        .clipShape(RoundedRectangle(cornerRadius: 12))
    }

    private var thumbnailPlaceholder: some View {
        ZStack {
            Theme.colorSchema.outline
            Image(systemName: isVideo ? "video" : "photo")
                .font(.system(size: 24))
                .foregroundColor(Theme.colorSchema.onSurfaceVariant)
        }
    }

    private var normalizedType: String {
        (media.mediaType ?? "").lowercased()
    }

    private var isVideo: Bool {
        if normalizedType.contains("video") {
            return true
        }
        if normalizedType.contains("image") {
            return false
        }
        let raw = (media.mediaUrl ?? media.mediaCompanionUrl ?? "").lowercased()
        return [".mp4", ".mov", ".m4v", ".webm", ".mkv", ".avi"].contains { raw.contains($0) }
    }

    private var thumbnailURL: URL? {
        let raw = isVideo
            ? (media.mediaCompanionUrl ?? media.mediaUrl)
            : (media.mediaUrl ?? media.mediaCompanionUrl)
        guard let raw, !raw.isEmpty else { return nil }
        return URL(string: raw)
    }
}

private struct MediaPreviewSheet: View {

    let media: MediaFallDataObject

    @Environment(\.dismiss) private var dismiss
    @State private var player = AVPlayer()
    @State private var didConfigurePlayer = false

    var body: some View {
        ZStack(alignment: .topTrailing) {
            Color.black
                .ignoresSafeArea()
            previewContent
            infoOverlay
            Button(action: {
                dismiss()
            }) {
                Image(systemName: "xmark")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundColor(.white)
                    .padding(12)
                    .background(Color.black.opacity(0.55).clipShape(Circle()))
            }
            .padding(.top, 16)
            .padding(.trailing, 16)
        }
        .onDisappear {
            player.pause()
        }
    }

    @ViewBuilder
    private var previewContent: some View {
        if isVideo, let url = videoURL {
            VideoPlayer(player: player)
                .onAppear {
                    guard !didConfigurePlayer else { return }
                    didConfigurePlayer = true
                    player.replaceCurrentItem(with: AVPlayerItem(url: url))
                    player.play()
                }
        } else if let url = imageURL {
            AppSetsAsyncImagePhase(url: url) { phase in
                switch phase {
                case .success(let image):
                    image
                        .resizable()
                        .scaledToFit()
                case .failure:
                    unavailableView
                case .empty:
                    ProgressView()
                        .tint(.white)
                @unknown default:
                    unavailableView
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        } else {
            unavailableView
        }
    }

    private var infoOverlay: some View {
        VStack(alignment: .leading, spacing: 6) {
            Spacer(minLength: 0)
            if let title = media.title, !title.isEmpty {
                Text(title)
                    .font(.system(size: 20, weight: .semibold))
                    .foregroundColor(.white)
                    .lineLimit(2)
            }
            if let description = media.description, !description.isEmpty {
                Text(description)
                    .font(.system(size: 14))
                    .foregroundColor(.white.opacity(0.9))
                    .lineLimit(4)
            }
            if let fromUrl = media.fromUrl, !fromUrl.isEmpty {
                Text(fromUrl)
                    .font(.system(size: 11))
                    .foregroundColor(.white.opacity(0.65))
                    .lineLimit(1)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomLeading)
        .padding(.horizontal, 20)
        .padding(.bottom, 28)
        .background(
            LinearGradient(
                colors: [Color.clear, Color.black.opacity(0.75)],
                startPoint: .center,
                endPoint: .bottom
            )
        )
        .allowsHitTesting(false)
    }

    private var unavailableView: some View {
        VStack(spacing: 10) {
            Image(systemName: "photo")
                .font(.system(size: 40))
                .foregroundColor(.white.opacity(0.5))
            Text("Media unavailable")
                .font(.system(size: 13))
                .foregroundColor(.white.opacity(0.6))
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    private var normalizedType: String {
        (media.mediaType ?? "").lowercased()
    }

    private var isVideo: Bool {
        if normalizedType.contains("video") {
            return true
        }
        if normalizedType.contains("image") {
            return false
        }
        let raw = (media.mediaUrl ?? media.mediaCompanionUrl ?? "").lowercased()
        return [".mp4", ".mov", ".m4v", ".webm", ".mkv", ".avi"].contains { raw.contains($0) }
    }

    private var videoURL: URL? {
        guard let raw = media.mediaUrl, !raw.isEmpty else { return nil }
        return URL(string: raw)
    }

    private var imageURL: URL? {
        guard let raw = media.mediaUrl ?? media.mediaCompanionUrl, !raw.isEmpty else { return nil }
        return URL(string: raw)
    }
}

#Preview {
    MediaPage()
}
