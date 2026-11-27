package xcj.app.appsets.ui.compose.conversation.agent

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import xcj.app.appsets.im.GenerativeAISessions
import xcj.app.appsets.ui.compose.settings.SettingsGroup
import xcj.app.appsets.ui.compose.settings.SwitchSettingsItem
import xcj.app.compose_share.components.DesignTextField
import xcj.app.compose_share.components.LiquidGlassDialog
import java.util.UUID

/**
 * Industry-standard agent capabilities that are not part of the identity/model
 * sections: MCP servers, reusable skills, sub-agent delegation, device control
 * permissions and the runtime/autonomy policy.
 *
 * The configuration is persisted with [GenerativeAISessions.AIModelInfo.agentConfig]
 * and can be consumed by the agent runtime as those integrations are enabled.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgentCapabilitySettings(
    config: GenerativeAISessions.AgentConfig,
    onConfigChange: (GenerativeAISessions.AgentConfig) -> Unit,
) {
    var showAddMcpDialog by remember { mutableStateOf(false) }

    SettingsGroup(title = stringResource(xcj.app.appsets.R.string.agent_mcp_services)) {
        CapabilityHint(stringResource(xcj.app.appsets.R.string.agent_mcp_hint))
        SwitchSettingsItem(
            icon = xcj.app.compose_share.R.drawable.ic_cloud_24,
            title = xcj.app.appsets.R.string.agent_enable_mcp,
            checked = config.mcpEnabled,
            onCheckedChange = { onConfigChange(config.copy(mcpEnabled = it)) }
        )
        if (config.mcpEnabled) {
            if (config.mcpServers.isEmpty()) {
                Text(
                    text = stringResource(xcj.app.appsets.R.string.agent_mcp_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                )
            }
            config.mcpServers.forEachIndexed { index, server ->
                McpServerRow(
                    server = server,
                    onEnabledChange = { enabled ->
                        val updated = config.mcpServers.toMutableList()
                        updated[index] = server.copy(enabled = enabled)
                        onConfigChange(config.copy(mcpServers = updated))
                    },
                    onDelete = {
                        val updated = config.mcpServers.toMutableList()
                        updated.removeAt(index)
                        onConfigChange(config.copy(mcpServers = updated))
                    }
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAddMcpDialog = true }
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    painter = painterResource(xcj.app.compose_share.R.drawable.ic_round_add_24),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(xcj.app.appsets.R.string.agent_add_mcp_server),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }

    CapabilityDivider()

    SettingsGroup(title = stringResource(xcj.app.appsets.R.string.agent_skills)) {
        CapabilityHint(stringResource(xcj.app.appsets.R.string.agent_skills_hint))
        config.skills.forEachIndexed { index, skill ->
            SwitchSettingsItem(
                icon = skillIconRes(skill.id),
                title = skillTitleRes(skill.id),
                checked = skill.enabled,
                onCheckedChange = { enabled ->
                    val updated = config.skills.toMutableList()
                    updated[index] = skill.copy(enabled = enabled)
                    onConfigChange(config.copy(skills = updated))
                }
            )
        }
    }

    CapabilityDivider()

    SettingsGroup(title = stringResource(xcj.app.appsets.R.string.agent_sub_agents)) {
        CapabilityHint(stringResource(xcj.app.appsets.R.string.agent_sub_agents_hint))
        config.subAgents.forEachIndexed { index, subAgent ->
            SwitchSettingsItem(
                icon = xcj.app.compose_share.R.drawable.ic_bubble_chart_24,
                title = subAgentTitleRes(subAgent.id),
                checked = subAgent.enabled,
                onCheckedChange = { enabled ->
                    val updated = config.subAgents.toMutableList()
                    updated[index] = subAgent.copy(enabled = enabled)
                    onConfigChange(config.copy(subAgents = updated))
                }
            )
        }
    }

    CapabilityDivider()

    SettingsGroup(title = stringResource(xcj.app.appsets.R.string.agent_device_control)) {
        CapabilityHint(stringResource(xcj.app.appsets.R.string.agent_device_control_hint))
        val device = config.deviceControl
        SwitchSettingsItem(
            icon = xcj.app.compose_share.R.drawable.ic_open_in_full_24px,
            title = xcj.app.appsets.R.string.agent_device_screen,
            checked = device.screenControl,
            onCheckedChange = {
                onConfigChange(
                    config.copy(deviceControl = device.copy(screenControl = it))
                )
            }
        )
        SwitchSettingsItem(
            icon = xcj.app.compose_share.R.drawable.ic_settings_24,
            title = xcj.app.appsets.R.string.agent_device_apps,
            checked = device.appControl,
            onCheckedChange = {
                onConfigChange(config.copy(deviceControl = device.copy(appControl = it)))
            }
        )
        SwitchSettingsItem(
            icon = xcj.app.compose_share.R.drawable.ic_notifications_none_24,
            title = xcj.app.appsets.R.string.agent_device_notifications,
            checked = device.notificationAccess,
            onCheckedChange = {
                onConfigChange(
                    config.copy(deviceControl = device.copy(notificationAccess = it))
                )
            }
        )
        SwitchSettingsItem(
            icon = xcj.app.compose_share.R.drawable.ic_notes_24,
            title = xcj.app.appsets.R.string.agent_device_clipboard,
            checked = device.clipboardAccess,
            onCheckedChange = {
                onConfigChange(
                    config.copy(deviceControl = device.copy(clipboardAccess = it))
                )
            }
        )
        SwitchSettingsItem(
            icon = xcj.app.compose_share.R.drawable.ic_folder_24,
            title = xcj.app.appsets.R.string.agent_device_files,
            checked = device.fileAccess,
            onCheckedChange = {
                onConfigChange(config.copy(deviceControl = device.copy(fileAccess = it)))
            }
        )
        SwitchSettingsItem(
            icon = xcj.app.compose_share.R.drawable.ic_camera_alt_24,
            title = xcj.app.appsets.R.string.agent_device_camera,
            checked = device.cameraAccess,
            onCheckedChange = {
                onConfigChange(config.copy(deviceControl = device.copy(cameraAccess = it)))
            }
        )
        SwitchSettingsItem(
            icon = xcj.app.compose_share.R.drawable.ic_outline_keyboard_voice_24,
            title = xcj.app.appsets.R.string.agent_device_microphone,
            checked = device.microphoneAccess,
            onCheckedChange = {
                onConfigChange(
                    config.copy(deviceControl = device.copy(microphoneAccess = it))
                )
            }
        )
        SwitchSettingsItem(
            icon = xcj.app.compose_share.R.drawable.ic_location_on_24,
            title = xcj.app.appsets.R.string.agent_device_location,
            checked = device.locationAccess,
            onCheckedChange = {
                onConfigChange(config.copy(deviceControl = device.copy(locationAccess = it)))
            }
        )
        SwitchSettingsItem(
            icon = xcj.app.compose_share.R.drawable.ic_round_swap_calls_24,
            title = xcj.app.appsets.R.string.agent_device_phone_sms,
            checked = device.phoneAndSmsAccess,
            onCheckedChange = {
                onConfigChange(
                    config.copy(deviceControl = device.copy(phoneAndSmsAccess = it))
                )
            }
        )
        Text(
            text = stringResource(xcj.app.appsets.R.string.agent_approval_mode),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
        )
        FlowRow(
            modifier = Modifier.padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                GenerativeAISessions.AgentConfig.APPROVAL_MODE_ASK to
                        xcj.app.appsets.R.string.agent_approval_ask,
                GenerativeAISessions.AgentConfig.APPROVAL_MODE_DANGEROUS to
                        xcj.app.appsets.R.string.agent_approval_dangerous,
                GenerativeAISessions.AgentConfig.APPROVAL_MODE_AUTO to
                        xcj.app.appsets.R.string.agent_approval_auto,
            ).forEach { (mode, titleRes) ->
                FilterChip(
                    selected = device.approvalMode == mode,
                    onClick = {
                        onConfigChange(
                            config.copy(deviceControl = device.copy(approvalMode = mode))
                        )
                    },
                    shape = CircleShape,
                    label = { Text(stringResource(titleRes)) }
                )
            }
        }
    }

    CapabilityDivider()

    SettingsGroup(title = stringResource(xcj.app.appsets.R.string.agent_runtime)) {
        Text(
            text = stringResource(xcj.app.appsets.R.string.agent_autonomy),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
        )
        FlowRow(
            modifier = Modifier.padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                GenerativeAISessions.AUTONOMY_STRICT to
                        xcj.app.appsets.R.string.agent_autonomy_strict,
                GenerativeAISessions.AUTONOMY_BALANCED to
                        xcj.app.appsets.R.string.agent_autonomy_balanced,
                GenerativeAISessions.AUTONOMY_AUTONOMOUS to
                        xcj.app.appsets.R.string.agent_autonomy_autonomous,
            ).forEach { (level, titleRes) ->
                FilterChip(
                    selected = config.autonomyLevel == level,
                    onClick = { onConfigChange(config.copy(autonomyLevel = level)) },
                    shape = CircleShape,
                    label = { Text(stringResource(titleRes)) }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(xcj.app.appsets.R.string.agent_max_steps),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = config.maxSteps.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Slider(
            modifier = Modifier.padding(horizontal = 24.dp),
            value = config.maxSteps.toFloat().coerceIn(1f, 24f),
            onValueChange = {
                onConfigChange(config.copy(maxSteps = it.toInt().coerceIn(1, 24)))
            },
            valueRange = 1f..24f,
            steps = 22
        )

        SwitchSettingsItem(
            icon = xcj.app.compose_share.R.drawable.ic_outline_lightbulb_24,
            title = xcj.app.appsets.R.string.agent_memory,
            subtitle = xcj.app.appsets.R.string.agent_memory_hint,
            checked = config.memoryEnabled,
            onCheckedChange = { onConfigChange(config.copy(memoryEnabled = it)) }
        )
        SwitchSettingsItem(
            icon = xcj.app.compose_share.R.drawable.ic_bookmarks_24,
            title = xcj.app.appsets.R.string.agent_knowledge,
            subtitle = xcj.app.appsets.R.string.agent_knowledge_hint,
            checked = config.knowledgeEnabled,
            onCheckedChange = { onConfigChange(config.copy(knowledgeEnabled = it)) }
        )
        SwitchSettingsItem(
            icon = xcj.app.compose_share.R.drawable.ic_outline_privacy_tip_24,
            title = xcj.app.appsets.R.string.agent_require_confirmation,
            subtitle = xcj.app.appsets.R.string.agent_require_confirmation_hint,
            checked = config.requireConfirmation,
            onCheckedChange = { onConfigChange(config.copy(requireConfirmation = it)) }
        )
    }

    if (showAddMcpDialog) {
        AddMcpServerDialog(
            onDismiss = { showAddMcpDialog = false },
            onAdd = { name, endpoint ->
                onConfigChange(
                    config.copy(
                        mcpServers = config.mcpServers + GenerativeAISessions.McpServerConfig(
                            id = UUID.randomUUID().toString(),
                            name = name,
                            endpoint = endpoint,
                        )
                    )
                )
                showAddMcpDialog = false
            }
        )
    }
}

@Composable
private fun CapabilityHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
    )
}

@Composable
private fun CapabilityDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}

@Composable
private fun McpServerRow(
    server: GenerativeAISessions.McpServerConfig,
    onEnabledChange: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            painter = painterResource(xcj.app.compose_share.R.drawable.ic_cloud_24),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = server.name,
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = server.endpoint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = server.enabled,
            onCheckedChange = onEnabledChange
        )
        IconButton(onClick = onDelete) {
            Icon(
                painter = painterResource(xcj.app.compose_share.R.drawable.ic_delete_24),
                contentDescription = stringResource(xcj.app.appsets.R.string.delete),
                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun AddMcpServerDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var endpoint by remember { mutableStateOf("") }
    LiquidGlassDialog(
        visible = true,
        onDismissRequest = onDismiss,
        maxWidth = 480.dp
    ) {
        Text(
            text = stringResource(xcj.app.appsets.R.string.agent_add_mcp_server),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(16.dp))
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DesignTextField(
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                value = name,
                onValueChange = { name = it },
                placeholder = {
                    Text(stringResource(xcj.app.appsets.R.string.agent_mcp_name_hint))
                }
            )
            DesignTextField(
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                value = endpoint,
                onValueChange = { endpoint = it },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                placeholder = {
                    Text(stringResource(xcj.app.appsets.R.string.agent_mcp_endpoint_hint))
                }
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onDismiss) {
                Text(stringResource(xcj.app.appsets.R.string.cancel))
            }
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(
                enabled = name.isNotBlank() && endpoint.isNotBlank(),
                onClick = { onAdd(name.trim(), endpoint.trim()) }
            ) {
                Text(stringResource(xcj.app.appsets.R.string.add))
            }
        }
    }
}

private fun skillTitleRes(id: String): Int = when (id) {
    "web_search" -> xcj.app.appsets.R.string.agent_skill_web_search
    "code_execution" -> xcj.app.appsets.R.string.agent_skill_code_execution
    "file_analysis" -> xcj.app.appsets.R.string.agent_skill_file_analysis
    "image_understanding" -> xcj.app.appsets.R.string.agent_skill_image_understanding
    "speech_transcription" -> xcj.app.appsets.R.string.agent_skill_speech
    "browser_control" -> xcj.app.appsets.R.string.agent_skill_browser
    else -> xcj.app.appsets.R.string.agent_skill_web_search
}

private fun skillIconRes(id: String): Int = when (id) {
    "web_search" -> xcj.app.compose_share.R.drawable.ic_round_search_24
    "code_execution" -> xcj.app.compose_share.R.drawable.ic_architecture_24
    "file_analysis" -> xcj.app.compose_share.R.drawable.ic_insert_drive_file_24
    "image_understanding" -> xcj.app.compose_share.R.drawable.ic_photo_24
    "speech_transcription" -> xcj.app.compose_share.R.drawable.ic_outline_keyboard_voice_24
    "browser_control" -> xcj.app.compose_share.R.drawable.ic_language_24
    else -> xcj.app.compose_share.R.drawable.ic_stars_2_24
}

private fun subAgentTitleRes(id: String): Int = when (id) {
    "researcher" -> xcj.app.appsets.R.string.agent_sub_agent_researcher
    "coder" -> xcj.app.appsets.R.string.agent_sub_agent_coder
    "planner" -> xcj.app.appsets.R.string.agent_sub_agent_planner
    "device_operator" -> xcj.app.appsets.R.string.agent_sub_agent_device
    else -> xcj.app.appsets.R.string.agent_sub_agents
}
