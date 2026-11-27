import Foundation

@Observable
class SearchUseCase {
    
    private static let TAG = "SearchUseCase"
    
    var searchResults: CombineSearchRes? = nil
    var isLoading: Bool = false
    var keywords: String = ""
    var errorInfo: String? = nil
    
    private let searchRepository = SearchRepository.Instance
    
    func search(keywords: String) {
        guard !keywords.isEmpty else {
            self.searchResults = nil
            return
        }
        self.keywords = keywords
        self.errorInfo = nil
        self.isLoading = true
        
        Task {
            let response = await searchRepository.commonSearch(keywords: keywords)
            DispatchQueue.main.async {
                if ApiErrorCode.isAuthError(response.code, info: response.info) {
                    // Keep the locally restored session: the server can reject
                    // a token transiently (for example while it is being
                    // refreshed). The user can log out manually if needed.
                    self.searchResults = nil
                    self.errorInfo = NSLocalizedString("login_required", comment: "")
                    self.isLoading = false
                    return
                }
                self.searchResults = response.data
                self.errorInfo = response.data == nil ? (response.info ?? "something_wrong") : nil
                self.isLoading = false
            }
        }
    }
    
    func clearResults() {
        searchResults = nil
        keywords = ""
        errorInfo = nil
    }
}
