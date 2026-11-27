package xcj.app.main.util

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import xcj.app.util.PurpleLogger

/**
 * 用户注销/删除时的数据清理。
 *
 * 旧实现只删除 user_2022，导致动态、评论、好友、设备等数据残留。
 * 这里按依赖顺序清理，并对历史库中可能不存在的表做存在性判断。
 */
@Component
class UserDataCleaner(
    private val jdbcTemplate: JdbcTemplate
) {
    companion object {
        private const val TAG = "UserDataCleaner"
    }

    @Transactional(rollbackFor = [Exception::class])
    fun cleanUpUserData(uid: String) {
        // 动态相关
        deleteIfExists(
            "user_screen_collect_2022",
            "DELETE FROM user_screen_collect_2022 WHERE uid = ? OR screen_id IN (SELECT screen_id FROM user_screen_2022 WHERE uid = ?)",
            uid, uid
        )
        deleteIfExists(
            "user_screen_review_2022",
            "DELETE FROM user_screen_review_2022 WHERE uid = ? OR screen_id IN (SELECT screen_id FROM user_screen_2022 WHERE uid = ?)",
            uid, uid
        )
        deleteIfExists(
            "user_screen_system_review_2022",
            "DELETE FROM user_screen_system_review_2022 WHERE screen_id IN (SELECT screen_id FROM user_screen_2022 WHERE uid = ?)",
            uid
        )
        deleteIfExists(
            "user_screen_media_file_url_2022",
            "DELETE FROM user_screen_media_file_url_2022 WHERE screen_id IN (SELECT screen_id FROM user_screen_2022 WHERE uid = ?)",
            uid
        )
        deleteIfExists("user_screen_2022", "DELETE FROM user_screen_2022 WHERE uid = ?", uid)

        // 群组：用户自己创建/拥有的群以及成员关系
        deleteIfExists(
            "user_chat_group_2022",
            "DELETE FROM user_chat_group_2022 WHERE uid = ? OR group_id IN (SELECT group_id FROM chat_group_2022 WHERE create_uid = ? OR current_owner_uid = ?)",
            uid, uid, uid
        )
        deleteIfExists(
            "chat_group_2022",
            "DELETE FROM chat_group_2022 WHERE create_uid = ? OR current_owner_uid = ?",
            uid, uid
        )

        // 社交关系
        deleteIfExists("user_friend_2022", "DELETE FROM user_friend_2022 WHERE uid = ? OR friend_uid = ?", uid, uid)
        deleteIfExists("user_followers_2022", "DELETE FROM user_followers_2022 WHERE uid = ? OR follower_uid = ?", uid, uid)

        // 审计、角色、设备
        deleteIfExists("login_info_2022", "DELETE FROM login_info_2022 WHERE uid = ?", uid)
        deleteIfExists("login_audit_2022", "DELETE FROM login_audit_2022 WHERE uid = ?", uid)
        deleteIfExists("role_2022", "DELETE FROM role_2022 WHERE uid = ?", uid)
        deleteIfExists("user_device_2022", "DELETE FROM user_device_2022 WHERE uid = ?", uid)
        deleteIfExists("user_security_2022", "DELETE FROM user_security_2022 WHERE uid = ?", uid)

        // 资料与账号
        deleteIfExists("user_info_2022", "DELETE FROM user_info_2022 WHERE uid = ?", uid)
        deleteIfExists("user_2022", "DELETE FROM user_2022 WHERE uid = ?", uid)

        PurpleLogger.current.d(TAG, "cleanUpUserData finished, uid:$uid")
    }

    private fun deleteIfExists(table: String, sql: String, vararg args: Any) {
        if (!tableExists(table)) {
            return
        }
        val affected = jdbcTemplate.update(sql, *args)
        PurpleLogger.current.d(TAG, "cleanUpUserData, table:$table affected:$affected")
    }

    private fun tableExists(table: String): Boolean {
        val count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = ?",
            Long::class.java,
            table
        ) ?: 0L
        return count > 0
    }
}
