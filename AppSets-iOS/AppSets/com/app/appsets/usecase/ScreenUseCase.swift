import Foundation

@Observable
class ScreenUseCase {
    
    private static let TAG = "ScreenUseCase"
    
    var userScreens: [ScreenInfo] = []
    var currentScreenInfo: ScreenInfo? = nil
    
    private let screenRepository: ScreenRepository = ScreenRepository()
    private var currentPage: Int = 1
    private var isLoading: Bool = false
    private var hasMore: Bool = true
    
    func loadOutSideScreen() {
        PurpleLogger.current.d(ScreenUseCase.TAG, "loadOutSideScreen")
        guard userScreens.isEmpty, !isLoading else {
            return
        }
        loadPage(1, replace: true)
    }
    
    func loadMoreOutSideScreen() {
        guard !isLoading, hasMore else {
            return
        }
        loadPage(currentPage + 1, replace: false)
    }
    
    private func loadPage(_ page: Int, replace: Bool) {
        isLoading = true
        Task {
            let screens = await screenRepository.getIndexRecommendScreens(page: page)
            DispatchQueue.main.async {
                self.isLoading = false
                guard let screens = screens else {
                    self.hasMore = false
                    return
                }
                if replace {
                    self.userScreens = screens
                } else {
                    let existingIds = Set(self.userScreens.compactMap { $0.screenId })
                    self.userScreens.append(contentsOf: screens.filter { screen in
                        guard let screenId = screen.screenId else { return true }
                        return !existingIds.contains(screenId)
                    })
                }
                self.currentPage = page
                self.hasMore = !screens.isEmpty
            }
        }
    }
    
    func setCurrentScreenInfo(_ screenInfo: ScreenInfo?) {
        self.currentScreenInfo = screenInfo
    }

    func changeCurrentScreenPublicState(_ isPublic: Bool) async {
        guard var screenInfo = currentScreenInfo,
              let screenId = screenInfo.screenId else {
            return
        }
        let success = await screenRepository.changeScreenPublicState(
            screenId: screenId,
            isPublic: isPublic
        )
        PurpleLogger.current.d(ScreenUseCase.TAG, "changeCurrentScreenPublicState, result:\(success)")
        if success {
            screenInfo.isPublic = isPublic ? 1 : 0
            currentScreenInfo = screenInfo
        }
    }
    
    private func updateScreens(_ screens: [ScreenInfo]) {
        userScreens = screens
    }
}
