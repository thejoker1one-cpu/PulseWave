package com.example.musicplayer.utils

import android.util.Log

/**
 * Structured application logger that masks bearer tokens and works safely
 * both on Android devices and in pure JVM unit tests.
 */
object AppLogger {
    private const val TAG_PREFIX = "PulseWave"

    private val tokenPattern = Regex(
        pattern = "(Bearer\\s+)[A-Za-z0-9._~+/-]+=*",
        option = RegexOption.IGNORE_CASE
    )

    fun d(tag: String, message: String) {
        safeLog(Log.DEBUG, tag, maskSensitive(message), null)
    }

    fun i(tag: String, message: String) {
        safeLog(Log.INFO, tag, maskSensitive(message), null)
    }

    fun w(tag: String, message: String, throwable: Throwable? = null) {
        safeLog(Log.WARN, tag, maskSensitive(message), throwable)
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        safeLog(Log.ERROR, tag, maskSensitive(message), throwable)
    }

    fun maskSensitive(input: String): String =
        tokenPattern.replace(input, "$1***")

    private fun safeLog(priority: Int, tag: String, message: String, throwable: Throwable?) {
        runCatching {
            val fullTag = "$TAG_PREFIX/$tag"
            when (priority) {
                Log.DEBUG -> Log.d(fullTag, message, throwable)
                Log.INFO -> Log.i(fullTag, message, throwable)
                Log.WARN -> Log.w(fullTag, message, throwable)
                else -> Log.e(fullTag, message, throwable)
            }
        }
    }
}
