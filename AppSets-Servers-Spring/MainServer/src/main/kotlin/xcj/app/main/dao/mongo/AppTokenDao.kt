package xcj.app.main.dao.mongo

import xcj.app.main.model.table.mongo.AppToken


interface AppTokenDao {

    fun getAppTokenByAppSetsAppId(appSetsAppId: String): AppToken?

    fun addToken(appToken: AppToken): AppToken?

    fun updateToken(appToken: AppToken): AppToken?

    /**
     * 兼容历史 appToken：历史 token 由启动时随机密钥签名，重启后签名校验会失败，
     * 因此仍允许“存在于 AppToken 集合中且未过期”的 token 通过。
     */
    fun isAppTokenExist(appToken: String): Boolean

}

