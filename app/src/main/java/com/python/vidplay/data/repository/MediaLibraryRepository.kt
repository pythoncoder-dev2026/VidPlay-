package com.python.vidplay.data.repository

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.python.vidplay.data.model.MediaFolder
import com.python.vidplay.data.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class MediaLibraryRepository(private val context: Context) {

    suspend fun scanVideos(): List<MediaItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<MediaItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.BUCKET_ID,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.DATA
        )

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndex(MediaStore.Video.Media.TITLE)
                val durCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
                val dateCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
                val mimeCol = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                val bucketIdCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_ID)
                val bucketNameCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val widthCol = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                val dataCol = cursor.getColumnIndex(MediaStore.Video.Media.DATA)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val displayName = cursor.getSafeString(nameCol) ?: "Video_$id"
                    val title = cursor.getSafeString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.')
                    val durationMs = cursor.getSafeLong(durCol)
                    val sizeBytes = cursor.getSafeLong(sizeCol)
                    val dateAdded = cursor.getSafeLong(dateCol)
                    val mime = cursor.getSafeString(mimeCol) ?: "video/*"
                    val bucketId = cursor.getSafeString(bucketIdCol) ?: "root"
                    val folderName = cursor.getSafeString(bucketNameCol)?.takeIf { it.isNotBlank() }
                        ?: "Internal Storage"
                    val width = cursor.getSafeInt(widthCol)
                    val height = cursor.getSafeInt(heightCol)
                    val path = cursor.getSafeString(dataCol)
                    val uri = ContentUris.withAppendedId(collection, id)

                    if (sizeBytes > 0L || durationMs > 0L) {
                        items.add(
                            MediaItem(
                                id = id,
                                uriString = uri.toString(),
                                filePath = path,
                                displayName = displayName,
                                title = title,
                                durationMs = durationMs,
                                sizeBytes = sizeBytes,
                                dateAddedSec = dateAdded,
                                mimeType = mime,
                                folderName = folderName,
                                bucketId = bucketId,
                                isAudio = false,
                                width = width,
                                height = height
                            )
                        )
                    }
                }
            }
        }
        items
    }

    suspend fun scanAudio(): List<MediaItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<MediaItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DATA
        )

        val selection = "${MediaStore.Audio.Media.DURATION} >= 3000"

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val durCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val dateCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val displayName = cursor.getSafeString(nameCol) ?: "Audio_$id"
                    val title = cursor.getSafeString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.')
                    val durationMs = cursor.getSafeLong(durCol)
                    val sizeBytes = cursor.getSafeLong(sizeCol)
                    val dateAdded = cursor.getSafeLong(dateCol)
                    val mime = cursor.getSafeString(mimeCol) ?: "audio/*"
                    val artist = cursor.getSafeString(artistCol)?.takeIf { it != "<unknown>" }
                    val albumId = cursor.getSafeLong(albumIdCol, -1L)
                    val path = cursor.getSafeString(dataCol)
                    val folderName = path?.let { File(it).parentFile?.name } ?: "Audio"
                    val uri = ContentUris.withAppendedId(collection, id)

                    items.add(
                        MediaItem(
                            id = id,
                            uriString = uri.toString(),
                            filePath = path,
                            displayName = displayName,
                            title = title,
                            durationMs = durationMs,
                            sizeBytes = sizeBytes,
                            dateAddedSec = dateAdded,
                            mimeType = mime,
                            folderName = folderName,
                            bucketId = folderName,
                            isAudio = true,
                            artist = artist,
                            albumId = albumId
                        )
                    )
                }
            }
        }
        items
    }

    fun groupIntoFolders(videos: List<MediaItem>): List<MediaFolder> {
        return videos
            .groupBy { it.bucketId }
            .map { (bucketId, list) ->
                val first = list.first()
                MediaFolder(
                    bucketId = bucketId,
                    name = first.folderName,
                    itemCount = list.size,
                    totalSizeBytes = list.sumOf { it.sizeBytes },
                    totalDurationMs = list.sumOf { it.durationMs },
                    previewUri = first.uriString,
                    previewItems = list.take(4)
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    suspend fun resolveExternalUri(uri: Uri): MediaItem = withContext(Dispatchers.IO) {
        val scheme = uri.scheme?.lowercase() ?: ""
        if (scheme in setOf("http", "https", "rtsp", "rtmp", "mms", "udp")) {
            val rawName = uri.lastPathSegment?.takeIf { it.isNotBlank() } ?: uri.host ?: "Network Stream"
            return@withContext MediaItem(
                id = uri.toString().hashCode().toLong(),
                uriString = uri.toString(),
                filePath = null,
                displayName = rawName,
                title = rawName,
                durationMs = 0L,
                sizeBytes = 0L,
                dateAddedSec = System.currentTimeMillis() / 1000L,
                mimeType = "video/*",
                folderName = "Network Stream",
                bucketId = "network",
                isAudio = false,
                isNetworkStream = true
            )
        }

        var displayName = "Media"
        var sizeBytes = 0L
        var mimeType = context.contentResolver.getType(uri) ?: ""

        if (scheme == "file") {
            val file = uri.path?.let { File(it) }
            if (file != null) {
                displayName = file.name
                sizeBytes = file.length()
            }
        } else {
            runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) {
                            c.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                        }
                        if (sizeIdx >= 0 && !c.isNull(sizeIdx)) {
                            sizeBytes = c.getLong(sizeIdx)
                        }
                    }
                }
            }
            if (displayName == "Media") {
                DocumentFile.fromSingleUri(context, uri)?.name?.let { displayName = it }
            }
        }

        if (mimeType.isBlank()) {
            mimeType = guessMimeFromExtension(displayName)
        }
        val isAudio = mimeType.startsWith("audio/") || isAudioExtension(displayName)

        var durationMs = 0L
        var width = 0
        var height = 0
        runCatching {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            retriever.release()
        }

        MediaItem(
            id = uri.toString().hashCode().toLong(),
            uriString = uri.toString(),
            filePath = if (scheme == "file") uri.path else null,
            displayName = displayName,
            title = displayName.substringBeforeLast('.').ifBlank { displayName },
            durationMs = durationMs,
            sizeBytes = sizeBytes,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            mimeType = mimeType,
            folderName = "External",
            bucketId = "external",
            isAudio = isAudio,
            isNetworkStream = false,
            width = width,
            height = height
        )
    }

    /**
     * Searches for a matching sidecar .srt (or .ass/.vtt) subtitle file for [item]
     * using direct filesystem access (when permitted) and MediaStore.Files fallback.
     * Copies content:// subtitle into app cache so libVLC can load it reliably.
     */
    suspend fun findMatchingSubtitleUri(item: MediaItem): String? = withContext(Dispatchers.IO) {
        if (item.isAudio || item.isNetworkStream) return@withContext null
        val baseName = item.displayName.substringBeforeLast('.')
        if (baseName.isBlank()) return@withContext null

        // 1. Direct filesystem check when filePath is readable
        item.filePath?.let { path ->
            runCatching {
                val videoFile = File(path)
                val parent = videoFile.parentFile
                if (parent != null && parent.exists() && parent.canRead()) {
                    val candidates = parent.listFiles()?.filter { file ->
                        file.isFile && file.canRead() &&
                            file.extension.lowercase() in setOf("srt", "ass", "ssa", "vtt") &&
                            file.nameWithoutExtension.equals(baseName, ignoreCase = true) ||
                            (file.isFile && file.canRead() &&
                                file.extension.lowercase() == "srt" &&
                                file.nameWithoutExtension.startsWith("$baseName.", ignoreCase = true))
                    }.orEmpty()
                    val best = candidates.firstOrNull {
                        it.nameWithoutExtension.equals(baseName, ignoreCase = true)
                    } ?: candidates.firstOrNull()
                    if (best != null) {
                        return@withContext Uri.fromFile(best).toString()
                    }
                }
            }
        }

        // 2. MediaStore.Files fallback (works on Scoped Storage when sidecar is indexed)
        if (item.bucketId.isNotBlank() && item.bucketId != "external") {
            runCatching {
                val filesUri = MediaStore.Files.getContentUri("external")
                val projection = arrayOf(
                    MediaStore.Files.FileColumns._ID,
                    MediaStore.Files.FileColumns.DISPLAY_NAME
                )
                val selection =
                    "${MediaStore.Files.FileColumns.BUCKET_ID} = ? AND ${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?"
                val args = arrayOf(item.bucketId, "$baseName%.srt")
                context.contentResolver.query(filesUri, projection, selection, args, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val subId = cursor.getLong(0)
                            val subName = cursor.getString(1) ?: "$baseName.srt"
                            val contentUri = ContentUris.withAppendedId(filesUri, subId)
                            return@withContext copySubtitleToCache(contentUri, subName)
                        }
                    }
            }
        }
        null
    }

    suspend fun copySubtitleToCache(uri: Uri, preferredName: String? = null): String? =
        withContext(Dispatchers.IO) {
            if (uri.scheme?.lowercase() == "file") {
                return@withContext uri.toString()
            }
            runCatching {
                val subDir = File(context.cacheDir, "subtitles").apply { mkdirs() }
                val rawName = preferredName
                    ?: DocumentFile.fromSingleUri(context, uri)?.name
                    ?: "external_${System.currentTimeMillis()}.srt"
                val safeName = rawName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val outFile = File(subDir, safeName)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(outFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext null
                Uri.fromFile(outFile).toString()
            }.getOrNull()
        }

    private fun guessMimeFromExtension(name: String): String {
        return when (name.substringAfterLast('.', "").lowercase()) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "avi" -> "video/x-msvideo"
            "flv" -> "video/x-flv"
            "wmv" -> "video/x-ms-wmv"
            "ts", "m2ts" -> "video/mp2t"
            "webm" -> "video/webm"
            "mov" -> "video/quicktime"
            "3gp" -> "video/3gpp"
            "mp3" -> "audio/mpeg"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "aac", "m4a" -> "audio/mp4"
            "ogg", "opus" -> "audio/ogg"
            else -> "video/*"
        }
    }

    private fun isAudioExtension(name: String): Boolean {
        return name.substringAfterLast('.', "").lowercase() in
            setOf("mp3", "flac", "wav", "aac", "m4a", "ogg", "opus", "wma", "alac")
    }

    private fun Cursor.getSafeString(col: Int): String? =
        if (col >= 0 && !isNull(col)) getString(col) else null

    private fun Cursor.getSafeLong(col: Int, default: Long = 0L): Long =
        if (col >= 0 && !isNull(col)) getLong(col) else default

    private fun Cursor.getSafeInt(col: Int, default: Int = 0): Int =
        if (col >= 0 && !isNull(col)) getInt(col) else default
}
