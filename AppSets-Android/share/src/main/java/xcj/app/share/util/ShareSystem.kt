package xcj.app.share.util

import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.test.LocalAndroidContextFileDir
import xcj.app.web.webserver.interfaces.FileCreator
import java.io.File

object ShareSystem : FileCreator {

    private const val TAG = "ShareSystem"
    const val SHARE_SYSTEM_CLOSE = "appsets/share/system/close"
    private const val MAX_FILE_NAME_TIMES_TO_FIND = 10000

    fun getShareDirPath(): String {
        val path = LocalAndroidContextFileDir.current.appSetsShareDir + File.separator
        return path
    }

    override fun makeFileIfNeeded(name: String, createFile: Boolean): File? {
        val pathPrefix = getShareDirPath()
        // The file name comes from the peer: strip any path component so a name
        // like "../../shared_prefs/x.xml" can not escape the share directory.
        val safeName = sanitizeFileName(name)
        val filePath = pathPrefix + safeName
        var file = File(filePath)
        val firstNameWithoutExtension = file.nameWithoutExtension
        var count = 0
        do {
            if (createFile) {
                // createNewFile is the race-safe check: two peers sending the
                // same name get different files instead of writing into one.
                val created = runCatching { file.createNewFile() }.getOrElse {
                    PurpleLogger.current.d(
                        TAG,
                        "makeFileIfNeeded, file:${file}, failed:${it.message}"
                    )
                    return null
                }
                if (created) {
                    file.setWritable(true)
                    return file
                }
            } else if (!file.exists()) {
                return file
            }
            if (count > MAX_FILE_NAME_TIMES_TO_FIND) {
                return null
            }
            PurpleLogger.current.d(
                TAG,
                "makeFileIfNeeded, file:${file}, exist find next available file..."
            )
            count += 1
            val filePath = pathPrefix + firstNameWithoutExtension + "-$count." + file.extension
            file = File(filePath)
        } while (true)
    }

    private fun sanitizeFileName(name: String): String {
        val baseName = name.substringAfterLast('/').substringAfterLast('\\')
            .replace("\u0000", "")
            .trim()
        if (baseName.isEmpty() || baseName == "." || baseName == "..") {
            return "shared_file_${System.currentTimeMillis()}"
        }
        // Keep the name within the frame header (512 bytes) and within the
        // file system limit for one path component (255 bytes).
        val maxBytes = 200
        val builder = StringBuilder()
        var usedBytes = 0
        for (char in baseName) {
            val charBytes = char.toString().toByteArray(Charsets.UTF_8).size
            if (usedBytes + charBytes > maxBytes) {
                break
            }
            builder.append(char)
            usedBytes += charBytes
        }
        return builder.toString().ifEmpty { "shared_file_${System.currentTimeMillis()}" }
    }
}