package com.jpn.app

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Bounded, privacy-filtered diagnostics for investigating VPN startup and tile updates.
 * This journal is separate from Android Logcat so users can export it without ADB.
 */
object JpnDiagnostics {
    private const val FILE_NAME = "jpn-startup-diagnostics.txt"
    private const val MAX_BYTES = 256 * 1024L
    private val lock = Any()

    fun record(context: Context, tag: String, message: String, error: Throwable? = null) {
        if (error == null) Log.i(tag, message) else Log.w(tag, message, error)
        val safeMessage = redact(message + (error?.let { " [${it.javaClass.simpleName}]" } ?: "")).take(2000)
        synchronized(lock) {
            runCatching {
                val file = File(context.filesDir, FILE_NAME)
                file.appendText(
                    "[${timestamp()}] [$tag] $safeMessage\n",
                    Charsets.UTF_8
                )
                if (file.length() > MAX_BYTES) {
                    val text = file.readText(Charsets.UTF_8)
                    val keepFrom = (text.length - (MAX_BYTES / 2).toInt()).coerceAtLeast(0)
                    file.writeText(text.substring(keepFrom), Charsets.UTF_8)
                }
            }.onFailure {
                Log.w("JPN-DIAGNOSTICS", "Could not persist diagnostic entry", it)
            }
        }
    }

    fun buildExportText(context: Context): String {
        val file = File(context.filesDir, FILE_NAME)
        val contents = runCatching { file.takeIf { it.exists() }?.readText(Charsets.UTF_8).orEmpty() }
            .getOrDefault("")
        return buildString {
            appendLine("JPN startup diagnostics")
            appendLine("Exported: ${timestamp()}")
            appendLine("Sensitive URLs, IP addresses and UUID-like values are filtered.")
            appendLine()
            append(contents.ifBlank { "Журнал пока пуст." })
        }
    }

    private fun timestamp(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())

    private fun redact(input: String): String {
        var value = input.replace(Regex("https?://\\S+", RegexOption.IGNORE_CASE), "[ссылка скрыта]")
        value = value.replace(
            Regex("(?i)(token|secret|password|private[-_ ]?key|credential)(\\s*[=:]\\s*)\\S+"),
            "$1$2[скрыто]"
        )
        value = value.replace(
            Regex("(?<![\\w.])(?:25[0-5]|2[0-4]\\d|1?\\d?\\d)(?:\\.(?:25[0-5]|2[0-4]\\d|1?\\d?\\d)){3}(?::\\d{1,5})?"),
            "[IP скрыт]"
        )
        value = value.replace(
            Regex("(?i)(?<![0-9a-f:])(?:[0-9a-f]{1,4}:){2,7}[0-9a-f]{0,4}(?:%[\\w.-]+)?(?::\\d{1,5})?(?![0-9a-f:])"),
            "[IPv6 скрыт]"
        )
        value = value.replace(
            Regex("(?i)\\b[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}\\b"),
            "[UUID скрыт]"
        )
        return value
    }
}
