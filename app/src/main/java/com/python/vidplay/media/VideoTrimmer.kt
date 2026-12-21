package com.python.vidplay.media

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.python.vidplay.VidPlayApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class TrimUiState {
    data object Idle : TrimUiState()
    data class Running(val progressPercent: Int) : TrimUiState()
    data class Completed(val outputUri: String, val displayName: String) : TrimUiState()
    data class Error(val message: String) : TrimUiState()
}

@UnstableApi
class VideoTrimmer(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioScope = CoroutineScope(Dispatchers.IO)

    private var activeTransformer: Transformer? = null
    private var activeTempFile: File? = null
    private var progressRunnable: Runnable? = null

    private val _state = MutableStateFlow<TrimUiState>(TrimUiState.Idle)
    val state: StateFlow<TrimUiState> = _state.asStateFlow()

    fun reset() {
        cancel()
        _state.value = TrimUiState.Idle
    }

    fun startTrim(
        sourceUri: Uri,
        sourceTitle: String,
        startMs: Long,
        endMs: Long
    ) {
        if (endMs <= startMs + 200L) {
            _state.value = TrimUiState.Error("Selected trim range must be at least 0.2 seconds.")
            return
        }

        cancelInternal(resetToIdle = false)
        _state.value = TrimUiState.Running(0)

        mainHandler.post {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val safeBase = sourceTitle.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(40).ifBlank { "clip" }
            val outFileName = "${safeBase}_trim_$stamp.mp4"
            val tempDir = File(context.cacheDir, "trim_work").apply { mkdirs() }
            val tempFile = File(tempDir, outFileName)
            activeTempFile = tempFile

            val clippedItem = MediaItem.Builder()
                .setUri(sourceUri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(startMs.coerceAtLeast(0L))
                        .setEndPositionMs(endMs)
                        .build()
                )
                .build()

            val editedItem = EditedMediaItem.Builder(clippedItem).build()

            val listener = object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    stopProgressPolling()
                    activeTransformer = null
                    ioScope.launch {
                        val targetFolder = runCatching {
                            (context.applicationContext as VidPlayApplication).preferencesRepository
                                .preferencesFlow.first().trimmedFolder
                        }.getOrDefault("${Environment.DIRECTORY_MOVIES}/vidPlay")
                        val savedUri = publishTrimmedVideoToMovies(tempFile, outFileName, targetFolder)
                        tempFile.delete()
                        if (savedUri != null) {
                            _state.value = TrimUiState.Completed(savedUri, outFileName)
                        } else {
                            _state.value = TrimUiState.Error("Unable to save trimmed video to $targetFolder.")
                        }
                    }
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    stopProgressPolling()
                    activeTransformer = null
                    tempFile.delete()
                    val detail = exportException.errorCodeName
                    _state.value = TrimUiState.Error(
                        "Unable to trim this video ($detail). Some formats or codecs (e.g. WMV/FLV) are not supported by Media3 Transformer."
                    )
                }
            }

            try {
                val transformer = Transformer.Builder(context)
                    .addListener(listener)
                    .build()
                activeTransformer = transformer
                transformer.start(editedItem, tempFile.absolutePath)
                startProgressPolling(transformer)
            } catch (t: Throwable) {
                tempFile.delete()
                _state.value = TrimUiState.Error(
                    t.message ?: "This video format cannot be trimmed on this device."
                )
            }
        }
    }

    fun cancel() {
        cancelInternal(resetToIdle = true)
    }

    private fun cancelInternal(resetToIdle: Boolean) {
        mainHandler.post {
            stopProgressPolling()
            runCatching { activeTransformer?.cancel() }
            activeTransformer = null
            activeTempFile?.delete()
            activeTempFile = null
            if (resetToIdle) {
                _state.value = TrimUiState.Idle
            }
        }
    }

    private fun startProgressPolling(transformer: Transformer) {
        stopProgressPolling()
        val holder = ProgressHolder()
        val runnable = object : Runnable {
            override fun run() {
                if (activeTransformer !== transformer) return
                val progressState = transformer.getProgress(holder)
                if (progressState == Transformer.PROGRESS_STATE_AVAILABLE) {
                    _state.value = TrimUiState.Running(holder.progress.coerceIn(0, 99))
                }
                if (progressState != Transformer.PROGRESS_STATE_NOT_STARTED) {
                    mainHandler.postDelayed(this, 250L)
                }
            }
        }
        progressRunnable = runnable
        mainHandler.postDelayed(runnable, 250L)
    }

    private fun stopProgressPolling() {
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
    }

    private suspend fun publishTrimmedVideoToMovies(
        tempFile: File,
        fileName: String,
        targetFolder: String
    ): String? =
        withContext(Dispatchers.IO) {
            if (!tempFile.exists() || tempFile.length() == 0L) return@withContext null
            val safeFolder = targetFolder.trim().trim('/').ifBlank { "${Environment.DIRECTORY_MOVIES}/vidPlay" }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                        put(MediaStore.Video.Media.RELATIVE_PATH, safeFolder)
                        put(MediaStore.Video.Media.IS_PENDING, 1)
                    }
                    val uri = context.contentResolver.insert(
                        MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                        values
                    ) ?: return@withContext null
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(tempFile).use { input -> input.copyTo(out) }
                    } ?: return@withContext null
                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    context.contentResolver.update(uri, values, null, null)
                    uri.toString()
                } else {
                    @Suppress("DEPRECATION")
                    val root = Environment.getExternalStorageDirectory()
                    val outDir = File(root, safeFolder).apply { mkdirs() }
                    val outFile = File(outDir, fileName)
                    FileInputStream(tempFile).use { input ->
                        FileOutputStream(outFile).use { out -> input.copyTo(out) }
                    }
                    MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf("video/mp4"), null)
                    Uri.fromFile(outFile).toString()
                }
            }.getOrNull()
        }
}
