package xcj.app.starter.android.logging

import android.content.Context
import android.content.Intent
import android.os.Build
import com.elvishew.xlog.LogConfiguration
import com.elvishew.xlog.LogLevel
import com.elvishew.xlog.Logger
import com.elvishew.xlog.XLog
import com.elvishew.xlog.flattener.Flattener2
import com.elvishew.xlog.printer.AndroidPrinter
import com.elvishew.xlog.printer.Printer
import com.elvishew.xlog.printer.file.FilePrinter
import com.elvishew.xlog.printer.file.backup.FileSizeBackupStrategy2
import com.elvishew.xlog.printer.file.clean.FileLastModifiedCleanStrategy
import com.elvishew.xlog.printer.file.naming.DateFileNameGenerator
import com.elvishew.xlog.printer.file.writer.Writer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import xcj.app.starter.android.crash.CrashActivity
import xcj.app.starter.test.LocalApplication
import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Central logging and crash-reporting entry point.
 *
 * XLog's file printer uses a dedicated background worker, so normal logging does
 * not block the UI or networking threads. Crash reports are additionally written
 * synchronously because the process may be killed immediately after a crash.
 */
object AppLogManager {

    private const val LOG_DIR_NAME = "logs"
    private const val EXPORT_DIR_NAME = "log_exports"
    private const val MAX_LOG_FILE_SIZE = 2L * 1024 * 1024
    private const val MAX_BACKUP_FILES = 5
    private const val LOG_RETENTION_DAYS = 7L
    private const val MAX_MEMORY_LINES = 500

    private val loggerCache = ConcurrentHashMap<String, Logger>()
    private val memoryLines = ArrayDeque<MemoryLogEntry>(MAX_MEMORY_LINES)
    private val memoryLock = Any()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var managedFileWriter: ManagedFileWriter? = null

    @Volatile
    private var initialized = false

    @Synchronized
    fun init(context: Context) {
        appContext = context.applicationContext
        if (initialized) {
            return
        }
        val logDirectory = logDir()
        if (!logDirectory.exists()) {
            logDirectory.mkdirs()
        }
        val fileWriter = ManagedFileWriter()
        managedFileWriter = fileWriter
        XLog.init(
            LogConfiguration.Builder()
                .logLevel(LogLevel.ALL)
                .tag("AppSets")
                .build(),
            AndroidPrinter(true),
            MemoryPrinter(),
            FilePrinter.Builder(logDirectory.absolutePath)
                .fileNameGenerator(DateFileNameGenerator())
                .backupStrategy(
                    FileSizeBackupStrategy2(MAX_LOG_FILE_SIZE, MAX_BACKUP_FILES)
                )
                .cleanStrategy(
                    FileLastModifiedCleanStrategy(
                        LOG_RETENTION_DAYS * 24 * 60 * 60 * 1000
                    )
                )
                .flattener(AppLogFlattener)
                .writer(fileWriter)
                .build()
        )
        loggerCache.clear()
        initialized = true
    }

    fun isInitialized(): Boolean {
        return initialized
    }

    internal fun logger(tag: String): Logger {
        if (!initialized) {
            val context = appContext ?: runCatching { LocalApplication.current }.getOrNull()
            if (context != null) {
                init(context)
            }
        }
        check(initialized) {
            "AppLogManager must be initialized before logging"
        }
        val safeTag = tag.ifBlank { "AppSets" }
        return loggerCache.getOrPut(safeTag) {
            XLog.tag(safeTag).build()
        }
    }

    fun logDir(): File {
        val context = appContext ?: runCatching { LocalApplication.current }.getOrNull()
        ?: return File("logs")
        return File(context.filesDir, LOG_DIR_NAME).apply { mkdirs() }
    }

    suspend fun readRecentLogs(maxLines: Int = 2000): String = withContext(Dispatchers.IO) {
        val files = logDir()
            .listFiles()
            ?.filter { it.isFile }
            ?.sortedBy { it.lastModified() }
            ?: return@withContext ""
        if (files.isEmpty()) {
            return@withContext ""
        }
        val lines = ArrayDeque<String>(maxLines)
        files.forEach { file ->
            runCatching {
                file.bufferedReader().useLines { sequence ->
                    sequence.forEach { line ->
                        if (lines.size >= maxLines) {
                            lines.removeFirst()
                        }
                        lines.addLast(line)
                    }
                }
            }
        }
        lines.joinToString("\n")
    }

    suspend fun exportLogs(context: Context): File? = withContext(Dispatchers.IO) {
        val files = logDir().listFiles()?.filter { it.isFile }.orEmpty()
        if (files.isEmpty()) {
            return@withContext null
        }
        val exportDirectory = File(context.cacheDir, EXPORT_DIR_NAME).apply { mkdirs() }
        exportDirectory.listFiles()?.forEach { it.delete() }
        val timestamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val zipFile = File(exportDirectory, "AppSets-logs-$timestamp.zip")
        ZipOutputStream(zipFile.outputStream().buffered()).use { zip ->
            files.forEach { file ->
                zip.putNextEntry(ZipEntry(file.name))
                file.inputStream().buffered().use { input ->
                    input.copyTo(zip)
                }
                zip.closeEntry()
            }
        }
        zipFile
    }

    /**
     * Fast snapshot for the floating log window. This is backed by an in-memory
     * ring buffer, so polling it does not touch the filesystem.
     */
    fun snapshotLines(maxLines: Int = 200): List<String> = synchronized(memoryLock) {
        if (memoryLines.isEmpty()) {
            return@synchronized emptyList()
        }
        val start = (memoryLines.size - maxLines).coerceAtLeast(0)
        memoryLines.drop(start).map { entry ->
            AppLogFlattener.flatten(
                entry.timeMillis,
                entry.logLevel,
                entry.tag,
                entry.message
            ).toString()
        }
    }

    suspend fun clearLogs() = withContext(Dispatchers.IO) {
        synchronized(memoryLock) {
            memoryLines.clear()
        }
        val activeFile = managedFileWriter?.truncateAndGetFile()
        logDir().listFiles()?.forEach { file ->
            if (activeFile == null || file.absolutePath != activeFile.absolutePath) {
                file.delete()
            }
        }
    }

    fun recordCrash(thread: Thread?, throwable: Throwable) {
        val report = buildCrashReport(thread, throwable)
        runCatching {
            logger("Crash").e(report, throwable)
        }
        // The XLog file worker is async; write the crash report synchronously so
        // it survives an immediate process death.
        runCatching {
            val timestamp = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(Date())
            File(logDir(), "crash-$timestamp.log").writeText(report)
        }
    }

    fun installCrashHandler() {
        val current = Thread.getDefaultUncaughtExceptionHandler()
        if (current is AppCrashHandler) {
            return
        }
        Thread.setDefaultUncaughtExceptionHandler(AppCrashHandler(current))
    }

    private fun launchCrashScreen(report: String): Boolean {
        val context = appContext ?: runCatching { LocalApplication.current }.getOrNull()
        ?: return false
        val intent = Intent(context, CrashActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )
            putExtra(CrashActivity.EXTRA_CRASH_REPORT, report)
        }
        context.startActivity(intent)
        return true
    }

    private fun buildCrashReport(thread: Thread?, throwable: Throwable): String {
        val context = appContext ?: runCatching { LocalApplication.current }.getOrNull()
        val versionName = context?.let {
            runCatching {
                it.packageManager.getPackageInfo(it.packageName, 0).versionName
            }.getOrNull()
        } ?: "unknown"
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
        return buildString {
            appendLine("=== AppSets Crash Report ===")
            appendLine("time: $time")
            appendLine("thread: ${thread?.name ?: "unknown"}")
            appendLine("device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("appVersion: $versionName")
            appendLine()
            appendLine(throwable.stackTraceToString())
        }
    }

    private data class MemoryLogEntry(
        val timeMillis: Long,
        val logLevel: Int,
        val tag: String?,
        val message: String?,
    )

    private class MemoryPrinter : Printer {
        override fun println(logLevel: Int, tag: String?, msg: String?) {
            synchronized(memoryLock) {
                if (memoryLines.size >= MAX_MEMORY_LINES) {
                    memoryLines.removeFirst()
                }
                memoryLines.addLast(
                    MemoryLogEntry(
                        timeMillis = System.currentTimeMillis(),
                        logLevel = logLevel,
                        tag = tag,
                        message = msg
                    )
                )
            }
        }
    }

    private class ManagedFileWriter : Writer() {
        private var logFile: File? = null
        private var bufferedWriter: BufferedWriter? = null

        @Synchronized
        override fun open(file: File): Boolean {
            logFile = file
            file.parentFile?.mkdirs()
            return openInternal()
        }

        @Synchronized
        override fun isOpened(): Boolean {
            return bufferedWriter != null && logFile?.exists() == true
        }

        @Synchronized
        override fun getOpenedFile(): File? = logFile

        @Synchronized
        override fun getOpenedFileName(): String? = logFile?.name

        @Synchronized
        override fun appendLog(log: String) {
            val writer = bufferedWriter ?: return
            runCatching {
                writer.write(log)
                writer.newLine()
                writer.flush()
            }
        }

        @Synchronized
        override fun close(): Boolean {
            runCatching { bufferedWriter?.close() }
            bufferedWriter = null
            logFile = null
            return true
        }

        @Synchronized
        fun truncateAndGetFile(): File? {
            val file = logFile ?: return null
            runCatching { bufferedWriter?.close() }
            bufferedWriter = null
            runCatching { file.writeText("") }
            openInternal()
            return file
        }

        private fun openInternal(): Boolean {
            val file = logFile ?: return false
            return try {
                if (!file.exists()) {
                    file.createNewFile()
                }
                bufferedWriter = BufferedWriter(FileWriter(file, true))
                true
            } catch (exception: Exception) {
                runCatching { bufferedWriter?.close() }
                bufferedWriter = null
                false
            }
        }
    }

    private object AppLogFlattener : Flattener2 {
        private val dateFormat = ThreadLocal.withInitial {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
        }

        override fun flatten(
            timeMillis: Long,
            logLevel: Int,
            tag: String?,
            message: String?,
        ): CharSequence {
            val level = when (logLevel) {
                LogLevel.VERBOSE -> "V"
                LogLevel.DEBUG -> "D"
                LogLevel.INFO -> "I"
                LogLevel.WARN -> "W"
                LogLevel.ERROR -> "E"
                else -> "?"
            }
            val time = dateFormat.get()?.format(Date(timeMillis)) ?: timeMillis.toString()
            return "$time|$level|${tag.orEmpty()}|${message.orEmpty()}"
        }
    }

    private class AppCrashHandler(
        private val previous: Thread.UncaughtExceptionHandler?,
    ) : Thread.UncaughtExceptionHandler {

        override fun uncaughtException(thread: Thread, throwable: Throwable) {
            val report = buildCrashReport(thread, throwable)
            runCatching { recordCrash(thread, throwable) }
            val launched = runCatching {
                launchCrashScreen(report)
            }.getOrDefault(false)
            if (launched) {
                // Give the :crash process time to receive the launch intent before
                // the main process is terminated.
                Thread.sleep(400)
                android.os.Process.killProcess(android.os.Process.myPid())
            } else if (previous != null && previous !== this) {
                previous.uncaughtException(thread, throwable)
            } else {
                android.os.Process.killProcess(android.os.Process.myPid())
            }
        }
    }
}
