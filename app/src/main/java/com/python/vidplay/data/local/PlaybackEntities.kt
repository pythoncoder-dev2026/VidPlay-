package com.python.vidplay.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.python.vidplay.data.model.MediaItem

@Entity(tableName = "playback_progress")
data class PlaybackProgressEntity(
    @PrimaryKey val mediaKey: String,
    val uriString: String,
    val title: String,
    val positionMs: Long,
    val durationMs: Long,
    val subtitleUri: String? = null,
    val subtitleDelayUs: Long = 0L,
    val subtitleSizeOrdinal: Int = 1,
    val playbackSpeed: Float = 1.0f,
    val lastPlayedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "stream_history")
data class StreamHistoryEntity(
    @PrimaryKey val url: String,
    val title: String,
    val lastPlayedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val mediaKey: String,
    val uriString: String,
    val filePath: String?,
    val title: String,
    val displayName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val mimeType: String,
    val folderName: String,
    val isAudio: Boolean,
    val artist: String?,
    val addedAtMs: Long = System.currentTimeMillis()
) {
    fun toMediaItem(): MediaItem = MediaItem(
        id = mediaKey.hashCode().toLong(),
        uriString = uriString,
        filePath = filePath,
        displayName = displayName,
        title = title,
        durationMs = durationMs,
        sizeBytes = sizeBytes,
        dateAddedSec = addedAtMs / 1000L,
        mimeType = mimeType,
        folderName = folderName,
        bucketId = "favorites",
        isAudio = isAudio,
        artist = artist
    )
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_items",
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["playlistId"])]
)
data class PlaylistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val playlistId: Long,
    val mediaKey: String,
    val uriString: String,
    val filePath: String?,
    val title: String,
    val displayName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val mimeType: String,
    val folderName: String,
    val isAudio: Boolean,
    val artist: String?,
    val positionOrder: Int
) {
    fun toMediaItem(): MediaItem = MediaItem(
        id = id,
        uriString = uriString,
        filePath = filePath,
        displayName = displayName,
        title = title,
        durationMs = durationMs,
        sizeBytes = sizeBytes,
        dateAddedSec = 0L,
        mimeType = mimeType,
        folderName = folderName,
        bucketId = "playlist_$playlistId",
        isAudio = isAudio,
        artist = artist
    )
}

@Entity(tableName = "private_files")
data class PrivateFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val privatePath: String,
    val originalUri: String?,
    val originalName: String,
    val title: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val isAudio: Boolean,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val sha256: String,
    val addedAtMs: Long = System.currentTimeMillis()
) {
    fun toMediaItem(): MediaItem = MediaItem(
        id = id,
        uriString = android.net.Uri.fromFile(java.io.File(privatePath)).toString(),
        filePath = privatePath,
        displayName = originalName,
        title = title,
        durationMs = durationMs,
        sizeBytes = sizeBytes,
        dateAddedSec = addedAtMs / 1000L,
        mimeType = mimeType,
        folderName = "Private Vault",
        bucketId = "private_vault",
        isAudio = isAudio,
        width = width,
        height = height,
        isPrivate = true
    )
}
