//
//  ContentView.swift
//  AppSets
//
//  Created by caiju Xu on 2023/12/11.
//

import SwiftUI
import PhotosUI
import AVFoundation

struct MainPage: View {
    public static let TAG = "MainPage"

    @Environment(MainViewModel.self) var viewModel: MainViewModel

    @State var isShowSettingsLiteDialog: Bool = false

    @State var aiModelSession: Session? = nil

    var brokerTest: BrokerTest = BrokerTest.Instance

    var body: some View {
        ZStack(alignment: .bottom) {
            Content()

            // The quick-access bar floats above the page content (like
            // Android's NowSpace overlay) so incoming messages never resize
            // or shift the page below it.
            VStack(spacing: 0) {
                NowSpace()
                Spacer(minLength: 0)
            }
            .zIndex(1)

            MainNavigationBar(isShowSettingsLiteDialog: $isShowSettingsLiteDialog)
        }
        .background(Theme.colorSchema.background)
        .sheet(isPresented: $isShowSettingsLiteDialog) {
            SettingsLiteDialog().presentationDetents([.medium])
        }
        .edgesIgnoringSafeArea(.all)
    }

    func getTestLinearGradient() -> LinearGradient {
        return LinearGradient(gradient: Gradient(stops: [
            .init(color: .red, location: 0.0),
            .init(color: .yellow, location: 0.5),
            .init(color: .green, location: 1.0),
        ]), startPoint: .top, endPoint: .bottom)
    }

    func NowSpace() -> some View {
        VStack {
            let nowSpaceContentUseCase = viewModel.nowSpaceContentUseCase
            let navigationUseCase = viewModel.navigationUseCase
            switch nowSpaceContentUseCase.content {
            case is NewImMessage:
                VStack {
                    let newImMessage = nowSpaceContentUseCase.content as! NewImMessage
                    let messageColorBarVisibility = navigationUseCase.getRawRoute() != PageRouteNameProvider.ConversationDetailsPage ||
                        viewModel.conversationUseCase.currentSession?.id != newImMessage.session.id
                    if messageColorBarVisibility {
                        MessageQuickAccessBar(newImMessage)
                    }
                }
            default:
                Spacer().frame(height: 0)
            }
        }
    }

    func MessageQuickAccessBar(_ newImMessage: NewImMessage) -> some View {
        VStack {
            let nowSpaceContentUseCase = viewModel.nowSpaceContentUseCase
            let navigationUseCase = viewModel.navigationUseCase
            VStack(spacing: 12) {
                Spacer().frame(height: 68)
                HStack {
                    Spacer()
                    HStack(spacing: 12) {
                        AppSetsAsyncImage(
                            url: URL(string: newImMessage.session.imObj.avatarUrl ?? ""),
                            content: { image in
                                image
                                    .resizable()
                                    .scaledToFit()
                                    .frame(width: 20, height: 20, alignment: .center)
                                    .clipShape(RoundedRectangle(cornerRadius: 6))
                            },
                            placeholder: {
                                RoundedRectangle(cornerRadius: 6)
                                    .frame(width: 20, height: 20, alignment: .center)
                                    .foregroundColor(Color(UIColor.separator))
                            }
                        )
                        Text(newImMessage.session.imObj.name).font(.system(size: 12)).lineLimit(1)
                    }
                    Spacer()
                }
                Divider()
                HStack {
                    Spacer()
                    Text(ImMessageStatic.readableContent(newImMessage.imMessage) ?? "").font(.system(size: 13)).lineLimit(3)
                    Spacer()
                }.padding(.init(top: 8, leading: 12, bottom: 20, trailing: 12))
            }
            .background(Color(UIColor.separator))
            .onTapGesture {
                nowSpaceContentUseCase.removeContent()
                viewModel.conversationUseCase.updateCurrentSessionBySession(newImMessage.session)
                navigationUseCase.navigateTo(PageRouteNameProvider.ConversationDetailsPage)
            }
        }
    }

    func onBioClick(_ bio: any Bio) {
        let navigationUseCase = viewModel.navigationUseCase
        switch bio {
        case is UserInfo:
            let userInfo = bio as! UserInfo
            viewModel.userInfoUseCase.updateCurrentUserInfo(userInfo)
            navigationUseCase.navigateTo(PageRouteNameProvider.UserProfilePage)

        case is GroupInfo:
            let groupInfo = bio as! GroupInfo
            Task {
                await viewModel.groupInfoUseCase.updateGroupInfo(groupInfo)
            }
            navigationUseCase.navigateTo(PageRouteNameProvider.GroupInfoPage)

        case is ScreenInfo:
            viewModel.screenUseCase.setCurrentScreenInfo(bio as? ScreenInfo)
            navigationUseCase.navigateTo(PageRouteNameProvider.ScreenDetailsPage)

        case is Application:
            let app = bio as! Application
            viewModel.appsUseCase.setViewApplication(app)
            navigationUseCase.navigateTo(PageRouteNameProvider.AppDetailsPage)

        default:
            return
        }
    }

    func Content() -> some View {
        ZStack {
            let navigationUseCase = viewModel.navigationUseCase
            let conversationUseCase = viewModel.conversationUseCase
            LoginInterceptorPage(
                navigationUseCase: navigationUseCase,
                onBackClick: {
                    navigationUseCase.navigationUp(force: true)
                },
                onLoginClick: {
                    navigationUseCase.navigateTo(PageRouteNameProvider.LoginPage)
                }
            ) {
                ZStack {
                    switch navigationUseCase.route {
                    case PageRouteNameProvider.GroupInfoPage:
                        GroupInfoPage(
                            onBackClick: {
                                navigationUseCase.navigationUp()
                            },
                            onBioClick: onBioClick,
                            onChatClick: { groupInfo in
                                viewModel.conversationUseCase.updateCurrentSessionByBio(groupInfo)
                                navigationUseCase.navigateTo(PageRouteNameProvider.ConversationDetailsPage)
                            }
                        )
                        .onAppear {
                            navigationUseCase.visible = false
                        }

                    case PageRouteNameProvider.SettingsPage:
                        SettingsPage(
                            onBackClick: {
                                navigationUseCase.navigationUp()
                            }
                        )
                        .onAppear {
                            navigationUseCase.visible = false
                        }

                    case PageRouteNameProvider.AboutPage:
                        AboutPage(
                            onBackClick: {
                                navigationUseCase.navigationUp()
                            }
                        )
                        .onAppear {
                            navigationUseCase.visible = false
                        }

                    case PageRouteNameProvider.UserProfilePage:
                        UserProfilePage(
                            onBackClick: {
                                navigationUseCase.navigationUp()
                            }
                        ).onAppear {
                            navigationUseCase.visible = false
                        }

                    case PageRouteNameProvider.ProfileModificationPage:
                        ProfileModificationPage(
                            onBackClick: {
                                navigationUseCase.navigationUp()
                            }
                        ).onAppear {
                            navigationUseCase.visible = false
                        }

                    case PageRouteNameProvider.SignUpPage:
                        SignUpPage()
                            .onAppear {
                                navigationUseCase.visible = true
                            }

                    case PageRouteNameProvider.LoginPage:
                        LoginPage(
                            onBackClick: {
                                navigationUseCase.navigationUp()
                            }
                        ).onAppear {
                            navigationUseCase.visible = false
                        }

                    case PageRouteNameProvider.AppsCenterPage:
                        AppsCenterPage(
                            onBioClick: onBioClick
                        ).onAppear {
                            navigationUseCase.visible = true
                        }

                    case PageRouteNameProvider.AppDetailsPage:
                        AppDetailsPage(
                            application: viewModel.appsUseCase.getViewApplication(),
                            onBackClick: {
                                navigationUseCase.navigationUp()
                            },
                            onShowApplicationCreatorClick: { uid in
                                guard let uid = uid, !uid.isEmpty else {
                                    return
                                }
                                Task {
                                    if let userInfo = await UserRepository.Instance.getUserInfoByUid(uid) {
                                        DispatchQueue.main.async {
                                            viewModel.userInfoUseCase.updateCurrentUserInfo(userInfo)
                                            navigationUseCase.navigateTo(PageRouteNameProvider.UserProfilePage)
                                        }
                                    }
                                }
                            },
                            onJoinToChatClick: { application in
                                conversationUseCase.updateCurrentSessionByBio(application)
                                navigationUseCase.navigateTo(PageRouteNameProvider.ConversationDetailsPage)
                            }
                        ).onAppear {
                            navigationUseCase.visible = false
                        }.onDisappear {
                            viewModel.appsUseCase.setViewApplication(nil)
                        }

                    case PageRouteNameProvider.CreateAppPage:
                        CreateAppPage(
                            onBackClick: {
                                navigationUseCase.navigationUp()
                            }
                        ).onAppear {
                            navigationUseCase.visible = false
                        }

                    case PageRouteNameProvider.OutSidePage:
                        OutSidePage(
                            onBioClick: onBioClick
                        ).onAppear {
                            navigationUseCase.visible = true
                        }

                    case PageRouteNameProvider.ScreenDetailsPage:
                        ScreenDetailsPage(
                            onBackClick: {
                                navigationUseCase.navigationUp()
                            }
                        ).onAppear {
                            navigationUseCase.visible = false
                        }

                    case PageRouteNameProvider.ScreenEditPage:
                        ScreenEditPage(
                            onBackClick: {
                                navigationUseCase.navigationUp()
                            }
                        ).onAppear {
                            navigationUseCase.visible = false
                        }

                    case PageRouteNameProvider.ConversationOverviewPage:
                        ConversationOverviewPage(
                            onSessionClick: { session in
                                viewModel.conversationUseCase.updateCurrentSessionByBio(session.imObj.bio)

                                navigationUseCase.navigateTo(PageRouteNameProvider.ConversationDetailsPage)
                            }
                        ).onAppear {
                            navigationUseCase.visible = true
                        }

                    case PageRouteNameProvider.ConversationDetailsPage:
                        ConversationDetailsPage(
                            onBackClick: {
                                navigationUseCase.navigationUp()
                            },
                            onBioClick: onBioClick
                        ).onAppear {
                            navigationUseCase.visible = false
                        }

                    case PageRouteNameProvider.CreateGroupPage:
                        CreateGroupPage(
                            onBackClick: {
                                navigationUseCase.navigationUp()
                            },
                            onGroupCreated: {
                                navigationUseCase.navigationUp()
                            }
                        ).onAppear {
                            navigationUseCase.visible = false
                        }

                    case PageRouteNameProvider.CreateScreenPage:
                        CreateScreenPage(
                            onBackClick: { _ in
                                navigationUseCase.navigationUp()
                            },
                            onConfirmClick: { content, topics, peoples, isPublic, selectedMedia, completion in
                                Task {
                                    let mediaFileUrls = selectedMedia.isEmpty
                                        ? nil
                                        : await uploadSelectedMedia(selectedMedia)
                                    let params = AddUserScreenParams(
                                        screenContent: content,
                                        associateTopics: topics.isEmpty ? nil : topics,
                                        associateUsers: peoples.isEmpty ? nil : peoples,
                                        mediaFileUrls: mediaFileUrls,
                                        isPublic: isPublic ? 1 : 0
                                    )
                                    let success = await UserRepository.Instance.addScreen(params: params)
                                    DispatchQueue.main.async {
                                        completion(success)
                                    }
                                }
                            }
                        ).onAppear {
                            navigationUseCase.visible = false
                        }

                    case PageRouteNameProvider.ConversationAIGCMarketPage:
                        ConversationAIGCMarketPage(
                            onBackClick: {
                                navigationUseCase.navigationUp()
                            },
                            onSessionClick: { session in
                                aiModelSession = session
                                navigationUseCase.navigateTo(PageRouteNameProvider.AIModelDetailsPage)
                            }
                        ).onAppear {
                            navigationUseCase.visible = false
                        }

                    case PageRouteNameProvider.AIModelDetailsPage:
                        if let session = aiModelSession {
                            AIModelDetailsPage(
                                session: session,
                                onBackClick: {
                                    navigationUseCase.navigationUp()
                                },
                                onSendMessage: { content in
                                    viewModel.conversationUseCase.updateCurrentSessionBySession(session)
                                    viewModel.conversationUseCase.onSendMessage(
                                        LocalContext.current,
                                        InputSelector.TEXT,
                                        content
                                    )
                                    navigationUseCase.navigateTo(PageRouteNameProvider.ConversationDetailsPage)
                                }
                            ).onAppear {
                                navigationUseCase.visible = false
                            }
                        } else {
                            StartPage().onAppear {
                                navigationUseCase.visible = false
                            }
                        }

                    case PageRouteNameProvider.MeidaPage:
                        MediaPage().onAppear {
                            navigationUseCase.visible = false
                        }

                    case PageRouteNameProvider.MeidaFallPage:
                        MediaFallPage().onAppear {
                            navigationUseCase.visible = false
                        }

                    case PageRouteNameProvider.SharePage:
                        SharePage(
                            onBackClick: {
                                navigationUseCase.navigationUp()
                            }
                        )
                        .onAppear {
                            navigationUseCase.visible = false
                        }

                    case PageRouteNameProvider.PrivacyPage:
                        PrivacyPage()
                            .onAppear {
                                navigationUseCase.visible = false
                            }

                    case PageRouteNameProvider.SearchPage:
                        SearchPage(
                            onBackClick: {
                                navigationUseCase.navigationUp()
                            },
                            onSearchClick: {
                            }
                        ).onAppear {
                            navigationUseCase.visible = true
                        }
                    case PageRouteNameProvider.AppToolsPage:
                        AppsToolsPage(
                            onBackClick: {
                                navigationUseCase.navigationUp()
                            },
                            onAppToolClick: { type in
                                navigationUseCase.navigateTo(PageRouteNameProvider.ToolDetailsPage + type)
                            }
                        ).onAppear {
                            navigationUseCase.visible = false
                        }

                    case let toolRoute where toolRoute.hasPrefix(PageRouteNameProvider.ToolDetailsPage):
                        let toolType = String(toolRoute.dropFirst(PageRouteNameProvider.ToolDetailsPage.count))
                        ToolDetailsPage(
                            toolType: toolType,
                            onBackClick: {
                                navigationUseCase.navigationUp()
                            }
                        ).onAppear {
                            navigationUseCase.visible = false
                        }
                    default:
                        StartPage(
                        ).onAppear {
                            navigationUseCase.visible = true
                        }
                    }
                }
                // The ZStack is only as large as its current page content.
                // Pin it to the whole page area so the scale transition is
                // anchored at the page's own centre instead of at the centre
                // of a smaller, centred content frame.
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                // Flatten the page into one compositing layer so the
                // scale/opacity transition doesn't re-render every subview
                // (images, strokes, lists) on each frame.
                .compositingGroup()
                .id(navigationUseCase.route)
                .transition(
                    .asymmetric(
                        // ...the new page arrives after the old one left. On
                        // back the roles swap automatically, so the sequence
                        // reverses.
                        insertion: .scale(scale: 0.95, anchor: .center)
                            .combined(with: .opacity)
                            .animation(NavigationUseCase.pageEnterAnimation),
                        // The old page leaves first.
                        removal: .scale(scale: 1.05, anchor: .center)
                            .combined(with: .opacity)
                            .animation(NavigationUseCase.pageExitAnimation)
                    )
                )
            }
        }
    }

    private func uploadSelectedMedia(_ selectedMedia: [SelectedMediaItem]) async -> [ScreenMediaFileUrl]? {
        if selectedMedia.isEmpty {
            return nil
        }
        var mediaFileUrls: [ScreenMediaFileUrl] = []
        for media in selectedMedia {
            let data: Data
            if let cachedData = media.data {
                data = cachedData
            } else {
                guard let loadedData = try? await media.pickerItem.loadTransferable(type: Data.self) else {
                    continue
                }
                data = loadedData
            }
            if media.isVideo && data.count > 104_857_600 {
                PurpleLogger.current.d(MainPage.TAG, "uploadSelectedMedia, video too large, skip")
                continue
            }
            let endpoint = UUID().uuidString
            let contentType = media.pickerItem.supportedContentTypes.first?.preferredMIMEType
                ?? (media.isVideo ? "video/mp4" : "image/jpeg")
            let uploaded = await CosFileIO.shared.upload(
                data: data,
                urlEndpoint: endpoint,
                contentType: contentType
            )
            if uploaded {
                var companionEndpoint: String? = nil
                if media.isVideo,
                   let thumbnailData = generateVideoThumbnail(data: data) {
                    let companion = UUID().uuidString
                    let thumbnailUploaded = await CosFileIO.shared.upload(
                        data: thumbnailData,
                        urlEndpoint: companion,
                        contentType: "image/jpeg"
                    )
                    if thumbnailUploaded {
                        companionEndpoint = companion
                    }
                }
                mediaFileUrls.append(
                    ScreenMediaFileUrl(
                        mediaFileUrl: endpoint,
                        mediaFileCompanionUrl: companionEndpoint,
                        mediaType: media.isVideo
                            ? ScreenMediaFileUrl.MEDIA_TYPE_VIDEO
                            : ScreenMediaFileUrl.MEDIA_TYPE_IMAGE,
                        mediaDescription: "",
                        x18Content: nil
                    )
                )
            }
        }
        return mediaFileUrls.isEmpty ? nil : mediaFileUrls
    }

    private func generateVideoThumbnail(data: Data) -> Data? {
        let tempUrl = FileManager.default.temporaryDirectory
            .appendingPathComponent(UUID().uuidString)
            .appendingPathExtension("mov")
        do {
            try data.write(to: tempUrl)
        } catch {
            return nil
        }
        defer {
            try? FileManager.default.removeItem(at: tempUrl)
        }
        let asset = AVAsset(url: tempUrl)
        let generator = AVAssetImageGenerator(asset: asset)
        generator.appliesPreferredTrackTransform = true
        let time = CMTime(seconds: 0, preferredTimescale: 600)
        guard let cgImage = try? generator.copyCGImage(at: time, actualTime: nil) else {
            return nil
        }
        return UIImage(cgImage: cgImage).jpegData(compressionQuality: 0.85)
    }

    func SettingsLiteDialog() -> some View {
        VStack(alignment: .leading, spacing: 24) {
            if LocalAccountManager.Instance.isLogged() {
                HStack(spacing: 12) {
                    let borderColor = if brokerTest.isOnline {
                        Color.green
                    } else {
                        Color.red
                    }
                    AppSetsAsyncImage(
                        url: URL(string: LocalAccountManager.Instance.userInfo.avatarUrl ?? ""),
                        content: { image in
                            image
                                .resizable()
                                .scaledToFit()
                                .frame(width: (Theme.size.iconSizeNormal * 2) - 2, height: (Theme.size.iconSizeNormal * 2) - 2)
                                .clipShape(Circle())
                        },
                        placeholder: {
                            designSymbolImage("drawable/face-face_symbol")
                                .resizable()
                                .scaledToFit()
                                .frame(width: Theme.size.iconSizeNormal, height: Theme.size.iconSizeNormal)
                                .padding(11)
                                .tint(Theme.colorSchema.onSurface)
                        }
                    ).overlay {
                        Circle().stroke(borderColor, lineWidth: 2)
                    }

                    Text(LocalAccountManager.Instance.userInfo.name ?? "")
                }

            } else {
                HStack(spacing: 12) {
                    designSymbolImage("drawable/face-face_symbol")
                        .resizable()
                        .scaledToFit()
                        .frame(width: Theme.size.iconSizeNormal, height: Theme.size.iconSizeNormal)
                        .tint(Theme.colorSchema.onSurface)
                        .padding(12)
                        .background(Theme.colorSchema.outline.clipShape(Circle()))

                    Text("Login to AppSets")
                }
            }

            HStack(spacing: 12) {
                designSymbolImage("drawable/settings-settings_symbol")
                    .resizable()
                    .scaledToFit()
                    .frame(width: Theme.size.iconSizeNormal, height: Theme.size.iconSizeNormal)
                    .tint(Theme.colorSchema.onSurface)
                    .padding(12)
                    .background(Theme.colorSchema.outline.clipShape(Circle()))
                Text("App Settings")
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.system(size: 13))
                    .foregroundColor(Theme.colorSchema.outlineVariant)
            }
            .contentShape(Rectangle())
            .onTapGesture {
                withAnimation {
                    isShowSettingsLiteDialog = false
                }
                viewModel.navigationUseCase.navigateTo(PageRouteNameProvider.SettingsPage)
            }
            let navigationUseCase = viewModel.navigationUseCase
            HStack(spacing: 12) {
                HStack {}
                    .frame(width: Theme.size.iconSizeNormal, height: Theme.size.iconSizeNormal)
                    .padding(12)

                let text = if LocalAccountManager.Instance.isLogged() {
                    "logout"
                } else {
                    "login"
                }
                Text(text)
                    .onTapGesture {
                        if LocalAccountManager.Instance.isLogged() {
                            viewModel.userLoginUseCase.logout(LocalContext.current)
                        } else {
                            withAnimation {
                                isShowSettingsLiteDialog = false
                            }
                            navigationUseCase.navigateTo(PageRouteNameProvider.LoginPage)
                        }
                    }
                Spacer()
            }
            Spacer()
        }
        .padding(32)
    }
}

private struct MainNavigationBar: View {
    @Environment(MainViewModel.self) var viewModel: MainViewModel

    @Binding var isShowSettingsLiteDialog: Bool

    @State private var navigationBarHeight: CGFloat = 0

    private var inSearchMode: Bool {
        viewModel.navigationUseCase.route == PageRouteNameProvider.SearchPage
    }

    private var searchKeywords: Binding<String> {
        Binding(
            get: { viewModel.searchUseCase.keywords },
            set: { viewModel.searchUseCase.keywords = $0 }
        )
    }

    var body: some View {
        ZStack {
            VStack(alignment: .center, spacing: 0) {
                if inSearchMode {
                    searchModeBar
                        .transition(.opacity.combined(with: .scale(scale: 0.98)))
                } else {
                    VStack(spacing: 0) {
                        Divider().foregroundColor(Theme.colorSchema.outline)
                        Spacer().frame(height: 6)
                        normalModeBar
                    }
                    .transition(.opacity)
                }
            }
            .animation(NavigationUseCase.pageTransitionAnimation, value: inSearchMode)
        }
        .padding(.init(top: 0, leading: 0, bottom: max(DesignBottomSafeAreaInset, 12), trailing: 0))
        .background {
            GeometryReader { proxy in
                Color.clear
                    .onAppear {
                        navigationBarHeight = proxy.size.height
                    }
                    .onChange(of: proxy.size.height) { _, newHeight in
                        navigationBarHeight = newHeight
                    }
            }
        }
        .background {
            navigationBarBackground
                .animation(NavigationUseCase.pageTransitionAnimation, value: inSearchMode)
        }
        // The bar stays mounted and slides out vertically, so its removal no
        // longer collapses the container instantly (which made the hide look
        // abrupt). `navigationBarHeight` is measured from the bar itself.
        .offset(y: viewModel.navigationUseCase.visible ? 0 : navigationBarHeight)
        .opacity(viewModel.navigationUseCase.visible ? 1 : 0)
        .allowsHitTesting(viewModel.navigationUseCase.visible)
        .accessibilityHidden(!viewModel.navigationUseCase.visible)
        .animation(NavigationUseCase.pageTransitionAnimation, value: viewModel.navigationUseCase.visible)
    }

    private var normalModeBar: some View {
        GeometryReader { proxy in
            ScrollView(.horizontal) {
                HStack(spacing: 8) {
                    Spacer(minLength: 8)
                    tabsRow
                    StandardSearchBar(onClick: handleSearchBarClick)
                    Spacer(minLength: 8)
                }
                .frame(minWidth: proxy.size.width, minHeight: 48)
                // Animate the per-tab action buttons appearing/disappearing
                // when the selected tab changes, instead of snapping them in
                // and out while the page transition runs.
                .animation(.spring(response: 0.4, dampingFraction: 1), value: viewModel.navigationUseCase.route)
            }
            .scrollIndicators(.hidden)
        }
        .frame(height: 48)
    }

    @ViewBuilder
    private var tabsRow: some View {
        let navigationUseCase = viewModel.navigationUseCase
        ForEach(navigationUseCase.tabItems.indices, id: \.self) { tabIndex in
            let tabItem = navigationUseCase.tabItems[tabIndex]

            TabMain(
                tabItem,
                onTabClick: { tabAction in
                    if tabAction == nil {
                        if navigationUseCase.route == PageRouteNameProvider.ConversationOverviewPage,
                           tabItem.route != PageRouteNameProvider.ConversationOverviewPage {
                            viewModel.conversationUseCase.setShowAddActions(false)
                        }
                        navigationUseCase.onTabItemClick(tabItem: tabItem)
                    } else {
                        if tabAction!.route != nil {
                            navigationUseCase.navigateTo(tabAction!.route!)
                        } else {
                            PurpleLogger.current.d(MainPage.TAG, "do tabAction click action")
                            if tabItem.route == PageRouteNameProvider.ConversationOverviewPage {
                                viewModel.conversationUseCase.onTabActionClick(tabAction!)
                            }
                        }
                    }
                }
            )
            if tabItem.route == navigationUseCase.route,
               let actions = tabItem.tabActions {
                ForEach(actions.indices, id: \.self) { actionIndex in
                    let tabAction = actions[actionIndex]
                    TabAction(
                        tabAction,
                        tabActionClick: {
                            if tabAction.route != nil {
                                navigationUseCase.navigateTo(tabAction.route!)
                            } else {
                                PurpleLogger.current.d(MainPage.TAG, "do tabAction click action")
                                if tabItem.route == PageRouteNameProvider.ConversationOverviewPage {
                                    viewModel.conversationUseCase.onTabActionClick(tabAction)
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    private var searchModeBar: some View {
        StandardSearchBar(
            onClick: handleSearchBarClick,
            isSearchMode: true,
            searchText: searchKeywords,
            onSubmitSearch: submitSearch,
            onBackClick: {
                viewModel.navigationUseCase.navigationUp()
            }
        )
        .padding(.horizontal, 8)
        .frame(minHeight: 48)
    }

    private func handleSearchBarClick(_ tab: String) {
        let navigationUseCase = viewModel.navigationUseCase
        switch tab {
        case "SearchBarIcon":
            navigationUseCase.navigateTo(PageRouteNameProvider.SearchPage)
        case "UserIcon":
            PurpleLogger.current.d(MainPage.TAG, "NavigationBar UserIcon onClick")
            withAnimation {
                isShowSettingsLiteDialog = true
            }
        case "ShareIcon":
            navigationUseCase.navigateTo(PageRouteNameProvider.SharePage)
        default:
            PurpleLogger.current.d(MainPage.TAG, "NavigationBar Default onClick")
        }
    }

    private func submitSearch() {
        let keywords = viewModel.searchUseCase.keywords.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !keywords.isEmpty else {
            viewModel.searchUseCase.clearResults()
            return
        }
        viewModel.searchUseCase.search(keywords: keywords)
    }

    /// Blurred, translucent background so content remains visible while it
    /// scrolls behind the bottom navigation bar. On the search page the bar
    /// itself is transparent; the glass effect lives on the search field.
    @ViewBuilder
    private var navigationBarBackground: some View {
        let settings = AppSettings.Instance
        let intensity = 0.6 + 0.4 * settings.hazeEffectIntensity

        if inSearchMode {
            Color.clear
                .transition(.opacity)
        } else {
            Group {
                if #available(iOS 26.0, *),
                   settings.hazeEffectType == AppSettings.HAZE_EFFECT_TYPE_GLASS {
                    Rectangle()
                        .fill(.clear)
                        .glassEffect(.regular, in: .rect(cornerRadius: 0))
                } else {
                    Rectangle()
                        .fill(.ultraThinMaterial)
                }
            }
            .opacity(intensity)
            .ignoresSafeArea(edges: .bottom)
            .transition(.opacity)
        }
    }

    func TabMain(_ tabItem: TabItem, onTabClick: @escaping (TabAction?) -> Void) -> some View {
        VStack {
            let navigationUseCase = viewModel.navigationUseCase
            HStack {
                VStack {
                    Button(
                        action: {
                            onTabClick(nil)
                        },
                        label: {
                            designSymbolImage(tabItem.icon)
                                .resizable()
                                .scaledToFit()
                                .frame(width: 20, height: 20)
                                .tint(Theme.colorSchema.onSurface)
                        }
                    )
                    .frame(width: 42, height: 42)
                    .background(Theme.colorSchema.outline.clipShape(Circle()))
                    if tabItem.route == navigationUseCase.route {
                        Spacer().frame(height: 2)
                        Spacer().frame(width: 8, height: 2).background(Theme.colorSchema.secondary.frame(width: 8, height: 2))
                    } else {
                        Spacer().frame(height: 4)
                    }
                }
            }
        }
    }
    

    func TabAction(_ tabAction: TabAction, tabActionClick: @escaping () -> Void) -> some View {
        VStack {
            let conversationUseCase = viewModel.conversationUseCase
            Button(
                action: tabActionClick,
                label: {
                    if tabAction.action == "add_action" {
                        let rotation = if conversationUseCase.isShowAddActions {
                            135.0
                        } else {
                            0.0
                        }
                        designSymbolImage(tabAction.icon)
                            .resizable()
                            .scaledToFit()
                            .frame(width: 20, height: 20)
                            .tint(Theme.colorSchema.onSurface)
                            .rotationEffect(Angle(degrees: rotation))
                            .animation(.spring(response: 0.4, dampingFraction: 1), value: rotation)

                    } else {
                        designSymbolImage(tabAction.icon)
                            .resizable()
                            .scaledToFit()
                            .frame(width: 20, height: 20)
                            .tint(Theme.colorSchema.onSurface)
                    }
                }
            )
            .frame(width: 42, height: 42)
            .background(Theme.colorSchema.outline.clipShape(Circle()))
        }
    }
}

#Preview {
    VStack {
        let viewModel = MainViewModel()
        MainPage().environment(viewModel)
    }.onAppear(perform: {
        LocalContext.provide(t: ContextImpl())
    })
}
