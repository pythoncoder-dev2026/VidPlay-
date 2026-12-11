package com.python.vidplay.data.repository

import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.python.vidplay.data.local.PrivateFileEntity
import com.python.vidplay.data.local.VidPlayDao
import com.python.vidplay.data.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

sealed class MoveToVaultResult {
    data class MovedAndDeletedOriginal(val entry: PrivateFileEntity) : MoveToVaultResult()
    data class CopiedNeedsConsentToDelete(
        val entry: PrivateFileEntity,
        val consentSender: IntentSender,
        val originalUri: Uri
    ) : MoveToVaultResult()
    data class CopiedOriginalKept(val entry: PrivateFileEntity, val reason: String) : MoveToVaultResult()
    data class Failed(val error: String) : MoveToVaultResult()
}

sealed class RestoreFromVaultResult {
    data class Success(val restoredUri: String) : RestoreFromVaultResult()
    data class Failed(val error: String) : RestoreFromVaultResult()
}

class PrivateVaultRepository(
    private val context: Context,
    private val dao: VidPlayDao,
    private val mediaFileOpsRepository: MediaFileOpsRepository
) {
    val privateFiles: Flow<List<PrivateFileEntity>> = dao.observePrivateFiles()

    private val vaultDir: File
        get() = File(context.filesDir, "private_vault").apply { mkdirs() }

    suspend fun moveToPrivateVault(item: MediaItem): MoveToVaultResult = withContext(Dispatchers.IO) {
        if (item.isNetworkStream || item.isPrivate) {
            return@withContext MoveToVaultResult.Failed("Only local device media can be moved to the Private Folder.")
        }

        val safeName = item.displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val destFile = File(vaultDir, "${UUID.randomUUID()}_$safeName")

        try {
            val (copiedBytes, copyHash) = context.contentResolver.openInputStream(item.uri)?.use { input ->
                copyAndHash(input, destFile)
            } ?: return@withContext MoveToVaultResult.Failed("Unable to read source file.")

            if (copiedBytes <= 0L || !destFile.exists() || destFile.length() != copiedBytes) {
                destFile.delete()
                return@withContext MoveToVaultResult.Failed("Copy verification failed (size mismatch).")
            }

            // Re-read the copied file to verify integrity before touching the original
            val verifiedHash = computeFileSha256(destFile)
            if (verifiedHash != copyHash) {
                destFile.delete()
                return@withContext MoveToVaultResult.Failed("Copy verification failed (checksum mismatch).")
            }

            val entity = PrivateFileEntity(
                privatePath = destFile.absolutePath,
                originalUri = item.uriString,
                originalName = item.displayName,
                title = item.title,
                durationMs = item.durationMs,
                sizeBytes = copiedBytes,
                isAudio = item.isAudio,
                width = item.width,
                height = item.height,
                mimeType = item.mimeType,
                sha256 = verifiedHash
            )
            val id = dao.insertPrivateFile(entity)
            val savedEntity = entity.copy(id = id)

            // Now safely delete original
            return@withContext when (val del = mediaFileOpsRepository.deleteMedia(item)) {
                is MediaOpResult.Success -> MoveToVaultResult.MovedAndDeletedOriginal(savedEntity)
                is MediaOpResult.NeedsConsent -> MoveToVaultResult.CopiedNeedsConsentToDelete(
                    entry = savedEntity,
                    consentSender = del.intentSender,
                    originalUri = item.uri
                )
                is MediaOpResult.Failed -> MoveToVaultResult.CopiedOriginalKept(
                    entry = savedEntity,
                    reason = del.message
                )
            }
        } catch (t: Throwable) {
            destFile.delete()
            MoveToVaultResult.Failed(t.message ?: "Failed to move file to Private Folder.")
        }
    }

    suspend fun restoreFromPrivateVault(entry: PrivateFileEntity): RestoreFromVaultResult =
        withContext(Dispatchers.IO) {
            val srcFile = File(entry.privatePath)
            if (!srcFile.exists()) {
                dao.deletePrivateFile(entry.id)
                return@withContext RestoreFromVaultResult.Failed("Private file missing on disk.")
            }

            try {
                val expectedHash = computeFileSha256(srcFile)
                val expectedSize = srcFile.length()

                val restoredUriString = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val collection = if (entry.isAudio) {
                        MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    } else {
                        MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    }
                    val relDir = if (entry.isAudio) {
                        "${Environment.DIRECTORY_MUSIC}/vidPlay"
                    } else {
                        "${Environment.DIRECTORY_MOVIES}/vidPlay"
                    }
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, entry.originalName)
                        put(MediaStore.MediaColumns.MIME_TYPE, entry.mimeType)
                        put(MediaStore.MediaColumns.RELATIVE_PATH, relDir)
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                    val targetUri = context.contentResolver.insert(collection, values)
                        ?: return@withContext RestoreFromVaultResult.Failed("Unable to create destination media entry.")

                    try {
                        context.contentResolver.openOutputStream(targetUri)?.use { out ->
                            FileInputStream(srcFile).use { input -> input.copyTo(out) }
                        } ?: throw IllegalStateException("Unable to open output stream")

                        val actualHash = context.contentResolver.openInputStream(targetUri)?.use { verifyIn ->
                            computeStreamSha256(verifyIn)
                        }
                        if (actualHash != expectedHash) {
                            context.contentResolver.delete(targetUri, null, null)
                            return@withContext RestoreFromVaultResult.Failed("Verification failed while restoring file.")
                        }

                        values.clear()
                        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                        context.contentResolver.update(targetUri, values, null, null)
                        targetUri.toString()
                    } catch (t: Throwable) {
                        context.contentResolver.delete(targetUri, null, null)
                        throw t
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val baseDir = Environment.getExternalStoragePublicDirectory(
                        if (entry.isAudio) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES
                    )
                    val outDir = File(baseDir, "vidPlay").apply { mkdirs() }
                    var outFile = File(outDir, entry.originalName)
                    if (outFile.exists()) {
                        val base = entry.originalName.substringBeforeLast('.')
                        val ext = entry.originalName.substringAfterLast('.', "")
                        val suffix = System.currentTimeMillis().toString().takeLast(5)
                        outFile = File(outDir, if (ext.isNotEmpty()) "${base}_$suffix.$ext" else "${base}_$suffix")
                    }
                    FileInputStream(srcFile).use { input ->
                        FileOutputStream(outFile).use { out -> input.copyTo(out) }
                    }
                    if (outFile.length() != expectedSize || computeFileSha256(outFile) != expectedHash) {
                        outFile.delete()
                        return@withContext RestoreFromVaultResult.Failed("Verification failed while restoring file.")
                    }
                    MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), null, null)
                    Uri.fromFile(outFile).toString()
                }

                // Delete private copy ONLY after verified restore
                srcFile.delete()
                dao.deletePrivateFile(entry.id)
                RestoreFromVaultResult.Success(restoredUriString)
            } catch (t: Throwable) {
                RestoreFromVaultResult.Failed(t.message ?: "Restore failed.")
            }
        }

    suspend fun deletePrivateEntry(entry: PrivateFileEntity) = withContext(Dispatchers.IO) {
        runCatching { File(entry.privatePath).delete() }
        dao.deletePrivateFile(entry.id)
    }

    suspend fun renamePrivateEntry(entry: PrivateFileEntity, newDisplayName: String): Boolean =
        withContext(Dispatchers.IO) {
            val safe = newDisplayName.trim().replace(Regex("[/\\\\]"), "_")
            if (safe.isEmpty()) return@withContext false
            val oldFile = File(entry.privatePath)
            val newFile = File(oldFile.parentFile, "${UUID.randomUUID()}_$safe")
            if (!oldFile.exists() || !oldFile.renameTo(newFile)) return@withContext false
            dao.updatePrivateFileMeta(
                id = entry.id,
                newTitle = safe.substringBeforeLast('.').ifBlank { safe },
                newName = safe,
                newPath = newFile.absolutePath
            )
            true
        }

    private fun copyAndHash(input: java.io.InputStream, destFile: File): Pair<Long, String> {
        val md = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        FileOutputStream(destFile).use { out ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                out.write(buffer, 0, read)
                md.update(buffer, 0, read)
                total += read
            }
            out.fd.sync()
        }
        val hash = md.digest().joinToString("") { "%02x".format(it) }
        return total to hash
    }

    private fun computeFileSha256(file: File): String {
        FileInputStream(file).use { return computeStreamSha256(it) }
    }

    private fun computeStreamSha256(input: java.io.InputStream): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            md.update(buffer, 0, read)
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
