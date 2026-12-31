package com.example.vpn

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

enum class CoreLogLevel(val label: String) {
    INFO("INFO"),
    OK("OK"),
    WARN("WARN"),
    ERROR("ERR")
}

data class CoreLogEntry(
    val id: Long,
    val timestampMs: Long,
    val level: CoreLogLevel,
    val tag: String,
    val message: String
) {
    val formattedTime: String
        get() = try {
            SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(timestampMs))
        } catch (_: Throwable) {
            "--:--:--"
        }
}

/**
 * Thread-safe bounded ring buffer capturing real sing-box engine, routing,
 * scanner, leak-guard, and background sync events for the live terminal UI.
 */
object CoreLogBuffer {
    private const val MAX_ENTRIES = 250
    private val seq = AtomicLong(1L)
    private val lock = Any()
    private val backing = ArrayDeque<CoreLogEntry>(MAX_ENTRIES)

    private val _entries = MutableStateFlow<List<CoreLogEntry>>(emptyList())
    val entries: StateFlow<List<CoreLogEntry>> = _entries.asStateFlow()

    fun log(level: CoreLogLevel, tag: String, message: String) {
        val cleaned = message.trim()
        if (cleaned.isEmpty()) return
        val entry = CoreLogEntry(
            id = seq.getAndIncrement(),
            timestampMs = System.currentTimeMillis(),
            level = level,
            tag = tag.trim().uppercase(Locale.US).take(10),
            message = cleaned.take(260)
        )
        synchronized(lock) {
            if (backing.size >= MAX_ENTRIES) {
                backing.removeFirst()
            }
            backing.addLast(entry)
            _entries.value = backing.toList()
        }
    }

    fun info(tag: String, message: String) = log(CoreLogLevel.INFO, tag, message)
    fun ok(tag: String, message: String) = log(CoreLogLevel.OK, tag, message)
    fun warn(tag: String, message: String) = log(CoreLogLevel.WARN, tag, message)
    fun error(tag: String, message: String) = log(CoreLogLevel.ERROR, tag, message)

    fun clear() {
        synchronized(lock) {
            backing.clear()
            _entries.value = emptyList()
        }
    }

    fun exportText(): String {
        val snapshot = _entries.value
        if (snapshot.isEmpty()) return ""
        return snapshot.joinToString("\n") { entry ->
            "[${entry.formattedTime}] [${entry.level.label}] [${entry.tag}] ${entry.message}"
        }
    }
}
