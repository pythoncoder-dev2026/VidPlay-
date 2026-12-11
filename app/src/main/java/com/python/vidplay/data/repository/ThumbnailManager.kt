package com.python.vidplay.data.repository

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import com.python.vidplay.data.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ThumbnailManager(private val context: Context) {

    private val cache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 1024 / 10).toInt().coerceAtLeast(8 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun getCached(key: String): Bitmap? = cache.get(key)

    suspend fun loadThumbnail(item: MediaItem): Bitmap? {
        val key = item.uriString
        cache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            val bmp = if (item.isAudio) {
                loadAudioArt(item)
            } else {
                loadVideoThumb(item)
            }
            if (bmp != null) {
                cache.put(key, bmp)
            }
            bmp
        }
    }

    private fun loadVideoThumb(item: MediaItem): Bitmap? {
        val uri = item.uri
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                return context.contentResolver.loadThumbnail(uri, Size(360, 220), null)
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
            retriever.setDataSource(context, uri)
            val frame = retriever.getFrameAtTime(1_500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
            retriever.release()
            frame
        }.getOrNull()
    }

    private fun loadAudioArt(item: MediaItem): Bitmap? {
        if (item.albumId > 0L) {
            val albumArtUri = ContentUris.withAppendedId(
                Uri.parse("content://media/external/audio/albumart"),
                item.albumId
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    return context.contentResolver.loadThumbnail(albumArtUri, Size(240, 240), null)
                }
            }
            runCatching {
                context.contentResolver.openInputStream(albumArtUri)?.use { stream ->
                    return BitmapFactory.decodeStream(stream)
                }
            }
        }
        return runCatching {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, item.uri)
            val bytes = retriever.embeddedPicture
            retriever.release()
            bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
        }.getOrNull()
    }
}
