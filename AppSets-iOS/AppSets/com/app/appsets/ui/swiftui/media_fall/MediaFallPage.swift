//
//  MediaFallPage.swift
//  AppSets
//
//  Created by caiju Xu on 2023/12/25.
//

import SwiftUI
import AVFoundation
import Combine
import UIKit

struct MediaFallPage: View {

    @Environment(MainViewModel.self) var viewModel: MainViewModel

    @State private var items: [MediaFallDataObject] = []
    @State private var isInitialLoading = false
    @State private var isLoadingMore = false
    @State private var errorMessage: String?
    @State private var didLoad = false
    @State private var nextPage = 2
    @State private var hasMore = true
    @State private var visibleIndex: Int? = 0
    @State private var isPageActive = true

    var body: some View {
        ZStack {
            Color.black
            content
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color.black)
        .ignoresSafeArea()
        .onAppear {
            isPageActive = true
            if !didLoad {
                didLoad = true
                Task { await loadInitial() }
            }
        }
        .onDisappear {
            isPageActive = false
        }
        .onChange(of: visibleIndex) { _, newValue in
            guard let index = newValue, index >= items.count - 2 else { return }
            Task { await loadMore() }
        }
        .overlay(alignment: .topLeading) {
            Button(action: {
                viewModel.navigationUseCase.navigationUp()
            }) {
                SwiftUI.Image(systemName: "chevron.left")
                    .font(.system(size: 20, weight: .thin))
                    .foregroundColor(.white)
                    .padding(12)
                    .background(Color.black.opacity(0.45).clipShape(Circle()))
            }
            .padding(.top, DesignTopSafeAreaInset)
            .padding(.leading, 12)
        }
    }

    @ViewBuilder
    private var content: some View {
        if isInitialLoading && items.isEmpty {
            ProgressView()
                .tint(.white)
        } else if items.isEmpty, let errorMessage {
            statusView(message: errorMessage, showsRetry: true)
        } else if items.isEmpty {
            statusView(message: "No media yet", showsRetry: false)
        } else {
            GeometryReader { proxy in
                ScrollView(.vertical) {
                    LazyVStack(spacing: 0) {
                        ForEach(Array(items.enumerated()), id: \.offset) { index, item in
                            MediaFallItemView(
                                item: item,
                                isActive: isPageActive && visibleIndex == index
                            )
                            .frame(width: proxy.size.width, height: proxy.size.height)
                            .id(index)
                            .onAppear {
                                if index >= items.count - 2 {
                                    Task { await loadMore() }
                                }
                            }
                        }
                    }
                    .scrollTargetLayout()
                }
                .scrollTargetBehavior(.paging)
                .scrollPosition(id: $visibleIndex)
                .scrollIndicators(.hidden)
                .overlay(alignment: .bottomTrailing) {
                    if isLoadingMore {
                        ProgressView()
                            .tint(.white)
                            .padding(20)
                    }
                }
            }
        }
    }

    private func statusView(message: String, showsRetry: Bool) -> some View {
        VStack(spacing: 16) {
            Text(message)
                .font(.system(size: 14))
                .foregroundColor(.white.opacity(0.8))
                .multilineTextAlignment(.center)
            if showsRetry {
                Button(action: {
                    Task { await loadInitial() }
                }) {
                    Text("Retry")
                        .font(.system(size: 14, weight: .medium))
                        .foregroundColor(.white)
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
        guard !isInitialLoading else { return }
        isInitialLoading = true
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

        isInitialLoading = false
    }

    @MainActor
    private func loadMore() async {
        guard !isInitialLoading, !isLoadingMore, hasMore, !items.isEmpty else { return }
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

private struct MediaFallItemView: View {

    let item: MediaFallDataObject
    let isActive: Bool

    @StateObject private var playerModel = FallPlayerModel()

    var body: some View {
        ZStack {
            Color.black
            mediaContent
            if isVideo {
                if playerModel.isBuffering {
                    ProgressView()
                        .tint(.white)
                        .scaleEffect(1.3)
                } else if !playerModel.isPlaying {
                    Image(systemName: "play.fill")
                        .font(.system(size: 46))
                        .foregroundColor(.white.opacity(0.85))
                        .allowsHitTesting(false)
                }
            }
            infoOverlay
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .clipped()
        .contentShape(Rectangle())
        .onTapGesture {
            if isVideo {
                playerModel.togglePlayPause()
            }
        }
        .onAppear {
            if isVideo {
                playerModel.activate(url: videoURL, play: isActive)
            }
        }
        .onDisappear {
            playerModel.pause()
        }
        .onChange(of: isActive) { _, active in
            guard isVideo else { return }
            if active {
                playerModel.activate(url: videoURL, play: true)
            } else {
                playerModel.pause()
            }
        }
    }

    @ViewBuilder
    private var mediaContent: some View {
        if isVideo {
            if videoURL != nil {
                FallPlayerLayerView(player: playerModel.player)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .allowsHitTesting(false)
            } else {
                unavailableView
            }
        } else if let url = imageURL {
            AppSetsAsyncImagePhase(url: url) { phase in
                switch phase {
                case .success(let image):
                    image
                        .resizable()
                        .scaledToFill()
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
            .clipped()
        } else {
            unavailableView
        }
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
        .background(Color.black)
    }

    private var infoOverlay: some View {
        VStack(alignment: .leading, spacing: 6) {
            Spacer(minLength: 0)
            if let title = item.title, !title.isEmpty {
                Text(title)
                    .font(.system(size: 20, weight: .thin))
                    .foregroundColor(.white)
                    .lineLimit(2)
            }
            if let description = item.description, !description.isEmpty {
                Text(description)
                    .font(.system(size: 14))
                    .foregroundColor(.white.opacity(0.9))
                    .lineLimit(4)
            }
            if let fromUrl = item.fromUrl, !fromUrl.isEmpty {
                Text(fromUrl)
                    .font(.system(size: 11))
                    .foregroundColor(.white.opacity(0.65))
                    .lineLimit(1)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomLeading)
        .padding(.leading, 20)
        .padding(.trailing, 24)
        .padding(.bottom, 36)
        .background(
            LinearGradient(
                colors: [Color.clear, Color.black.opacity(0.15), Color.black.opacity(0.8)],
                startPoint: .center,
                endPoint: .bottom
            )
        )
        .allowsHitTesting(false)
    }

    private var normalizedType: String {
        (item.mediaType ?? "").lowercased()
    }

    private var isVideo: Bool {
        if normalizedType.contains("video") {
            return true
        }
        if normalizedType.contains("image") {
            return false
        }
        let raw = (item.mediaUrl ?? item.mediaCompanionUrl ?? "").lowercased()
        return [".mp4", ".mov", ".m4v", ".webm", ".mkv", ".avi"].contains { raw.contains($0) }
    }

    private var videoURL: URL? {
        guard let raw = item.mediaUrl, !raw.isEmpty else { return nil }
        return URL(string: raw)
    }

    private var imageURL: URL? {
        guard let raw = item.mediaUrl ?? item.mediaCompanionUrl, !raw.isEmpty else { return nil }
        return URL(string: raw)
    }
}

private final class FallPlayerModel: Combine.ObservableObject {

    let player = AVPlayer()

    @Published private(set) var isBuffering = false
    @Published private(set) var isPlaying = false

    private var currentURL: URL?
    private var itemStatusObservation: NSKeyValueObservation?
    private var timeControlObservation: NSKeyValueObservation?
    private var endObserver: NSObjectProtocol?

    init() {
        player.actionAtItemEnd = .pause
        timeControlObservation = player.observe(\.timeControlStatus, options: [.initial, .new]) { [weak self] player, _ in
            DispatchQueue.main.async {
                guard let self else { return }
                self.isPlaying = player.timeControlStatus == .playing
                self.isBuffering = player.timeControlStatus == .waitingToPlayAtSpecifiedRate
            }
        }
        endObserver = NotificationCenter.default.addObserver(
            forName: .AVPlayerItemDidPlayToEndTime,
            object: nil,
            queue: .main
        ) { [weak self] notification in
            guard let self,
                  let endedItem = notification.object as? AVPlayerItem,
                  endedItem === self.player.currentItem else { return }
            self.player.seek(to: .zero)
            self.player.play()
        }
    }

    deinit {
        if let endObserver {
            NotificationCenter.default.removeObserver(endObserver)
        }
        itemStatusObservation?.invalidate()
        timeControlObservation?.invalidate()
    }

    func activate(url: URL?, play: Bool) {
        guard let url else { return }
        if currentURL != url {
            currentURL = url
            isBuffering = true
            let item = AVPlayerItem(url: url)
            itemStatusObservation?.invalidate()
            itemStatusObservation = item.observe(\.status, options: [.new]) { [weak self] item, _ in
                DispatchQueue.main.async {
                    guard let self else { return }
                    switch item.status {
                    case .readyToPlay:
                        self.isBuffering = false
                    case .failed:
                        self.isBuffering = false
                        self.isPlaying = false
                    default:
                        break
                    }
                }
            }
            player.replaceCurrentItem(with: item)
        }
        if play {
            player.play()
        } else {
            player.pause()
        }
    }

    func pause() {
        player.pause()
    }

    func togglePlayPause() {
        if player.timeControlStatus == .playing {
            player.pause()
        } else {
            player.play()
        }
    }
}

private struct FallPlayerLayerView: UIViewRepresentable {

    typealias UIViewType = FallPlayerContainerView

    let player: AVPlayer

    func makeUIView(context: UIViewRepresentableContext<FallPlayerLayerView>) -> FallPlayerContainerView {
        let view = FallPlayerContainerView()
        view.playerLayer.videoGravity = .resizeAspectFill
        view.playerLayer.player = player
        return view
    }

    func updateUIView(_ uiView: FallPlayerContainerView, context: UIViewRepresentableContext<FallPlayerLayerView>) {
        if uiView.playerLayer.player !== player {
            uiView.playerLayer.player = player
        }
    }
}

private final class FallPlayerContainerView: UIView {

    override class var layerClass: AnyClass {
        AVPlayerLayer.self
    }

    var playerLayer: AVPlayerLayer {
        layer as! AVPlayerLayer
    }
}

#Preview {
    MediaFallPage()
}
