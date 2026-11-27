import SwiftUI

private enum SearchCategory: Identifiable {
    case applications([Application])
    case users([UserInfo])
    case groups([GroupInfo])
    case screens([ScreenInfo])

    var id: String {
        switch self {
        case .applications: return "applications"
        case .users: return "users"
        case .groups: return "groups"
        case .screens: return "screens"
        }
    }

    var title: String {
        switch self {
        case .applications:
            return NSLocalizedString("applications", comment: "")
        case .users:
            return NSLocalizedString("users", comment: "")
        case .groups:
            return NSLocalizedString("groups", comment: "")
        case .screens:
            return NSLocalizedString("screens", comment: "")
        }
    }

    var count: Int {
        switch self {
        case .applications(let applications): return applications.count
        case .users(let users): return users.count
        case .groups(let groups): return groups.count
        case .screens(let screens): return screens.count
        }
    }
}

struct SearchPage: View {
    
    let onBackClickListener: () -> Void
    let onSearchClickListener: () -> Void
    
    @Environment(MainViewModel.self) var viewModel: MainViewModel
    
    @State private var selectedIndex: Int = 0
    
    init(onBackClick: @escaping () -> Void, onSearchClick: @escaping () -> Void) {
        self.onBackClickListener = onBackClick
        self.onSearchClickListener = onSearchClick
    }
    
    private var searchUseCase: SearchUseCase {
        viewModel.searchUseCase
    }
    
    private var categories: [SearchCategory] {
        guard let results = searchUseCase.searchResults else {
            return []
        }
        var categories: [SearchCategory] = []
        if let applications = results.applications, !applications.isEmpty {
            categories.append(.applications(applications))
        }
        if let users = results.users, !users.isEmpty {
            categories.append(.users(users))
        }
        if let groups = results.groups, !groups.isEmpty {
            categories.append(.groups(groups))
        }
        if let screens = results.screens, !screens.isEmpty {
            categories.append(.screens(screens))
        }
        return categories
    }
    
    var body: some View {
        // `categories` is derived from async search results. Read it once so
        // every child uses the same snapshot; recomputing it per access could
        // yield different arrays between `indices` and subscripting and crash
        // with "Index out of range".
        let categories = self.categories
        return ZStack(alignment: .top) {
            Theme.colorSchema.background
                .ignoresSafeArea()
            
            resultContent(categories)

            LinearGradient(
                colors: [Theme.colorSchema.background, Theme.colorSchema.background.opacity(0)],
                startPoint: .top,
                endPoint: .bottom
            )
            .frame(height: DesignTopSafeAreaInset + 12)
            .allowsHitTesting(false)
            .zIndex(1)
            
            VStack {
                Spacer()
                LinearGradient(
                    colors: [Theme.colorSchema.background.opacity(0), Theme.colorSchema.background],
                    startPoint: .top,
                    endPoint: .bottom
                )
                .frame(height: 120)
                .allowsHitTesting(false)
            }
            .zIndex(1)
            
            if categories.count > 1 {
                VStack {
                    Spacer()
                    categoryChips(categories)
                        .padding(.bottom, 92)
                }
                .zIndex(2)
            }
        }
        .frame(minWidth: 0, maxWidth: .infinity, minHeight: 0, maxHeight: .infinity)
        .edgesIgnoringSafeArea(.all)
        // The search field now lives in the navigation bar; follow its
        // keywords and search after a short debounce.
        .task(id: searchUseCase.keywords) {
            let keywords = searchUseCase.keywords.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !keywords.isEmpty else {
                searchUseCase.clearResults()
                return
            }
            try? await Task.sleep(nanoseconds: 350_000_000)
            guard !Task.isCancelled else {
                return
            }
            searchUseCase.search(keywords: keywords)
        }
        .onChange(of: categories.count) { newCount in
            if selectedIndex >= newCount {
                selectedIndex = max(0, newCount - 1)
            }
        }
    }
    
    @ViewBuilder
    private func resultContent(_ categories: [SearchCategory]) -> some View {
        if searchUseCase.isLoading {
            loadingContent
        } else if let errorInfo = searchUseCase.errorInfo, !errorInfo.isEmpty {
            Text(errorInfo)
                .font(.system(size: 14))
                .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 24)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        } else if searchUseCase.searchResults != nil {
            if categories.isEmpty {
                emptyContent
            } else {
                categoryPager(categories)
            }
        } else if !searchUseCase.keywords.isEmpty {
            emptyContent
        } else {
            Color.clear
        }
    }
    
    private var loadingContent: some View {
        VStack(spacing: 12) {
            ProgressView()
                .tint(Theme.colorSchema.primary)
            Text("searching")
                .font(.system(size: 14))
                .foregroundColor(Theme.colorSchema.onSurface)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
    
    private var emptyContent: some View {
        Text("no_results_found")
            .font(.system(size: 14))
            .foregroundColor(Theme.colorSchema.onSurfaceVariant)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
    
    private func categoryPager(_ categories: [SearchCategory]) -> some View {
        // Clamp the selection before SwiftUI reads it: when a new search
        // returns fewer categories, the old `selectedIndex` may point past
        // the end and page-style TabView indexes out of range.
        let selection = Binding<Int>(
            get: {
                guard !categories.isEmpty else {
                    return 0
                }
                return min(selectedIndex, categories.count - 1)
            },
            set: { selectedIndex = $0 }
        )
        return TabView(selection: selection) {
            ForEach(categories.indices, id: \.self) { index in
                resultPage(categories[index])
                    .tag(index)
            }
        }
        .tabViewStyle(.page(indexDisplayMode: .never))
    }
    
    private func categoryChips(_ categories: [SearchCategory]) -> some View {
        ScrollView(.horizontal) {
            HStack(spacing: 12) {
                Spacer().frame(width: 12)
                ForEach(categories.indices, id: \.self) { index in
                    let category = categories[index]
                    Button(action: {
                        withAnimation(.easeInOut(duration: 0.3)) {
                            selectedIndex = index
                        }
                    }) {
                        Text("\(category.title)(\(category.count))")
                            .font(.system(size: 12))
                            .foregroundColor(Theme.colorSchema.onSurface)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 6)
                            .background(
                                Capsule()
                                    .fill(
                                        selectedIndex == index
                                            ? Theme.colorSchema.secondaryContainer
                                            : Color.clear
                                    )
                            )
                            .overlay(
                                Capsule()
                                    .stroke(Theme.colorSchema.outline, lineWidth: 1)
                            )
                    }
                }
                Spacer().frame(width: 12)
            }
        }
        .scrollIndicators(.hidden)
    }
    
    @ViewBuilder
    private func resultPage(_ category: SearchCategory) -> some View {
        switch category {
        case .applications(let applications):
            applicationGrid(applications)
        case .users(let users):
            userList(users)
        case .groups(let groups):
            groupList(groups)
        case .screens(let screens):
            ScreenList(
                screens: screens,
                onBioClick: onBioClick,
                contentTopPadding: DesignTopSafeAreaInset + 12
            )
        }
    }
    
    private func applicationGrid(_ applications: [Application]) -> some View {
        ScrollView {
            LazyVGrid(
                columns: [GridItem(.adaptive(minimum: 90), spacing: 12)],
                spacing: 16
            ) {
                ForEach(applications, id: \.id) { application in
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
                        onBioClick(application)
                    }
                }
            }
            .padding(.horizontal, 12)
            .padding(.top, DesignTopSafeAreaInset + 12)
            .padding(.bottom, 150)
        }
        .scrollIndicators(.hidden)
    }
    
    private func userList(_ users: [UserInfo]) -> some View {
        ScrollView {
            LazyVStack(spacing: 0) {
                ForEach(users, id: \.uid) { userInfo in
                    userGroupRow(
                        name: userInfo.name ?? "",
                        introduction: userInfo.introduction ?? "",
                        avatarUrl: userInfo.avatarUrl
                    ) {
                        onBioClick(userInfo)
                    }
                }
            }
            .frame(maxWidth: 560)
            .frame(maxWidth: .infinity)
            .padding(.top, DesignTopSafeAreaInset + 12)
            .padding(.bottom, 150)
        }
        .scrollIndicators(.hidden)
    }
    
    private func groupList(_ groups: [GroupInfo]) -> some View {
        ScrollView {
            LazyVStack(spacing: 0) {
                ForEach(groups, id: \.groupId) { groupInfo in
                    userGroupRow(
                        name: groupInfo.name ?? "",
                        introduction: groupInfo.instroduction ?? "",
                        avatarUrl: groupInfo.iconUrl
                    ) {
                        onBioClick(groupInfo)
                    }
                }
            }
            .frame(maxWidth: 560)
            .frame(maxWidth: .infinity)
            .padding(.top, DesignTopSafeAreaInset + 12)
            .padding(.bottom, 150)
        }
        .scrollIndicators(.hidden)
    }
    
    private func userGroupRow(
        name: String,
        introduction: String,
        avatarUrl: String?,
        onClick: @escaping () -> Void
    ) -> some View {
        HStack(spacing: 10) {
            AppSetsAsyncImage(
                url: URL(string: avatarUrl ?? ""),
                content: { image in
                    image
                        .resizable()
                        .scaledToFill()
                        .frame(width: 48, height: 48)
                        .clipShape(RoundedRectangle(cornerRadius: 16))
                },
                placeholder: {
                    RoundedRectangle(cornerRadius: 16)
                        .fill(Theme.colorSchema.outline)
                        .frame(width: 48, height: 48)
                }
            )
            VStack(alignment: .leading, spacing: 8) {
                Text(name)
                    .font(.system(size: 14))
                    .foregroundColor(Theme.colorSchema.onSurface)
                Text(introduction)
                    .font(.system(size: 10))
                    .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                    .lineLimit(2)
            }
            Spacer()
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 8)
        .contentShape(Rectangle())
        .onTapGesture(perform: onClick)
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
            
        case let screenInfo as ScreenInfo:
            viewModel.screenUseCase.setCurrentScreenInfo(screenInfo)
            viewModel.navigationUseCase.navigateTo(PageRouteNameProvider.ScreenDetailsPage)
            
        default:
            break
        }
    }
    
    private func performSearch() {
        let keywords = searchUseCase.keywords.trimmingCharacters(in: .whitespacesAndNewlines)
        if keywords.isEmpty {
            searchUseCase.clearResults()
            return
        }
        searchUseCase.search(keywords: keywords)
    }
}

#Preview {
    SearchPage(
        onBackClick: {},
        onSearchClick: {}
    )
}
