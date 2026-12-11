package com.example.audio

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import androidx.core.content.FileProvider
import com.example.data.model.AmbientMixSettings
import com.example.data.model.ExportAudioFormat
import com.example.data.model.SongGenrePreset
import com.example.data.model.VoiceEffectSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

private const val TAG = "AudioEngine"
private const val TTS_DEFAULT_SAMPLE_RATE = 24_000
private const val RECORD_SAMPLE_RATE = 16_000

data class UploadedAudioSample(
    val bytes: ByteArray,
    val mimeType: String,
    val fileName: String
)

data class PlaybackState(
    val activeAudioKey: String? = null,
    val title: String = "",
    val subtitle: String = "",
    val isPlaying: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val pitch: Float = 1.0f,
    val speed: Float = 1.0f,
    val waveform: List<Float> = emptyList(),
    val liveLevel: Float = 0f
)

class AudioEngine(private val appContext: Context) {

    private val voiceoversDir: File
        get() = File(appContext.filesDir, "voiceovers").apply { if (!exists()) mkdirs() }

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _recordingLevel = MutableStateFlow(0f)
    val recordingLevel: StateFlow<Float> = _recordingLevel.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _recordingElapsedMs = MutableStateFlow(0L)
    val recordingElapsedMs: StateFlow<Long> = _recordingElapsedMs.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var recordingJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var recordedPcmBuffer: ByteArrayOutputStream? = null

    fun getTakeFile(fileName: String): File = File(voiceoversDir, fileName)

    fun getProcessedTakeFile(fileName: String): File = File(voiceoversDir, "fx_$fileName")

    fun getEffectiveFile(fileName: String, useFx: Boolean): File {
        if (useFx) {
            val fxFile = getProcessedTakeFile(fileName)
            if (fxFile.exists() && fxFile.length() > 44L) {
                return fxFile
            }
        }
        return getTakeFile(fileName)
    }

    fun getAmbientPreviewFile(trackId: String): File {
        val safeId = trackId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(appContext.cacheDir, "ambient_preview_$safeId.wav")
    }

    suspend fun applyEffectsToTake(
        fileName: String,
        settings: VoiceEffectSettings,
        ambientMix: AmbientMixSettings = AmbientMixSettings()
    ): Result<Pair<File, Long>> {
        val dryFile = getTakeFile(fileName)
        if (!dryFile.exists() || dryFile.length() <= 44L) {
            return Result.failure(IllegalStateException("File audio asli tidak ditemukan."))
        }
        val fxFile = getProcessedTakeFile(fileName)
        if (settings.isDefault && !ambientMix.isActive) {
            if (fxFile.exists()) {
                try {
                    fxFile.delete()
                } catch (_: Exception) {
                }
            }
            val durationMs = estimateWavDurationMs(dryFile.readBytes())
            return Result.success(dryFile to durationMs)
        }
        return AudioEffectProcessor.processWavFile(dryFile, fxFile, settings, ambientMix).map { durationMs ->
            fxFile to durationMs
        }
    }

    fun reloadActiveAudioFile(
        audioKey: String,
        file: File,
        scope: CoroutineScope,
        forcePlay: Boolean = false
    ) {
        if (!file.exists()) return
        val current = _playbackState.value
        if (current.activeAudioKey != audioKey) return

        val shouldPlay = forcePlay || current.isPlaying
        val prevTitle = current.title
        val prevSubtitle = current.subtitle
        val prevPitch = current.pitch
        val prevSpeed = current.speed
        val waveform = extractWaveformFromFile(file)

        progressJob?.cancel()
        progressJob = null
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null

        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                prepare()
                playbackParams = PlaybackParams()
                    .setPitch(prevPitch.coerceIn(0.7f, 1.4f))
                    .setSpeed(prevSpeed.coerceIn(0.7f, 1.5f))
                if (!shouldPlay && isPlaying) {
                    pause()
                }
                setOnCompletionListener {
                    progressJob?.cancel()
                    _playbackState.value = _playbackState.value.copy(
                        isPlaying = false,
                        positionMs = 0,
                        liveLevel = 0f
                    )
                }
                if (shouldPlay) {
                    start()
                }
            }
            mediaPlayer = player
            val durationMs = player.duration.coerceAtLeast(1)
            _playbackState.value = PlaybackState(
                activeAudioKey = audioKey,
                title = prevTitle,
                subtitle = prevSubtitle,
                isPlaying = shouldPlay,
                positionMs = 0,
                durationMs = durationMs,
                pitch = prevPitch,
                speed = prevSpeed,
                waveform = waveform,
                liveLevel = if (shouldPlay) sampleWaveformLevel(waveform, 0, durationMs) else 0f
            )
            if (shouldPlay) {
                startProgressTicker(scope)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to reload audio file with FX", e)
            stopPlayback()
        }
    }

    fun saveGeneratedAudioAsWav(
        rawBytes: ByteArray,
        mimeType: String,
        fileName: String
    ): Pair<File, Long> {
        val targetFile = getTakeFile(fileName)
        val isAlreadyWav = mimeType.contains("wav", ignoreCase = true) ||
            (rawBytes.size >= 4 &&
                rawBytes[0] == 'R'.code.toByte() &&
                rawBytes[1] == 'I'.code.toByte() &&
                rawBytes[2] == 'F'.code.toByte() &&
                rawBytes[3] == 'F'.code.toByte())

        val wavBytes = if (isAlreadyWav) {
            rawBytes
        } else {
            val sampleRate = parseSampleRate(mimeType) ?: TTS_DEFAULT_SAMPLE_RATE
            wrapPcmAsWav(
                pcmData = rawBytes,
                sampleRate = sampleRate,
                channels = 1,
                bitsPerSample = 16
            )
        }

        FileOutputStream(targetFile).use { it.write(wavBytes) }

        val durationMs = estimateWavDurationMs(wavBytes)
        return targetFile to durationMs
    }

    suspend fun saveMixedSongWav(
        vocalRawBytes: ByteArray,
        vocalMimeType: String,
        genre: SongGenrePreset,
        bpm: Int,
        chords: List<String>,
        instrumentalMixLevel: Float,
        fileName: String
    ): Result<Pair<File, Long>> {
        val targetFile = getTakeFile(fileName)
        return SongAudioMixer.mixVocalWithInstrumentalToFile(
            vocalRawBytes = vocalRawBytes,
            vocalMimeType = vocalMimeType,
            genre = genre,
            bpm = bpm,
            chords = chords,
            instrumentalMixLevel = instrumentalMixLevel,
            outputFile = targetFile
        ).map { durationMs ->
            targetFile to durationMs
        }
    }

    suspend fun playWavBytesPreview(
        wavBytes: ByteArray,
        previewKey: String,
        title: String,
        subtitle: String,
        scope: CoroutineScope
    ) {
        val tempFile = withContext(Dispatchers.IO) {
            File(appContext.cacheDir, "chord_preview_${previewKey.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.wav").apply {
                FileOutputStream(this).use { it.write(wavBytes) }
            }
        }
        playFile(
            audioKey = previewKey,
            file = tempFile,
            title = title,
            subtitle = subtitle,
            pitch = 1.0f,
            speed = 1.0f,
            scope = scope
        )
    }

    suspend fun saveDuetAudioAsWav(
        segments: List<Pair<ByteArray, String>>,
        pauseMs: Int,
        fileName: String,
        songGenre: SongGenrePreset? = null,
        songBpm: Int = 104,
        songChords: List<String> = emptyList(),
        instrumentalMixLevel: Float = 0.65f
    ): Result<Pair<File, Long>> = withContext(Dispatchers.Default) {
        try {
            val combinedWav = AudioEnhancerAndTrimProcessor.concatenateSegmentsToWavBytes(
                segments = segments,
                pauseMs = pauseMs,
                targetSampleRate = TTS_DEFAULT_SAMPLE_RATE
            )
            val targetFile = getTakeFile(fileName)
            if (songGenre != null) {
                SongAudioMixer.mixVocalWithInstrumentalToFile(
                    vocalRawBytes = combinedWav,
                    vocalMimeType = "audio/wav",
                    genre = songGenre,
                    bpm = songBpm,
                    chords = songChords.ifEmpty { songGenre.defaultChords },
                    instrumentalMixLevel = instrumentalMixLevel,
                    outputFile = targetFile
                ).map { durationMs -> targetFile to durationMs }
            } else {
                FileOutputStream(targetFile).use { it.write(combinedWav) }
                val durationMs = estimateWavDurationMs(combinedWav)
                Result.success(targetFile to durationMs)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun trimTakeWavFile(
        sourceFileName: String,
        outputFileName: String,
        startMs: Long,
        endMs: Long,
        useFxSource: Boolean
    ): Result<Pair<File, Long>> {
        val sourceFile = getEffectiveFile(sourceFileName, useFxSource)
        val tempOrTarget = if (sourceFileName == outputFileName) {
            File(voiceoversDir, "trim_tmp_${System.currentTimeMillis()}.wav")
        } else {
            getTakeFile(outputFileName)
        }
        return AudioEnhancerAndTrimProcessor.trimWavFile(
            sourceFile = sourceFile,
            destinationFile = tempOrTarget,
            startMs = startMs,
            endMs = endMs
        ).map { durationMs ->
            val finalFile = getTakeFile(outputFileName)
            if (tempOrTarget.absolutePath != finalFile.absolutePath) {
                if (finalFile.exists()) finalFile.delete()
                tempOrTarget.renameTo(finalFile)
            }
            val oldFx = getProcessedTakeFile(outputFileName)
            if (oldFx.exists()) oldFx.delete()
            finalFile to durationMs
        }
    }

    fun extractWaveformFromFile(file: File, barCount: Int = 64): List<Float> {
        if (!file.exists() || file.length() <= 44L) return List(barCount.coerceAtLeast(1)) { 0.25f }
        return try {
            val bytes = file.readBytes()
            extractWaveformFromWavBytes(bytes, barCount)
        } catch (_: Exception) {
            List(barCount.coerceAtLeast(1)) { 0.25f }
        }
    }

    fun extractWaveformFromWavBytes(wavBytes: ByteArray, barCount: Int = 64): List<Float> {
        val headerOffset = if (wavBytes.size > 44) 44 else 0
        val sampleCount = (wavBytes.size - headerOffset) / 2
        if (sampleCount <= 0 || barCount <= 0) return List(barCount.coerceAtLeast(1)) { 0.2f }

        val step = (sampleCount / barCount).coerceAtLeast(1)
        val buffer = ByteBuffer.wrap(wavBytes, headerOffset, wavBytes.size - headerOffset)
            .order(ByteOrder.LITTLE_ENDIAN)

        val rawAmps = MutableList(barCount) { 0f }
        for (bar in 0 until barCount) {
            val startSample = bar * step
            val endSample = min(startSample + step, sampleCount)
            var peak = 0f
            var sumSq = 0.0
            var sampled = 0
            var index = startSample
            val innerStep = ((endSample - startSample) / 32).coerceAtLeast(1)
            while (index < endSample) {
                val bytePos = index * 2
                if (bytePos + 1 < buffer.limit()) {
                    val sample = abs(buffer.getShort(bytePos).toInt()) / 32768f
                    if (sample > peak) peak = sample
                    sumSq += (sample * sample).toDouble()
                    sampled++
                }
                index += innerStep
            }
            val rms = if (sampled > 0) sqrt(sumSq / sampled).toFloat() else 0f
            rawAmps[bar] = 0.62f * peak + 0.38f * rms
        }
        val maxAmp = rawAmps.maxOrNull()?.takeIf { it > 0.04f } ?: 1f
        return rawAmps.map { (it / maxAmp).coerceIn(0.12f, 1f) }
    }

    fun sampleWaveformLevel(waveform: List<Float>, positionMs: Int, durationMs: Int): Float {
        if (waveform.isEmpty() || durationMs <= 0) return 0f
        val fraction = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        val scaledIndex = fraction * (waveform.size - 1)
        val low = scaledIndex.toInt().coerceIn(0, waveform.lastIndex)
        val high = (low + 1).coerceIn(0, waveform.lastIndex)
        val t = scaledIndex - low
        return (waveform[low] * (1f - t) + waveform[high] * t).coerceIn(0f, 1f)
    }

    fun playFile(
        audioKey: String,
        file: File,
        title: String,
        subtitle: String,
        pitch: Float,
        speed: Float,
        scope: CoroutineScope
    ) {
        if (!file.exists()) {
            Log.w(TAG, "Audio file does not exist: ${file.absolutePath}")
            return
        }

        val current = _playbackState.value
        if (current.activeAudioKey == audioKey && mediaPlayer != null) {
            if (current.isPlaying) {
                pausePlayback()
            } else {
                resumePlayback(scope)
            }
            return
        }

        stopPlayback()
        val waveform = extractWaveformFromFile(file)

        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                prepare()
                playbackParams = PlaybackParams()
                    .setPitch(pitch.coerceIn(0.7f, 1.4f))
                    .setSpeed(speed.coerceIn(0.7f, 1.5f))
                setOnCompletionListener {
                    progressJob?.cancel()
                    _playbackState.value = _playbackState.value.copy(
                        isPlaying = false,
                        positionMs = 0,
                        liveLevel = 0f
                    )
                }
                start()
            }
            mediaPlayer = player
            val durationMs = player.duration.coerceAtLeast(1)
            _playbackState.value = PlaybackState(
                activeAudioKey = audioKey,
                title = title,
                subtitle = subtitle,
                isPlaying = true,
                positionMs = 0,
                durationMs = durationMs,
                pitch = pitch.coerceIn(0.7f, 1.4f),
                speed = speed.coerceIn(0.7f, 1.5f),
                waveform = waveform,
                liveLevel = sampleWaveformLevel(waveform, 0, durationMs)
            )
            startProgressTicker(scope)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to play WAV file", e)
            stopPlayback()
        }
    }

    fun pausePlayback() {
        try {
            mediaPlayer?.let {
                if (it.isPlaying) it.pause()
            }
            progressJob?.cancel()
            _playbackState.value = _playbackState.value.copy(
                isPlaying = false,
                liveLevel = 0f
            )
        } catch (e: Exception) {
            Log.w(TAG, "Pause playback failed: ${e.message}")
        }
    }

    fun resumePlayback(scope: CoroutineScope) {
        try {
            mediaPlayer?.let {
                it.start()
                val cur = _playbackState.value
                _playbackState.value = cur.copy(
                    isPlaying = true,
                    liveLevel = sampleWaveformLevel(cur.waveform, cur.positionMs, cur.durationMs)
                )
                startProgressTicker(scope)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Resume playback failed: ${e.message}")
        }
    }

    fun seekTo(positionMs: Int) {
        try {
            mediaPlayer?.let { player ->
                val duration = player.duration.coerceAtLeast(1)
                val clamped = positionMs.coerceIn(0, duration)
                player.seekTo(clamped)
                val cur = _playbackState.value
                _playbackState.value = cur.copy(
                    positionMs = clamped,
                    durationMs = duration,
                    liveLevel = sampleWaveformLevel(cur.waveform, clamped, duration)
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Seek failed: ${e.message}")
        }
    }

    fun updatePlaybackTuning(pitch: Float, speed: Float) {
        val safePitch = pitch.coerceIn(0.7f, 1.4f)
        val safeSpeed = speed.coerceIn(0.7f, 1.5f)
        _playbackState.value = _playbackState.value.copy(pitch = safePitch, speed = safeSpeed)
        try {
            mediaPlayer?.let { player ->
                val wasPlaying = player.isPlaying
                player.playbackParams = PlaybackParams()
                    .setPitch(safePitch)
                    .setSpeed(safeSpeed)
                if (!wasPlaying && player.isPlaying) {
                    player.pause()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to apply PlaybackParams: ${e.message}")
        }
    }

    fun stopPlayback() {
        progressJob?.cancel()
        progressJob = null
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        _playbackState.value = PlaybackState()
    }

    private fun startProgressTicker(scope: CoroutineScope) {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val player = mediaPlayer ?: break
                try {
                    if (player.isPlaying) {
                        val pos = player.currentPosition
                        val dur = player.duration.coerceAtLeast(1)
                        val cur = _playbackState.value
                        _playbackState.value = cur.copy(
                            positionMs = pos,
                            durationMs = dur,
                            liveLevel = sampleWaveformLevel(cur.waveform, pos, dur)
                        )
                    } else {
                        break
                    }
                } catch (_: Exception) {
                    break
                }
                delay(32L)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startRecordingSample(scope: CoroutineScope): Result<Unit> {
        if (_isRecording.value) return Result.success(Unit)
        stopPlayback()
        return try {
            val minBuf = AudioRecord.getMinBufferSize(
                RECORD_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                RECORD_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                return Result.failure(IllegalStateException("Mikrofon tidak dapat diinisialisasi."))
            }

            val output = ByteArrayOutputStream()
            recordedPcmBuffer = output
            audioRecord = recorder
            recorder.startRecording()
            _isRecording.value = true
            _recordingElapsedMs.value = 0L

            val startTime = System.currentTimeMillis()
            recordingJob = scope.launch(Dispatchers.IO) {
                val readBuf = ByteArray(minBuf)
                try {
                    while (isActive && _isRecording.value) {
                        val read = recorder.read(readBuf, 0, readBuf.size)
                        if (read > 0) {
                            output.write(readBuf, 0, read)
                            var sumSq = 0.0
                            val samples = read / 2
                            for (i in 0 until samples) {
                                val lo = readBuf[i * 2].toInt() and 0xFF
                                val hi = readBuf[i * 2 + 1].toInt()
                                val sample = ((hi shl 8) or lo).toShort().toDouble() / 32768.0
                                sumSq += sample * sample
                            }
                            val rms = if (samples > 0) sqrt(sumSq / samples).toFloat() else 0f
                            _recordingLevel.value = (rms * 4.5f).coerceIn(0f, 1f)
                            val elapsed = System.currentTimeMillis() - startTime
                            _recordingElapsedMs.value = elapsed
                            if (elapsed >= 25_000L) {
                                _isRecording.value = false
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "AudioRecord loop error", e)
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start AudioRecord", e)
            Result.failure(e)
        }
    }

    suspend fun stopRecordingSample(): UploadedAudioSample? = withContext(Dispatchers.IO) {
        _isRecording.value = false
        _recordingLevel.value = 0f
        recordingJob?.cancel()
        recordingJob = null

        try {
            audioRecord?.stop()
        } catch (_: Exception) {
        }
        try {
            audioRecord?.release()
        } catch (_: Exception) {
        }
        audioRecord = null

        val pcmBytes = recordedPcmBuffer?.toByteArray()
        recordedPcmBuffer = null
        if (pcmBytes == null || pcmBytes.size < RECORD_SAMPLE_RATE) {
            return@withContext null
        }
        val wavBytes = wrapPcmAsWav(
            pcmData = pcmBytes,
            sampleRate = RECORD_SAMPLE_RATE,
            channels = 1,
            bitsPerSample = 16
        )
        UploadedAudioSample(
            bytes = wavBytes,
            mimeType = "audio/wav",
            fileName = "rekaman_suara_${System.currentTimeMillis() % 10000}.wav"
        )
    }

    suspend fun readAudioFromUri(uri: Uri): Result<UploadedAudioSample> = withContext(Dispatchers.IO) {
        try {
            val resolver = appContext.contentResolver
            val rawMime = resolver.getType(uri) ?: "audio/mpeg"
            val fileName = queryFileName(uri) ?: "sample_suara"
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalStateException("File audio tidak dapat dibaca."))
            if (bytes.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("File audio kosong."))
            }
            if (bytes.size > 18 * 1024 * 1024) {
                return@withContext Result.failure(IllegalStateException("Ukuran file melebihi batas 18 MB. Gunakan klip 5–30 detik."))
            }
            val normalizedMime = when {
                rawMime.startsWith("audio/") -> rawMime
                fileName.endsWith(".wav", ignoreCase = true) -> "audio/wav"
                fileName.endsWith(".m4a", ignoreCase = true) -> "audio/mp4"
                fileName.endsWith(".ogg", ignoreCase = true) -> "audio/ogg"
                else -> "audio/mpeg"
            }
            Result.success(UploadedAudioSample(bytes, normalizedMime, fileName))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildShareAudioIntent(file: File, title: String, mimeType: String = "audio/wav"): Intent? {
        if (!file.exists()) return null
        val authority = "${appContext.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(appContext, authority, file)
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun prepareExportFile(
        fileName: String,
        format: ExportAudioFormat,
        useFx: Boolean
    ): Result<File> = withContext(Dispatchers.Default) {
        val sourceWav = getEffectiveFile(fileName, useFx)
        if (!sourceWav.exists() || sourceWav.length() <= 44L) {
            return@withContext Result.failure(
                IllegalStateException("File audio belum tersedia di perangkat.")
            )
        }
        if (format == ExportAudioFormat.WAV) {
            return@withContext Result.success(sourceWav)
        }
        val m4aFile = File(appContext.cacheDir, "export_${fileName.removeSuffix(".wav")}.m4a")
        AudioEnhancerAndTrimProcessor.encodeWavFileToM4a(sourceWav, m4aFile).map { m4aFile }
    }

    fun buildDownloadFileName(
        displayTitle: String,
        format: ExportAudioFormat = ExportAudioFormat.WAV
    ): String {
        val sanitized = displayTitle
            .trim()
            .replace(Regex("[^A-Za-z0-9_\\- ]"), "")
            .replace(Regex("\\s+"), "_")
            .trim('_')
            .take(40)
            .ifEmpty { "voiceover" }
        val suffix = System.currentTimeMillis() % 100_000L
        return "VoxStudio_${sanitized}_${suffix}.${format.extension}"
    }

    suspend fun saveAudioToDownloads(
        fileName: String,
        displayTitle: String,
        useFx: Boolean = false,
        format: ExportAudioFormat = ExportAudioFormat.WAV
    ): Result<String> = withContext(Dispatchers.IO) {
        val exportFile = prepareExportFile(fileName, format, useFx).getOrElse {
            return@withContext Result.failure(it)
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return@withContext Result.failure(UnsupportedOperationException("SAF_REQUIRED"))
        }

        val targetName = buildDownloadFileName(displayTitle, format)
        val resolver = appContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, targetName)
            put(MediaStore.Downloads.MIME_TYPE, format.mimeType)
            put(
                MediaStore.Downloads.RELATIVE_PATH,
                "${Environment.DIRECTORY_DOWNLOADS}/VoxStudio"
            )
            put(MediaStore.Downloads.IS_PENDING, 1)
        }

        var insertedUri: Uri? = null
        try {
            insertedUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext Result.failure(
                    IllegalStateException("Gagal membuat file di folder Download.")
                )
            resolver.openOutputStream(insertedUri)?.use { out ->
                exportFile.inputStream().use { input ->
                    input.copyTo(out)
                }
            } ?: return@withContext Result.failure(
                IllegalStateException("Tidak dapat menulis ke folder Download.")
            )

            val publishValues = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            resolver.update(insertedUri, publishValues, null, null)
            Result.success("Download/VoxStudio/$targetName")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (insertedUri != null) {
                try {
                    resolver.delete(insertedUri, null, null)
                } catch (_: Exception) {
                }
            }
            Log.e(TAG, "Failed to export audio to Downloads", e)
            Result.failure(e)
        }
    }

    suspend fun copyAudioToUri(
        fileName: String,
        targetUri: Uri,
        useFx: Boolean = false,
        format: ExportAudioFormat = ExportAudioFormat.WAV
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val exportFile = prepareExportFile(fileName, format, useFx).getOrElse {
            return@withContext Result.failure(it)
        }
        try {
            appContext.contentResolver.openOutputStream(targetUri)?.use { out ->
                exportFile.inputStream().use { input ->
                    input.copyTo(out)
                }
            } ?: return@withContext Result.failure(
                IllegalStateException("Tidak dapat menulis file tujuan.")
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to copy audio to chosen URI", e)
            Result.failure(e)
        }
    }

    fun deleteTakeAudioFile(fileName: String) {
        if (fileName.isBlank()) return
        try {
            val file = getTakeFile(fileName)
            if (file.exists()) file.delete()
            val fxFile = getProcessedTakeFile(fileName)
            if (fxFile.exists()) fxFile.delete()
        } catch (_: Exception) {
        }
    }

    private fun queryFileName(uri: Uri): String? {
        return try {
            appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && cursor.moveToFirst()) cursor.getString(nameIndex) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseSampleRate(mimeType: String): Int? {
        val match = Regex("rate=(\\d+)").find(mimeType) ?: return null
        return match.groupValues[1].toIntOrNull()
    }

    private fun estimateWavDurationMs(wavBytes: ByteArray): Long {
        if (wavBytes.size <= 44) return 0L
        val buf = ByteBuffer.wrap(wavBytes).order(ByteOrder.LITTLE_ENDIAN)
        val sampleRate = buf.getInt(24).takeIf { it > 0 } ?: TTS_DEFAULT_SAMPLE_RATE
        val byteRate = buf.getInt(28).takeIf { it > 0 } ?: (sampleRate * 2)
        val dataBytes = (wavBytes.size - 44).coerceAtLeast(0)
        return (dataBytes.toLong() * 1000L) / byteRate.toLong()
    }

    private fun wrapPcmAsWav(
        pcmData: ByteArray,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val dataSize = pcmData.size
        val chunkSize = 36 + dataSize

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(chunkSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM subchunk size
            putShort(1.toShort()) // AudioFormat = 1 (PCM)
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign)
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        return ByteArray(44 + dataSize).apply {
            System.arraycopy(header, 0, this, 0, 44)
            System.arraycopy(pcmData, 0, this, 44, dataSize)
        }
    }
}
