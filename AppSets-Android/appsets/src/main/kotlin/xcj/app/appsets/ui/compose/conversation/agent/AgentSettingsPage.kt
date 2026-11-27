package xcj.app.appsets.ui.compose.conversation.agent

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xcj.app.appsets.im.GenerativeAISessions
import xcj.app.appsets.im.Session
import xcj.app.appsets.ui.compose.LocalUseCaseOfConversation
import xcj.app.appsets.ui.compose.custom_component.AnyImage
import xcj.app.appsets.ui.compose.custom_component.HideNavBar
import xcj.app.appsets.ui.compose.custom_component.HorizontalOverscrollBox2
import xcj.app.appsets.ui.compose.custom_component.VerticalOverscrollBox
import xcj.app.appsets.ui.compose.settings.SettingsGroup
import xcj.app.appsets.ui.compose.theme.ExtraLarge2
import xcj.app.compose_share.components.BackActionTopBar
import xcj.app.compose_share.components.DesignTextField
import xcj.app.compose_share.components.LiquidGlassDialog
import xcj.app.compose_share.components.StatusBarWithTopActionBarSpacer

/**
 * Avatar options offered for an agent. They are the logo set used by the model market.
 */
private val agentAvatarOptions = listOf(
    xcj.app.appsets.R.drawable.ai_model_logo_google_gemini,
    xcj.app.appsets.R.drawable.ai_model_logo_claude,
    xcj.app.appsets.R.drawable.ai_model_logo_openai,
    xcj.app.appsets.R.drawable.ai_model_logo_microsoft_copilot,
    xcj.app.appsets.R.drawable.ai_model_logo_deepseek,
    xcj.app.appsets.R.drawable.ai_model_logo_baidu_wenxin,
    xcj.app.appsets.R.drawable.ai_model_logo_doubao,
    xcj.app.appsets.R.drawable.ai_model_logo_alibaba_qwen,
    xcj.app.appsets.R.drawable.ai_model_logo_tencent_yuanbao,
)

/**
 * Full page holding every setting of one agent conversation.
 *
 * Follows the app's existing page conventions: immersive content under a floating
 * back bar, [SettingsGroup] sections, [DesignTextField] inputs with a bold label, and
 * the primary action in the top bar (like "Create group").
 */
@Composable
fun AgentSettingsPage(
    agentId: String?,
    onBackClick: () -> Unit,
    onViewDetail: (GenerativeAISessions.AIModelInfo) -> Unit,
    onDeleted: () -> Unit,
) {
    HideNavBar()
    val conversationUseCase = LocalUseCaseOfConversation.current
    val agentSettingsRevision = conversationUseCase.agentSettingsRevision.value
    val session = remember(agentId, agentSettingsRevision) {
        agentId?.let { conversationUseCase.findSessionById(it) }
    }
    val agentInfo = session?.imObj?.bio as? GenerativeAISessions.AIModelInfo

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopStart) {
        VerticalOverscrollBox(modifier = Modifier.widthIn(max = TextFieldDefaults.MinWidth * 2)) {
            if (session == null || agentInfo == null) {
                Column(modifier = Modifier.fillMaxSize()) {
                    StatusBarWithTopActionBarSpacer()
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = stringResource(xcj.app.appsets.R.string.not_found))
                    }
                }
                BackActionTopBar(
                    modifier = Modifier.align(Alignment.TopCenter),
                    backButtonText = stringResource(
                        xcj.app.appsets.R.string.agent_session_settings
                    ),
                    showScrim = true,
                    onBackClick = onBackClick
                )
            } else {
                AgentSettingsContent(
                    agentInfo = agentInfo,
                    session = session,
                    onSaved = {
                        conversationUseCase.saveAgentSettings(agentInfo)
                        onBackClick()
                    },
                    onDelete = {
                        conversationUseCase.deleteAgentSession(session)
                        onDeleted()
                    },
                    onClearMessages = {
                        conversationUseCase.clearSessionMessages(session)
                    },
                    onViewDetail = { onViewDetail(agentInfo) },
                    onBackClick = onBackClick
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BoxScope.AgentSettingsContent(
    agentInfo: GenerativeAISessions.AIModelInfo,
    session: Session,
    onSaved: () -> Unit,
    onDelete: () -> Unit,
    onClearMessages: () -> Unit,
    onViewDetail: () -> Unit,
    onBackClick: () -> Unit,
) {
    val key = agentInfo.bioId
    var name by remember(key) { mutableStateOf(agentInfo.bioName) }
    var description by remember(key) { mutableStateOf(agentInfo.description ?: "") }
    var avatarRes by remember(key) {
        mutableIntStateOf(agentInfo.bioUrl ?: agentAvatarOptions.first())
    }
    var instructions by remember(key) { mutableStateOf(agentInfo.systemPrompt) }
    var selectedModel by remember(key) { mutableStateOf(agentInfo.selectedModelName) }
    var agentConfig by remember(key) {
        mutableStateOf(agentInfo.agentConfig ?: GenerativeAISessions.AgentConfig())
    }
    var messageCount by remember(session.id) {
        mutableIntStateOf(session.conversationState.messages.size)
    }
    var showDeleteConfirm by remember(key) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        StatusBarWithTopActionBarSpacer()

        // Identity of the agent being configured, updated while editing.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AnyImage(
                modifier = Modifier
                    .size(64.dp)
                    .clip(ExtraLarge2)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline,
                        shape = ExtraLarge2
                    ),
                model = avatarRes
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = name.ifBlank { agentInfo.bioName },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = description.ifBlank {
                        stringResource(agentTypeTextRes(agentInfo.type))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        SettingsGroup(title = stringResource(xcj.app.appsets.R.string.agent_profile)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(xcj.app.appsets.R.string.agent_avatar),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall
                )
                // Boundary overscroll effect, matching the app's other horizontal lists.
                HorizontalOverscrollBox2(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        agentAvatarOptions.forEach { resId ->
                            val selected = avatarRes == resId
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .background(
                                        MaterialTheme.colorScheme.outline,
                                        CircleShape
                                    )
                                    .clip(CircleShape)
                                    .border(
                                        width = if (selected) 2.dp else 0.dp,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        },
                                        shape = CircleShape
                                    )
                                    .clickable { avatarRes = resId }
                                    .padding(4.dp)
                            ) {
                                AnyImage(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape),
                                    model = resId
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(xcj.app.appsets.R.string.name),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall
                )
                DesignTextField(
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    value = name,
                    onValueChange = { name = it },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    placeholder = {
                        Text(
                            text = stringResource(xcj.app.appsets.R.string.agent_name_hint),
                            fontSize = 12.sp
                        )
                    }
                )
            }
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(xcj.app.appsets.R.string.agent_description),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall
                )
                DesignTextField(
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4,
                    value = description,
                    onValueChange = { description = it },
                    placeholder = {
                        Text(
                            text = stringResource(xcj.app.appsets.R.string.agent_description_hint),
                            fontSize = 12.sp
                        )
                    }
                )
            }
        }

        AgentSettingsDivider()

        SettingsGroup(title = stringResource(xcj.app.appsets.R.string.agent_model)) {
            AgentActionRow(
                icon = xcj.app.compose_share.R.drawable.ic_info_24,
                title = stringResource(xcj.app.appsets.R.string.agent_type),
                value = stringResource(agentTypeTextRes(agentInfo.type)),
                onClick = {}
            )
            if (agentInfo.models.isEmpty()) {
                AgentActionRow(
                    icon = xcj.app.compose_share.R.drawable.ic_settings_24,
                    title = stringResource(xcj.app.appsets.R.string.agent_model),
                    value = stringResource(xcj.app.appsets.R.string.agent_model_default),
                    onClick = {}
                )
            } else {
                FlowRow(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedModel == null,
                        onClick = { selectedModel = null },
                        label = {
                            Text(stringResource(xcj.app.appsets.R.string.agent_model_default))
                        }
                    )
                    agentInfo.models.forEach { model ->
                        FilterChip(
                            selected = selectedModel == model.name,
                            onClick = { selectedModel = model.name },
                            label = { Text(model.name) }
                        )
                    }
                }
            }
        }

        AgentSettingsDivider()

        SettingsGroup(title = stringResource(xcj.app.appsets.R.string.agent_instructions)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DesignTextField(
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                    maxLines = 8,
                    value = instructions,
                    onValueChange = { instructions = it },
                    placeholder = {
                        Text(
                            text = stringResource(xcj.app.appsets.R.string.agent_instructions_hint),
                            fontSize = 12.sp
                        )
                    }
                )
            }
        }

        AgentSettingsDivider()

        AgentCapabilitySettings(
            config = agentConfig,
            onConfigChange = { agentConfig = it }
        )

        AgentSettingsDivider()

        SettingsGroup(title = stringResource(xcj.app.appsets.R.string.agent_conversation)) {
            AgentActionRow(
                icon = xcj.app.compose_share.R.drawable.ic_delete_24,
                title = stringResource(xcj.app.appsets.R.string.agent_clear_conversation),
                value = messageCount.toString(),
                enabled = messageCount > 0,
                onClick = {
                    onClearMessages()
                    messageCount = 0
                }
            )
            AgentActionRow(
                icon = xcj.app.compose_share.R.drawable.ic_info_24,
                title = stringResource(xcj.app.appsets.R.string.agent_view_detail),
                showChevron = true,
                onClick = onViewDetail
            )
            AgentActionRow(
                icon = xcj.app.compose_share.R.drawable.ic_delete_forever_24,
                title = stringResource(xcj.app.appsets.R.string.agent_delete),
                danger = true,
                onClick = { showDeleteConfirm = true }
            )
        }

        Spacer(Modifier.height(150.dp))
    }

    BackActionTopBar(
        modifier = Modifier.align(Alignment.TopCenter),
        backButtonText = stringResource(xcj.app.appsets.R.string.agent_session_settings),
        endButtonText = stringResource(xcj.app.appsets.R.string.save),
        showScrim = true,
        onBackClick = onBackClick,
        onEndButtonClick = {
            agentInfo.bioName = name.trim().ifEmpty { agentInfo.bioName }
            agentInfo.description = description.trim().takeIf { it.isNotEmpty() }
            agentInfo.bioUrl = avatarRes
            agentInfo.systemPrompt = instructions
            agentInfo.selectedModelName = selectedModel
            agentInfo.agentConfig = agentConfig
            onSaved()
        }
    )

    LiquidGlassDialog(
        visible = showDeleteConfirm,
        onDismissRequest = { showDeleteConfirm = false }
    ) {
        Text(
            text = stringResource(xcj.app.appsets.R.string.agent_delete),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(xcj.app.appsets.R.string.agent_delete_confirm),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { showDeleteConfirm = false }) {
                Text(text = stringResource(xcj.app.appsets.R.string.cancel))
            }
            TextButton(
                onClick = {
                    showDeleteConfirm = false
                    onDelete()
                }
            ) {
                Text(
                    text = stringResource(xcj.app.appsets.R.string.delete),
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun AgentSettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}

/**
 * Settings row matching [xcj.app.appsets.ui.compose.settings.SettingsClickableItem], with
 * support for a trailing value, a chevron and a destructive style.
 */
@Composable
private fun AgentActionRow(
    icon: Int,
    title: String,
    value: String? = null,
    showChevron: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val contentColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        danger -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            painter = painterResource(id = icon),
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = if (enabled) {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
            modifier = Modifier.weight(1f)
        )
        if (value != null) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (showChevron) {
            Icon(
                painter = painterResource(
                    xcj.app.compose_share.R.drawable.ic_round_chevron_right_24
                ),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}

private fun agentTypeTextRes(type: Int): Int {
    return when (type) {
        GenerativeAISessions.TYPE_ON_DEVICE -> xcj.app.appsets.R.string.agent_type_on_device
        GenerativeAISessions.TYPE_MIX -> xcj.app.appsets.R.string.agent_type_mixed
        else -> xcj.app.appsets.R.string.agent_type_online
    }
}
