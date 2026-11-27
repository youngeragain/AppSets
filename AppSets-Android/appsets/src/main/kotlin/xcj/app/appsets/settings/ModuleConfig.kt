package xcj.app.appsets.settings

data class ModuleConfiguration(
    val canSignUp: Boolean,
    val apiSchema: String,
    val apiHost: String,
    val apiPort: Int,
    val apiUrl: String,
    val appsetsAppId: String,
    val imBrokerProperties: String
)

object ModuleConfig {
    private var updateTime: Long = 0
    private var updating = false

    var isTest: Boolean = false

    @Volatile
    var moduleConfiguration: ModuleConfiguration = createConfiguration()

    private fun createConfiguration(): ModuleConfiguration {
        val baseConfiguration = if (isTest) {
            ModuleConfiguration(
                canSignUp = true,
                apiSchema = "https",
                apiHost = "127.0.0.1",
                apiPort = 8084,
                apiUrl = "",
                appsetsAppId = "APPSETS2023071579019880338529",
                imBrokerProperties = ""
            )
        } else {
            ModuleConfiguration(
                canSignUp = true,
                apiSchema = ServerConfig.DEFAULT_SCHEMA,
                apiHost = ServerConfig.DEFAULT_HOST,
                apiPort = ServerConfig.DEFAULT_PORT,
                apiUrl = "",
                appsetsAppId = "APPSETS2023071579019880338529",
                imBrokerProperties = ""
            )
        }

        // Read synchronously before any Retrofit service is created. The custom
        // address must be applied before ApiProvider builds its base URL cache.
        val customConfig = ServerConfigPreferences.read()
        return if (customConfig == null) {
            baseConfiguration
        } else {
            baseConfiguration.copy(
                apiSchema = customConfig.schema,
                apiHost = customConfig.host,
                apiPort = customConfig.port,
                // ApiProvider builds "${schema}://${apiUrl}" when apiUrl is set.
                apiUrl = if (customConfig.path.isEmpty()) {
                    ""
                } else {
                    "${customConfig.host}:${customConfig.port}${customConfig.path}"
                }
            )
        }
    }

    /**
     * Re-reads the persisted custom server address. Called during module init,
     * before any API provider has been created.
     */
    fun reload() {
        moduleConfiguration = createConfiguration()
    }

    fun isNeedUpdateImBrokerProperties(): Boolean {
        return moduleConfiguration.imBrokerProperties.isEmpty()
    }

    fun updateImBrokerProperties(properties: String) {
        moduleConfiguration = moduleConfiguration.copy(imBrokerProperties = properties)
    }

    fun update() {
        if (updating) {
            return
        }
    }
}