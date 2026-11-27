import SwiftUI

private enum ProfileContent {
    case none
    case applications
    case screens
    case followers
}

struct UserProfilePage: View {
    
    @Environment(MainViewModel.self) var viewModel: MainViewModel
    
    let onBackClickListener: () -> Void
    
    @State private var selectedContent: ProfileContent = .none
    @State private var userApplications: [Application] = []
    @State private var userScreens: [ScreenInfo] = []
    @State private var followers: [UserInfo] = []
    @State private var following: [UserInfo] = []
    @State private var isFollowing: Bool = false
    @State private var isLoadingScreens: Bool = false
    @State private var screenPage: Int = 1
    @State private var hasMoreScreens: Bool = true
    @State private var followerPageIndex: Int = 0
    @State private var alertMessage: String? = nil
    
    init(onBackClick: @escaping () -> Void) {
        self.onBackClickListener = onBackClick
    }
    
    private var userInfo: UserInfo {
        viewModel.userInfoUseCase.currentUserInfo
    }
    
    private var isSelf: Bool {
        userInfo.uid == LocalAccountManager.Instance.userInfo.uid
    }
    
    var body: some View {
        ZStack(alignment: .top) {
            Theme.colorSchema.background
                .ignoresSafeArea()
            
            header
            
            if selectedContent != .none {
                contentView
                    .transition(.opacity)
                    .background(Theme.colorSchema.background.opacity(0.94))
            }
            
            BackActionTopBar(
                backText: nil,
                onBackClick: {
                    if selectedContent != .none {
                        withAnimation(.easeInOut(duration: 0.2)) {
                            selectedContent = .none
                        }
                    } else {
                        onBackClickListener()
                    }
                }
            )
        }
        .frame(minWidth: 0, maxWidth: .infinity, minHeight: 0, maxHeight: .infinity)
        .edgesIgnoringSafeArea(.all)
        .onAppear {
            loadUserProfile()
        }
        .alert(
            "tips",
            isPresented: Binding(
                get: { alertMessage != nil },
                set: { if !$0 { alertMessage = nil } }
            )
        ) {
            Button("ok", role: .cancel) {
                alertMessage = nil
            }
        } message: {
            Text(alertMessage ?? "")
        }
    }
    
    private var header: some View {
        ScrollView {
            VStack(spacing: 12) {
                Spacer().frame(height: DesignTopBarHeight)
                
                AppSetsAsyncImage(
                    url: URL(string: userInfo.avatarUrl ?? ""),
                    content: { image in
                        image
                            .resizable()
                            .scaledToFill()
                            .frame(width: 250, height: 250)
                            .clipShape(RoundedRectangle(cornerRadius: 68))
                    },
                    placeholder: {
                        RoundedRectangle(cornerRadius: 68)
                            .fill(Theme.colorSchema.outline)
                            .frame(width: 250, height: 250)
                    }
                )
                .overlay(
                    RoundedRectangle(cornerRadius: 68)
                        .stroke(Theme.colorSchema.outline, lineWidth: 1)
                )
                
                Text(userInfo.name ?? "")
                    .font(.system(size: 22, weight: .bold))
                    .padding(.horizontal, 12)
                
                Text(
                    String.isNullOrEmpty(userInfo.introduction)
                        ? NSLocalizedString("no_introduction", comment: "")
                        : (userInfo.introduction ?? "")
                )
                .font(.system(size: 12))
                .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 12)
                
                ProfileFlowLayout(spacing: 12) {
                    ForEach(Array(actions.enumerated()), id: \.offset) { _, action in
                        profileActionChip(action.title) {
                            action.onClick()
                        }
                    }
                }
                .padding(.horizontal, 12)
                
                if selectedContent == .none {
                    Spacer().frame(height: 24)
                    Text("select_a_display_content")
                        .font(.system(size: 12))
                        .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                }
                
                Spacer().frame(height: 150)
            }
            .frame(maxWidth: .infinity)
        }
        .scrollIndicators(.hidden)
        .blur(radius: selectedContent == .none ? 0 : 30)
        .allowsHitTesting(selectedContent == .none)
        .animation(.easeInOut(duration: 0.25), value: selectedContent)
    }
    
    private var actions: [(title: String, onClick: () -> Void)] {
        var actions: [(title: String, onClick: () -> Void)] = [
            (NSLocalizedString("application", comment: ""), {
                withAnimation {
                    selectedContent = .applications
                }
            }),
            (NSLocalizedString("screen", comment: ""), {
                withAnimation {
                    selectedContent = .screens
                }
                loadUserScreens(reset: true)
            }),
            (NSLocalizedString("chat", comment: ""), {
                viewModel.conversationUseCase.updateCurrentSessionByBio(userInfo)
                viewModel.navigationUseCase.navigateTo(PageRouteNameProvider.ConversationDetailsPage)
            })
        ]
        
        if !isSelf && !RelationsUseCase.Instance.hasUserRelated(userInfo.uid) {
            actions.append((NSLocalizedString("add_friend", comment: ""), {
                requestAddFriend()
            }))
        }
        
        if isSelf {
            actions.append((NSLocalizedString("update_information", comment: ""), {
                viewModel.navigationUseCase.navigateTo(PageRouteNameProvider.ProfileModificationPage)
            }))
        } else {
            actions.append((
                NSLocalizedString(isFollowing ? "cancel_follow" : "follow", comment: ""),
                {
                    toggleFollow()
                }
            ))
        }
        
        actions.append((
            "\(followers.count)/\(following.count) (Follower/Followed)",
            {
                withAnimation {
                    selectedContent = .followers
                }
            }
        ))
        
        return actions
    }
    
    private func profileActionChip(_ title: String, onClick: @escaping () -> Void) -> some View {
        Button(action: onClick) {
            Text(title)
                .font(.system(size: 12))
                .foregroundColor(Theme.colorSchema.onSurface)
                .padding(.horizontal, 14)
                .padding(.vertical, 10)
                .overlay(
                    Capsule()
                        .stroke(Theme.colorSchema.outline, lineWidth: 1)
                )
        }
    }
    
    @ViewBuilder
    private var contentView: some View {
        VStack(spacing: 0) {
            Spacer().frame(height: DesignTopBarHeight + 12)
            
            switch selectedContent {
            case .applications:
                applicationsContent
            case .screens:
                ScreenList(
                    screens: userScreens,
                    onBioClick: onBioClick,
                    onLoadMore: {
                        loadUserScreens(reset: false)
                    },
                    contentTopPadding: DesignTopBarHeight + 12
                )
            case .followers:
                followersContent
            case .none:
                EmptyView()
            }
        }
    }
    
    private var applicationsContent: some View {
        Group {
            if userApplications.isEmpty {
                Text("no_application")
                    .font(.system(size: 12))
                    .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                ScrollView {
                    LazyVGrid(
                        columns: [GridItem(.adaptive(minimum: 90), spacing: 12)],
                        spacing: 16
                    ) {
                        ForEach(userApplications, id: \.id) { application in
                            VStack(spacing: 8) {
                                AppSetsAsyncImage(
                                    url: URL(string: application.iconUrl ?? ""),
                                    content: { image in
                                        image
                                            .resizable()
                                            .scaledToFill()
                                            .frame(width: 68, height: 68)
                                            .clipShape(RoundedRectangle(cornerRadius: 24))
                                    },
                                    placeholder: {
                                        RoundedRectangle(cornerRadius: 24)
                                            .fill(Theme.colorSchema.outline)
                                            .frame(width: 68, height: 68)
                                    }
                                )
                                Text(application.name ?? "")
                                    .font(.system(size: 12))
                                    .lineLimit(1)
                                    .frame(maxWidth: 82)
                                    .multilineTextAlignment(.center)
                            }
                            .contentShape(Rectangle())
                            .onTapGesture {
                                viewModel.appsUseCase.setViewApplication(application)
                                viewModel.navigationUseCase.navigateTo(PageRouteNameProvider.AppDetailsPage)
                            }
                        }
                    }
                    .padding(.horizontal, 12)
                    .padding(.bottom, 150)
                }
                .scrollIndicators(.hidden)
            }
        }
    }
    
    private var followersContent: some View {
        VStack(spacing: 0) {
            HStack(spacing: 6) {
                Capsule()
                    .fill(followerPageIndex == 0 ? Theme.colorSchema.primary : Theme.colorSchema.outline)
                    .frame(width: followerPageIndex == 0 ? 24 : 8, height: 8)
                Capsule()
                    .fill(followerPageIndex == 1 ? Theme.colorSchema.primary : Theme.colorSchema.outline)
                    .frame(width: followerPageIndex == 1 ? 24 : 8, height: 8)
            }
            .animation(.easeInOut(duration: 0.2), value: followerPageIndex)
            .padding(.vertical, 12)
            
            TabView(selection: $followerPageIndex) {
                followersPage(users: followers, title: "Follower", emptyText: "no_follower")
                    .tag(0)
                followersPage(users: following, title: "Followed", emptyText: "no_followed")
                    .tag(1)
            }
            .tabViewStyle(.page(indexDisplayMode: .never))
        }
    }
    
    private func followersPage(users: [UserInfo], title: String, emptyText: String) -> some View {
        Group {
            if users.isEmpty {
                Text(emptyText)
                    .font(.system(size: 12))
                    .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 0) {
                        Text(title)
                            .font(.system(size: 16, weight: .bold))
                            .padding(.vertical, 8)
                        
                        ForEach(users, id: \.uid) { userInfo in
                            HStack(spacing: 10) {
                                AppSetsAsyncImage(
                                    url: URL(string: userInfo.avatarUrl ?? ""),
                                    content: { image in
                                        image
                                            .resizable()
                                            .scaledToFill()
                                            .frame(width: 36, height: 36)
                                            .clipShape(RoundedRectangle(cornerRadius: 16))
                                    },
                                    placeholder: {
                                        RoundedRectangle(cornerRadius: 16)
                                            .fill(Theme.colorSchema.outline)
                                            .frame(width: 36, height: 36)
                                    }
                                )
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(userInfo.name ?? "")
                                        .font(.system(size: 14))
                                    Text(
                                        String.isNullOrEmpty(userInfo.introduction)
                                            ? NSLocalizedString("no_introduction", comment: "")
                                            : (userInfo.introduction ?? "")
                                    )
                                    .font(.system(size: 12))
                                    .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                                    .lineLimit(1)
                                }
                                Spacer()
                            }
                            .padding(6)
                            .contentShape(Rectangle())
                            .onTapGesture {
                                openUserProfile(userInfo)
                            }
                        }
                    }
                    .padding(.horizontal, 12)
                    .padding(.bottom, 150)
                }
                .scrollIndicators(.hidden)
            }
        }
    }
    
    private func onBioClick(_ bio: any Bio) {
        switch bio {
        case let userInfo as UserInfo:
            openUserProfile(userInfo)
        case let application as Application:
            viewModel.appsUseCase.setViewApplication(application)
            viewModel.navigationUseCase.navigateTo(PageRouteNameProvider.AppDetailsPage)
        case let screenInfo as ScreenInfo:
            viewModel.screenUseCase.setCurrentScreenInfo(screenInfo)
            viewModel.navigationUseCase.navigateTo(PageRouteNameProvider.ScreenDetailsPage)
        case let groupInfo as GroupInfo:
            Task {
                await viewModel.groupInfoUseCase.updateGroupInfo(groupInfo)
            }
            viewModel.navigationUseCase.navigateTo(PageRouteNameProvider.GroupInfoPage)
        default:
            break
        }
    }
    
    private func openUserProfile(_ userInfo: UserInfo) {
        viewModel.userInfoUseCase.updateCurrentUserInfo(userInfo)
        selectedContent = .none
        resetUserData()
        loadUserProfile()
    }
    
    private func resetUserData() {
        userApplications = []
        userScreens = []
        followers = []
        following = []
        isFollowing = false
        screenPage = 1
        hasMoreScreens = true
    }
    
    private func loadUserProfile() {
        let uid = userInfo.uid
        guard !uid.isEmpty else { return }
        
        Task {
            let apps = await AppSetsRepository.Instance.getUsersApplications(uid: uid)
            let followersData = await UserRepository.Instance.getFollowersByUser(uid: uid)
            let followed = await UserRepository.Instance.getMyFollowedThisUser(uid: uid)
            
            DispatchQueue.main.async {
                self.userApplications = apps ?? []
                self.followers = (followersData?["active"] ?? []) ?? []
                self.following = (followersData?["passive"] ?? []) ?? []
                self.isFollowing = followed ?? false
            }
        }
        
        loadUserScreens(reset: true)
    }
    
    private func loadUserScreens(reset: Bool) {
        guard !isLoadingScreens else { return }
        if !reset && !hasMoreScreens {
            return
        }
        let uid = userInfo.uid
        guard !uid.isEmpty else { return }
        isLoadingScreens = true
        let page = reset ? 1 : screenPage + 1
        
        Task {
            let screens = await ScreenRepository().getScreenByUid(uid, page: page)
            DispatchQueue.main.async {
                self.isLoadingScreens = false
                guard let screens = screens else {
                    self.hasMoreScreens = false
                    return
                }
                if reset {
                    self.userScreens = screens
                } else {
                    let existingIds = Set(self.userScreens.compactMap { $0.screenId })
                    self.userScreens.append(contentsOf: screens.filter { screen in
                        guard let screenId = screen.screenId else { return true }
                        return !existingIds.contains(screenId)
                    })
                }
                self.screenPage = page
                self.hasMoreScreens = !screens.isEmpty
            }
        }
    }
    
    private func toggleFollow() {
        let uid = userInfo.uid
        Task {
            let success = await UserRepository.Instance.flipFollowToUserState(uid: uid)
            DispatchQueue.main.async {
                if success {
                    isFollowing.toggle()
                }
            }
        }
    }
    
    private func requestAddFriend() {
        let uid = userInfo.uid
        Task {
            let requestId = await UserRepository.Instance.requestAddFriend(targetUid: uid)
            DispatchQueue.main.async {
                alertMessage = String.isNullOrEmpty(requestId)
                    ? NSLocalizedString("request_add_friend_failed", comment: "")
                    : NSLocalizedString("request_add_friend_success", comment: "")
            }
        }
    }
}

private struct ProfileFlowLayout: Layout {
    var spacing: CGFloat = 12
    
    func sizeThatFits(
        proposal: ProposedViewSize,
        subviews: Subviews,
        cache: inout ()
    ) -> CGSize {
        let maxWidth = proposal.width ?? .infinity
        var x: CGFloat = 0
        var y: CGFloat = 0
        var rowHeight: CGFloat = 0
        
        for subview in subviews {
            let size = subview.sizeThatFits(.unspecified)
            if x > 0 && x + size.width > maxWidth {
                x = 0
                y += rowHeight + spacing
                rowHeight = 0
            }
            x += size.width + spacing
            rowHeight = max(rowHeight, size.height)
        }
        
        return CGSize(
            width: maxWidth.isFinite ? maxWidth : x,
            height: y + rowHeight
        )
    }
    
    func placeSubviews(
        in bounds: CGRect,
        proposal: ProposedViewSize,
        subviews: Subviews,
        cache: inout ()
    ) {
        var x = bounds.minX
        var y = bounds.minY
        var rowHeight: CGFloat = 0
        
        for subview in subviews {
            let size = subview.sizeThatFits(.unspecified)
            if x > bounds.minX && x + size.width > bounds.maxX {
                x = bounds.minX
                y += rowHeight + spacing
                rowHeight = 0
            }
            subview.place(
                at: CGPoint(x: x, y: y),
                proposal: ProposedViewSize(size)
            )
            x += size.width + spacing
            rowHeight = max(rowHeight, size.height)
        }
    }
}

#Preview {
    UserProfilePage(onBackClick: {})
}
