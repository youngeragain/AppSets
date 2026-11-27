package xcj.app.appsets.db.room.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import xcj.app.appsets.db.room.dao.AgentProfileDao
import xcj.app.appsets.db.room.entity.AgentProfileEntity
import xcj.app.appsets.im.GenerativeAISessions
import xcj.app.appsets.im.IMMessageGenerator
import xcj.app.starter.android.util.PurpleLogger

/**
 * Persists agent configuration so the Agent tab and the agent's settings survive a
 * restart. Conversations of an agent are stored in the normal message table with
 * `toType = "agent"`.
 */
class AgentProfileRepository private constructor(
    private val agentProfileDao: AgentProfileDao,
) {
    companion object {
        private const val TAG = "AgentProfileRepository"

        @Volatile
        private var INSTANCE: AgentProfileRepository? = null

        fun getInstance(): AgentProfileRepository {
            return INSTANCE ?: synchronized(this) {
                val repository = AgentProfileRepository(AgentProfileDao.getInstance())
                INSTANCE = repository
                repository
            }
        }
    }

    suspend fun save(agentInfo: GenerativeAISessions.AIModelInfo) = withContext(Dispatchers.IO) {
        PurpleLogger.current.d(TAG, "save, id:${agentInfo.bioId}")
        agentProfileDao.upsert(
            AgentProfileEntity(
                id = agentInfo.bioId,
                configJson = serialize(agentInfo),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun getAll(): List<GenerativeAISessions.AIModelInfo> = withContext(Dispatchers.IO) {
        agentProfileDao.getAll().mapNotNull { entity ->
            deserialize(entity.configJson)
        }
    }

    suspend fun delete(agentId: String) = withContext(Dispatchers.IO) {
        PurpleLogger.current.d(TAG, "delete, id:$agentId")
        agentProfileDao.deleteById(agentId)
    }

    /** The agent configuration is persisted as a single JSON document. */
    fun serialize(agentInfo: GenerativeAISessions.AIModelInfo): String {
        return IMMessageGenerator.gson.toJson(agentInfo)
    }

    fun deserialize(configJson: String): GenerativeAISessions.AIModelInfo? {
        return runCatching {
            IMMessageGenerator.gson.fromJson(
                configJson,
                GenerativeAISessions.AIModelInfo::class.java
            )
        }.getOrNull()?.takeIf { it.bioId.isNotBlank() }
    }
}
