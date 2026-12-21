package com.python.vidplay.util

import java.util.Locale
import kotlin.math.abs

object FormatUtils {

    fun formatDuration(ms: Long): String {
        if (ms <= 0L) return "00:00"
        val totalSeconds = ms / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    /**
     * Compact duration for video list rows matching the reference screenshot:
     * e.g. "4min", "1h 20min", "2h", "45s".
     */
    fun formatCompactDuration(ms: Long): String {
        if (ms <= 0L) return "—"
        val totalSeconds = ms / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return when {
            hours > 0L && minutes > 0L -> "${hours}h ${minutes}min"
            hours > 0L -> "${hours}h"
            minutes > 0L -> "${minutes}min"
            else -> "${seconds}s"
        }
    }

    fun formatDelta(deltaMs: Long): String {
        val sign = if (deltaMs >= 0) "+" else "-"
        return "$sign${formatDuration(abs(deltaMs))}"
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun formatDateAdded(epochSec: Long): String {
        if (epochSec <= 0L) return "Unknown"
        val sdf = java.text.SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        return sdf.format(java.util.Date(epochSec * 1000L))
    }

    /**
     * Splits a filename into base name and extension (including dot) so the
     * extension always stays visible when the name is ellipsized in the middle.
     */
    fun splitFileName(displayName: String): Pair<String, String> {
        val dotIndex = displayName.lastIndexOf('.')
        if (dotIndex <= 0 || dotIndex >= displayName.lastIndex) {
            return displayName to ""
        }
        val ext = displayName.substring(dotIndex)
        return if (ext.length in 2..6) {
            displayName.substring(0, dotIndex) to ext
        } else {
            displayName to ""
        }
    }

    fun isValidStreamUrl(input: String): Boolean {
        val trimmed = input.trim().lowercase(Locale.US)
        return trimmed.startsWith("http://") ||
            trimmed.startsWith("https://") ||
            trimmed.startsWith("rtsp://") ||
            trimmed.startsWith("rtmp://") ||
            trimmed.startsWith("udp://") ||
            trimmed.startsWith("mms://")
    }
}
