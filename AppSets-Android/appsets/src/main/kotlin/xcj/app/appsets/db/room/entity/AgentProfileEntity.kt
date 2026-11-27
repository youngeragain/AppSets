package xcj.app.appsets.db.room.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Persisted configuration of an agent.
 *
 * The whole configuration is stored as one JSON document: agent settings evolve
 * (instructions, model selection, future fields), and a JSON column keeps old rows
 * readable without a schema migration for every new field.
 */
@Entity(tableName = "agent_profile")
data class AgentProfileEntity(
    @PrimaryKey(autoGenerate = false)
    var id: String,
    /** Serialized [xcj.app.appsets.im.GenerativeAISessions.AIModelInfo]. */
    var configJson: String,
    var updatedAt: Long,
)
