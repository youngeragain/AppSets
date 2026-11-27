//
//  ConversationDetailsPage.swift
//  AppSets
//
//  Created by caiju Xu on 2023/12/25.
//

import SwiftUI
import AVKit

private struct ConversationMediaPreview: Identifiable {
    let id = UUID()
    let url: URL
    let isVideo: Bool
}

struct ConversationDetailsPage: View {

    @Environment(MainViewModel.self) var viewModel: MainViewModel

    let onBackClickListener: () -> Void
    let onBioClickListener: ((any Bio) -> Void)?

    @State private var inputContent: String = ""
    @State private var sessionSearchKeywords: String = ""

    @FocusState private var isFocused: Bool

    @State private var isShowMoreInfo: Bool = false
    @State private var isShowContentActions: Bool = false
    @State private var isShowExpandedEditor: Bool = false
    @State private var isNearBottom: Bool = true

    @State private var isRecording: Bool = false
    @State private var isRecordPaused: Bool = false
    @State private var recordSeconds: Int = 0

    @State private var alertMessage: String? = nil
    @State private var mediaPreview: ConversationMediaPreview? = nil

    init(
        onBackClick: @escaping () -> Void,
        onBioClick: ((any Bio) -> Void)? = nil
    ) {
        onBackClickListener = onBackClick
        onBioClickListener = onBioClick
    }

    private var conversationUseCase: ConversationUseCase {
        viewModel.conversationUseCase
    }

    private var settings: AppSettings {
        AppSettings.Instance
    }

    private var messages: [any ImMessage] {
        conversationUseCase.currentSession?.conversationState.messages.elements ?? []
    }

    private static let messageDateFormatter: DateFormatter = {
        let formatter = DateFormatter()
        formatter.dateFormat = ImMessageConstant.messageDateFormatTemplate
        return formatter
    }()

    var body: some View {
        ScrollViewReader { proxy in
            ZStack(alignment: .top) {
                VStack(spacing: 0) {
                    messageList(proxy)
                    inputBar(proxy)
                }
                .frame(minWidth: 0, maxWidth: .infinity, minHeight: 0, maxHeight: .infinity)
                .ignoresSafeArea(.container, edges: [.top, .horizontal])

                topBar
            }
            .background(Theme.colorSchema.background)
            .onAppear {
                scrollToBottom(proxy, animated: false)
            }
            .onChange(of: messages.count) { _ in
                scrollToBottom(proxy, animated: true)
            }
            .onChange(of: conversationUseCase.currentSession?.id) { _ in
                scrollToBottom(proxy, animated: false)
            }
            .task(id: isRecording) {
                guard isRecording else {
                    return
                }
                while isRecording {
                    try? await Task.sleep(nanoseconds: 1_000_000_000)
                    if !isRecording {
                        break
                    }
                    if !isRecordPaused {
                        recordSeconds += 1
                    }
                }
            }
        }
        .onDisappear {
            conversationUseCase.onDispose()
        }
        .sheet(isPresented: $isShowMoreInfo) {
            ConversationMoreInfoSheet(
                session: conversationUseCase.currentSession,
                onDismiss: {
                    isShowMoreInfo = false
                }
            )
            .presentationDetents([.medium])
        }
        .sheet(isPresented: $isShowContentActions) {
            ConversationContentActionsSheet(
                onSelect: { title in
                    isShowContentActions = false
                    alertMessage = String(
                        format: NSLocalizedString("media_sending_simulated_on_ios", comment: ""),
                        title
                    )
                },
                onDismiss: {
                    isShowContentActions = false
                }
            )
            .presentationDetents([.height(250)])
        }
        .sheet(isPresented: $isShowExpandedEditor) {
            ConversationExpandedInputSheet(
                text: $inputContent,
                onSend: {
                    sendText()
                    isShowExpandedEditor = false
                },
                onDismiss: {
                    isShowExpandedEditor = false
                }
            )
        }
        .fullScreenCover(item: $mediaPreview) { preview in
            ConversationMediaViewer(preview: preview)
        }
        .alert(
            "tips",
            isPresented: Binding(
                get: { alertMessage != nil },
                set: { if !$0 { alertMessage = nil } }
            )
        ) {
            Button("ok", role: .cancel) { alertMessage = nil }
        } message: {
            Text(alertMessage ?? "")
        }
    }

    // MARK: - Top bar

    private var sessionsForTopBar: [Session] {
        var sessions: [Session] = []
        if let current = conversationUseCase.currentSession {
            sessions.append(current)
        }
        sessions.append(
            contentsOf: conversationUseCase.getAllSimpleSessionsByKeywords(sessionSearchKeywords)
        )
        return sessions
    }

    private var topBar: some View {
        ZStack(alignment: .topLeading) {
            ScrollView(.horizontal) {
                HStack(spacing: 8) {
                    ForEach(sessionsForTopBar) { session in
                        sessionPill(session)
                    }
                }
                .padding(.leading, 68)
                .padding(.trailing, 12)
            }
            .scrollIndicators(.hidden)
            .padding(.top, DesignTopSafeAreaInset + 12)

            BackActionTopBar(
                backText: nil,
                onBackClick: onBackClickListener
            )
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func sessionPill(_ session: Session) -> some View {
        let isCurrent = session.id == conversationUseCase.currentSession?.id
        return Button(action: {
            if isCurrent {
                isShowMoreInfo = true
            } else {
                conversationUseCase.updateCurrentSessionBySession(session)
            }
        }) {
            HStack(spacing: 8) {
                AppSetsAsyncImage(
                    url: URL(string: session.imObj.avatarUrl ?? ""),
                    content: { image in
                        image
                            .resizable()
                            .scaledToFill()
                            .frame(width: 20, height: 20)
                            .clipShape(Circle())
                    },
                    placeholder: {
                        Circle()
                            .fill(Theme.colorSchema.outline)
                            .frame(width: 20, height: 20)
                    }
                )
                Text(session.imObj.name)
                    .font(.system(size: 12))
                    .foregroundColor(Theme.colorSchema.onSurface)
                    .lineLimit(1)
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 10)
            .background(
                Capsule()
                    .fill(
                        isCurrent
                            ? Theme.colorSchema.secondaryContainer
                            : Theme.colorSchema.surface.opacity(0.75)
                    )
            )
            .overlay(
                Capsule().stroke(Theme.colorSchema.outline, lineWidth: 1)
            )
        }
        .buttonStyle(.plain)
    }

    // MARK: - Message list

    private func messageList(_ proxy: ScrollViewProxy) -> some View {
        ScrollView {
            LazyVStack(spacing: 10) {
                Spacer().frame(height: DesignTopBarHeight + 12)

                ForEach(messages, id: \.id) { message in
                    messageRow(message)
                        .id(message.id)
                }

                Spacer().frame(height: 16)
            }
            .padding(.horizontal, 12)
        }
        .scrollIndicators(.hidden)
        .onScrollGeometryChange(for: CGFloat.self) { geometry in
            geometry.contentSize.height
                - geometry.contentOffset.y
                - geometry.containerSize.height
        } action: { _, distance in
            isNearBottom = distance < 120
        }
    }

    private func scrollToBottom(_ proxy: ScrollViewProxy, animated: Bool) {
        guard let lastId = messages.last?.id else {
            return
        }
        if animated {
            withAnimation(.easeOut(duration: 0.2)) {
                proxy.scrollTo(lastId, anchor: .bottom)
            }
        } else {
            proxy.scrollTo(lastId, anchor: .bottom)
        }
    }

    @ViewBuilder
    private func messageRow(_ message: any ImMessage) -> some View {
        if message is IM_System {
            systemMessageRow(message)
        } else {
            let isMine = message.fromInfo.uid == LocalAccountManager.Instance.userInfo.uid
            let bubbleOnEnd = shouldBubbleEnd(isMine: isMine)
            HStack(alignment: .top, spacing: 8) {
                if !bubbleOnEnd {
                    messageAvatar(message)
                } else {
                    Spacer(minLength: 40)
                }

                VStack(
                    alignment: bubbleOnEnd ? .trailing : .leading,
                    spacing: 4
                ) {
                    if settings.isImMessageShowDate {
                        Text(dateText(message))
                            .font(.system(size: 10))
                            .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                    } else {
                        Spacer().frame(height: 8)
                    }

                    if isGroupSession, !isMine {
                        Text(message.fromInfo.name ?? "")
                            .font(.system(size: 10))
                            .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                    }

                    messageBubble(message, bubbleOnEnd: bubbleOnEnd)
                }

                if bubbleOnEnd {
                    messageAvatar(message)
                } else {
                    Spacer(minLength: 40)
                }
            }
        }
    }

    private var isGroupSession: Bool {
        conversationUseCase.currentSession?.imObj is ImGroup
    }

    private func dateText(_ message: any ImMessage) -> String {
        if let readable = message.readableDate, !readable.isEmpty {
            return readable
        }
        return Self.messageDateFormatter.string(from: message.timestamp)
    }

    private func shouldBubbleEnd(isMine: Bool) -> Bool {
        switch settings.imBubbleAlignment {
        case AppSettings.IM_BUBBLE_ALIGNMENT_ALL_START:
            return false
        case AppSettings.IM_BUBBLE_ALIGNMENT_ALL_END:
            return true
        default:
            return isMine
        }
    }

    private func messageAvatar(_ message: any ImMessage) -> some View {
        Button(action: {
            onBioClickListener?(message.fromInfo)
        }) {
            AppSetsAsyncImage(
                url: URL(string: message.fromInfo.avatarUrl ?? ""),
                content: { image in
                    image
                        .resizable()
                        .scaledToFill()
                        .frame(width: 42, height: 42)
                        .clipShape(RoundedRectangle(cornerRadius: 16))
                },
                placeholder: {
                    RoundedRectangle(cornerRadius: 16)
                        .fill(Theme.colorSchema.outline)
                        .frame(width: 42, height: 42)
                }
            )
        }
        .buttonStyle(.plain)
    }

    @ViewBuilder
    private func messageBubble(_ message: any ImMessage, bubbleOnEnd: Bool) -> some View {
        switch message.messageType {
        case ImMessageDesignType.TYPE_IMAGE:
            imageBubble(message, bubbleOnEnd: bubbleOnEnd)
        case ImMessageDesignType.TYPE_VIDEO:
            videoBubble(message, bubbleOnEnd: bubbleOnEnd)
        case ImMessageDesignType.TYPE_VOICE:
            voiceBubble(message, bubbleOnEnd: bubbleOnEnd)
        case ImMessageDesignType.TYPE_FILE:
            labelledBubble(
                message,
                bubbleOnEnd: bubbleOnEnd,
                icon: "doc.fill",
                fallback: "file"
            )
        case ImMessageDesignType.TYPE_LOCATION:
            labelledBubble(
                message,
                bubbleOnEnd: bubbleOnEnd,
                icon: "location.fill",
                fallback: "location"
            )
        case ImMessageDesignType.TYPE_MUSIC:
            labelledBubble(
                message,
                bubbleOnEnd: bubbleOnEnd,
                icon: "music.note",
                fallback: "music"
            )
        case ImMessageDesignType.TYPE_HTML:
            labelledBubble(
                message,
                bubbleOnEnd: bubbleOnEnd,
                icon: "globe",
                fallback: "message"
            )
        default:
            textBubble(message, bubbleOnEnd: bubbleOnEnd)
        }
    }

    private func textBubble(_ message: any ImMessage, bubbleOnEnd: Bool) -> some View {
        Text(displayContent(message))
            .font(.system(size: 15))
            .foregroundColor(bubbleContentColor(bubbleOnEnd: bubbleOnEnd))
            .padding(12)
            .frame(minWidth: 40, maxWidth: 280, alignment: .leading)
            .background(bubbleColor(bubbleOnEnd: bubbleOnEnd))
            .clipShape(bubbleShape(bubbleOnEnd: bubbleOnEnd))
    }

    private func labelledBubble(
        _ message: any ImMessage,
        bubbleOnEnd: Bool,
        icon: String,
        fallback: String
    ) -> some View {
        HStack(spacing: 10) {
            Image(systemName: icon)
                .font(.system(size: 16))
                .foregroundColor(bubbleContentColor(bubbleOnEnd: bubbleOnEnd))
            Text(displayContent(message, fallback: fallback))
                .font(.system(size: 15))
                .foregroundColor(bubbleContentColor(bubbleOnEnd: bubbleOnEnd))
                .lineLimit(4)
        }
        .padding(12)
        .frame(minWidth: 60, maxWidth: 280, alignment: .leading)
        .background(bubbleColor(bubbleOnEnd: bubbleOnEnd))
        .clipShape(RoundedRectangle(cornerRadius: 28))
    }

    @ViewBuilder
    private func imageBubble(_ message: any ImMessage, bubbleOnEnd: Bool) -> some View {
        let raw = mediaUrl(message)
        if let raw, let url = URL(string: raw), !raw.isEmpty {
            Button(action: {
                mediaPreview = ConversationMediaPreview(url: url, isVideo: false)
            }) {
                AppSetsAsyncImage(
                    url: url,
                    content: { image in
                        image
                            .resizable()
                            .scaledToFill()
                            .frame(width: 200, height: 355)
                            .clipped()
                    },
                    placeholder: {
                        RoundedRectangle(cornerRadius: 28)
                            .fill(Theme.colorSchema.outline)
                            .frame(width: 200, height: 355)
                            .overlay(
                                ProgressView().tint(Theme.colorSchema.primary)
                            )
                    }
                )
                .frame(width: 200, height: 355)
                .clipShape(RoundedRectangle(cornerRadius: 28))
            }
            .buttonStyle(.plain)
        } else {
            labelledBubble(message, bubbleOnEnd: bubbleOnEnd, icon: "photo.fill", fallback: "image")
        }
    }

    @ViewBuilder
    private func videoBubble(_ message: any ImMessage, bubbleOnEnd: Bool) -> some View {
        let raw = mediaUrl(message)
        let videoUrl = raw.flatMap { URL(string: $0) }
        Button(action: {
            if let videoUrl {
                mediaPreview = ConversationMediaPreview(url: videoUrl, isVideo: true)
            } else {
                alertMessage = NSLocalizedString("media_sending_simulated_on_ios", comment: "")
            }
        }) {
            ZStack {
                RoundedRectangle(cornerRadius: 28)
                    .fill(Theme.colorSchema.surfaceVariant)
                    .frame(width: 200, height: 355)
                Image(systemName: "play.circle.fill")
                    .font(.system(size: 44))
                    .foregroundColor(Theme.colorSchema.tertiaryContainer)
            }
        }
        .buttonStyle(.plain)
    }

    private func voiceBubble(_ message: any ImMessage, bubbleOnEnd: Bool) -> some View {
        HStack(spacing: 10) {
            Image(systemName: "waveform")
                .font(.system(size: 18))
                .foregroundColor(bubbleContentColor(bubbleOnEnd: bubbleOnEnd))
            Text(displayContent(message, fallback: "voice"))
                .font(.system(size: 14))
                .foregroundColor(bubbleContentColor(bubbleOnEnd: bubbleOnEnd))
                .lineLimit(1)
            Spacer(minLength: 4)
            Button(action: {
                alertMessage = NSLocalizedString("voice_simulated_on_ios", comment: "")
            }) {
                Image(systemName: "play.circle.fill")
                    .font(.system(size: 24))
                    .foregroundColor(bubbleContentColor(bubbleOnEnd: bubbleOnEnd))
            }
            .buttonStyle(.plain)
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 8)
        .frame(width: 200)
        .background(bubbleColor(bubbleOnEnd: bubbleOnEnd))
        .clipShape(RoundedRectangle(cornerRadius: 28))
    }

    private func mediaUrl(_ message: any ImMessage) -> String? {
        guard let metadata = message.metadata as? StringMessageMetadata else {
            return nil
        }
        let value = metadata.data
        return value.isEmpty ? nil : value
    }

    private func displayContent(_ message: any ImMessage, fallback: String? = nil) -> String {
        if let content = ImMessageStatic.readableContent(message), !content.isEmpty {
            return content
        }
        if message is IM_System,
           let metadata = message.metadata as? StringMessageMetadata,
           !metadata.data.isEmpty {
            return metadata.data
        }
        let description = message.metadata.description
        if !description.isEmpty {
            return description
        }
        return NSLocalizedString(fallback ?? "message", comment: "")
    }

    private func bubbleColor(bubbleOnEnd: Bool) -> Color {
        bubbleOnEnd
            ? Theme.colorSchema.tertiaryContainer
            : Theme.colorSchema.secondaryContainer
    }

    private func bubbleContentColor(bubbleOnEnd: Bool) -> Color {
        bubbleOnEnd
            ? Theme.colorSchema.onTertiaryContainer
            : Theme.colorSchema.onSecondaryContainer
    }

    private func bubbleShape(bubbleOnEnd: Bool) -> UnevenRoundedRectangle {
        UnevenRoundedRectangle(
            topLeadingRadius: bubbleOnEnd ? 20 : 2,
            bottomLeadingRadius: 20,
            bottomTrailingRadius: 20,
            topTrailingRadius: bubbleOnEnd ? 2 : 20
        )
    }

    private func systemMessageRow(_ message: any ImMessage) -> some View {
        HStack {
            Spacer()
            Text(displayContent(message))
                .font(.system(size: 11))
                .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .background(Theme.colorSchema.surfaceVariant.clipShape(Capsule()))
            Spacer()
        }
    }

    // MARK: - Input bar

    private var trimmedInput: String {
        inputContent.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private func inputBar(_ proxy: ScrollViewProxy) -> some View {
        VStack(spacing: 6) {
            inputActionsRow(proxy)
            inputTextField
        }
        .padding(.horizontal, 12)
        .padding(.top, 6)
        .padding(.bottom, 6)
        .background(Theme.colorSchema.surface)
        .overlay(alignment: .top) {
            Divider().foregroundColor(Theme.colorSchema.outline)
        }
    }

    private func inputActionsRow(_ proxy: ScrollViewProxy) -> some View {
        HStack(spacing: 12) {
            circleActionButton("plus") {
                isShowContentActions = true
            }

            if isRecording {
                recordingSpace
            } else {
                circleActionButton("mic.fill") {
                    startRecording()
                }
            }

            if !isNearBottom {
                Button(action: {
                    scrollToBottom(proxy, animated: true)
                }) {
                    HStack(spacing: 8) {
                        Image(systemName: "chevron.down")
                            .font(.system(size: 14, weight: .medium))
                        Text("Latest")
                            .font(.system(size: 12))
                            .lineLimit(1)
                    }
                    .foregroundColor(Theme.colorSchema.onSurface)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 11)
                    .overlay(Capsule().stroke(Theme.colorSchema.outline, lineWidth: 1))
                }
                .buttonStyle(.plain)
            }

            Spacer()

            if !trimmedInput.isEmpty {
                circleActionButton("arrow.up.left.and.arrow.down.right") {
                    isShowExpandedEditor = true
                }
                circleActionButton("magnifyingglass") {
                    sessionSearchKeywords = trimmedInput
                }
                circleActionButton("paperplane.fill") {
                    sendText()
                }
            }
        }
        .frame(height: 48)
    }

    private func circleActionButton(_ icon: String, onClick: @escaping () -> Void) -> some View {
        Button(action: onClick) {
            Image(systemName: icon)
                .font(.system(size: 16, weight: .medium))
                .foregroundColor(Theme.colorSchema.onSurface)
                .frame(width: 44, height: 44)
                .background(Theme.colorSchema.surface.clipShape(Circle()))
                .overlay(Circle().stroke(Theme.colorSchema.outline, lineWidth: 1))
        }
        .buttonStyle(.plain)
    }

    private var inputTextField: some View {
        TextField("Text Something", text: $inputContent, axis: .vertical)
            .font(.system(size: 15))
            .focused($isFocused)
            .lineLimit(1...5)
            .padding(.horizontal, 16)
            .padding(.vertical, 20)
            .frame(minHeight: 64)
            .background(
                RoundedRectangle(cornerRadius: 28)
                    .fill(Theme.colorSchema.surface)
            )
            .overlay(
                RoundedRectangle(cornerRadius: 28)
                    .stroke(Theme.colorSchema.outline, lineWidth: 1)
            )
    }

    private var recordingSpace: some View {
        HStack(spacing: 8) {
            Text("\(recordSeconds)s")
                .font(.system(size: 11, weight: .medium))
                .foregroundColor(Theme.colorSchema.onSurface)
                .frame(minWidth: 28)

            recordAction("Stop") {
                stopRecording(send: false)
            }
            recordAction(isRecordPaused ? "Resume" : "Pause") {
                isRecordPaused.toggle()
            }
            if isRecordPaused {
                recordAction("Send") {
                    stopRecording(send: true)
                }
            }
        }
    }

    private func recordAction(_ title: String, onClick: @escaping () -> Void) -> some View {
        Button(action: onClick) {
            Text(title)
                .font(.system(size: 11, weight: .medium))
                .foregroundColor(Theme.colorSchema.onSurface)
                .padding(.horizontal, 10)
                .padding(.vertical, 6)
                .overlay(Capsule().stroke(Theme.colorSchema.outline, lineWidth: 1))
        }
        .buttonStyle(.plain)
    }

    private func startRecording() {
        isRecording = true
        isRecordPaused = false
        recordSeconds = 0
    }

    private func stopRecording(send: Bool) {
        isRecording = false
        isRecordPaused = false
        if send {
            alertMessage = NSLocalizedString("voice_simulated_on_ios", comment: "")
        }
        recordSeconds = 0
    }

    private func sendText() {
        guard !trimmedInput.isEmpty else {
            return
        }
        conversationUseCase.onSendMessage(
            LocalContext.current,
            InputSelector.TEXT,
            trimmedInput
        )
        inputContent = ""
        isFocused = false
        isShowContentActions = false
    }
}

// MARK: - Content actions sheet

private struct ConversationContentActionsSheet: View {
    let onSelect: (String) -> Void
    let onDismiss: () -> Void

    private let actions: [(String, String)] = [
        ("photo", "photo"),
        ("camera", "camera"),
        ("doc", "file"),
        ("location", "location")
    ]

    var body: some View {
        VStack(spacing: 16) {
            HStack {
                Text("more_action")
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(Theme.colorSchema.onSurface)
                Spacer()
                Button(action: onDismiss) {
                    Image(systemName: "xmark")
                        .font(.system(size: 14))
                        .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                }
                .buttonStyle(.plain)
            }

            LazyVGrid(
                columns: [GridItem(.adaptive(minimum: 72, maximum: 110), spacing: 12)],
                spacing: 16
            ) {
                ForEach(actions.indices, id: \.self) { index in
                    let action = actions[index]
                    Button(action: {
                        onSelect(action.1)
                    }) {
                        VStack(spacing: 8) {
                            Image(systemName: action.0)
                                .font(.system(size: 20))
                                .foregroundColor(Theme.colorSchema.onSecondaryContainer)
                                .frame(width: 52, height: 52)
                                .background(
                                    Theme.colorSchema.secondaryContainer
                                        .clipShape(RoundedRectangle(cornerRadius: 16))
                                )
                            Text(action.1)
                                .font(.system(size: 11))
                                .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                        }
                    }
                    .buttonStyle(.plain)
                }
            }
            Spacer()
        }
        .padding(20)
    }
}

// MARK: - Expanded editor sheet

private struct ConversationExpandedInputSheet: View {
    @Binding var text: String
    let onSend: () -> Void
    let onDismiss: () -> Void

    @FocusState private var focused: Bool

    var body: some View {
        VStack(spacing: 12) {
            HStack {
                Button(action: onDismiss) {
                    Image(systemName: "xmark")
                        .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                }
                Spacer()
                Button(action: onSend) {
                    Text("send")
                        .font(.system(size: 14, weight: .medium))
                        .foregroundColor(Theme.colorSchema.primary)
                }
            }
            TextEditor(text: $text)
                .font(.system(size: 15))
                .focused($focused)
            Spacer()
        }
        .padding(20)
        .onAppear {
            focused = true
        }
    }
}

// MARK: - Media viewer

private struct ConversationMediaViewer: View {
    let preview: ConversationMediaPreview

    @Environment(\.dismiss) private var dismiss

    var body: some View {
        ZStack(alignment: .topTrailing) {
            Color.black.ignoresSafeArea()

            if preview.isVideo {
                VideoPlayer(player: AVPlayer(url: preview.url))
                    .ignoresSafeArea()
            } else {
                AppSetsAsyncImage(
                    url: preview.url,
                    content: { image in
                        image
                            .resizable()
                            .scaledToFit()
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                    },
                    placeholder: {
                        ProgressView().tint(.white)
                    }
                )
            }

            Button(action: { dismiss() }) {
                Image(systemName: "xmark")
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(.white)
                    .frame(width: 36, height: 36)
                    .background(Color.black.opacity(0.45).clipShape(Circle()))
            }
            .padding(.top, DesignTopSafeAreaInset + 12)
            .padding(.trailing, 16)
        }
    }
}

// MARK: - More info sheet

private struct ConversationMoreInfoSheet: View {
    @Environment(MainViewModel.self) private var viewModel: MainViewModel

    let session: Session?
    let onDismiss: () -> Void

    @State private var resultMessage: String? = nil

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            if let session = session {
                if session.imObj is ImGroup {
                    ActionRow(text: "check_the_details") {
                        onCheckDetails(session.imObj.bio)
                    }
                    ActionRow(text: "apply_to_join") {
                        requestJoinGroup(session.imObj.id)
                    }
                } else {
                    ActionRow(text: "check_the_details") {
                        onCheckDetails(session.imObj.bio)
                    }
                    if !(session.imObj.bio is AIModelInfo) {
                        ActionRow(text: "add_friend") {
                            requestAddFriend(session.imObj.id)
                        }
                    }
                }
            } else {
                Text("not_found")
                    .font(.system(size: 14))
                    .foregroundColor(Theme.colorSchema.onSurfaceVariant)
            }
            Spacer()
        }
        .padding(.horizontal, 12)
        .padding(.top, 24)
        .alert(
            "tips",
            isPresented: Binding(
                get: { resultMessage != nil },
                set: { if !$0 { resultMessage = nil } }
            )
        ) {
            Button("ok", role: .cancel) { resultMessage = nil }
        } message: {
            Text(resultMessage ?? "")
        }
    }

    private func onCheckDetails(_ bio: any Bio) {
        onDismiss()
        switch bio {
        case let userInfo as UserInfo:
            viewModel.userInfoUseCase.updateCurrentUserInfo(userInfo)
            viewModel.navigationUseCase.navigateTo(PageRouteNameProvider.UserProfilePage)

        case let groupInfo as GroupInfo:
            Task {
                await viewModel.groupInfoUseCase.updateGroupInfo(groupInfo)
            }
            viewModel.navigationUseCase.navigateTo(PageRouteNameProvider.GroupInfoPage)

        case let application as Application:
            viewModel.appsUseCase.setViewApplication(application)
            viewModel.navigationUseCase.navigateTo(PageRouteNameProvider.AppDetailsPage)

        default:
            break
        }
    }

    private func requestAddFriend(_ uid: String) {
        Task {
            let requestId = await UserRepository.Instance.requestAddFriend(targetUid: uid)
            DispatchQueue.main.async {
                resultMessage = String.isNullOrEmpty(requestId) ? "request_add_friend_failed" : "request_add_friend_success"
            }
        }
    }

    private func requestJoinGroup(_ groupId: String) {
        Task {
            let requestId = await UserRepository.Instance.requestJoinGroup(groupId: groupId)
            DispatchQueue.main.async {
                resultMessage = String.isNullOrEmpty(requestId) ? "request_join_group_failed" : "request_join_group_success"
            }
        }
    }
}

private struct ActionRow: View {
    let text: String
    let onClick: () -> Void

    var body: some View {
        Button(action: onClick) {
            HStack {
                Text(text)
                    .font(.system(size: 14))
                    .foregroundColor(Theme.colorSchema.onSurface)
                Spacer()
            }
            .padding(12)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

#Preview {
    ConversationDetailsPage(
        onBackClick: {}
    )
}
