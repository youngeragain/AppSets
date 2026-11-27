import SwiftUI

struct ScreenDetailsPage: View {
    
    let onBackClickListener: () -> Void
    
    @Environment(MainViewModel.self) var viewModel: MainViewModel
    
    @State private var reviews: [ScreenReview] = []
    @State private var viewCount: Int = 0
    @State private var likedCount: Int = 0
    @State private var isCollected: Bool = false
    @State private var showReviews: Bool = false
    @State private var showReviewInput: Bool = false
    @State private var showCollectInput: Bool = false
    @State private var reviewContent: String = ""
    @State private var collectCategory: String = ""
    @State private var showLikeAnimation: Bool = false
    @State private var viewerMedias: [ScreenMediaFileUrl] = []
    @State private var viewerIndex: Int = 0
    @State private var showMediaViewer: Bool = false
    
    init(onBackClick: @escaping () -> Void) {
        self.onBackClickListener = onBackClick
    }
    
    private var screenInfo: ScreenInfo? {
        viewModel.screenUseCase.currentScreenInfo
    }
    
    private var isOwner: Bool {
        screenInfo?.uid == LocalAccountManager.Instance.userInfo.uid
    }
    
    var body: some View {
        ZStack(alignment: .top) {
            Theme.colorSchema.background
                .ignoresSafeArea()
            
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    Spacer().frame(height: DesignTopBarHeight)
                    if let screenInfo = screenInfo {
                        Screen(
                            screenInfo: screenInfo,
                            onBioClick: onBioClick,
                            onMediaClick: { media, medias in
                                viewerMedias = medias
                                viewerIndex = medias.firstIndex(where: { $0.mediaFileUrl == media.mediaFileUrl }) ?? 0
                                showMediaViewer = true
                            }
                        )
                        .padding(.horizontal, 12)
                    } else {
                        Text("no_corresponding_screen_found")
                            .font(.system(size: 14))
                            .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                            .frame(maxWidth: .infinity)
                            .padding(.top, 120)
                    }
                    Spacer().frame(height: 150)
                }
            }
            .scrollIndicators(.hidden)
            
            if showReviews {
                ScreenReviewsOverlay(
                    reviews: reviews,
                    onBioClick: onBioClick,
                    onAddReviewClick: {
                        showReviewInput = true
                    }
                )
                .transition(.opacity)
            }
            
            BackActionTopBar(
                backText: nil,
                onBackClick: onBackClickListener,
                customEndView: {
                    topActions
                }
            )
        }
        .frame(minWidth: 0, maxWidth: .infinity, minHeight: 0, maxHeight: .infinity)
        .edgesIgnoringSafeArea(.all)
        .overlay(alignment: .center) {
            if showLikeAnimation {
                Image(systemName: "heart.fill")
                    .font(.system(size: 150))
                    .foregroundColor(.red)
                    .rotation3DEffect(
                        .degrees(showLikeAnimation ? 0 : 180),
                        axis: (x: 0, y: 1, z: 0)
                    )
                    .scaleEffect(showLikeAnimation ? 1 : 0.1)
                    .opacity(showLikeAnimation ? 1 : 0)
                    .allowsHitTesting(false)
            }
        }
        .sheet(isPresented: $showReviewInput) {
            ReviewInputSheet(
                content: $reviewContent,
                onCancel: {
                    showReviewInput = false
                },
                onConfirm: {
                    submitReview()
                    showReviewInput = false
                }
            )
            .presentationDetents([.large])
        }
        .sheet(isPresented: $showCollectInput) {
            CollectInputSheet(
                category: $collectCategory,
                onCancel: {
                    showCollectInput = false
                },
                onConfirm: {
                    collectScreen(category: collectCategory)
                    showCollectInput = false
                }
            )
            .presentationDetents([.height(220)])
        }
        .onAppear {
            loadScreenInteractions()
        }
        .fullScreenCover(isPresented: $showMediaViewer) {
            ScreenMediaViewer(medias: viewerMedias, initialIndex: viewerIndex)
        }
    }
    
    private var topActions: some View {
        HStack(spacing: 2) {
            Button(action: {
                withAnimation {
                    showReviews.toggle()
                }
            }) {
                Image(systemName: "text.bubble")
                    .font(.system(size: 16))
                    .padding(8)
            }
            
            HStack(spacing: 4) {
                Text("\(viewCount)")
                    .font(.system(size: 12))
                Image(systemName: "eye")
                    .font(.system(size: 16))
            }
            .padding(.horizontal, 4)
            
            Button(action: {
                likeScreen()
                withAnimation(.easeInOut(duration: 0.45)) {
                    showLikeAnimation = true
                }
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.45) {
                    withAnimation(.easeInOut(duration: 0.45)) {
                        showLikeAnimation = false
                    }
                }
            }) {
                HStack(spacing: 4) {
                    Text("\(likedCount)")
                        .font(.system(size: 12))
                    Image(systemName: "heart")
                        .font(.system(size: 16))
                }
                .padding(8)
            }
            
            if isOwner {
                Button(action: {
                    viewModel.navigationUseCase.navigateTo(PageRouteNameProvider.ScreenEditPage)
                }) {
                    Image(systemName: "pencil")
                        .font(.system(size: 16))
                        .padding(8)
                }
            } else {
                Button(action: {
                    if isCollected {
                        collectScreen(category: nil)
                    } else {
                        collectCategory = ""
                        showCollectInput = true
                    }
                }) {
                    Image(systemName: isCollected ? "bookmark.fill" : "bookmark")
                        .font(.system(size: 16))
                        .padding(8)
                }
            }
        }
        .foregroundColor(Theme.colorSchema.onSurface)
    }
    
    private func onBioClick(_ bio: any Bio) {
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
    
    private func loadScreenInteractions() {
        guard let screenId = screenInfo?.screenId else { return }
        Task {
            let _ = await UserRepository.Instance.screenViewedByUser(screenId: screenId)
            let views = await UserRepository.Instance.getScreenViewCount(screenId: screenId)
            let likes = await UserRepository.Instance.getScreenLikedCount(screenId: screenId)
            let collected = await UserRepository.Instance.screenIsCollectByUser(screenId: screenId)
            let fetchedReviews = await UserRepository.Instance.getScreenReviews(screenId: screenId)
            DispatchQueue.main.async {
                viewCount = views
                likedCount = likes
                isCollected = collected
                reviews = fetchedReviews ?? []
            }
        }
    }
    
    private func likeScreen() {
        guard let screenId = screenInfo?.screenId else { return }
        Task {
            let _ = await UserRepository.Instance.screenLikeItByUser(screenId: screenId, count: 1)
            let count = await UserRepository.Instance.getScreenLikedCount(screenId: screenId)
            DispatchQueue.main.async { likedCount = count }
        }
    }
    
    private func collectScreen(category: String?) {
        guard let screenId = screenInfo?.screenId else { return }
        Task {
            if isCollected {
                let _ = await UserRepository.Instance.removeCollectedScreen(screenId: screenId)
            } else {
                let _ = await UserRepository.Instance.screenCollectByUser(
                    screenId: screenId,
                    category: category
                )
            }
            DispatchQueue.main.async { isCollected.toggle() }
        }
    }
    
    private func submitReview() {
        guard let screenId = screenInfo?.screenId else { return }
        let content = reviewContent
        reviewContent = ""
        Task {
            let _ = await UserRepository.Instance.addScreenReview(screenId: screenId, content: content)
            let fetchedReviews = await UserRepository.Instance.getScreenReviews(screenId: screenId)
            DispatchQueue.main.async {
                reviews = fetchedReviews ?? []
                showReviews = true
            }
        }
    }
}

private struct ScreenReviewsOverlay: View {
    let reviews: [ScreenReview]
    let onBioClick: (any Bio) -> Void
    let onAddReviewClick: () -> Void
    
    var body: some View {
        ZStack {
            Theme.colorSchema.surface
                .ignoresSafeArea()
            
            VStack(spacing: 0) {
                if reviews.isEmpty {
                    Spacer()
                    Text("no_reply")
                        .font(.system(size: 12))
                        .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                    Spacer()
                } else {
                    ScrollView {
                        LazyVStack(alignment: .leading, spacing: 0) {
                            let orderedReviews = Array(reviews.reversed())
                            ForEach(orderedReviews.indices, id: \.self) { index in
                                let review = orderedReviews[index]
                                HStack(alignment: .top, spacing: 10) {
                                    VStack(spacing: 8) {
                                        Text("#\(index + 1)")
                                            .font(.system(size: 10))
                                            .lineLimit(1)
                                        AppSetsAsyncImage(
                                            url: URL(string: review.userInfo?.avatarUrl ?? ""),
                                            content: { image in
                                                image
                                                    .resizable()
                                                    .scaledToFill()
                                                    .frame(width: 24, height: 24)
                                                    .clipShape(RoundedRectangle(cornerRadius: 10))
                                            },
                                            placeholder: {
                                                RoundedRectangle(cornerRadius: 10)
                                                    .fill(Theme.colorSchema.outline)
                                                    .frame(width: 24, height: 24)
                                            }
                                        )
                                        .onTapGesture {
                                            if let userInfo = review.userInfo {
                                                onBioClick(userInfo)
                                            }
                                        }
                                    }
                                    
                                    VStack(alignment: .leading, spacing: 8) {
                                        Text("\(review.userInfo?.name ?? "") | \(review.createTime ?? "")")
                                            .font(.system(size: 10))
                                            .lineLimit(1)
                                        Text(review.content ?? "")
                                            .font(.system(size: 12))
                                    }
                                    Spacer()
                                }
                                .padding(.vertical, 12)
                            }
                        }
                        .padding(.horizontal, 12)
                        .padding(.top, DesignTopBarHeight)
                        .padding(.bottom, 120)
                    }
                    .scrollIndicators(.hidden)
                }
                
                Button(action: onAddReviewClick) {
                    Text("add_reply")
                        .font(.system(size: 14))
                        .padding(.horizontal, 20)
                        .padding(.vertical, 10)
                        .background(
                            RoundedRectangle(cornerRadius: 20)
                                .fill(Theme.colorSchema.secondaryContainer)
                        )
                        .foregroundColor(Theme.colorSchema.onSecondaryContainer)
                }
                .padding(.bottom, 28)
            }
        }
    }
}

private struct ReviewInputSheet: View {
    @Binding var content: String
    let onCancel: () -> Void
    let onConfirm: () -> Void
    
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Spacer()
                Button("ok") {
                    onConfirm()
                }
                .padding(8)
            }
            TextEditor(text: $content)
                .font(.system(size: 14))
                .frame(minHeight: 350)
                .padding(8)
                .overlay(
                    RoundedRectangle(cornerRadius: 12)
                        .stroke(Theme.colorSchema.outline, lineWidth: 1)
                )
                .overlay(alignment: .topLeading) {
                    if content.isEmpty {
                        Text("text_something")
                            .font(.system(size: 12))
                            .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 16)
                    }
                }
            Spacer()
        }
        .padding(.horizontal, 12)
        .padding(.top, 12)
    }
}

private struct CollectInputSheet: View {
    @Binding var category: String
    let onCancel: () -> Void
    let onConfirm: () -> Void
    
    var body: some View {
        VStack(spacing: 12) {
            HStack {
                Text("add_favorite_category")
                Spacer()
                Button("ok") {
                    onConfirm()
                }
            }
            TextField("default_", text: $category)
                .padding(12)
                .overlay(
                    RoundedRectangle(cornerRadius: 16)
                        .stroke(Theme.colorSchema.outline, lineWidth: 1)
                )
            Spacer()
        }
        .padding(12)
    }
}

#Preview {
    ScreenDetailsPage(onBackClick: {})
}
