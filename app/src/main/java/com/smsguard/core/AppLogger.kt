package com.smsguard.core

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

object AppLogger {
    private const val PREFIX = "SmsGuard"
    private const val MAX_ENTRIES = 200
    private val lock = ReentrantLock()
    private val entries = ArrayDeque<String>()
    private val formatter = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
    @Volatile
    private var logFile: File? = null

    fun init(context: Context) {
        logFile = File(context.applicationContext.filesDir, "debug-log.txt")
    }

    fun info(tag: String, message: String) {
        append("INFO", tag, message, null)
        Log.i("$PREFIX-$tag", message)
    }

    fun warn(tag: String, message: String, throwable: Throwable? = null) {
        append("WARN", tag, message, throwable)
        Log.w("$PREFIX-$tag", message, throwable)
    }

    fun error(tag: String, message: String, throwable: Throwable? = null) {
        append("ERROR", tag, message, throwable)
        Log.e("$PREFIX-$tag", message, throwable)
    }

    fun snapshot(): String = lock.withLock {
        val fileContent = logFile?.takeIf { it.exists() }?.readText().orEmpty().trim()
        if (fileContent.isNotBlank()) {
            fileContent
        } else {
            entries.joinToString(separator = "\n")
        }
    }

    fun clear() {
        lock.withLock {
            entries.clear()
            logFile?.writeText("")
        }
    }

    private fun append(
        level: String,
        tag: String,
        message: String,
        throwable: Throwable?,
    ) {
        lock.withLock {
            val line = buildString {
                append(formatter.format(Date()))
                append(" [")
                append(level)
                append("] ")
                append(tag)
                append(" - ")
                append(message)
                throwable?.let {
                    append(" | ")
                    append(it::class.java.simpleName)
                    append(": ")
                    append(it.message.orEmpty())
                }
            }
            if (entries.size >= MAX_ENTRIES) {
                entries.removeFirst()
            }
            entries.addLast(line)
            logFile?.let { file ->
                runCatching {
                    val current = if (file.exists()) file.readLines() else emptyList()
                    val updated = (current + line).takeLast(MAX_ENTRIES)
                    file.writeText(updated.joinToString(separator = "\n"))
                }
            }
        }
    }
}
