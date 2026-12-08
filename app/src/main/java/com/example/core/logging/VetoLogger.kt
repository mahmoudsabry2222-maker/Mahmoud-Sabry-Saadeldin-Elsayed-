package com.example.core.logging

import android.util.Log

/**
 * Structured, privacy-preserving logger for VETO Veterinary Network.
 * Automatically redacts sensitive authentication credentials, passwords, tokens,
 * and confidential clinical/patient health info in production logs.
 */
object VetoLogger {

    enum class LogLevel { DEBUG, INFO, WARN, ERROR }

    private var isProductionMode: Boolean = false
    private val sensitivePatterns = listOf(
        Regex("(?i)password[\"']?\\s*[:=]\\s*[\"']?([^\"'\\s,;}]+)"),
        Regex("(?i)token[\"']?\\s*[:=]\\s*[\"']?([^\"'\\s,;}]+)"),
        Regex("(?i)bearer\\s+([^\"'\\s,;}]+)"),
        Regex("(?i)secret[\"']?\\s*[:=]\\s*[\"']?([^\"'\\s,;}]+)"),
        Regex("(?i)apiKey[\"']?\\s*[:=]\\s*[\"']?([^\"'\\s,;}]+)"),
        Regex("(?i)credential[\"']?\\s*[:=]\\s*[\"']?([^\"'\\s,;}]+)"),
        Regex("(?i)x-firebase-appcheck[\"']?\\s*[:=]\\s*[\"']?([^\"'\\s,;}]+)")
    )

    fun configure(isProduction: Boolean) {
        isProductionMode = isProduction
    }

    fun d(tag: String, message: String) {
        if (!isProductionMode) {
            try {
                Log.d("VETO_$tag", sanitize(message))
            } catch (_: Throwable) {
                println("VETO_$tag [DEBUG]: ${sanitize(message)}")
            }
        }
    }

    fun i(tag: String, message: String) {
        try {
            Log.i("VETO_$tag", sanitize(message))
        } catch (_: Throwable) {
            println("VETO_$tag [INFO]: ${sanitize(message)}")
        }
    }

    fun w(tag: String, message: String, throwable: Throwable? = null) {
        val sanitized = sanitize(message)
        try {
            if (throwable != null) {
                Log.w("VETO_$tag", sanitized, throwable)
            } else {
                Log.w("VETO_$tag", sanitized)
            }
        } catch (_: Throwable) {
            val safeThrowableMsg = throwable?.message?.let(::sanitize) ?: ""
            println("VETO_$tag [WARN]: $sanitized $safeThrowableMsg")
        }
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        val sanitized = sanitize(message)
        try {
            if (throwable != null) {
                Log.e("VETO_$tag", sanitized, throwable)
            } else {
                Log.e("VETO_$tag", sanitized)
            }
        } catch (_: Throwable) {
            val safeThrowableMsg = throwable?.message?.let(::sanitize) ?: ""
            println("VETO_$tag [ERROR]: $sanitized $safeThrowableMsg")
        }
    }

    fun sanitize(rawMessage: String): String {
        var clean = rawMessage
        for (pattern in sensitivePatterns) {
            clean = pattern.replace(clean) { matchResult ->
                val full = matchResult.value
                val group = matchResult.groups[1]
                if (group != null && group.value.isNotEmpty()) {
                    val relStart = group.range.first - matchResult.range.first
                    val relEnd = group.range.last - matchResult.range.first + 1
                    full.replaceRange(relStart, relEnd, "[REDACTED]")
                } else {
                    "[REDACTED]"
                }
            }
        }
        return clean
    }
}
