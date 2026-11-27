package xcj.app.appsets.settings

import android.content.Context
import android.content.Intent
import android.os.Process
import xcj.app.starter.test.LocalApplication
import java.net.URI

data class ServerConfig(
    val schema: String,
    val host: String,
    val port: Int,
    val path: String = "",
) {
    val url: String
        get() = "$schema://$host:$port$path"

    fun normalized(): ServerConfig {
        val normalizedPath = path.trim().let { rawPath ->
            when {
                rawPath.isEmpty() || rawPath == "/" -> ""
                rawPath.startsWith("/") && rawPath.endsWith("/") -> rawPath
                rawPath.startsWith("/") -> "$rawPath/"
                else -> "/$rawPath/"
            }
        }
        return copy(
            schema = schema.trim().lowercase(),
            host = host.trim(),
            port = port,
            path = normalizedPath
        )
    }

    companion object {
        const val DEFAULT_SCHEMA = "https"
        const val DEFAULT_HOST = "8.137.93.144"
        const val DEFAULT_PORT = 3401

        fun default(): ServerConfig {
            return ServerConfig(DEFAULT_SCHEMA, DEFAULT_HOST, DEFAULT_PORT)
        }

        fun parse(raw: String): ServerConfig? {
            var text = raw.trim()
            if (text.isEmpty()) {
                return null
            }
            if (!text.contains("://")) {
                text = "$DEFAULT_SCHEMA://$text"
            }
            return try {
                val uri = URI(text)
                val schema = uri.scheme?.trim()?.lowercase()
                if (schema != "http" && schema != "https") {
                    return null
                }
                val host = uri.host?.trim()
                if (host.isNullOrEmpty()) {
                    return null
                }
                if (!uri.query.isNullOrEmpty() || !uri.fragment.isNullOrEmpty()) {
                    return null
                }
                val port = when {
                    uri.port != -1 -> uri.port
                    schema == "https" -> 443
                    else -> 80
                }
                if (port !in 1..65535) {
                    return null
                }
                ServerConfig(
                    schema = schema,
                    host = host,
                    port = port,
                    path = uri.path.orEmpty()
                ).normalized()
            } catch (exception: Exception) {
                null
            }
        }
    }
}

/**
 * Server address store.
 *
 * This intentionally uses SharedPreferences instead of DataStore: the value must
 * be readable synchronously when [ModuleConfig] creates the API base URL, before
 * any Retrofit service is constructed.
 */
object ServerConfigPreferences {

    private const val PREFERENCES_NAME = "server_config"
    private const val KEY_CUSTOM = "custom"
    private const val KEY_SCHEMA = "schema"
    private const val KEY_HOST = "host"
    private const val KEY_PORT = "port"
    private const val KEY_PATH = "path"

    fun read(context: Context = LocalApplication.current): ServerConfig? {
        return try {
            val preferences =
                context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            if (!preferences.getBoolean(KEY_CUSTOM, false)) {
                return null
            }
            val host = preferences.getString(KEY_HOST, null)?.trim().orEmpty()
            if (host.isEmpty()) {
                return null
            }
            ServerConfig(
                schema = preferences.getString(KEY_SCHEMA, ServerConfig.DEFAULT_SCHEMA)
                    ?: ServerConfig.DEFAULT_SCHEMA,
                host = host,
                port = preferences.getInt(KEY_PORT, ServerConfig.DEFAULT_PORT),
                path = preferences.getString(KEY_PATH, "").orEmpty()
            ).normalized()
        } catch (exception: Exception) {
            null
        }
    }

    fun save(context: Context, config: ServerConfig) {
        val normalized = config.normalized()
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_CUSTOM, true)
            .putString(KEY_SCHEMA, normalized.schema)
            .putString(KEY_HOST, normalized.host)
            .putInt(KEY_PORT, normalized.port)
            .putString(KEY_PATH, normalized.path)
            .commit()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    fun restartApp(context: Context) {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            )
            context.startActivity(launchIntent)
        }
        Process.killProcess(Process.myPid())
    }
}
