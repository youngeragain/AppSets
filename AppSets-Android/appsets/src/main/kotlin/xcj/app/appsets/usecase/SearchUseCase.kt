@file:OptIn(FlowPreview::class)

package xcj.app.appsets.usecase

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import xcj.app.appsets.account.LocalAccountManager
import xcj.app.appsets.server.model.CombineSearchRes
import xcj.app.appsets.server.repository.SearchRepository
import xcj.app.appsets.ui.model.page_state.SearchPageUIState
import xcj.app.appsets.cli.AppCommandRegistry
import xcj.app.appsets.im.Session
import xcj.app.appsets.im.message.TextMessage
import xcj.app.appsets.ui.model.state.SearchResult
import xcj.app.compose_share.dynamic.ComposeLifecycleAware
import xcj.app.starter.server.HttpRequestFail
import xcj.app.appsets.server.request
import kotlin.time.Duration.Companion.milliseconds

class SearchUseCase(
    private val searchRepository: SearchRepository,
) : ComposeLifecycleAware {

    companion object {
        private const val TAG = "SearchUseCase"
    }

    val searchPageUIState: MutableState<SearchPageUIState> =
        mutableStateOf(SearchPageUIState.SearchStart())

    private val searchInputFlow: MutableStateFlow<String> = MutableStateFlow("")

    private val searchFlow: Flow<String> = searchInputFlow
        .debounce(200.milliseconds)
        .distinctUntilChanged()
        .onEach { keywords ->
            // The initial empty emission used to replace SearchStart with an
            // empty SearchSuccess right as the page/nav-bar transition ran,
            // which made entering search look janky.
            if (keywords.isEmpty() &&
                searchPageUIState.value is SearchPageUIState.SearchStart
            ) {
                return@onEach
            }
            search(keywords)
        }

    private var searchJob: Job? = null

    fun updateKeywords(keywords: String) {
        searchInputFlow.value = keywords
    }

    fun attachToSearchFlow(coroutineScope: CoroutineScope) {
        searchJob = searchFlow.launchIn(coroutineScope)
    }

    fun detachToSearchFlow() {
        searchJob?.cancel()
    }

    private suspend fun search(keywords: String) {
        val searchState = searchPageUIState.value
        val localResults = searchLocalSessions(keywords) + searchLocalCommands(keywords)

        // Local conversations are available without an account and must not be
        // hidden by the login gate for the remote search. Logged-out users get
        // local results (or an empty local result) instead of a login wall.
        if (!LocalAccountManager.isLogged()) {
            searchPageUIState.value =
                SearchPageUIState.SearchSuccess(
                    keywords = keywords,
                    tips = if (keywords.isEmpty()) {
                        null
                    } else {
                        xcj.app.appsets.R.string.no_content
                    },
                    subTips = null,
                    results = localResults
                )
            return
        }
        if (searchState is SearchPageUIState.SearchSuccess &&
            searchState.keywords == keywords
        ) {
            return
        }
        if (keywords.isEmpty()) {
            searchPageUIState.value =
                SearchPageUIState.SearchSuccess(
                    keywords = keywords,
                    tips = if (localResults.isEmpty()) {
                        xcj.app.appsets.R.string.no_content
                    } else {
                        null
                    },
                    subTips = null,
                    results = localResults,
                )
            return
        }


        this.searchPageUIState.value =
            SearchPageUIState.Searching(keywords = keywords)

        request {
            searchRepository.commonSearch(keywords)
        }.onSuccess {
            handleSearchResult(keywords, it, localResults)
        }.onFailure { exception ->
            // Keep local matches visible when the remote search is unavailable.
            if (localResults.isNotEmpty()) {
                this@SearchUseCase.searchPageUIState.value =
                    SearchPageUIState.SearchSuccess(
                        keywords = keywords,
                        tips = null,
                        subTips = null,
                        results = localResults
                    )
                return@onFailure
            }
            if (exception is HttpRequestFail) {
                when (exception.response?.code) {
                    -3 -> {
                        this@SearchUseCase.searchPageUIState.value =
                            SearchPageUIState.SearchFailed(
                                keywords = keywords,
                                tips = xcj.app.appsets.R.string.login_required,
                                subTips = xcj.app.appsets.R.string.expired_information
                            )
                    }

                    else -> {
                        this@SearchUseCase.searchPageUIState.value =
                            SearchPageUIState.SearchFailed(
                                keywords = keywords,
                                tips = xcj.app.appsets.R.string.something_wrong
                            )
                    }
                }
            }

        }
    }

    /**
     * Searches conversations that already exist on this device. Agent chats are
     * fully local; user/group chats are included when their sessions have been
     * loaded.
     */
    private suspend fun searchLocalSessions(keywords: String): List<SearchResult> {
        val query = keywords.trim()
        if (query.isEmpty()) {
            return emptyList()
        }
        val conversationUseCase = ConversationUseCase.getInstance()
        // Local user/group sessions are normally loaded by the post-login sync.
        // When the user is logged out the search page must still be able to
        // find chats that already exist in the local database.
        try {
            conversationUseCase.initSessionsIfNeeded(force = false)
        } catch (_: Exception) {
            // Local agent sessions are still available even if this fails.
        }
        val sessions = conversationUseCase
            .getAllSessions()
            .asSequence()
            .filter { session ->
                session.imObj.name.contains(query, ignoreCase = true) ||
                        session.id.contains(query, ignoreCase = true) ||
                        session.conversationState.messages.any { message ->
                            message is TextMessage &&
                                    message.metadata.data.contains(query, ignoreCase = true)
                        }
            }
            .distinctBy { it.id }
            .sortedByDescending {
                it.latestIMMessage?.timestamp?.time ?: it.createTime
            }
            .take(50)
            .toList()
        return if (sessions.isEmpty()) {
            emptyList()
        } else {
            listOf(SearchResult.SearchedSessions(sessions))
        }
    }

    private fun searchLocalCommands(keywords: String): List<SearchResult> {
        val commands = AppCommandRegistry.search(keywords)
        return if (commands.isEmpty()) {
            emptyList()
        } else {
            listOf(SearchResult.SearchedCommands(commands))
        }
    }

    private suspend fun handleSearchResult(
        keywords: String,
        combineSearchRes: CombineSearchRes,
        localResults: List<SearchResult>,
    ) {
        if (combineSearchRes.isEmpty && localResults.isEmpty()) {
            val searchSuccess =
                SearchPageUIState.SearchSuccess(
                    keywords = keywords,
                    tips = xcj.app.appsets.R.string.no_content,
                    subTips = null,
                    results = emptyList(),
                )
            searchPageUIState.value = searchSuccess
            return
        }

        val searchResults = mutableListOf<SearchResult>()
        // Local conversations are listed first so they are immediately visible.
        searchResults.addAll(localResults)
        val searchSuccess = SearchPageUIState.SearchSuccess(
            keywords = keywords,
            tips = null,
            subTips = null,
            results = searchResults
        )
        if (!combineSearchRes.applications.isNullOrEmpty()) {
            searchResults.add(SearchResult.SearchedApplications(combineSearchRes.applications))
        }

        if (!combineSearchRes.users.isNullOrEmpty()) {
            searchResults.add(SearchResult.SearchedUsers(combineSearchRes.users))
        }
        if (!combineSearchRes.groups.isNullOrEmpty()) {
            searchResults.add(SearchResult.SearchedGroups(combineSearchRes.groups))

        }
        if (!combineSearchRes.screens.isNullOrEmpty()) {
            searchResults.add(SearchResult.SearchedScreens(combineSearchRes.screens))
        }
        if (!combineSearchRes.goods.isNullOrEmpty()) {
            searchResults.add(SearchResult.SearchedGoods(combineSearchRes.goods))
        }
        searchPageUIState.value = searchSuccess
    }

    override fun onComposeDispose(by: String?) {

    }
}