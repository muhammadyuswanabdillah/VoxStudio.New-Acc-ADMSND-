package com.example.ui.viewmodel

import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.VoiceAiService
import com.example.audio.AudioEngine
import com.example.audio.PlaybackState
import com.example.audio.UploadedAudioSample
import com.example.data.model.EmotionPreset
import com.example.data.model.StudioCatalog
import com.example.data.model.TemplateVoice
import com.example.data.model.VoiceCloneAnalysis
import com.example.data.model.VoiceProfile
import com.example.data.model.VoiceSourceType
import com.example.data.model.VoiceoverTake
import com.example.data.repository.StudioRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "StudioViewModel"
private const val STOP_TIMEOUT_MS = 5000L

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

sealed interface SelectedVoice {
    val displayName: String
    val sourceType: VoiceSourceType
    val baseVoiceId: String
    val vocalCharacter: String
    val accentStyle: String
    val directionPrompt: String
    val defaultPitch: Float
    val defaultSpeed: Float

    data class Template(val template: TemplateVoice) : SelectedVoice {
        override val displayName: String = template.displayName
        override val sourceType: VoiceSourceType = VoiceSourceType.TEMPLATE
        override val baseVoiceId: String = template.baseVoiceId
        override val vocalCharacter: String = template.vocalCharacter
        override val accentStyle: String = template.accentStyle
        override val directionPrompt: String = template.directionPrompt
        override val defaultPitch: Float = template.defaultPitch.toFloat()
        override val defaultSpeed: Float = template.defaultSpeed.toFloat()
    }

    data class Cloned(val profile: VoiceProfile) : SelectedVoice {
        override val displayName: String = profile.name
        override val sourceType: VoiceSourceType = VoiceSourceType.CLONED
        override val baseVoiceId: String = profile.baseVoiceId
        override val vocalCharacter: String = profile.vocalCharacter
        override val accentStyle: String = profile.accentStyle
        override val directionPrompt: String = profile.directionPrompt
        override val defaultPitch: Float = profile.pitch.toFloat()
        override val defaultSpeed: Float = profile.speed.toFloat()
    }
}

sealed interface CloneAnalysisState {
    data object Idle : CloneAnalysisState
    data object Analyzing : CloneAnalysisState
    data class Ready(val analysis: VoiceCloneAnalysis) : CloneAnalysisState
    data class Error(val message: String) : CloneAnalysisState
}

sealed interface VoiceoverGenState {
    data object Idle : VoiceoverGenState
    data object Generating : VoiceoverGenState
    data class Ready(val take: VoiceoverTake, val localFileName: String) : VoiceoverGenState
    data class Error(val message: String) : VoiceoverGenState
}

class StudioViewModel(
    private val repository: StudioRepository,
    private val voiceAiService: VoiceAiService,
    val audioEngine: AudioEngine,
    private val currentUserId: String
) : ViewModel() {

    val voiceProfilesState: StateFlow<DataUiState<List<VoiceProfile>>> =
        repository.observeVoiceProfiles(currentUserId)
            .map<List<VoiceProfile>, DataUiState<List<VoiceProfile>>> { DataUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing voice profiles", rootError)
                emit(DataUiState.Error(rootError.message ?: "Gagal memuat profil suara."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = DataUiState.Loading
            )

    val takesState: StateFlow<DataUiState<List<VoiceoverTake>>> =
        repository.observeVoiceoverTakes(currentUserId)
            .map<List<VoiceoverTake>, DataUiState<List<VoiceoverTake>>> { DataUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing voiceover takes", rootError)
                emit(DataUiState.Error(rootError.message ?: "Gagal memuat riwayat voice over."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = DataUiState.Loading
            )

    val playbackState: StateFlow<PlaybackState> = audioEngine.playbackState
    val isRecordingSample: StateFlow<Boolean> = audioEngine.isRecording
    val recordingLevel: StateFlow<Float> = audioEngine.recordingLevel
    val recordingElapsedMs: StateFlow<Long> = audioEngine.recordingElapsedMs

    private val _selectedVoice = MutableStateFlow<SelectedVoice>(
        SelectedVoice.Template(StudioCatalog.templateVoices.first())
    )
    val selectedVoice: StateFlow<SelectedVoice> = _selectedVoice.asStateFlow()

    private val _selectedEmotion = MutableStateFlow(StudioCatalog.emotionPresets.first())
    val selectedEmotion: StateFlow<EmotionPreset> = _selectedEmotion.asStateFlow()

    private val _takeTitle = MutableStateFlow("Narasi Studio #1")
    val takeTitle: StateFlow<String> = _takeTitle.asStateFlow()

    private val _scriptText = MutableStateFlow(
        "Halo teman-teman! Selamat datang di VoxStudio. Kamu bisa mengubah naskah apa saja menjadi suara profesional dengan kloning suara atau template studio."
    )
    val scriptText: StateFlow<String> = _scriptText.asStateFlow()

    private val _pitch = MutableStateFlow(1.0f)
    val pitch: StateFlow<Float> = _pitch.asStateFlow()

    private val _speed = MutableStateFlow(1.0f)
    val speed: StateFlow<Float> = _speed.asStateFlow()

    private val _isPolishingScript = MutableStateFlow(false)
    val isPolishingScript: StateFlow<Boolean> = _isPolishingScript.asStateFlow()

    private val _generationState = MutableStateFlow<VoiceoverGenState>(VoiceoverGenState.Idle)
    val generationState: StateFlow<VoiceoverGenState> = _generationState.asStateFlow()

    private val _uploadedSample = MutableStateFlow<UploadedAudioSample?>(null)
    val uploadedSample: StateFlow<UploadedAudioSample?> = _uploadedSample.asStateFlow()

    private val _cloneAnalysisState = MutableStateFlow<CloneAnalysisState>(CloneAnalysisState.Idle)
    val cloneAnalysisState: StateFlow<CloneAnalysisState> = _cloneAnalysisState.asStateFlow()

    private val _cloneNameDraft = MutableStateFlow("")
    val cloneNameDraft: StateFlow<String> = _cloneNameDraft.asStateFlow()

    private val _clonePitchDraft = MutableStateFlow(1.0f)
    val clonePitchDraft: StateFlow<Float> = _clonePitchDraft.asStateFlow()

    private val _cloneSpeedDraft = MutableStateFlow(1.0f)
    val cloneSpeedDraft: StateFlow<Float> = _cloneSpeedDraft.asStateFlow()

    private val _isSavingClone = MutableStateFlow(false)
    val isSavingClone: StateFlow<Boolean> = _isSavingClone.asStateFlow()

    private val _previewingVoiceId = MutableStateFlow<String?>(null)
    val previewingVoiceId: StateFlow<String?> = _previewingVoiceId.asStateFlow()

    private val _renderingTakeId = MutableStateFlow<String?>(null)
    val renderingTakeId: StateFlow<String?> = _renderingTakeId.asStateFlow()

    private val _downloadingKey = MutableStateFlow<String?>(null)
    val downloadingKey: StateFlow<String?> = _downloadingKey.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun selectTemplateVoice(template: TemplateVoice) {
        _selectedVoice.value = SelectedVoice.Template(template)
        _pitch.value = template.defaultPitch.toFloat()
        _speed.value = template.defaultSpeed.toFloat()
        audioEngine.updatePlaybackTuning(_pitch.value, _speed.value)
    }

    fun selectClonedVoice(profile: VoiceProfile) {
        _selectedVoice.value = SelectedVoice.Cloned(profile)
        _pitch.value = profile.pitch.toFloat().coerceIn(0.7f, 1.4f)
        _speed.value = profile.speed.toFloat().coerceIn(0.7f, 1.5f)
        audioEngine.updatePlaybackTuning(_pitch.value, _speed.value)
    }

    fun selectEmotion(emotion: EmotionPreset) {
        _selectedEmotion.value = emotion
    }

    fun updateTitle(value: String) {
        _takeTitle.value = value.take(100)
    }

    fun updateScript(value: String) {
        _scriptText.value = value.take(3000)
    }

    fun updatePitch(value: Float) {
        val clamped = value.coerceIn(0.70f, 1.40f)
        _pitch.value = clamped
        audioEngine.updatePlaybackTuning(clamped, _speed.value)
    }

    fun updateSpeed(value: Float) {
        val clamped = value.coerceIn(0.70f, 1.50f)
        _speed.value = clamped
        audioEngine.updatePlaybackTuning(_pitch.value, clamped)
    }

    fun polishScriptWithAi() {
        if (_isPolishingScript.value) return
        val draft = _scriptText.value
        if (draft.isBlank()) {
            _snackbarMessage.value = "Tulis topik atau draf singkat terlebih dahulu."
            return
        }
        viewModelScope.launch {
            _isPolishingScript.value = true
            val result = voiceAiService.polishVoiceoverScript(
                topicOrDraft = draft,
                emotionStyle = _selectedEmotion.value.label
            ) { partial ->
                _scriptText.value = partial.take(3000)
            }
            _isPolishingScript.value = false
            result.onSuccess { polished ->
                _scriptText.value = polished.take(3000)
                _snackbarMessage.value = "Naskah disempurnakan untuk Voice Over."
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal menyempurnakan naskah."
            }
        }
    }

    fun generateVoiceover() {
        if (_generationState.value is VoiceoverGenState.Generating) return
        val script = _scriptText.value.trim()
        if (script.isEmpty()) {
            _generationState.value = VoiceoverGenState.Error("Naskah voice over tidak boleh kosong.")
            return
        }

        val voice = _selectedVoice.value
        val emotion = _selectedEmotion.value
        val title = _takeTitle.value.trim().ifEmpty { "Voiceover ${voice.displayName}" }.take(100)
        val pitchVal = _pitch.value
        val speedVal = _speed.value

        viewModelScope.launch {
            _generationState.value = VoiceoverGenState.Generating
            val aiResult = voiceAiService.generateVoiceoverAudio(
                scriptText = script,
                baseVoiceId = voice.baseVoiceId,
                directionPrompt = voice.directionPrompt,
                emotionInstruction = emotion.styleInstruction
            )

            aiResult.onSuccess { generated ->
                val fileName = "vo_${System.currentTimeMillis()}.wav"
                val (file, durationMs) = audioEngine.saveGeneratedAudioAsWav(
                    rawBytes = generated.audioBytes,
                    mimeType = generated.mimeType,
                    fileName = fileName
                )
                val take = VoiceoverTake(
                    userId = currentUserId,
                    title = title,
                    scriptText = script,
                    voiceName = voice.displayName,
                    voiceSourceType = voice.sourceType.name,
                    baseVoiceId = voice.baseVoiceId,
                    emotionPreset = emotion.id,
                    pitch = pitchVal.toDouble(),
                    speed = speedVal.toDouble(),
                    durationMs = durationMs,
                    audioFileName = fileName
                )
                val saveResult = repository.saveVoiceoverTake(take)
                saveResult.onSuccess { docId ->
                    val savedTake = take.copy(id = docId)
                    _generationState.value = VoiceoverGenState.Ready(savedTake, fileName)
                    audioEngine.playFile(
                        audioKey = fileName,
                        file = file,
                        title = title,
                        subtitle = "${voice.displayName} • ${emotion.label}",
                        pitch = pitchVal,
                        speed = speedVal,
                        scope = viewModelScope
                    )
                }.onFailure { err ->
                    // Still allow local playback even if cloud metadata write had an issue
                    _generationState.value = VoiceoverGenState.Ready(take, fileName)
                    audioEngine.playFile(
                        audioKey = fileName,
                        file = file,
                        title = title,
                        subtitle = "${voice.displayName} • ${emotion.label}",
                        pitch = pitchVal,
                        speed = speedVal,
                        scope = viewModelScope
                    )
                    _snackbarMessage.value = "Audio dibuat, namun gagal sinkron ke cloud: ${err.localizedMessage}"
                }
            }.onFailure { err ->
                _generationState.value = VoiceoverGenState.Error(
                    err.localizedMessage ?: "Gagal membuat suara Voice Over."
                )
            }
        }
    }

    fun previewTemplateVoice(template: TemplateVoice) {
        if (_previewingVoiceId.value != null) return
        val cachedFile = audioEngine.getTakeFile("preview_${template.baseVoiceId}.wav")
        if (cachedFile.exists() && cachedFile.length() > 44L) {
            audioEngine.playFile(
                audioKey = "preview_${template.baseVoiceId}",
                file = cachedFile,
                title = "Preview: ${template.displayName}",
                subtitle = template.roleTag,
                pitch = template.defaultPitch.toFloat(),
                speed = template.defaultSpeed.toFloat(),
                scope = viewModelScope
            )
            return
        }

        viewModelScope.launch {
            _previewingVoiceId.value = template.baseVoiceId
            val result = voiceAiService.generateVoiceoverAudio(
                scriptText = template.samplePreviewLine,
                baseVoiceId = template.baseVoiceId,
                directionPrompt = template.directionPrompt,
                emotionInstruction = "natural studio sample"
            )
            _previewingVoiceId.value = null
            result.onSuccess { audio ->
                val (file, _) = audioEngine.saveGeneratedAudioAsWav(
                    rawBytes = audio.audioBytes,
                    mimeType = audio.mimeType,
                    fileName = "preview_${template.baseVoiceId}.wav"
                )
                audioEngine.playFile(
                    audioKey = "preview_${template.baseVoiceId}",
                    file = file,
                    title = "Preview: ${template.displayName}",
                    subtitle = template.roleTag,
                    pitch = template.defaultPitch.toFloat(),
                    speed = template.defaultSpeed.toFloat(),
                    scope = viewModelScope
                )
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal memutar preview suara."
            }
        }
    }

    fun handlePickedAudioUri(uri: Uri) {
        viewModelScope.launch {
            val result = audioEngine.readAudioFromUri(uri)
            result.onSuccess { sample ->
                _uploadedSample.value = sample
                _cloneAnalysisState.value = CloneAnalysisState.Idle
                _snackbarMessage.value = "Sampel '${sample.fileName}' siap dianalisis."
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal membaca file audio."
            }
        }
    }

    fun startMicSampleRecording() {
        val result = audioEngine.startRecordingSample(viewModelScope)
        result.onFailure { err ->
            _snackbarMessage.value = err.localizedMessage ?: "Gagal memulai perekaman suara."
        }
    }

    fun stopMicSampleRecording() {
        viewModelScope.launch {
            val sample = audioEngine.stopRecordingSample()
            if (sample != null) {
                _uploadedSample.value = sample
                _cloneAnalysisState.value = CloneAnalysisState.Idle
                _snackbarMessage.value = "Rekaman suara siap dianalisis untuk kloning."
            } else {
                _snackbarMessage.value = "Rekaman terlalu pendek. Rekam minimal 2 detik suara jelas."
            }
        }
    }

    fun analyzeUploadedSample() {
        val sample = _uploadedSample.value
        if (sample == null) {
            _cloneAnalysisState.value = CloneAnalysisState.Error("Unggah file audio atau rekam suara terlebih dahulu.")
            return
        }
        if (_cloneAnalysisState.value is CloneAnalysisState.Analyzing) return

        viewModelScope.launch {
            _cloneAnalysisState.value = CloneAnalysisState.Analyzing
            val result = voiceAiService.analyzeVoiceSample(
                audioBytes = sample.bytes,
                mimeType = sample.mimeType,
                sampleFileName = sample.fileName
            )
            result.onSuccess { analysis ->
                _cloneNameDraft.value = analysis.suggestedName
                _clonePitchDraft.value = analysis.recommendedPitch.toFloat()
                _cloneSpeedDraft.value = analysis.recommendedSpeed.toFloat()
                _cloneAnalysisState.value = CloneAnalysisState.Ready(analysis)
            }.onFailure { err ->
                _cloneAnalysisState.value = CloneAnalysisState.Error(
                    err.localizedMessage ?: "Gagal menganalisis karakter suara."
                )
            }
        }
    }

    fun updateCloneNameDraft(name: String) {
        _cloneNameDraft.value = name.take(60)
    }

    fun updateClonePitchDraft(value: Float) {
        _clonePitchDraft.value = value.coerceIn(0.75f, 1.35f)
    }

    fun updateCloneSpeedDraft(value: Float) {
        _cloneSpeedDraft.value = value.coerceIn(0.75f, 1.40f)
    }

    fun saveClonedVoiceProfile(onSavedAndSelected: () -> Unit) {
        val state = _cloneAnalysisState.value as? CloneAnalysisState.Ready ?: return
        if (_isSavingClone.value) return
        val name = _cloneNameDraft.value.trim().ifEmpty { state.analysis.suggestedName }.take(60)

        viewModelScope.launch {
            _isSavingClone.value = true
            val profile = VoiceProfile(
                userId = currentUserId,
                name = name,
                sourceType = VoiceSourceType.CLONED.name,
                baseVoiceId = state.analysis.baseVoiceId,
                vocalCharacter = state.analysis.vocalCharacter,
                accentStyle = state.analysis.accentStyle,
                directionPrompt = state.analysis.directionPrompt,
                sampleFileName = state.analysis.sampleFileName,
                pitch = _clonePitchDraft.value.toDouble(),
                speed = _cloneSpeedDraft.value.toDouble()
            )
            val result = repository.saveVoiceProfile(profile)
            _isSavingClone.value = false
            result.onSuccess { docId ->
                selectClonedVoice(profile.copy(id = docId))
                _cloneAnalysisState.value = CloneAnalysisState.Idle
                _uploadedSample.value = null
                _snackbarMessage.value = "Suara kloning '$name' disimpan & aktif di Studio!"
                onSavedAndSelected()
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal menyimpan profil kloning suara."
            }
        }
    }

    fun deleteVoiceProfile(profileId: String) {
        viewModelScope.launch {
            val result = repository.deleteVoiceProfile(profileId)
            result.onSuccess {
                val active = _selectedVoice.value
                if (active is SelectedVoice.Cloned && active.profile.id == profileId) {
                    selectTemplateVoice(StudioCatalog.templateVoices.first())
                }
                _snackbarMessage.value = "Profil suara dihapus."
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal menghapus profil suara."
            }
        }
    }

    fun playOrRenderTake(take: VoiceoverTake) {
        val fileName = take.audioFileName.ifBlank { "take_${take.id}.wav" }
        val localFile = audioEngine.getTakeFile(fileName)
        if (localFile.exists() && localFile.length() > 44L) {
            audioEngine.playFile(
                audioKey = fileName,
                file = localFile,
                title = take.title,
                subtitle = "${take.voiceName} • ${take.emotionPreset}",
                pitch = take.pitch.toFloat(),
                speed = take.speed.toFloat(),
                scope = viewModelScope
            )
            return
        }

        if (_renderingTakeId.value != null) return
        viewModelScope.launch {
            _renderingTakeId.value = take.id
            val emotionInstruction = StudioCatalog.emotionPresets
                .firstOrNull { it.id == take.emotionPreset }?.styleInstruction
                ?: "natural clear studio delivery"
            val result = voiceAiService.generateVoiceoverAudio(
                scriptText = take.scriptText,
                baseVoiceId = take.baseVoiceId,
                directionPrompt = "Speak matching voice persona ${take.voiceName}.",
                emotionInstruction = emotionInstruction
            )
            _renderingTakeId.value = null
            result.onSuccess { audio ->
                val (file, _) = audioEngine.saveGeneratedAudioAsWav(
                    rawBytes = audio.audioBytes,
                    mimeType = audio.mimeType,
                    fileName = fileName
                )
                audioEngine.playFile(
                    audioKey = fileName,
                    file = file,
                    title = take.title,
                    subtitle = "${take.voiceName} • ${take.emotionPreset}",
                    pitch = take.pitch.toFloat(),
                    speed = take.speed.toFloat(),
                    scope = viewModelScope
                )
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal merender ulang audio."
            }
        }
    }

    fun renameTake(take: VoiceoverTake, newTitle: String) {
        val clean = newTitle.trim().take(100)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val result = repository.updateTakePlayback(
                takeId = take.id,
                title = clean,
                pitch = take.pitch,
                speed = take.speed
            )
            result.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal mengubah judul."
            }
        }
    }

    fun deleteTake(take: VoiceoverTake) {
        viewModelScope.launch {
            val fileKey = take.audioFileName
            if (playbackState.value.activeAudioKey == fileKey) {
                audioEngine.stopPlayback()
            }
            val result = repository.deleteVoiceoverTake(take.id)
            result.onSuccess {
                audioEngine.deleteTakeAudioFile(fileKey)
                _snackbarMessage.value = "Take '${take.title}' dihapus."
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal menghapus take."
            }
        }
    }

    fun buildShareIntent(fileName: String, title: String): Intent? {
        val file = audioEngine.getTakeFile(fileName)
        return audioEngine.buildShareAudioIntent(file, title)
    }

    fun downloadAudioFile(
        fileName: String,
        title: String,
        onNeedDocumentPicker: (suggestedFileName: String) -> Unit
    ) {
        if (_downloadingKey.value != null) return
        viewModelScope.launch {
            _downloadingKey.value = fileName
            val result = audioEngine.saveAudioToDownloads(fileName, title)
            _downloadingKey.value = null
            result.onSuccess { savedPath ->
                _snackbarMessage.value = "Audio disimpan ke $savedPath"
            }.onFailure { err ->
                if (err is UnsupportedOperationException && err.message == "SAF_REQUIRED") {
                    onNeedDocumentPicker(audioEngine.buildDownloadFileName(title))
                } else {
                    _snackbarMessage.value = err.localizedMessage ?: "Gagal mengunduh audio."
                }
            }
        }
    }

    fun downloadOrRenderTake(
        take: VoiceoverTake,
        onNeedDocumentPicker: (fileName: String, suggestedFileName: String) -> Unit
    ) {
        if (_downloadingKey.value != null || _renderingTakeId.value != null) return
        val fileName = take.audioFileName.ifBlank { "take_${take.id}.wav" }
        val localFile = audioEngine.getTakeFile(fileName)
        if (localFile.exists() && localFile.length() > 44L) {
            downloadAudioFile(fileName, take.title) { suggested ->
                onNeedDocumentPicker(fileName, suggested)
            }
            return
        }

        viewModelScope.launch {
            _downloadingKey.value = take.id
            val emotionInstruction = StudioCatalog.emotionPresets
                .firstOrNull { it.id == take.emotionPreset }?.styleInstruction
                ?: "natural clear studio delivery"
            val aiResult = voiceAiService.generateVoiceoverAudio(
                scriptText = take.scriptText,
                baseVoiceId = take.baseVoiceId,
                directionPrompt = "Speak matching voice persona ${take.voiceName}.",
                emotionInstruction = emotionInstruction
            )
            aiResult.onSuccess { audio ->
                audioEngine.saveGeneratedAudioAsWav(
                    rawBytes = audio.audioBytes,
                    mimeType = audio.mimeType,
                    fileName = fileName
                )
                val saveResult = audioEngine.saveAudioToDownloads(fileName, take.title)
                _downloadingKey.value = null
                saveResult.onSuccess { savedPath ->
                    _snackbarMessage.value = "Audio disimpan ke $savedPath"
                }.onFailure { err ->
                    if (err is UnsupportedOperationException && err.message == "SAF_REQUIRED") {
                        onNeedDocumentPicker(fileName, audioEngine.buildDownloadFileName(take.title))
                    } else {
                        _snackbarMessage.value = err.localizedMessage ?: "Gagal mengunduh audio."
                    }
                }
            }.onFailure { err ->
                _downloadingKey.value = null
                _snackbarMessage.value = err.localizedMessage ?: "Gagal menyiapkan audio untuk diunduh."
            }
        }
    }

    fun saveAudioToChosenUri(fileName: String, targetUri: Uri) {
        viewModelScope.launch {
            val result = audioEngine.copyAudioToUri(fileName, targetUri)
            result.onSuccess {
                _snackbarMessage.value = "Audio WAV berhasil disimpan ke perangkat!"
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal menyimpan file audio."
            }
        }
    }

    fun togglePlayPause() {
        val state = playbackState.value
        if (state.isPlaying) {
            audioEngine.pausePlayback()
        } else if (state.activeAudioKey != null) {
            audioEngine.resumePlayback(viewModelScope)
        }
    }

    fun seekTo(positionMs: Int) {
        audioEngine.seekTo(positionMs)
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.stopPlayback()
    }
}
