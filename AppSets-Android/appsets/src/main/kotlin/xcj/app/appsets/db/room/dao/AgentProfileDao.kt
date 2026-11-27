package xcj.app.appsets.db.room.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import xcj.app.appsets.db.room.AppDatabase
import xcj.app.appsets.db.room.entity.AgentProfileEntity
import xcj.app.appsets.purple_module.ModuleConstant
import xcj.app.starter.android.ModuleHelper
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.foundation.Identifiable

@Dao
interface AgentProfileDao {

    @Upsert
    suspend fun upsert(profile: AgentProfileEntity)

    @Query("select * from agent_profile order by updatedAt desc")
    suspend fun getAll(): List<AgentProfileEntity>

    @Query("select * from agent_profile where id=:id limit 1")
    suspend fun getById(id: String): AgentProfileEntity?

    @Query("delete from agent_profile where id=:id")
    suspend fun deleteById(id: String)

    companion object {
        private const val TAG = "AgentProfileDao"

        fun getInstance(): AgentProfileDao {
            val dataBase = ModuleHelper.get<AppDatabase>(
                Identifiable.fromString(ModuleConstant.MODULE_NAME + "/database")
            )
            PurpleLogger.current.d(TAG, "getInstance, dataBase:${dataBase}")
            if (dataBase == null) {
                PurpleLogger.current.e(TAG, "getInstance, dataBase is null!!!")
                throw Exception()
            }
            return dataBase.agentProfileDao()
        }
    }
}
