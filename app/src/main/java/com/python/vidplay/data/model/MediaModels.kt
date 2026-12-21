package com.python.vidplay.data.model

import android.net.Uri

enum class LibraryTab(val label: String) {
    VIDEOS("Videos"),
    FOLDERS("Folders"),
    AUDIO("Audio"),
    PLAYLISTS("Playlists")
}

enum class SortField(val label: String) {
    NAME("Name"),
    DATE_ADDED("Date added"),
    DURATION("Duration"),
    SIZE("Size"),
    RESOLUTION("Resolution")
}

enum class SortOption(val label: String, val field: SortField, val ascending: Boolean) {
    NAME_ASC("Name (A–Z)", SortField.NAME, true),
    NAME_DESC("Name (Z–A)", SortField.NAME, false),
    DATE_DESC("Date added (Newest)", SortField.DATE_ADDED, false),
    DATE_ASC("Date added (Oldest)", SortField.DATE_ADDED, true),
    DURATION_DESC("Duration (Longest)", SortField.DURATION, false),
    DURATION_ASC("Duration (Shortest)", SortField.DURATION, true),
    SIZE_DESC("Size (Largest)", SortField.SIZE, false),
    SIZE_ASC("Size (Smallest)", SortField.SIZE, true),
    RESOLUTION_DESC("Resolution (Highest)", SortField.RESOLUTION, false),
    RESOLUTION_ASC("Resolution (Lowest)", SortField.RESOLUTION, true)
}

enum class ThemeMode(val label: String) {
    SYSTEM("System default"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class ViewMode(val label: String) {
    LIST("List"),
    GRID("Grid")
}

enum class OrientationMode(val label: String) {
    AUTO("Auto-rotate"),
    LANDSCAPE("Lock landscape"),
    PORTRAIT("Lock portrait")
}

enum class SubtitleColorPreset(val label: String, val vlcColorInt: Int, val argbLong: Long) {
    WHITE("White", 0xFFFFFF, 0xFFFFFFFFL),
    YELLOW("Yellow", 0xFFE600, 0xFFFFE600L),
    CYAN("Cyan", 0x22D3EE, 0xFF22D3EEL),
    GREEN("Green", 0x4ADE80, 0xFF4ADE80L)
}

enum class SubtitleBgPreset(val label: String, val vlcOpacity: Int) {
    NONE("None", 0),
    TRANSLUCENT("Translucent", 140),
    OPAQUE("Solid black", 255)
}

enum class PopupSizePreset(val label: String, val widthDp: Int, val heightDp: Int) {
    SMALL("Small", 230, 148),
    MEDIUM("Medium", 300, 196),
    LARGE("Large", 360, 232)
}

enum class SlideshowTransition(val label: String) {
    FADE("Fade"),
    SLIDE("Slide"),
    ZOOM("Zoom"),
    NONE("None")
}

enum class ThumbnailQuality(val label: String, val widthPx: Int, val heightPx: Int, val jpegQuality: Int) {
    LOW("Low (faster)", 240, 135, 65),
    MEDIUM("Balanced", 400, 225, 78),
    HIGH("High", 640, 360, 88)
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

    val resolutionPixels: Long
        get() = width.toLong() * height.toLong()

    val resolutionDimensions: String?
        get() = if (width > 0 && height > 0) "${width}x${height}" else null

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
    val previewUri: String?,
    val previewItems: List<MediaItem> = emptyList()
)

data class TrackOption(
    val id: Int,
    val name: String,
    val isSelected: Boolean
)
