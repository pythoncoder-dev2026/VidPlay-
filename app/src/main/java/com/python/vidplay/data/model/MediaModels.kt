package com.python.vidplay.data.model

import android.net.Uri

enum class LibraryTab {
    VIDEOS,
    FOLDERS,
    AUDIO,
    PLAYLISTS
}

enum class SortOption(val label: String) {
    DATE_DESC("Newest"),
    DATE_ASC("Oldest"),
    NAME_ASC("Name A–Z"),
    NAME_DESC("Name Z–A"),
    SIZE_DESC("Largest"),
    DURATION_DESC("Longest")
}

enum class AspectRatioMode(val label: String, val ratio: String?, val scale: Float) {
    BEST_FIT("Best Fit", null, 0f),
    FIT_SCREEN("Fit Screen", null, -1f),
    FILL("Fill", "FILL", 0f),
    RATIO_16_9("16:9", "16:9", 0f),
    RATIO_4_3("4:3", "4:3", 0f),
    ORIGINAL("Original", null, 1f)
}

enum class SubtitleSizePreset(val label: String, val relFontSize: Int, val scalePercent: Int) {
    SMALL("Small", 19, 75),
    NORMAL("Normal", 16, 100),
    LARGE("Large", 13, 135),
    XL("Extra Large", 10, 175)
}

enum class RepeatMode(val label: String) {
    OFF("Repeat Off"),
    ALL("Repeat All"),
    ONE("Repeat One")
}

enum class SleepTimerMode(val label: String) {
    OFF("Off"),
    MINUTES_15("15 min"),
    MINUTES_30("30 min"),
    MINUTES_45("45 min"),
    MINUTES_60("60 min"),
    CUSTOM("Custom"),
    END_OF_VIDEO("End of video")
}

data class MediaItem(
    val id: Long,
    val uriString: String,
    val filePath: String? = null,
    val displayName: String,
    val title: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val mimeType: String,
    val folderName: String,
    val bucketId: String,
    val isAudio: Boolean,
    val isNetworkStream: Boolean = false,
    val width: Int = 0,
    val height: Int = 0,
    val artist: String? = null,
    val albumId: Long = -1L,
    val isPrivate: Boolean = false
) {
    val uri: Uri get() = Uri.parse(uriString)

    val mediaKey: String
        get() = filePath?.takeIf { it.isNotBlank() } ?: uriString

    val resolutionLabel: String?
        get() = when {
            width >= 3840 || height >= 2160 -> "4K"
            width >= 1920 || height >= 1080 -> "1080p"
            width >= 1280 || height >= 720 -> "720p"
            width > 0 && height > 0 -> "${minOf(width, height)}p"
            else -> null
        }

    val extensionLabel: String
        get() = displayName.substringAfterLast('.', "").uppercase().takeIf { it.length in 2..5 } ?: ""
}

data class MediaFolder(
    val bucketId: String,
    val name: String,
    val itemCount: Int,
    val totalSizeBytes: Long,
    val totalDurationMs: Long,
    val previewUri: String?
)

data class TrackOption(
    val id: Int,
    val name: String,
    val isSelected: Boolean
)
