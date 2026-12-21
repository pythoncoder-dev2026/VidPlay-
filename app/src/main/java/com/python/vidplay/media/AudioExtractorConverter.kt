package com.python.vidplay.media

import android.content.ContentValues
import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import de.sciss.jump3r.mp3.BitStream
import de.sciss.jump3r.mp3.GainAnalysis
import de.sciss.jump3r.mp3.GetAudio
import de.sciss.jump3r.mp3.ID3Tag
import de.sciss.jump3r.mp3.Lame
import de.sciss.jump3r.mp3.LameGlobalFlags
import de.sciss.jump3r.mp3.MPEGMode
import de.sciss.jump3r.mp3.Parse
import de.sciss.jump3r.mp3.Presets
import de.sciss.jump3r.mp3.Quantize
import de.sciss.jump3r.mp3.QuantizePVT
import de.sciss.jump3r.mp3.Reservoir
import de.sciss.jump3r.mp3.Takehiro
import de.sciss.jump3r.mp3.VBRTag
import de.sciss.jump3r.mp3.Version
import de.sciss.jump3r.mpg.Common
import de.sciss.jump3r.mpg.Interface
import de.sciss.jump3r.mpg.MPGLib
import com.python.vidplay.VidPlayApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class Mp3ExportUiState {
    data object Idle : Mp3ExportUiState()
    data class Running(val progressPercent: Int, val stage: String) : Mp3ExportUiState()
    data class Completed(val outputUri: String, val displayName: String) : Mp3ExportUiState()
    data class Error(val message: String) : Mp3ExportUiState()
}

class AudioExtractorConverter(private val context: Context) {

    private val scope = CoroutineScope(Dispatchers.IO)
    private var activeJob: Job? = null

    private val _state = MutableStateFlow<Mp3ExportUiState>(Mp3ExportUiState.Idle)
    val state: StateFlow<Mp3ExportUiState> = _state.asStateFlow()

    fun reset() {
        cancel()
        _state.value = Mp3ExportUiState.Idle
    }

    fun cancel() {
        activeJob?.cancel()
        activeJob = null
        _state.value = Mp3ExportUiState.Idle
    }

    fun startConvertToMp3(sourceUri: Uri, sourceTitle: String, bitrateKbps: Int = 192) {
        activeJob?.cancel()
        _state.value = Mp3ExportUiState.Running(0, "Preparing audio decoder…")

        activeJob = scope.launch {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val safeBase = sourceTitle.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(40).ifBlank { "audio" }
            val outFileName = "${safeBase}_$stamp.mp3"
            val tempDir = File(context.cacheDir, "mp3_work").apply { mkdirs() }
            val tempMp3 = File(tempDir, outFileName)

            try {
                convertInternal(sourceUri, tempMp3, bitrateKbps) { pct ->
                    _state.value = Mp3ExportUiState.Running(pct, "Encoding MP3…")
                }

                ensureActive()
                val targetFolder = runCatching {
                    (context.applicationContext as VidPlayApplication).preferencesRepository
                        .preferencesFlow.first().mp3Folder
                }.getOrDefault("${Environment.DIRECTORY_MUSIC}/vidPlay")
                _state.value = Mp3ExportUiState.Running(99, "Saving to $targetFolder…")
                val savedUri = publishMp3ToMusic(tempMp3, outFileName, targetFolder)
                tempMp3.delete()

                if (savedUri != null) {
                    _state.value = Mp3ExportUiState.Completed(savedUri, outFileName)
                } else {
                    _state.value = Mp3ExportUiState.Error("Failed to save MP3 to $targetFolder.")
                }
            } catch (_: CancellationException) {
                tempMp3.delete()
                _state.value = Mp3ExportUiState.Idle
            } catch (t: Throwable) {
                tempMp3.delete()
                _state.value = Mp3ExportUiState.Error(
                    t.message ?: "Unable to extract and convert audio to MP3."
                )
            }
        }
    }

    private suspend fun convertInternal(
        sourceUri: Uri,
        destMp3: File,
        bitrateKbps: Int,
        onProgress: (Int) -> Unit
    ) = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        var lameSession: PureLameEncoder? = null

        try {
            extractor.setDataSource(context, sourceUri, null)

            var audioTrackIndex = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    inputFormat = fmt
                    break
                }
            }

            if (audioTrackIndex < 0 || inputFormat == null) {
                throw IllegalStateException("No audio track found in this file.")
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalStateException("Missing audio MIME type.")
            val durationUs = if (inputFormat.containsKey(MediaFormat.KEY_DURATION)) {
                inputFormat.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(1L)
            } else {
                0L
            }

            var sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channelCount = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var pcmEncoding = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                inputFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)
            ) {
                inputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
            } else {
                AudioFormat.ENCODING_PCM_16BIT
            }

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(inputFormat, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var sawInputEos = false
            var sawOutputEos = false
            val mp3Scratch = ByteArray(65536)

            FileOutputStream(destMp3).use { fos ->
                while (!sawOutputEos) {
                    ensureActive()

                    if (!sawInputEos) {
                        val inIdx = codec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)!!
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(
                                    inIdx,
                                    0,
                                    0,
                                    0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                sawInputEos = true
                            } else {
                                val ptsUs = extractor.sampleTime
                                codec.queueInputBuffer(inIdx, 0, sampleSize, ptsUs, 0)
                                if (durationUs > 0L && ptsUs >= 0L) {
                                    val pct = ((ptsUs.toDouble() / durationUs.toDouble()) * 95.0)
                                        .toInt()
                                        .coerceIn(0, 95)
                                    onProgress(pct)
                                }
                                extractor.advance()
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFmt = codec.outputFormat
                            if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            }
                            if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                channelCount = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                                outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)
                            ) {
                                pcmEncoding = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && bufferInfo.size > 0) {
                                if (lameSession == null) {
                                    val outChannels = if (channelCount <= 1) 1 else 2
                                    val encSampleRate = if (sampleRate > 48_000) sampleRate / 2 else sampleRate
                                    lameSession = PureLameEncoder(
                                        inSampleRate = encSampleRate,
                                        outChannels = outChannels,
                                        bitrateKbps = bitrateKbps
                                    )
                                }

                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                outBuf.order(ByteOrder.LITTLE_ENDIAN)

                                val (leftSamples, rightSamples, frameCount) = extractPcmChannels(
                                    buffer = outBuf,
                                    byteCount = bufferInfo.size,
                                    channelCount = channelCount.coerceAtLeast(1),
                                    isFloatPcm = pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT,
                                    downsampleHalf = sampleRate > 48_000
                                )

                                if (frameCount > 0) {
                                    val needed = (1.25 * frameCount + 7200).toInt()
                                    val outBytes = if (needed <= mp3Scratch.size) mp3Scratch else ByteArray(needed)
                                    val encoded = lameSession.encodeIntBuffers(
                                        left = leftSamples,
                                        right = rightSamples,
                                        sampleCount = frameCount,
                                        mp3Out = outBytes
                                    )
                                    if (encoded > 0) {
                                        fos.write(outBytes, 0, encoded)
                                    }
                                }
                            }

                            val isEos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                            codec.releaseOutputBuffer(outIdx, false)
                            if (isEos) {
                                sawOutputEos = true
                            }
                        }
                    }
                }

                lameSession?.let { enc ->
                    val flushed = enc.flush(mp3Scratch)
                    if (flushed > 0) {
                        fos.write(mp3Scratch, 0, flushed)
                    }
                }
                fos.fd.sync()
            }
        } finally {
            runCatching { lameSession?.close() }
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private data class PcmSplit(
        val left: IntArray,
        val right: IntArray,
        val frameCount: Int
    )

    private fun extractPcmChannels(
        buffer: java.nio.ByteBuffer,
        byteCount: Int,
        channelCount: Int,
        isFloatPcm: Boolean,
        downsampleHalf: Boolean
    ): PcmSplit {
        val bytesPerSample = if (isFloatPcm) 4 else 2
        val totalFrames = byteCount / (bytesPerSample * channelCount)
        if (totalFrames <= 0) return PcmSplit(IntArray(0), IntArray(0), 0)

        val step = if (downsampleHalf) 2 else 1
        val outFrames = (totalFrames + step - 1) / step
        val left = IntArray(outFrames)
        val right = IntArray(outFrames)

        var outIdx = 0
        var frameIdx = 0
        while (frameIdx < totalFrames && outIdx < outFrames) {
            val lSample16 = if (isFloatPcm) {
                (buffer.float.coerceIn(-1f, 1f) * 32767f).toInt()
            } else {
                buffer.short.toInt()
            }
            val rSample16 = if (channelCount >= 2) {
                if (isFloatPcm) {
                    (buffer.float.coerceIn(-1f, 1f) * 32767f).toInt()
                } else {
                    buffer.short.toInt()
                }
            } else {
                lSample16
            }
            // Skip remaining surround channels if > 2
            for (extra in 2 until channelCount) {
                if (isFloatPcm) buffer.float else buffer.short
            }
            // Skip next frame if downsampling 2:1
            if (downsampleHalf && frameIdx + 1 < totalFrames) {
                for (ch in 0 until channelCount) {
                    if (isFloatPcm) buffer.float else buffer.short
                }
                frameIdx += 2
            } else {
                frameIdx += 1
            }

            // jump3r's lame_encode_buffer_int scales int samples by 2^-16
            left[outIdx] = lSample16 shl 16
            right[outIdx] = rSample16 shl 16
            outIdx++
        }

        return PcmSplit(left, right, outIdx)
    }

    private suspend fun publishMp3ToMusic(
        tempMp3: File,
        fileName: String,
        targetFolder: String
    ): String? =
        withContext(Dispatchers.IO) {
            if (!tempMp3.exists() || tempMp3.length() == 0L) return@withContext null
            val safeFolder = targetFolder.trim().trim('/').ifBlank { "${Environment.DIRECTORY_MUSIC}/vidPlay" }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg")
                        put(MediaStore.Audio.Media.RELATIVE_PATH, safeFolder)
                        put(MediaStore.Audio.Media.IS_MUSIC, 1)
                        put(MediaStore.Audio.Media.IS_PENDING, 1)
                    }
                    val uri = context.contentResolver.insert(
                        MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                        values
                    ) ?: return@withContext null
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(tempMp3).use { input -> input.copyTo(out) }
                    } ?: return@withContext null
                    values.clear()
                    values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                    context.contentResolver.update(uri, values, null, null)
                    uri.toString()
                } else {
                    @Suppress("DEPRECATION")
                    val root = Environment.getExternalStorageDirectory()
                    val outDir = File(root, safeFolder).apply { mkdirs() }
                    val outFile = File(outDir, fileName)
                    FileInputStream(tempMp3).use { input ->
                        FileOutputStream(outFile).use { out -> input.copyTo(out) }
                    }
                    MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf("audio/mpeg"), null)
                    Uri.fromFile(outFile).toString()
                }
            }.getOrNull()
        }

    /**
     * Pure-Java LAME 3.98.4 wrapper around de.sciss.jump3r.mp3.Lame without javax.sound.sampled.
     */
    private class PureLameEncoder(
        inSampleRate: Int,
        outChannels: Int,
        bitrateKbps: Int
    ) {
        private val lame = Lame()
        private val ga = GainAnalysis()
        private val bs = BitStream()
        private val p = Presets()
        private val qupvt = QuantizePVT()
        private val qu = Quantize()
        private val vbr = VBRTag()
        private val ver = Version()
        private val id3 = ID3Tag()
        private val rv = Reservoir()
        private val tak = Takehiro()
        private val parse = Parse()
        private val gaud = GetAudio()
        private val mpg = MPGLib()
        private val intf = Interface()
        private val common = Common()
        private val gfp: LameGlobalFlags

        init {
            lame.setModules(ga, bs, p, qupvt, qu, vbr, ver, id3, mpg)
            bs.setModules(ga, mpg, ver, vbr)
            id3.setModules(bs, ver)
            p.setModules(lame)
            qu.setModules(bs, rv, qupvt, tak)
            qupvt.setModules(tak, rv, lame.enc.psy)
            rv.setModules(bs)
            tak.setModules(qupvt)
            vbr.setModules(lame, bs, ver)
            gaud.setModules(parse, mpg)
            parse.setModules(ver, id3, p)
            mpg.setModules(intf, common)
            intf.setModules(vbr, common)

            gfp = lame.lame_init()
            gfp.num_channels = outChannels
            gfp.in_samplerate = inSampleRate
            gfp.out_samplerate = inSampleRate
            gfp.mode = if (outChannels == 1) MPEGMode.MONO else MPEGMode.JOINT_STEREO
            gfp.brate = bitrateKbps
            gfp.quality = 5
            id3.id3tag_init(gfp)
            gfp.write_id3tag_automatic = false
            val rc = lame.lame_init_params(gfp)
            if (rc < 0) {
                throw IllegalStateException("LAME initialization failed (code $rc)")
            }
        }

        fun encodeIntBuffers(left: IntArray, right: IntArray, sampleCount: Int, mp3Out: ByteArray): Int {
            return lame.lame_encode_buffer_int(gfp, left, right, sampleCount, mp3Out, 0, mp3Out.size)
        }

        fun flush(mp3Out: ByteArray): Int {
            return lame.lame_encode_flush(gfp, mp3Out, 0, mp3Out.size)
        }

        fun close() {
            lame.lame_close(gfp)
        }
    }
}
