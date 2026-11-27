package xcj.app.appsets.db.room.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import xcj.app.appsets.db.room.AppDatabase
import xcj.app.appsets.db.room.entity.FlatImMessage
import xcj.app.appsets.im.MessageStatus
import xcj.app.appsets.purple_module.ModuleConstant
import xcj.app.starter.android.ModuleHelper
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.foundation.Identifiable

@Dao
interface FlatImMessageDao {

    /**
     * Upsert instead of a plain insert: the same message id is written more than once
     * (outbox row -> sent row, echo from the broker, retry), and a plain @Insert
     * aborted with a constraint exception and silently dropped the update.
     */
    @Upsert
    suspend fun addFlatImMessage(flatImMessage: FlatImMessage)

    @Query("select * from flatimmessage where id=:id limit 1")
    suspend fun getFlatImMessageById(id: String): FlatImMessage?

    /** Outbox: everything that has not been delivered yet, oldest first. */
    @Query("select * from flatimmessage where status != :sentStatus order by timestamp asc")
    suspend fun getPendingImMessages(sentStatus: String = MessageStatus.SENT): List<FlatImMessage>

    @Query(
        "update flatimmessage set status=:status, attempts=:attempts, failureReason=:failureReason where id=:id"
    )
    suspend fun updateImMessageStatus(
        id: String,
        status: String,
        attempts: Int,
        failureReason: String?,
    )

    /**
     * 查询用户发的所有消息
     * @param uid 消息发送的主体用户
     * @param masterUid 当前请求加载会话的使用者
     */
    @Query("select * from flatimmessage where uid=:uid or (uid=:masterUid and toId=:uid) order by timestamp desc limit :limit offset :offset")
    suspend fun getFlatImMessageByUid(
        uid: String,
        masterUid: String,
        limit: Int,
        offset: Int,
    ): List<FlatImMessage>

    @Query("select * from flatimmessage where toId=:groupId order by timestamp desc limit :limit offset :offset")
    suspend fun getFlatImMessageByGroupId(
        groupId: String,
        limit: Int,
        offset: Int,
    ): List<FlatImMessage>

    @Query(
        "select * from flatimmessage where toType='agent' and (toId=:agentId or uid=:agentId) " +
                "order by timestamp desc limit :limit offset :offset"
    )
    suspend fun getFlatImMessageByAgentId(
        agentId: String,
        limit: Int,
        offset: Int,
    ): List<FlatImMessage>

    @Query("delete from flatimmessage where toType='agent' and (toId=:agentId or uid=:agentId)")
    suspend fun deleteFlatImMessagesByAgentId(agentId: String)

    companion object {

        private const val TAG = "FlatImMessageDao"

        fun getInstance(): FlatImMessageDao {
            val dataBase =
                ModuleHelper.get<AppDatabase>(Identifiable.fromString(ModuleConstant.MODULE_NAME + "/database"))
            PurpleLogger.current.d(TAG, "getInstance, dataBase:${dataBase}")
            if (dataBase == null) {
                PurpleLogger.current.e(TAG, "getInstance, dataBase is null!!!")
                throw Exception()
            }
            return dataBase.flatImMessageDao()
        }

    }
}