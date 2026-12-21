package com.python.vidplay.data.repository

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import com.python.vidplay.data.model.MediaItem
import com.python.vidplay.data.model.ThumbnailQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

data class DetailedMediaInfo(
    val path: String,
    val sizeBytes: Long,
    val format: String,
    val resolution: String,
    val videoCodec: String,
    val audioCodec: String,
    val durationMs: Long,
    val dateAddedSec: Long
)

class ThumbnailManager(private val context: Context) {

    @Volatile
    private var quality: ThumbnailQuality = ThumbnailQuality.MEDIUM

    private val diskCacheDir: File
        get() = File(context.cacheDir, "thumbnails").apply { if (!exists()) mkdirs() }

    private val memoryCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 1024 / 10).toInt().coerceAtLeast(8 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun updateQuality(newQuality: ThumbnailQuality) {
        if (quality != newQuality) {
            quality = newQuality
            memoryCache.evictAll()
        }
    }

    private fun cacheKey(uriString: String): String = "${quality.name}:$uriString"

    private fun diskFileFor(key: String): File {
        val md = MessageDigest.getInstance("SHA-1")
        val hex = md.digest(key.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(diskCacheDir, "$hex.jpg")
    }

    fun getCached(uriString: String): Bitmap? = memoryCache.get(cacheKey(uriString))

    suspend fun loadThumbnail(item: MediaItem): Bitmap? {
        val key = cacheKey(item.uriString)
        memoryCache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            val file = diskFileFor(key)
            if (file.exists() && file.length() > 0L) {
                val diskBmp = runCatching {
                    BitmapFactory.decodeFile(file.absolutePath)
                }.getOrNull()
                if (diskBmp != null) {
                    memoryCache.put(key, diskBmp)
                    return@withContext diskBmp
                }
            }

            val bmp = if (item.isAudio) {
                loadAudioArt(item)
            } else {
                loadVideoThumb(item)
            }

            if (bmp != null) {
                val scaled = downsampleIfNeeded(bmp, quality.widthPx, quality.heightPx)
                memoryCache.put(key, scaled)
                runCatching {
                    FileOutputStream(file).use { out ->
                        scaled.compress(Bitmap.CompressFormat.JPEG, quality.jpegQuality, out)
                    }
                }
                scaled
            } else {
                null
            }
        }
    }

    private fun downsampleIfNeeded(src: Bitmap, maxW: Int, maxH: Int): Bitmap {
        if (src.width <= maxW && src.height <= maxH) return src
        val ratio = minOf(maxW.toFloat() / src.width.toFloat(), maxH.toFloat() / src.height.toFloat())
        val targetW = (src.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, targetW, targetH, true).also {
            if (it !== src) src.recycle()
        }
    }

    private fun loadVideoThumb(item: MediaItem): Bitmap? {
        val uri = item.uri
        val q = quality
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                return context.contentResolver.loadThumbnail(uri, Size(q.widthPx, q.heightPx), null)
            }
        }
        @Suppress("DEPRECATION")
        if (item.id > 0L) {
            runCatching {
                val thumb = MediaStore.Video.Thumbnails.getThumbnail(
                    context.contentResolver,
                    item.id,
                    MediaStore.Video.Thumbnails.MINI_KIND,
                    null
                )
                if (thumb != null) return thumb
            }
        }
        return runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                if (!item.filePath.isNullOrBlank() && File(item.filePath).canRead()) {
                    retriever.setDataSource(item.filePath)
                } else {
                    retriever.setDataSource(context, uri)
                }
                retriever.getFrameAtTime(1_500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.frameAtTime
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrNull()
    }

    private fun loadAudioArt(item: MediaItem): Bitmap? {
        val q = quality
        if (item.albumId > 0L) {
            val albumArtUri = ContentUris.withAppendedId(
                Uri.parse("content://media/external/audio/albumart"),
                item.albumId
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    return context.contentResolver.loadThumbnail(albumArtUri, Size(q.heightPx, q.heightPx), null)
                }
            }
            runCatching {
                context.contentResolver.openInputStream(albumArtUri)?.use { stream ->
                    return decodeSampledBytes(stream.readBytes(), q.heightPx, q.heightPx)
                }
            }
        }
        return runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, item.uri)
                val bytes = retriever.embeddedPicture
                bytes?.let { decodeSampledBytes(it, q.heightPx, q.heightPx) }
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrNull()
    }

    private fun decodeSampledBytes(bytes: ByteArray, reqW: Int, reqH: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / sample > reqW * 2 || bounds.outHeight / sample > reqH * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    suspend fun getCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        val files = diskCacheDir.listFiles() ?: return@withContext 0L
        files.sumOf { it.length() }
    }

    suspend fun clearCache(): Long = withContext(Dispatchers.IO) {
        memoryCache.evictAll()
        val files = diskCacheDir.listFiles() ?: return@withContext 0L
        var freed = 0L
        files.forEach { file ->
            freed += file.length()
            file.delete()
        }
        freed
    }

    suspend fun inspectMediaInfo(item: MediaItem): DetailedMediaInfo = withContext(Dispatchers.IO) {
        var videoCodec = "Unknown"
        var audioCodec = "Unknown"
        var width = item.width
        var height = item.height
        var duration = item.durationMs

        if (!item.isNetworkStream) {
            runCatching {
                val extractor = MediaExtractor()
                try {
                    if (!item.filePath.isNullOrBlank() && File(item.filePath).canRead()) {
                        extractor.setDataSource(item.filePath)
                    } else {
                        extractor.setDataSource(context, item.uri, null)
                    }
                    for (i in 0 until extractor.trackCount) {
                        val format = extractor.getTrackFormat(i)
                        val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                        if (mime.startsWith("video/") && videoCodec == "Unknown") {
                            videoCodec = friendlyCodec(mime)
                            if (width <= 0 && format.containsKey(MediaFormat.KEY_WIDTH)) {
                                width = format.getInteger(MediaFormat.KEY_WIDTH)
                            }
                            if (height <= 0 && format.containsKey(MediaFormat.KEY_HEIGHT)) {
                                height = format.getInteger(MediaFormat.KEY_HEIGHT)
                            }
                            if (duration <= 0L && format.containsKey(MediaFormat.KEY_DURATION)) {
                                duration = format.getLong(MediaFormat.KEY_DURATION) / 1000L
                            }
                        } else if (mime.startsWith("audio/") && audioCodec == "Unknown") {
                            audioCodec = friendlyCodec(mime)
                        }
                    }
                } finally {
                    runCatching { extractor.release() }
                }
            }
        }

        DetailedMediaInfo(
            path = item.filePath ?: item.uriString,
            sizeBytes = item.sizeBytes,
            format = item.extensionLabel.ifBlank { item.mimeType.substringAfterLast('/').uppercase() },
            resolution = if (width > 0 && height > 0) "${width}x${height}" else if (item.isAudio) "Audio" else "Unknown",
            videoCodec = if (item.isAudio) "—" else videoCodec,
            audioCodec = audioCodec,
            durationMs = duration,
            dateAddedSec = item.dateAddedSec
        )
    }

    private fun friendlyCodec(mime: String): String = when (mime.lowercase()) {
        "video/avc" -> "H.264 (AVC)"
        "video/hevc" -> "H.265 (HEVC)"
        "video/x-vnd.on2.vp9" -> "VP9"
        "video/x-vnd.on2.vp8" -> "VP8"
        "video/av01" -> "AV1"
        "video/mp4v-es" -> "MPEG-4"
        "audio/mp4a-latm" -> "AAC"
        "audio/mpeg" -> "MP3"
        "audio/flac" -> "FLAC"
        "audio/opus" -> "Opus"
        "audio/vorbis" -> "Vorbis"
        "audio/ac3" -> "AC-3"
        "audio/eac3" -> "E-AC-3"
        else -> mime.substringAfterLast('/').uppercase()
    }
}
