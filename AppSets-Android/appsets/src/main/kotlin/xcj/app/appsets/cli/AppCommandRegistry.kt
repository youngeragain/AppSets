package xcj.app.appsets.cli

import xcj.app.appsets.ui.compose.PageRouteNames

/**
 * Local App pages that can be opened from search and from the CLI.
 *
 * Keep the command id stable: it is the CLI token and the persisted search key.
 */
data class AppCommand(
    val id: String,
    val titleRes: Int,
    val iconRes: Int,
    val route: String,
    val keywords: List<String> = emptyList(),
)

object AppCommandRegistry {

    val pages: List<AppCommand> = listOf(
        AppCommand(
            id = "conversation",
            titleRes = xcj.app.appsets.R.string.conversation,
            iconRes = xcj.app.compose_share.R.drawable.ic_bubble_chart_24,
            route = PageRouteNames.ConversationOverviewPage,
            keywords = listOf("chat", "message", "session", "会话", "聊天", "消息")
        ),
        AppCommand(
            id = "apps",
            titleRes = xcj.app.appsets.R.string.application,
            iconRes = xcj.app.compose_share.R.drawable.ic_outline_shopping_bag_24,
            route = PageRouteNames.AppsCenterPage,
            keywords = listOf("app", "center", "应用", "应用中心")
        ),
        AppCommand(
            id = "outside",
            titleRes = xcj.app.appsets.R.string.out_side,
            iconRes = xcj.app.compose_share.R.drawable.ic_explore_24,
            route = PageRouteNames.OutSidePage,
            keywords = listOf("discover", "explore", "发现", "广场")
        ),
        AppCommand(
            id = "settings",
            titleRes = xcj.app.appsets.R.string.settings,
            iconRes = xcj.app.compose_share.R.drawable.ic_settings_24,
            route = PageRouteNames.SettingsPage,
            keywords = listOf("preference", "设置", "首选项")
        ),
        AppCommand(
            id = "agents",
            titleRes = xcj.app.appsets.R.string.add_ai_agent,
            iconRes = xcj.app.compose_share.R.drawable.ic_stars_2_24,
            route = PageRouteNames.ConversationAIGCMarketPage,
            keywords = listOf("agent", "ai", "model", "智能体", "模型")
        ),
        AppCommand(
            id = "group",
            titleRes = xcj.app.appsets.R.string.create_group,
            iconRes = xcj.app.compose_share.R.drawable.ic_round_add_24,
            route = PageRouteNames.CreateGroupPage,
            keywords = listOf("create", "group", "群组", "创建群组")
        ),
        AppCommand(
            id = "tools",
            titleRes = xcj.app.appsets.R.string.tools,
            iconRes = xcj.app.compose_share.R.drawable.ic_architecture_24,
            route = PageRouteNames.ToolsStartPage,
            keywords = listOf("tool", "工具")
        ),
        AppCommand(
            id = "logs",
            titleRes = xcj.app.appsets.R.string.logs,
            iconRes = xcj.app.compose_share.R.drawable.ic_bug_report_24,
            route = PageRouteNames.LogPage,
            keywords = listOf("log", "debug", "日志", "调试")
        )
    )

    fun search(query: String): List<AppCommand> {
        val keyword = query.trim()
        if (keyword.isEmpty()) {
            return emptyList()
        }
        return pages.filter { command ->
            command.id.contains(keyword, ignoreCase = true) ||
                    command.keywords.any { it.contains(keyword, ignoreCase = true) }
        }
    }

    fun find(token: String): AppCommand? {
        val key = token.trim()
        return pages.firstOrNull {
            it.id.equals(key, ignoreCase = true) ||
                    it.keywords.any { keyword -> keyword.equals(key, ignoreCase = true) }
        }
    }

    fun byRoute(route: String): AppCommand? {
        return pages.firstOrNull { it.route == route }
    }
}
