package com.python.vidplay.data.repository

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.python.vidplay.data.local.VidPlayDao
import com.python.vidplay.data.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

sealed class MediaOpResult {
    data object Success : MediaOpResult()
    data class NeedsConsent(val intentSender: IntentSender) : MediaOpResult()
    data class Failed(val message: String) : MediaOpResult()
}

class MediaFileOpsRepository(
    private val context: Context,
    private val dao: VidPlayDao
) {

    fun buildShareIntent(item: MediaItem): Intent? {
        val shareUri: Uri = when {
            item.isPrivate && !item.filePath.isNullOrBlank() -> {
                val file = File(item.filePath)
                if (!file.exists()) return null
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }
            item.uri.scheme == "file" -> {
                val path = item.uri.path ?: return null
                val file = File(path)
                if (!file.exists()) return null
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }
            else -> item.uri
        }

        val mime = item.mimeType.ifBlank { if (item.isAudio) "audio/*" else "video/*" }
        return Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_TITLE, item.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }.let { Intent.createChooser(it, "Share ${item.title}") }
    }

    suspend fun deleteMedia(item: MediaItem): MediaOpResult = withContext(Dispatchers.IO) {
        if (item.isNetworkStream) {
            return@withContext MediaOpResult.Failed("Network streams cannot be deleted from device storage.")
        }

        val uri = item.uri
        if (uri.scheme == "content" && uri.authority == MediaStore.AUTHORITY) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val pi = MediaStore.createDeleteRequest(context.contentResolver, listOf(uri))
                return@withContext MediaOpResult.NeedsConsent(pi.intentSender)
            }
            return@withContext try {
                val rows = context.contentResolver.delete(uri, null, null)
                if (rows > 0) {
                    cleanupDbReferences(item.mediaKey)
                    MediaOpResult.Success
                } else {
                    MediaOpResult.Failed("File could not be deleted.")
                }
            } catch (sec: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && sec is RecoverableSecurityException) {
                    MediaOpResult.NeedsConsent(sec.userAction.actionIntent.intentSender)
                } else {
                    MediaOpResult.Failed(sec.message ?: "Permission denied to delete file.")
                }
            }
        }

        // Direct file path fallback
        val path = item.filePath ?: uri.path
        if (!path.isNullOrBlank()) {
            val file = File(path)
            if (file.exists() && file.delete()) {
                MediaScannerConnection.scanFile(context, arrayOf(path), null, null)
                cleanupDbReferences(item.mediaKey)
                return@withContext MediaOpResult.Success
            }
        }
        MediaOpResult.Failed("Unable to delete file.")
    }

    suspend fun completeDeleteAfterConsent(item: MediaItem): MediaOpResult = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // createDeleteRequest already deleted the item once user granted consent
            cleanupDbReferences(item.mediaKey)
            return@withContext MediaOpResult.Success
        }
        return@withContext try {
            val rows = context.contentResolver.delete(item.uri, null, null)
            if (rows > 0) {
                cleanupDbReferences(item.mediaKey)
                MediaOpResult.Success
            } else {
                MediaOpResult.Failed("Delete failed after consent.")
            }
        } catch (t: Throwable) {
            MediaOpResult.Failed(t.message ?: "Delete failed.")
        }
    }

    suspend fun renameMedia(item: MediaItem, newBaseName: String): MediaOpResult =
        withContext(Dispatchers.IO) {
            val cleanBase = newBaseName.trim().replace(Regex("[/\\\\:*?\"<>|]"), "_")
            if (cleanBase.isEmpty()) {
                return@withContext MediaOpResult.Failed("Name cannot be empty.")
            }
            val ext = item.displayName.substringAfterLast('.', "")
            val finalDisplayName = if (ext.isNotEmpty() && !cleanBase.endsWith(".$ext", ignoreCase = true)) {
                "$cleanBase.$ext"
            } else {
                cleanBase
            }

            val uri = item.uri
            if (uri.scheme == "content" && uri.authority == MediaStore.AUTHORITY) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, finalDisplayName)
                    }
                    // Try direct update first (succeeds for files owned by app), else request write consent
                    return@withContext try {
                        val updated = context.contentResolver.update(uri, values, null, null)
                        if (updated > 0) {
                            dao.updateProgressTitle(item.mediaKey, finalDisplayName.substringBeforeLast('.'))
                            MediaOpResult.Success
                        } else {
                            val pi = MediaStore.createWriteRequest(context.contentResolver, listOf(uri))
                            MediaOpResult.NeedsConsent(pi.intentSender)
                        }
                    } catch (_: SecurityException) {
                        val pi = MediaStore.createWriteRequest(context.contentResolver, listOf(uri))
                        MediaOpResult.NeedsConsent(pi.intentSender)
                    }
                }

                return@withContext try {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, finalDisplayName)
                    }
                    val rows = context.contentResolver.update(uri, values, null, null)
                    if (rows > 0) {
                        dao.updateProgressTitle(item.mediaKey, finalDisplayName.substringBeforeLast('.'))
                        MediaOpResult.Success
                    } else {
                        MediaOpResult.Failed("Unable to rename file.")
                    }
                } catch (sec: SecurityException) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && sec is RecoverableSecurityException) {
                        MediaOpResult.NeedsConsent(sec.userAction.actionIntent.intentSender)
                    } else {
                        MediaOpResult.Failed(sec.message ?: "Permission denied to rename file.")
                    }
                }
            }

            val path = item.filePath ?: uri.path
            if (!path.isNullOrBlank()) {
                val oldFile = File(path)
                val newFile = File(oldFile.parentFile, finalDisplayName)
                if (oldFile.exists() && oldFile.renameTo(newFile)) {
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(path, newFile.absolutePath),
                        null,
                        null
                    )
                    return@withContext MediaOpResult.Success
                }
            }
            MediaOpResult.Failed("Unable to rename file.")
        }

    suspend fun completeRenameAfterConsent(item: MediaItem, newBaseName: String): MediaOpResult =
        withContext(Dispatchers.IO) {
            val cleanBase = newBaseName.trim().replace(Regex("[/\\\\:*?\"<>|]"), "_")
            val ext = item.displayName.substringAfterLast('.', "")
            val finalDisplayName = if (ext.isNotEmpty() && !cleanBase.endsWith(".$ext", ignoreCase = true)) {
                "$cleanBase.$ext"
            } else {
                cleanBase
            }
            return@withContext try {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, finalDisplayName)
                }
                val rows = context.contentResolver.update(item.uri, values, null, null)
                if (rows > 0) {
                    dao.updateProgressTitle(item.mediaKey, finalDisplayName.substringBeforeLast('.'))
                    MediaOpResult.Success
                } else {
                    MediaOpResult.Failed("Rename failed after consent.")
                }
            } catch (t: Throwable) {
                MediaOpResult.Failed(t.message ?: "Rename failed.")
            }
        }

    private suspend fun cleanupDbReferences(mediaKey: String) {
        dao.deleteProgress(mediaKey)
        dao.deleteFavorite(mediaKey)
        dao.deletePlaylistItemsByMediaKey(mediaKey)
    }
}
