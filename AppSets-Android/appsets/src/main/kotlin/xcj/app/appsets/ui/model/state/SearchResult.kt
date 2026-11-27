package xcj.app.appsets.ui.model.state

import xcj.app.appsets.server.model.Application
import xcj.app.appsets.server.model.GoodsInfo
import xcj.app.appsets.server.model.GroupInfo
import xcj.app.appsets.server.model.ScreenInfo
import xcj.app.appsets.server.model.UserInfo
import xcj.app.appsets.cli.AppCommand
import xcj.app.appsets.im.Session

sealed interface SearchResult {

    val count: Int

    data class SearchedUsers(
        val users: List<UserInfo>,
    ) : SearchResult {
        override val count: Int
            get() = users.size
    }

    data class SearchedGroups(
        val groups: List<GroupInfo>,
    ) : SearchResult {
        override val count: Int
            get() = groups.size
    }

    data class SearchedScreens(
        val screens: List<ScreenInfo>,
    ) : SearchResult {
        override val count: Int
            get() = screens.size
    }

    data class SearchedApplications(
        val applications: List<Application>,
    ) : SearchResult {
        override val count: Int
            get() = applications.size
    }

    data class SearchedGoods(
        val goodsList: List<GoodsInfo>,
    ) : SearchResult {
        override val count: Int
            get() = goodsList.size
    }

    /**
     * Local conversations (AI agents, users, groups and system chats) searched on
     * this device. They are shown together with remote search results.
     */
    data class SearchedSessions(
        val sessions: List<Session>,
    ) : SearchResult {
        override val count: Int
            get() = sessions.size
    }

    /** Local pages/features that can be opened directly from the search page. */
    data class SearchedCommands(
        val commands: List<AppCommand>,
    ) : SearchResult {
        override val count: Int
            get() = commands.size
    }
}