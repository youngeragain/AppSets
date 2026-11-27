package xcj.app.appsets.ui.compose.settings

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import xcj.app.appsets.R
import xcj.app.starter.android.logging.AppLogManager
import java.io.File

suspend fun exportAndShareLogs(context: Context): Boolean {
    val zipFile = runCatching {
        AppLogManager.exportLogs(context)
    }.getOrNull() ?: return false
    return runCatching {
        shareLogFile(context, zipFile)
        true
    }.getOrDefault(false)
}

fun shareLogFile(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.provider",
        file
    )
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "application/zip"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.logs))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(
        sendIntent,
        context.getString(R.string.export_logs)
    )
    if (context !is android.app.Activity) {
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(chooser)
}
