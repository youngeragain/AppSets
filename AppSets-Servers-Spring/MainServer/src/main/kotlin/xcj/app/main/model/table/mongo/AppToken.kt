package xcj.app.main.model.table.mongo

import org.bson.types.ObjectId
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.mapping.Document

@Document("AppToken")
data class AppToken(
    @Id val id: ObjectId?,
    val appToken: String,
    val appSetsAppId: String,
    /**
     * 创建时间（毫秒）。历史数据可能为 null。
     */
    val createdAt: Long? = null,
    /**
     * 过期时间（毫秒）。历史数据可能为 null，首次读取时会自动轮换并补齐。
     */
    val expireAt: Long? = null
)
