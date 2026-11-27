package xcj.app.appsets.ui.compose.cli

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xcj.app.appsets.R
import xcj.app.appsets.cli.AppCommandRegistry
import xcj.app.appsets.ui.compose.custom_component.HideNavBar
import xcj.app.compose_share.components.BackActionTopBar
import xcj.app.compose_share.components.DesignTextField
import xcj.app.compose_share.components.StatusBarWithTopActionBarSpacer
import java.util.UUID

private data class CliLine(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isError: Boolean = false,
    val isCommand: Boolean = false,
)

private const val HELP_TEXT = """Available commands:
  help                 Show this help
  pages                List page shortcuts
  open <page>          Open a page
  tab <page>           Switch bottom navigation tab
  search <keywords>    Search local sessions and online content
  back                 Close CLI
  clear                Clear output"""

@Composable
fun CliPage(
    onBackClick: () -> Unit,
    onNavigate: (String) -> Unit,
    onSwitchTab: (String) -> Unit,
    onSearch: (String) -> Unit,
) {
    HideNavBar()
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val lines = remember { mutableStateListOf<CliLine>() }
    var input by remember { mutableStateOf("") }

    fun add(text: String, isError: Boolean = false, isCommand: Boolean = false) {
        lines.add(CliLine(text = text, isError = isError, isCommand = isCommand))
    }

    fun addWelcome() {
        add("AppSets CLI")
        add("Type \"help\" to list commands.")
    }

    fun printPages() {
        add("Page shortcuts:")
        AppCommandRegistry.pages.forEach { command ->
            add("  ${command.id.padEnd(16)} ${context.getString(command.titleRes)}")
        }
    }

    fun execute(rawInput: String) {
        val commandText = rawInput.trim()
        if (commandText.isEmpty()) {
            return
        }
        add("> $commandText", isCommand = true)
        val parts = commandText.split(Regex("\\s+"), limit = 2)
        val command = parts[0].lowercase()
        val argument = parts.getOrNull(1)?.trim().orEmpty()
        when (command) {
            "help" -> add(HELP_TEXT)
            "pages" -> printPages()
            "open" -> {
                if (argument.isEmpty()) {
                    add("Usage: open <page>. Try \"pages\".", isError = true)
                } else {
                    val page = AppCommandRegistry.find(argument)
                    if (page == null) {
                        add("Unknown page: $argument. Try \"pages\".", isError = true)
                    } else {
                        add("Opening ${context.getString(page.titleRes)}")
                        onNavigate(page.route)
                    }
                }
            }

            "tab" -> {
                val page = argument.takeIf { it.isNotEmpty() }?.let {
                    AppCommandRegistry.find(it)
                }
                if (page == null) {
                    add("Usage: tab conversation|apps|outside", isError = true)
                } else {
                    add("Switching to ${context.getString(page.titleRes)}")
                    onSwitchTab(page.route)
                }
            }

            "search" -> {
                if (argument.isEmpty()) {
                    add("Usage: search <keywords>", isError = true)
                } else {
                    add("Searching $argument")
                    onSearch(argument)
                }
            }

            "back" -> onBackClick()
            "clear" -> {
                lines.clear()
                addWelcome()
            }

            else -> add("Unknown command: $command. Type \"help\".", isError = true)
        }
    }

    LaunchedEffect(Unit) {
        if (lines.isEmpty()) {
            addWelcome()
            add(HELP_TEXT)
        }
    }
    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) {
            listState.animateScrollToItem(lines.lastIndex)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            StatusBarWithTopActionBarSpacer()
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                state = listState,
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = 12.dp
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(lines, key = { it.id }) { line ->
                    Text(
                        text = line.text,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = when {
                            line.isError -> MaterialTheme.colorScheme.error
                            line.isCommand -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DesignTextField(
                    modifier = Modifier.weight(1f),
                    value = input,
                    onValueChange = { input = it },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.cli_hint),
                            fontSize = 12.sp
                        )
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            execute(input)
                            input = ""
                        }
                    ),
                    trailingIcon = {
                        Icon(
                            modifier = Modifier
                                .clickable {
                                    execute(input)
                                    input = ""
                                }
                                .padding(8.dp)
                                .size(20.dp),
                            painter = painterResource(
                                xcj.app.compose_share.R.drawable.ic_send_24
                            ),
                            contentDescription = stringResource(R.string.cli)
                        )
                    }
                )
            }
        }
        BackActionTopBar(
            backButtonText = stringResource(R.string.cli),
            onBackClick = onBackClick
        )
    }
}
