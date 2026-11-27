package xcj.app.main.dao.mongo

import org.springframework.data.mongodb.core.MongoTemplate
import org.springframework.data.mongodb.core.query.Criteria
import org.springframework.data.mongodb.core.query.Query
import org.springframework.stereotype.Component
import xcj.app.main.model.table.mongo.AppToken

@Component
class AppTokenDaoImpl(
    private val mongoTemplate: MongoTemplate
) : AppTokenDao {

    override fun getAppTokenByAppSetsAppId(appSetsAppId: String): AppToken? {
        return mongoTemplate.findOne(
            Query.query(Criteria.where("appSetsAppId").`is`(appSetsAppId)),
            AppToken::class.java,
            "AppToken"
        )
    }

    override fun addToken(appToken: AppToken): AppToken? {
        return mongoTemplate.insert(appToken)
    }

    override fun updateToken(appToken: AppToken): AppToken? {
        return mongoTemplate.save(appToken, "AppToken")
    }

    override fun isAppTokenExist(appToken: String): Boolean {
        val now = System.currentTimeMillis()
        val query = Query.query(
            Criteria.where("appToken").`is`(appToken).andOperator(
                Criteria().orOperator(
                    Criteria.where("expireAt").`is`(null),
                    Criteria.where("expireAt").gt(now)
                )
            )
        )
        return mongoTemplate.exists(query, AppToken::class.java, "AppToken")
    }
}
