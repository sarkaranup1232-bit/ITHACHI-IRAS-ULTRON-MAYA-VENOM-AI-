package com.example.core

import android.content.Context
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class DiagnosticLevel { INFO, WARN, ERROR, CRASH }

data class DiagnosticEvent(
    val id: Long,
    val timestamp: String,
    val level: DiagnosticLevel,
    val tag: String,
    val message: String,
    val stackTrace: String = ""
)

/**
 * Thread-safe diagnostic ring buffer (last 200 entries) for the in-app Bug Hunter panel
 * and uncaught crash capture.
 */
object DiagnosticLogBuffer {
    private const val MAX_ENTRIES = 200
    private val lock = Any()
    private val buffer = ArrayDeque<DiagnosticEvent>(MAX_ENTRIES)
    private var nextId = 1L
    private var uncaughtInstalled = false

    private val _events = MutableStateFlow<List<DiagnosticEvent>>(emptyList())
    val events: StateFlow<List<DiagnosticEvent>> = _events.asStateFlow()

    fun installUncaughtHandler(context: Context) {
        if (uncaughtInstalled) return
        uncaughtInstalled = true
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        val appCtx = context.applicationContext
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            record(
                level = DiagnosticLevel.CRASH,
                tag = "Uncaught/${thread.name}",
                message = throwable.message ?: throwable.javaClass.simpleName,
                stackTrace = throwable.stackTraceToString().take(1800)
            )
            runCatching {
                val crashFile = File(appCtx.filesDir, "last_crash.txt")
                crashFile.writeText(buildExportReport())
            }
            prev?.uncaughtException(thread, throwable)
        }
    }

    fun recordInfo(tag: String, message: String) =
        record(DiagnosticLevel.INFO, tag, message)

    fun recordWarn(tag: String, message: String) =
        record(DiagnosticLevel.WARN, tag, message)

    fun recordError(tag: String, message: String, throwable: Throwable? = null) =
        record(
            level = DiagnosticLevel.ERROR,
            tag = tag,
            message = message,
            stackTrace = throwable?.stackTraceToString()?.take(1200).orEmpty()
        )

    private fun record(
        level: DiagnosticLevel,
        tag: String,
        message: String,
        stackTrace: String = ""
    ) {
        val ts = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
        val snapshot: List<DiagnosticEvent>
        synchronized(lock) {
            if (buffer.size >= MAX_ENTRIES) buffer.removeFirst()
            buffer.addLast(
                DiagnosticEvent(
                    id = nextId++,
                    timestamp = ts,
                    level = level,
                    tag = tag,
                    message = message,
                    stackTrace = stackTrace
                )
            )
            snapshot = buffer.toList().asReversed()
        }
        _events.value = snapshot
    }

    fun clearBuffer() {
        synchronized(lock) {
            buffer.clear()
        }
        _events.value = emptyList()
    }

    fun clearAppCache(context: Context): Long {
        var freedBytes = 0L
        runCatching {
            freedBytes += deleteChildren(context.cacheDir)
            context.externalCacheDir?.let { freedBytes += deleteChildren(it) }
        }
        recordInfo("BugHunter", "Cleared app cache (${freedBytes / 1024} KB freed)")
        return freedBytes
    }

    private fun deleteChildren(dir: File): Long {
        var bytes = 0L
        dir.listFiles()?.forEach { child ->
            bytes += if (child.isDirectory) {
                val sub = deleteChildren(child)
                child.delete()
                sub
            } else {
                val len = child.length()
                if (child.delete()) len else 0L
            }
        }
        return bytes
    }

    fun buildExportReport(): String {
        val items = _events.value
        return buildString {
            appendLine("MOUSOMI AI — DIAGNOSTIC REPORT")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Generated: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}")
            appendLine("Entries: ${items.size}")
            appendLine("=".repeat(64))
            items.forEach { ev ->
                appendLine("[${ev.timestamp}] [${ev.level}] [${ev.tag}] ${ev.message}")
                if (ev.stackTrace.isNotBlank()) {
                    appendLine(ev.stackTrace)
                }
            }
        }
    }
}
