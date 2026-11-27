package xcj.app.appsets.im

import android.os.Parcelable
import kotlinx.coroutines.delay
import kotlinx.parcelize.Parcelize
import xcj.app.appsets.account.LocalAccountManager
import xcj.app.appsets.db.room.repository.FlatImMessageRepository
import xcj.app.appsets.im.message.IMMessage
import xcj.app.appsets.im.message.StringMessageMetadata
import xcj.app.appsets.im.message.TextMessage
import java.util.Date
import java.util.UUID

/**
 * Agent catalog and in-memory agent conversations.
 *
 * An "Agent" is a configured assistant: a name, avatar, description, model list and
 * the instructions it should follow. The conversation itself is a normal [Session], so
 * message handling, unread state and attachments keep working for agents too.
 *
 * Agent ids are stable (`agent:<key>`) so adding the same agent twice reuses the
 * existing conversation (and its settings) instead of creating a duplicate.
 */
object GenerativeAISessions {

    @Parcelize
    data class AIModel(val name: String) : Parcelable

    @Parcelize
    data class AgentToggle(
        var id: String,
        var enabled: Boolean = false,
    ) : Parcelable

    @Parcelize
    data class McpServerConfig(
        var id: String,
        var name: String,
        var endpoint: String,
        var enabled: Boolean = true,
    ) : Parcelable

    @Parcelize
    data class DeviceControlConfig(
        var screenControl: Boolean = false,
        var appControl: Boolean = false,
        var notificationAccess: Boolean = false,
        var clipboardAccess: Boolean = false,
        var fileAccess: Boolean = false,
        var cameraAccess: Boolean = false,
        var microphoneAccess: Boolean = false,
        var locationAccess: Boolean = false,
        var phoneAndSmsAccess: Boolean = false,
        var approvalMode: String = AgentConfig.APPROVAL_MODE_ASK,
    ) : Parcelable

    @Parcelize
    data class AgentConfig(
        var mcpEnabled: Boolean = false,
        var mcpServers: List<McpServerConfig> = emptyList(),
        var skills: List<AgentToggle> = defaultSkills(),
        var subAgents: List<AgentToggle> = defaultSubAgents(),
        var deviceControl: DeviceControlConfig = DeviceControlConfig(),
        var autonomyLevel: String = AUTONOMY_BALANCED,
        var maxSteps: Int = DEFAULT_MAX_STEPS,
        var memoryEnabled: Boolean = true,
        var knowledgeEnabled: Boolean = false,
        var requireConfirmation: Boolean = true,
    ) : Parcelable {
        companion object {
            const val APPROVAL_MODE_ASK = "ask"
            const val APPROVAL_MODE_DANGEROUS = "dangerous"
            const val APPROVAL_MODE_AUTO = "auto"

            const val DEFAULT_MAX_STEPS = 8

            fun defaultSkills(): List<AgentToggle> = listOf(
                AgentToggle("web_search", true),
                AgentToggle("code_execution", false),
                AgentToggle("file_analysis", true),
                AgentToggle("image_understanding", true),
                AgentToggle("speech_transcription", false),
                AgentToggle("browser_control", false),
            )

            fun defaultSubAgents(): List<AgentToggle> = listOf(
                AgentToggle("researcher", true),
                AgentToggle("coder", false),
                AgentToggle("planner", true),
                AgentToggle("device_operator", false),
            )
        }
    }

    @Parcelize
    data class AIModelInfo(
        var description: String?,
        var models: List<AIModel>,
        val type: Int,
        override val bioId: String,
        override var bioName: String,
        override var bioUrl: Int?,
        /** Instructions applied to this agent's prompts. */
        var systemPrompt: String = "",
        /** Model selected in the agent settings; null means "provider default". */
        var selectedModelName: String? = null,
        /** Industry-standard agent runtime configuration. */
        var agentConfig: AgentConfig? = null,
    ) : Bio

    const val TYPE_ONLINE = 0
    const val TYPE_ON_DEVICE = 1
    const val TYPE_MIX = 2

    const val AUTONOMY_STRICT = "strict"
    const val AUTONOMY_BALANCED = "balanced"
    const val AUTONOMY_AUTONOMOUS = "autonomous"

    private const val AGENT_ID_PREFIX = "agent:"

    suspend fun handleSessionNewMessage(session: Session, userPrompt: Any) {
        if (userPrompt is TextMessage) {
            session.conversationState.addMessage(userPrompt)
            persistAgentMessage(userPrompt)
            delay(200)
            val imMessage = createResponseTemplateMessage(session, userPrompt)
            session.conversationState.addMessage(imMessage)
            persistAgentMessage(imMessage)
        }
    }

    /**
     * Agent conversations are ordinary messages marked with
     * [IMMessage.TYPE_AGENT], so they survive a restart together with the profile.
     */
    private suspend fun persistAgentMessage(message: IMMessage<*>) {
        runCatching {
            FlatImMessageRepository.getInstance().saveImMessage(message)
        }
    }

    fun createResponseTemplateMessage(session: Session, userPrompt: TextMessage): IMMessage<*> {
        val messageFromInfo = MessageFromInfo(
            session.imObj.id,
            session.imObj.name,
            null
        ).apply {
            bioUrl = session.imObj.bio.bioUrl
        }
        // Keep the agent as the conversation target in both directions so the
        // persisted thread can be queried by agent id.
        val messageToInfo = MessageToInfo.fromImObj(session.imObj).apply {
            bioUrl = session.imObj.bio.bioUrl
        }
        return TextMessage(
            id = UUID.randomUUID().toString(),
            timestamp = Date(),
            fromInfo = messageFromInfo,
            toInfo = messageToInfo,
            messageGroupTag = null,
            metadata = StringMessageMetadata.fromString("\uD83D\uDC31, Sorry, temporarily unavailable!"),
        )
    }


    fun createStartMessage(bio: Bio): IMMessage<*> {
        val toUserInfo = LocalAccountManager.userInfo
        val toIMObj = IMObj.fromBio(toUserInfo)
        val messageToInfo = MessageToInfo.fromImObj(toIMObj).apply {
            bioUrl = bio.bioUrl
        }
        val messageFromInfo = MessageFromInfo(bio.bioId, bio.bioName, null).apply {
            bioUrl = bio.bioUrl
        }
        return TextMessage(
            id = UUID.randomUUID().toString(),
            timestamp = Date(),
            fromInfo = messageFromInfo,
            toInfo = messageToInfo,
            messageGroupTag = null,
            metadata = StringMessageMetadata.fromString("Ask me anything!")
        )
    }

    /**
     * Builds one agent session with a stable id.
     */
    private fun agentSession(
        key: String,
        name: String,
        iconRes: Int,
        description: String,
        models: List<AIModel> = emptyList(),
        type: Int = TYPE_ONLINE,
    ): Session {
        val bio = AIModelInfo(
            description = description,
            models = models,
            type = type,
            bioId = "$AGENT_ID_PREFIX$key",
            bioName = name,
            bioUrl = iconRes
        )
        return Session(
            imObj = IMObj.fromBio(bio),
            conversationState = ConversationState()
        )
    }

    val onlineSessions: List<Session>
        get() = listOf(
            geminiSession,
            claudeSession,
            openAiChatGPTSession,
            microsoftCopilotSession,
            deepSeekSession,
            wenxinyiyanSession,
            doubaoSession,
            qwenSession,
            yuanbaoSession,
        )

    val geminiSession: Session
        get() = agentSession(
            key = "gemini",
            name = "Gemini",
            iconRes = xcj.app.appsets.R.drawable.ai_model_logo_google_gemini,
            description = "Gemini is Google's AI Model"
        )

    val claudeSession: Session
        get() = agentSession(
            key = "claude",
            name = "Claude",
            iconRes = xcj.app.appsets.R.drawable.ai_model_logo_claude,
            description = "Claude is Anthropic's AI Model"
        )

    val openAiChatGPTSession: Session
        get() = agentSession(
            key = "openai-chatgpt",
            name = "OpenAI ChatGPT",
            iconRes = xcj.app.appsets.R.drawable.ai_model_logo_openai,
            description = "OpenAI ChatGPT is OpenAI's AI Model"
        )

    val microsoftCopilotSession: Session
        get() = agentSession(
            key = "microsoft-copilot",
            name = "Microsoft Copilot",
            iconRes = xcj.app.appsets.R.drawable.ai_model_logo_microsoft_copilot,
            description = "Microsoft Copilot is Microsoft's AI Model"
        )

    val deepSeekSession: Session
        get() = agentSession(
            key = "deepseek",
            name = "DeepSeek",
            iconRes = xcj.app.appsets.R.drawable.ai_model_logo_deepseek,
            description = "DeepSeek is 深度求索's AI Model"
        )

    val wenxinyiyanSession: Session
        get() = agentSession(
            key = "wenxin",
            name = "文心一言",
            iconRes = xcj.app.appsets.R.drawable.ai_model_logo_baidu_wenxin,
            description = "文心一言 is Baidu's AI Model"
        )

    val doubaoSession: Session
        get() = agentSession(
            key = "doubao",
            name = "豆包",
            iconRes = xcj.app.appsets.R.drawable.ai_model_logo_doubao,
            description = "豆包 is ByteDance's AI Model"
        )

    val qwenSession: Session
        get() = agentSession(
            key = "qwen",
            name = "千问",
            iconRes = xcj.app.appsets.R.drawable.ai_model_logo_alibaba_qwen,
            description = "千问 is Alibaba's AI Model"
        )

    val yuanbaoSession: Session
        get() = agentSession(
            key = "yuanbao",
            name = "元宝",
            iconRes = xcj.app.appsets.R.drawable.ai_model_logo_tencent_yuanbao,
            description = "元宝 is Tencent's AI Model"
        )

    val onDeviceSessions: List<Session>
        get() = listOf(
            geminiNanoSession,
            gemmaSession,
            mistralSession,
            phi_2Session,
            tinyLlamaSession,
            zephyrSession
        )

    val geminiNanoSession: Session
        get() = agentSession(
            key = "gemini-nano",
            name = "Gemini Nano",
            iconRes = xcj.app.appsets.R.drawable.ai_model_logo_google_gemini,
            description = "Gemini Nano is On-device AI Model",
            type = TYPE_ON_DEVICE
        )

    val gemmaSession: Session
        get() = agentSession(
            key = "gemma",
            name = "Gemma",
            iconRes = xcj.app.appsets.R.drawable.ai_model_logo_google_gemini,
            description = "Gemma is On-device AI Model",
            models = listOf(AIModel("Gemma 2B"), AIModel("Gemma 7B")),
            type = TYPE_ON_DEVICE
        )

    val mistralSession: Session
        get() = agentSession(
            key = "mistral",
            name = "Mistral",
            iconRes = xcj.app.appsets.R.drawable.ai_model_logo_google_gemini,
            description = "Mistral is On-device AI Model",
            models = listOf(AIModel("Mistral-Lite 7B")),
            type = TYPE_ON_DEVICE
        )

    val phi_2Session: Session
        get() = agentSession(
            key = "phi-2",
            name = "Phi-2",
            iconRes = xcj.app.appsets.R.drawable.ai_model_logo_google_gemini,
            description = "Phi-2 is On-device AI Model",
            type = TYPE_ON_DEVICE
        )

    val tinyLlamaSession: Session
        get() = agentSession(
            key = "tinyllama",
            name = "TinyLlama",
            iconRes = xcj.app.appsets.R.drawable.ai_model_logo_google_gemini,
            description = "TinyLlama is On-device AI Model",
            type = TYPE_ON_DEVICE
        )

    val zephyrSession: Session
        get() = agentSession(
            key = "zephyr",
            name = "Zephyr",
            iconRes = xcj.app.appsets.R.drawable.ai_model_logo_google_gemini,
            description = "Zephyr is On-device AI Model",
            type = TYPE_ON_DEVICE
        )

    val mixedSessions: List<Session>
        get() = listOf()
}
