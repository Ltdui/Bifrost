package dev.pranav.applock.core.utils

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.temporal.ChronoUnit

/** Private bounded three-day audit history; exports are separate redacted snapshots. */
object LogUtils {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val guard = Any()
    private const val MAX_BYTES = 1024 * 1024L
    private const val TAG = "LogUtils"
    private const val SECURITY_LOGS = "audit_log.txt"
    private lateinit var context: Context
    @Volatile private var loggingEnabled = false
    fun initialize(application: Context) { context = application.applicationContext }
    fun setLoggingEnabled(enabled: Boolean) { loggingEnabled = enabled }
    fun d(tag: String, message: String) = write("D", tag, message)
    fun e(tag: String, message: String, e: Throwable? = null) =
        write("E", tag, message + (e?.let { " (" + it.javaClass.simpleName + ")" } ?: ""))

    private fun write(level: String, tag: String, message: String) {
        if (!loggingEnabled || !::context.isInitialized) return
        val clean = message.replace(Regex("[\r\n]"), " ").take(512)
        val safeTag = tag.filter { it.isLetterOrDigit() || it == '_' }.take(64)
        scope.launch {
            synchronized(guard) {
                runCatching {
                    val file = File(context.filesDir, SECURITY_LOGS)
                    if (file.length() > MAX_BYTES) purge(file)
                    if (file.length() > MAX_BYTES) {
                        val lines = file.readLines().takeLast(1000)
                        file.writeText(lines.joinToString("\n", postfix = "\n"))
                    }
                    file.appendText("${Instant.now()} $level $safeTag: $clean\n")
                }.onFailure { Log.w(TAG, "Unable to write audit entry") }
            }
        }
    }

    suspend fun exportAuditLogs(): Uri? = export("audit-log")
    suspend fun exportLogs(): Uri? = export("diagnostics")

    private suspend fun export(name: String): Uri? = withContext(Dispatchers.IO) {
        if (!::context.isInitialized) return@withContext null
        synchronized(guard) {
            runCatching {
                val src = File(context.filesDir, SECURITY_LOGS)
                if (!src.exists()) return@runCatching null
                purge(src)
                val dir = File(context.cacheDir, "byfrost-log-export").apply { mkdirs() }
                dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86_400_000L }?.forEach { it.delete() }
                val output = File(dir, "$name-${System.currentTimeMillis()}.txt")
                output.bufferedWriter().use { writer ->
                    writer.appendLine("Byfrost $name · app-only diagnostic metadata (messages omitted to protect private app identities)")
                    src.useLines { lines -> lines.forEach { line ->
                        val parts = line.split(' ', limit = 4)
                        if (parts.size >= 3 && runCatching { Instant.parse(parts[0]) }.isSuccess) {
                            // Export only date, severity and a controlled tag, never arbitrary messages/credentials.
                            val tag = parts[2].filter { it.isLetterOrDigit() || it == '_' }.take(64)
                            val category = when {
                                parts.getOrNull(3)?.contains("authentication succeeded", true) == true -> "authentication succeeded"
                                parts.getOrNull(3)?.contains("authentication failed", true) == true -> "authentication failed"
                                parts[1] == "E" -> "error"
                                else -> "event"
                            }
                            writer.appendLine("${parts[0]} ${if (parts[1] == "E") "E" else "D"} $tag: $category")
                        }
                    } }
                }
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", output)
            }.getOrNull()
        }
    }

    fun clearAllLogs() { if (::context.isInitialized) scope.launch { synchronized(guard) {
        File(context.filesDir, SECURITY_LOGS).delete()
        File(context.cacheDir, "byfrost-log-export").listFiles()?.forEach { it.delete() }
    } } }

    fun purgeOldLogs() { if (::context.isInitialized) scope.launch { synchronized(guard) {
        runCatching { purge(File(context.filesDir, SECURITY_LOGS)) }
    } } }

    private fun purge(file: File) {
        if (!file.exists()) return
        val cutoff = Instant.now().minus(3, ChronoUnit.DAYS)
        val temp = File(file.parentFile, file.name + ".processing")
        try {
            temp.bufferedWriter().use { writer -> file.useLines { lines -> lines.forEach { line ->
                val timestamp = runCatching { Instant.parse(line.substringBefore(' ')) }.getOrNull()
                if (timestamp != null && timestamp.isAfter(cutoff)) writer.appendLine(line)
            } } }
            check(temp.renameTo(file)) { "Could not replace audit log" }
        } finally { if (temp.exists()) temp.delete() }
    }
}
