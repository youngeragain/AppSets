package xcj.app.share.wlanp2p.common

import android.content.Context
import android.provider.Settings
import xcj.app.share.base.DataContent
import java.security.MessageDigest

/**
 * Stable identity for resumable transfers.
 *
 * The URI returned by the system picker may change between sessions even for
 * the same document, so for URI content prefer the resolved file path or the
 * display name + size instead of the raw URI.
 */
@Volatile
private var cachedAndroidId: String? = null

private fun resolveAndroidId(context: Context): String {
    cachedAndroidId?.let { return it }
    val id = runCatching {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
    }.getOrNull().orEmpty()
    cachedAndroidId = id
    return id
}

internal fun computeResumeKey(
    context: Context,
    deviceName: String,
    content: DataContent,
): String? {
    val identity = when (content) {
        is DataContent.FileContent -> {
            val file = content.file
            "${file.absolutePath}|${file.length()}|${file.lastModified()}"
        }

        is DataContent.UriContent -> {
            val uriFile = content.androidUriFile
            val file = uriFile?.file
            val displayName = uriFile?.displayName
            val size = uriFile?.size ?: 0L
            when {
                file != null ->
                    "${file.absolutePath}|${file.length()}|${file.lastModified()}"

                !displayName.isNullOrEmpty() && size > 0L ->
                    "uri:$displayName|$size"

                else -> "uri:${content.uri}|$size"
            }
        }

        else -> return null
    }
    if (identity.isEmpty()) {
        return null
    }
    val androidId = resolveAndroidId(context)
    val seed = "$androidId|$deviceName|$identity"
    return MessageDigest.getInstance("SHA-256")
        .digest(seed.toByteArray())
        .joinToString("") { "%02x".format(it) }
        .take(FrameProtocol.RESUME_KEY_SIZE)
}
