package com.example.util

import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import android.provider.DocumentsContract
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

object Formatters {
    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return if (digitGroups == 0) {
            "$bytes B"
        } else {
            String.format(Locale.US, "%.1f %s", value, units[digitGroups])
        }
    }

    fun formatTimestampSeconds(seconds: Long): String {
        if (seconds <= 0L) return "—"
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(seconds * 1000L))
    }

    fun formatTimestampMillis(millis: Long): String {
        if (millis <= 0L) return "—"
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(millis))
    }

    fun formatDurationMs(durationMs: Long): String {
        if (durationMs <= 0L) return "00:00"
        val totalSec = durationMs / 1000L
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    fun extractSafFolderLabel(uri: Uri): String {
        return try {
            val docId = DocumentsContract.getTreeDocumentId(uri)
            docId.substringAfter(':', docId).ifBlank { uri.lastPathSegment ?: "Selected Folder" }
        } catch (_: Exception) {
            uri.lastPathSegment ?: "Selected Folder"
        }
    }
}

object LocaleHelper {
    fun createLocalizedContext(base: Context, languageCode: String): Context {
        val targetLocale = when (languageCode) {
            "en" -> Locale("en")
            "ur" -> Locale("ur")
            else -> base.resources.configuration.locales[0] ?: Locale.getDefault()
        }
        val config = Configuration(base.resources.configuration)
        config.setLocale(targetLocale)
        config.setLayoutDirection(targetLocale)
        return base.createConfigurationContext(config)
    }

    fun isRtlLanguage(languageCode: String, systemLocale: Locale = Locale.getDefault()): Boolean {
        return when (languageCode) {
            "ur" -> true
            "en" -> false
            else -> systemLocale.language == "ur" || systemLocale.language == "ar"
        }
    }
}
