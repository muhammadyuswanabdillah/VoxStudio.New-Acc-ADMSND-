package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.VoiceAiService
import com.example.audio.AmbientSoundEngine
import com.example.audio.AudioEngine
import com.example.audio.AudioEnhancerAndTrimProcessor
import com.example.audio.PlaybackState
import com.example.audio.SongAudioMixer
import com.example.audio.UploadedAudioSample
import com.example.data.model.AmbientMixSettings
import com.example.data.model.AmbientTrackPreset
import com.example.data.model.DubbingLanguage
import com.example.data.model.DuetMode
import com.example.data.model.DuetTurnLine
import com.example.data.model.EmotionPreset
import com.example.data.model.ExportAudioFormat
import com.example.data.model.GeneratedChordSheet
import com.example.data.model.SongGenrePreset
import com.example.data.model.SongVoiceSourceMode
import com.example.data.model.SpeakerSlot
import com.example.data.model.StudioCatalog
import com.example.data.model.TemplateVoice
import com.example.data.model.VoiceCloneAnalysis
import com.example.data.model.VoiceEffectPreset
import com.example.data.model.VoiceEffectSettings
import com.example.data.model.VoiceProfile
import com.example.data.model.VoiceSourceType
import com.example.data.model.VoiceoverTake
import com.example.data.repository.StudioRepository
import com.example.notifications.NoOpProcessNotifier
import com.example.notifications.ProcessNotifier
import com.example.ui.screens.TakeHistoryClassifier
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.pow

private const val TAG = "StudioViewModel"
private const val STOP_TIMEOUT_MS = 5000L
private const val NOTIF_ID_VOICEOVER = 2001
private const val NOTIF_ID_SONG = 2002
private const val NOTIF_ID_DUET = 2003
private const val NOTIF_ID_CLONING = 2004
private const val NOTIF_ID_EXPORT = 2005
private const val NOTIF_ID_AI_TEXT = 2006
private const val NOTIF_ID_CHORDS = 2007
private const val NOTIF_ID_FX = 2008
private const val NOTIF_ID_AMBIENT = 2009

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

sealed interface SongGenState {
    data object Idle : SongGenState
    data object ComposingLyrics : SongGenState
    data object AnalyzingVoice : SongGenState
    data object SynthesizingVocal : SongGenState
    data object MixingTrack : SongGenState
    data class Ready(
        val take: VoiceoverTake,
        val localFileName: String,
        val lyrics: String,
        val genreLabel: String,
        val bpm: Int,
        val musicalKey: String,
        val chords: List<String>
    ) : SongGenState
    data class Error(val message: String) : SongGenState
}

sealed interface DuetGenState {
    data object Idle : DuetGenState
    data class Generating(val currentTurn: Int, val totalTurns: Int, val statusLabel: String) : DuetGenState
    data class Ready(val take: VoiceoverTake, val localFileName: String, val turnsCount: Int) : DuetGenState
    data class Error(val message: String) : DuetGenState
}

data class TrimExportTarget(
    val fileName: String,
    val title: String,
    val durationMs: Long,
    val waveform: List<Float>,
    val takeId: String? = null
)

sealed interface ChordGenState {
    data object Idle : ChordGenState
    data object Generating : ChordGenState
    data class Ready(val sheet: GeneratedChordSheet) : ChordGenState
    data class Error(val message: String) : ChordGenState
}

enum class StudioTargetTab {
    VOICE_OVER,
    SONG,
    DUET
}

enum class ProcessPhase {
    RUNNING,
    COMPLETED,
    FAILED
}

data class ProcessNotificationState(
    val id: Int,
    val title: String,
    val subtitle: String,
    val phase: ProcessPhase,
    val progressPercent: Int? = null
)

data class ActionConfirmationRequest(
    val title: String,
    val question: String,
    val detailChip: String? = null,
    val confirmLabel: String = "Ya, Lanjutkan",
    val cancelLabel: String = "Batal",
    val isDestructive: Boolean = false,
    val onConfirm: () -> Unit
)

class StudioViewModel(
    private val repository: StudioRepository,
    private val voiceAiService: VoiceAiService,
    val audioEngine: AudioEngine,
    private val currentUserId: String,
    private val processNotifier: ProcessNotifier = NoOpProcessNotifier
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

    private val _voiceEffectSettings = MutableStateFlow(VoiceEffectSettings())
    val voiceEffectSettings: StateFlow<VoiceEffectSettings> = _voiceEffectSettings.asStateFlow()

    private val _ambientMixSettings = MutableStateFlow(AmbientMixSettings())
    val ambientMixSettings: StateFlow<AmbientMixSettings> = _ambientMixSettings.asStateFlow()

    private val _previewingAmbientId = MutableStateFlow<String?>(null)
    val previewingAmbientId: StateFlow<String?> = _previewingAmbientId.asStateFlow()

    private val _isProcessingEffects = MutableStateFlow(false)
    val isProcessingEffects: StateFlow<Boolean> = _isProcessingEffects.asStateFlow()

    private var effectRenderJob: Job? = null
    private var ambientPreviewJob: Job? = null

    private val _activeRecordingOwner = MutableStateFlow<String?>(null)
    val activeRecordingOwner: StateFlow<String?> = _activeRecordingOwner.asStateFlow()

    // Dedicated Song Studio states
    private val _songVoiceMode = MutableStateFlow(SongVoiceSourceMode.TEMPLATE)
    val songVoiceMode: StateFlow<SongVoiceSourceMode> = _songVoiceMode.asStateFlow()

    private val _songSelectedVoice = MutableStateFlow<SelectedVoice>(
        SelectedVoice.Template(StudioCatalog.templateVoices.first())
    )
    val songSelectedVoice: StateFlow<SelectedVoice> = _songSelectedVoice.asStateFlow()

    private val _songCustomSample = MutableStateFlow<UploadedAudioSample?>(null)
    val songCustomSample: StateFlow<UploadedAudioSample?> = _songCustomSample.asStateFlow()

    private val _songVoiceAnalysisState = MutableStateFlow<CloneAnalysisState>(CloneAnalysisState.Idle)
    val songVoiceAnalysisState: StateFlow<CloneAnalysisState> = _songVoiceAnalysisState.asStateFlow()

    private val _songTitle = MutableStateFlow("")
    val songTitle: StateFlow<String> = _songTitle.asStateFlow()

    private val _songTopicOrLyrics = MutableStateFlow(
        "Langit pagi menyapa kota yang terjaga\nLangkah kecil membawa mimpi menyala\nBersama nada kita melaju tanpa ragu\nHari ini milik kita untuk bersinar selalu"
    )
    val songTopicOrLyrics: StateFlow<String> = _songTopicOrLyrics.asStateFlow()

    private val _songSelectedGenre = MutableStateFlow(StudioCatalog.songGenrePresets.first())
    val songSelectedGenre: StateFlow<SongGenrePreset> = _songSelectedGenre.asStateFlow()

    private val _songInstrumentalMix = MutableStateFlow(0.68f)
    val songInstrumentalMix: StateFlow<Float> = _songInstrumentalMix.asStateFlow()

    private val _songBpm = MutableStateFlow(StudioCatalog.songGenrePresets.first().defaultBpm)
    val songBpm: StateFlow<Int> = _songBpm.asStateFlow()

    private val _songChords = MutableStateFlow(StudioCatalog.songGenrePresets.first().defaultChords)
    val songChords: StateFlow<List<String>> = _songChords.asStateFlow()

    private val _songMusicalKey = MutableStateFlow("C Major")
    val songMusicalKey: StateFlow<String> = _songMusicalKey.asStateFlow()

    private val _songVocalCue = MutableStateFlow(StudioCatalog.songGenrePresets.first().musicalDirection)
    val songVocalCue: StateFlow<String> = _songVocalCue.asStateFlow()

    private val _isComposingSongLyrics = MutableStateFlow(false)
    val isComposingSongLyrics: StateFlow<Boolean> = _isComposingSongLyrics.asStateFlow()

    private val _songGenState = MutableStateFlow<SongGenState>(SongGenState.Idle)
    val songGenState: StateFlow<SongGenState> = _songGenState.asStateFlow()

    // Noise Reducer & Voice Enhancer states
    private val _isEnhancingSample = MutableStateFlow(false)
    val isEnhancingSample: StateFlow<Boolean> = _isEnhancingSample.asStateFlow()

    private val _enhancedSampleNotice = MutableStateFlow<String?>(null)
    val enhancedSampleNotice: StateFlow<String?> = _enhancedSampleNotice.asStateFlow()

    private val _songSampleEnhancedNotice = MutableStateFlow<String?>(null)
    val songSampleEnhancedNotice: StateFlow<String?> = _songSampleEnhancedNotice.asStateFlow()

    // Dubbing & Auto-Translate states
    private val _selectedDubbingLanguage = MutableStateFlow(StudioCatalog.dubbingLanguages.first())
    val selectedDubbingLanguage: StateFlow<DubbingLanguage> = _selectedDubbingLanguage.asStateFlow()

    private val _isDubbingTranslating = MutableStateFlow(false)
    val isDubbingTranslating: StateFlow<Boolean> = _isDubbingTranslating.asStateFlow()

    // Duet & Multi-Speaker states
    private val _duetMode = MutableStateFlow(DuetMode.DIALOG)
    val duetMode: StateFlow<DuetMode> = _duetMode.asStateFlow()

    private val _duetSpeakerA = MutableStateFlow<SelectedVoice>(
        SelectedVoice.Template(StudioCatalog.templateVoices[0])
    )
    val duetSpeakerA: StateFlow<SelectedVoice> = _duetSpeakerA.asStateFlow()

    private val _duetSpeakerB = MutableStateFlow<SelectedVoice>(
        SelectedVoice.Template(StudioCatalog.templateVoices[1])
    )
    val duetSpeakerB: StateFlow<SelectedVoice> = _duetSpeakerB.asStateFlow()

    private val _duetTitle = MutableStateFlow("Obrolan Studio Duet")
    val duetTitle: StateFlow<String> = _duetTitle.asStateFlow()

    private val _duetTopicDraft = MutableStateFlow("Bahas tren konten audio AI dan ide kreatif kreator lokal")
    val duetTopicDraft: StateFlow<String> = _duetTopicDraft.asStateFlow()

    private val _duetTurns = MutableStateFlow(
        listOf(
            DuetTurnLine("init_1", SpeakerSlot.A, "Halo semuanya! Hari ini kita bakal bahas cara bikin konten audio yang langsung mencuri perhatian."),
            DuetTurnLine("init_2", SpeakerSlot.B, "Betul banget! Apalagi sekarang suara dialog dan lagu duet bisa diatur langsung dalam satu studio.")
        )
    )
    val duetTurns: StateFlow<List<DuetTurnLine>> = _duetTurns.asStateFlow()

    private val _duetSongGenre = MutableStateFlow(StudioCatalog.songGenrePresets.first())
    val duetSongGenre: StateFlow<SongGenrePreset> = _duetSongGenre.asStateFlow()

    private val _duetSongBpm = MutableStateFlow(StudioCatalog.songGenrePresets.first().defaultBpm)
    val duetSongBpm: StateFlow<Int> = _duetSongBpm.asStateFlow()

    private val _duetSongChords = MutableStateFlow(StudioCatalog.songGenrePresets.first().defaultChords)
    val duetSongChords: StateFlow<List<String>> = _duetSongChords.asStateFlow()

    private val _duetInstrumentalMix = MutableStateFlow(0.65f)
    val duetInstrumentalMix: StateFlow<Float> = _duetInstrumentalMix.asStateFlow()

    private val _isComposingDuet = MutableStateFlow(false)
    val isComposingDuet: StateFlow<Boolean> = _isComposingDuet.asStateFlow()

    private val _duetGenState = MutableStateFlow<DuetGenState>(DuetGenState.Idle)
    val duetGenState: StateFlow<DuetGenState> = _duetGenState.asStateFlow()

    // Trimmer & Multi-Format Export states
    private val _trimExportTarget = MutableStateFlow<TrimExportTarget?>(null)
    val trimExportTarget: StateFlow<TrimExportTarget?> = _trimExportTarget.asStateFlow()

    private val _isTrimOrExportBusy = MutableStateFlow(false)
    val isTrimOrExportBusy: StateFlow<Boolean> = _isTrimOrExportBusy.asStateFlow()

    // Auto-Generate Chord Sheet states
    private val _chordGenState = MutableStateFlow<ChordGenState>(ChordGenState.Idle)
    val chordGenState: StateFlow<ChordGenState> = _chordGenState.asStateFlow()

    private val _chordSheetModalVisible = MutableStateFlow(false)
    val chordSheetModalVisible: StateFlow<Boolean> = _chordSheetModalVisible.asStateFlow()

    private var chordGenJob: Job? = null

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _processNotification = MutableStateFlow<ProcessNotificationState?>(null)
    val processNotification: StateFlow<ProcessNotificationState?> = _processNotification.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<ActionConfirmationRequest?>(null)
    val pendingConfirmation: StateFlow<ActionConfirmationRequest?> = _pendingConfirmation.asStateFlow()

    private var processAutoDismissJob: Job? = null

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun requestConfirmation(
        title: String,
        question: String,
        detailChip: String? = null,
        confirmLabel: String = "Ya, Lanjutkan",
        cancelLabel: String = "Batal",
        isDestructive: Boolean = false,
        onConfirm: () -> Unit
    ) {
        _pendingConfirmation.value = ActionConfirmationRequest(
            title = title,
            question = question,
            detailChip = detailChip,
            confirmLabel = confirmLabel,
            cancelLabel = cancelLabel,
            isDestructive = isDestructive,
            onConfirm = onConfirm
        )
    }

    fun confirmPendingAction() {
        val action = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        action.onConfirm()
    }

    fun dismissPendingConfirmation() {
        _pendingConfirmation.value = null
    }

    fun dismissProcessNotification() {
        processAutoDismissJob?.cancel()
        _processNotification.value = null
    }

    private fun notifyProcessRunning(
        id: Int,
        title: String,
        subtitle: String,
        progressPercent: Int? = null
    ) {
        processAutoDismissJob?.cancel()
        _processNotification.value = ProcessNotificationState(
            id = id,
            title = title,
            subtitle = subtitle,
            phase = ProcessPhase.RUNNING,
            progressPercent = progressPercent
        )
        processNotifier.notifyProgress(id, title, subtitle, progressPercent)
    }

    private fun notifyProcessCompleted(
        id: Int,
        title: String,
        subtitle: String
    ) {
        processAutoDismissJob?.cancel()
        _processNotification.value = ProcessNotificationState(
            id = id,
            title = title,
            subtitle = subtitle,
            phase = ProcessPhase.COMPLETED,
            progressPercent = 100
        )
        processNotifier.notifyCompleted(id, title, subtitle)
        processAutoDismissJob = viewModelScope.launch {
            delay(4500L)
            if (_processNotification.value?.id == id &&
                _processNotification.value?.phase == ProcessPhase.COMPLETED
            ) {
                _processNotification.value = null
            }
        }
    }

    private fun notifyProcessFailed(
        id: Int,
        title: String,
        subtitle: String
    ) {
        processAutoDismissJob?.cancel()
        _processNotification.value = ProcessNotificationState(
            id = id,
            title = title,
            subtitle = subtitle,
            phase = ProcessPhase.FAILED,
            progressPercent = null
        )
        processNotifier.notifyFailed(id, title, subtitle)
        processAutoDismissJob = viewModelScope.launch {
            delay(5500L)
            if (_processNotification.value?.id == id &&
                _processNotification.value?.phase == ProcessPhase.FAILED
            ) {
                _processNotification.value = null
            }
        }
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
            notifyProcessRunning(
                NOTIF_ID_AI_TEXT,
                "Menyempurnakan Naskah",
                "Mengadaptasi gaya bicara ${_selectedEmotion.value.label}..."
            )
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
                notifyProcessCompleted(
                    NOTIF_ID_AI_TEXT,
                    "Naskah Disempurnakan",
                    "Naskah Voice Over siap digunakan."
                )
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Gagal menyempurnakan naskah."
                _snackbarMessage.value = msg
                notifyProcessFailed(NOTIF_ID_AI_TEXT, "Gagal Menyempurnakan Naskah", msg)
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
            notifyProcessRunning(
                NOTIF_ID_VOICEOVER,
                "Membuat Voice Over",
                "Merender suara ${voice.displayName} (${emotion.label})...",
                progressPercent = 35
            )
            val aiResult = voiceAiService.generateVoiceoverAudio(
                scriptText = script,
                baseVoiceId = voice.baseVoiceId,
                directionPrompt = voice.directionPrompt,
                emotionInstruction = emotion.styleInstruction
            )

            aiResult.onSuccess { generated ->
                notifyProcessRunning(
                    NOTIF_ID_VOICEOVER,
                    "Menyimpan Voice Over",
                    "Memproses audio WAV & sinkronisasi riwayat...",
                    progressPercent = 80
                )
                val fileName = "vo_${System.currentTimeMillis()}.wav"
                val (dryFile, dryDurationMs) = audioEngine.saveGeneratedAudioAsWav(
                    rawBytes = generated.audioBytes,
                    mimeType = generated.mimeType,
                    fileName = fileName
                )
                val activeAmbientMix = _ambientMixSettings.value
                var playbackFile = dryFile
                var finalDurationMs = dryDurationMs
                if (activeAmbientMix.isActive) {
                    notifyProcessRunning(
                        NOTIF_ID_VOICEOVER,
                        "Mencampur Latar Ambience",
                        "Menyelaraskan vokal dengan ${StudioCatalog.ambientTracks.firstOrNull { it.id == activeAmbientMix.trackId }?.title ?: "Latar Audio"}...",
                        progressPercent = 90
                    )
                    val mixedRes = audioEngine.applyEffectsToTake(
                        fileName = fileName,
                        settings = VoiceEffectSettings(),
                        ambientMix = activeAmbientMix
                    )
                    mixedRes.onSuccess { (fxFile, fxDuration) ->
                        playbackFile = fxFile
                        finalDurationMs = fxDuration
                    }
                }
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
                    durationMs = finalDurationMs,
                    audioFileName = fileName
                )
                val saveResult = repository.saveVoiceoverTake(take)
                _voiceEffectSettings.value = VoiceEffectSettings()
                val subtitleLabel = buildString {
                    append("${voice.displayName} • ${emotion.label}")
                    if (activeAmbientMix.trackId != "none") {
                        val trackTitle = StudioCatalog.ambientTracks
                            .firstOrNull { it.id == activeAmbientMix.trackId }?.title
                        if (!trackTitle.isNullOrBlank()) {
                            append(" • $trackTitle")
                        }
                    }
                }
                saveResult.onSuccess { docId ->
                    val savedTake = take.copy(id = docId)
                    _generationState.value = VoiceoverGenState.Ready(savedTake, fileName)
                    notifyProcessCompleted(
                        NOTIF_ID_VOICEOVER,
                        "Voice Over Selesai",
                        "'$title' (${voice.displayName}) siap diputar & diunduh."
                    )
                    audioEngine.playFile(
                        audioKey = fileName,
                        file = playbackFile,
                        title = title,
                        subtitle = subtitleLabel,
                        pitch = pitchVal,
                        speed = speedVal,
                        scope = viewModelScope
                    )
                }.onFailure { err ->
                    // Still allow local playback even if cloud metadata write had an issue
                    _generationState.value = VoiceoverGenState.Ready(take, fileName)
                    notifyProcessCompleted(
                        NOTIF_ID_VOICEOVER,
                        "Voice Over Selesai (Lokal)",
                        "'$title' siap diputar, sinkron cloud tertunda."
                    )
                    audioEngine.playFile(
                        audioKey = fileName,
                        file = playbackFile,
                        title = title,
                        subtitle = subtitleLabel,
                        pitch = pitchVal,
                        speed = speedVal,
                        scope = viewModelScope
                    )
                    _snackbarMessage.value = "Audio dibuat, namun gagal sinkron ke cloud: ${err.localizedMessage}"
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Gagal membuat suara Voice Over."
                _generationState.value = VoiceoverGenState.Error(msg)
                notifyProcessFailed(NOTIF_ID_VOICEOVER, "Voice Over Gagal", msg)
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
        result.onSuccess {
            _activeRecordingOwner.value = "voice_lab"
        }.onFailure { err ->
            _snackbarMessage.value = err.localizedMessage ?: "Gagal memulai perekaman suara."
        }
    }

    fun stopMicSampleRecording() {
        viewModelScope.launch {
            val sample = audioEngine.stopRecordingSample()
            _activeRecordingOwner.value = null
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
            notifyProcessRunning(
                NOTIF_ID_CLONING,
                "Menganalisis DNA Vokal",
                "Memetakan karakter, intonasi & timbre '${sample.fileName}'...",
                progressPercent = 45
            )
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
                notifyProcessCompleted(
                    NOTIF_ID_CLONING,
                    "Blueprint Kloning Siap",
                    "Karakter vokal '${analysis.suggestedName}' berhasil dianalisis."
                )
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Gagal menganalisis karakter suara."
                _cloneAnalysisState.value = CloneAnalysisState.Error(msg)
                notifyProcessFailed(NOTIF_ID_CLONING, "Analisis Kloning Gagal", msg)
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
            val isSameTrack = playbackState.value.activeAudioKey == fileName
            val fileToPlay = if (isSameTrack) {
                audioEngine.getEffectiveFile(fileName, !_voiceEffectSettings.value.isDefault)
            } else {
                _voiceEffectSettings.value = VoiceEffectSettings()
                localFile
            }
            audioEngine.playFile(
                audioKey = fileName,
                file = fileToPlay,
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
            val isSong = take.emotionPreset.startsWith("Lagu")
            val procId = if (isSong) NOTIF_ID_SONG else NOTIF_ID_VOICEOVER
            notifyProcessRunning(
                procId,
                if (isSong) "Merender Ulang Lagu" else "Merender Ulang Audio",
                "Menyiapkan '${take.title}' dari cloud...",
                progressPercent = 40
            )
            if (isSong) {
                val genreName = take.emotionPreset.removePrefix("Lagu • ").trim()
                val genre = StudioCatalog.songGenrePresets
                    .firstOrNull { it.label.equals(genreName, ignoreCase = true) }
                    ?: StudioCatalog.songGenrePresets.first()
                val vocalResult = voiceAiService.generateSingingVocalAudio(
                    lyrics = take.scriptText,
                    baseVoiceId = take.baseVoiceId,
                    directionPrompt = "Perform in vocal persona ${take.voiceName}.",
                    genre = genre,
                    bpm = genre.defaultBpm,
                    vocalCue = genre.musicalDirection
                )
                vocalResult.onSuccess { audio ->
                    notifyProcessRunning(
                        procId,
                        "Mixing Ulang Lagu",
                        "Menggabungkan vokal & aransemen '${take.title}'...",
                        progressPercent = 82
                    )
                    val mixResult = audioEngine.saveMixedSongWav(
                        vocalRawBytes = audio.audioBytes,
                        vocalMimeType = audio.mimeType,
                        genre = genre,
                        bpm = genre.defaultBpm,
                        chords = genre.defaultChords,
                        instrumentalMixLevel = 0.68f,
                        fileName = fileName
                    )
                    _renderingTakeId.value = null
                    mixResult.onSuccess { (file, _) ->
                        notifyProcessCompleted(
                            procId,
                            "Lagu Siap Diputar",
                            "'${take.title}' berhasil dirender."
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
                        val msg = err.localizedMessage ?: "Gagal me-mix ulang lagu."
                        _snackbarMessage.value = msg
                        notifyProcessFailed(procId, "Gagal Mixing Lagu", msg)
                    }
                }.onFailure { err ->
                    _renderingTakeId.value = null
                    val msg = err.localizedMessage ?: "Gagal merender ulang lagu."
                    _snackbarMessage.value = msg
                    notifyProcessFailed(procId, "Render Lagu Gagal", msg)
                }
            } else {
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
                    notifyProcessCompleted(
                        procId,
                        "Audio Siap Diputar",
                        "'${take.title}' berhasil dirender."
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
                    val msg = err.localizedMessage ?: "Gagal merender ulang audio."
                    _snackbarMessage.value = msg
                    notifyProcessFailed(procId, "Render Audio Gagal", msg)
                }
            }
        }
    }

    fun renameTake(take: VoiceoverTake, newTitle: String) {
        updateTakeDetails(
            take = take,
            newTitle = newTitle,
            newPitch = take.pitch.toFloat(),
            newSpeed = take.speed.toFloat()
        )
    }

    fun updateTakeDetails(
        take: VoiceoverTake,
        newTitle: String,
        newPitch: Float,
        newSpeed: Float
    ) {
        val clean = newTitle.trim().take(100)
        if (clean.isEmpty()) return
        val clampedPitch = newPitch.coerceIn(0.70f, 1.40f)
        val clampedSpeed = newSpeed.coerceIn(0.70f, 1.50f)

        if (playbackState.value.activeAudioKey == take.audioFileName) {
            audioEngine.updatePlaybackTuning(clampedPitch, clampedSpeed)
        }

        viewModelScope.launch {
            val result = repository.updateTakePlayback(
                takeId = take.id,
                title = clean,
                pitch = clampedPitch.toDouble(),
                speed = clampedSpeed.toDouble()
            )
            result.onSuccess {
                _snackbarMessage.value = "Proyek '$clean' diperbarui."
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal memperbarui detail proyek."
            }
        }
    }

    fun loadTakeIntoStudio(take: VoiceoverTake): StudioTargetTab {
        val savedProfiles = (voiceProfilesState.value as? DataUiState.Success<List<VoiceProfile>>)?.data.orEmpty()

        fun resolveVoice(name: String, baseId: String, sourceType: String): SelectedVoice {
            if (sourceType == VoiceSourceType.CLONED.name) {
                val matchedProfile = savedProfiles.firstOrNull {
                    it.name.equals(name, ignoreCase = true)
                } ?: savedProfiles.firstOrNull {
                    it.baseVoiceId == baseId
                }
                if (matchedProfile != null) {
                    return SelectedVoice.Cloned(matchedProfile)
                }
            }
            val matchedTemplate = StudioCatalog.templateVoices.firstOrNull {
                it.baseVoiceId.equals(baseId, ignoreCase = true) ||
                    it.displayName.equals(name, ignoreCase = true)
            } ?: StudioCatalog.templateVoices.first()
            return SelectedVoice.Template(matchedTemplate)
        }

        val isSong = TakeHistoryClassifier.isSongTake(take)
        val isDuet = TakeHistoryClassifier.isDuetTake(take)

        return when {
            isDuet -> {
                val cleanTitle = take.title
                    .removePrefix("[Lagu Duet]")
                    .removePrefix("[Duet]")
                    .trim()
                    .ifBlank { take.title }
                _duetTitle.value = cleanTitle.take(100)
                _duetMode.value = if (isSong) DuetMode.SONG_DUET else DuetMode.DIALOG
                if (isSong) {
                    val genreName = take.emotionPreset.removePrefix("Lagu • ").trim()
                    val genre = StudioCatalog.songGenrePresets.firstOrNull {
                        it.label.equals(genreName, ignoreCase = true)
                    } ?: StudioCatalog.songGenrePresets.first()
                    selectDuetSongGenre(genre)
                }

                val parsedLines = take.scriptText
                    .lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                if (parsedLines.isNotEmpty()) {
                    val speakerLabels = mutableListOf<String>()
                    val turns = parsedLines.mapIndexed { idx, line ->
                        val colonIdx = line.indexOf(':')
                        val (speakerName, body) = if (colonIdx in 1..32) {
                            line.substring(0, colonIdx).trim() to line.substring(colonIdx + 1).trim()
                        } else {
                            "" to line
                        }
                        if (speakerName.isNotEmpty() && !speakerLabels.contains(speakerName)) {
                            speakerLabels.add(speakerName)
                        }
                        val slot = when {
                            speakerName.isEmpty() -> if (idx % 2 == 0) SpeakerSlot.A else SpeakerSlot.B
                            speakerLabels.indexOf(speakerName) % 2 == 0 -> SpeakerSlot.A
                            else -> SpeakerSlot.B
                        }
                        DuetTurnLine(
                            id = "loaded_${idx}_${System.currentTimeMillis() % 10000}",
                            speaker = slot,
                            text = body.ifEmpty { line }.take(500)
                        )
                    }
                    _duetTurns.value = turns
                }
                _snackbarMessage.value = "Proyek duet '$cleanTitle' dimuat ke Duet Studio!"
                StudioTargetTab.DUET
            }

            isSong -> {
                val cleanTitle = take.title
                    .removePrefix("[Lagu]")
                    .trim()
                    .ifBlank { take.title }
                val genreName = take.emotionPreset.removePrefix("Lagu • ").trim()
                val genre = StudioCatalog.songGenrePresets.firstOrNull {
                    it.label.equals(genreName, ignoreCase = true)
                } ?: StudioCatalog.songGenrePresets.first()
                selectSongGenre(genre)
                _songVoiceMode.value = SongVoiceSourceMode.TEMPLATE
                _songSelectedVoice.value = resolveVoice(take.voiceName, take.baseVoiceId, take.voiceSourceType)
                _songTitle.value = cleanTitle.take(80)
                _songTopicOrLyrics.value = take.scriptText.take(1500)
                _snackbarMessage.value = "Proyek lagu '$cleanTitle' dimuat ke Lagu AI!"
                StudioTargetTab.SONG
            }

            else -> {
                val resolvedVoice = resolveVoice(take.voiceName, take.baseVoiceId, take.voiceSourceType)
                val emotion = StudioCatalog.emotionPresets.firstOrNull {
                    it.id.equals(take.emotionPreset, ignoreCase = true) ||
                        it.label.equals(take.emotionPreset, ignoreCase = true)
                } ?: StudioCatalog.emotionPresets.first()
                _selectedVoice.value = resolvedVoice
                _selectedEmotion.value = emotion
                _takeTitle.value = take.title.take(100)
                _scriptText.value = take.scriptText.take(3000)
                _pitch.value = take.pitch.toFloat().coerceIn(0.70f, 1.40f)
                _speed.value = take.speed.toFloat().coerceIn(0.70f, 1.50f)
                _snackbarMessage.value = "Proyek '${take.title}' dimuat ke Studio VO!"
                StudioTargetTab.VOICE_OVER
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

    private fun shouldUseEffectsForFile(fileName: String): Boolean {
        if (_voiceEffectSettings.value.isDefault && !_ambientMixSettings.value.isActive) return false
        val activeKey = playbackState.value.activeAudioKey
        val latestVoKey = (_generationState.value as? VoiceoverGenState.Ready)?.localFileName
        val latestSongKey = (_songGenState.value as? SongGenState.Ready)?.localFileName
        val latestDuetKey = (_duetGenState.value as? DuetGenState.Ready)?.localFileName
        return activeKey == fileName || latestVoKey == fileName || latestSongKey == fileName || latestDuetKey == fileName
    }

    fun updateEffectDraft(
        reverb: Float = _voiceEffectSettings.value.reverb,
        pitchSemitones: Float = _voiceEffectSettings.value.pitchSemitones,
        pitchFineCents: Float = _voiceEffectSettings.value.pitchFineCents,
        formantShift: Float = _voiceEffectSettings.value.formantShift,
        echo: Float = _voiceEffectSettings.value.echo,
        noiseClean: Boolean = _voiceEffectSettings.value.noiseClean,
        enhanceClarity: Boolean = _voiceEffectSettings.value.enhanceClarity
    ) {
        _voiceEffectSettings.value = VoiceEffectSettings(
            reverb = reverb.coerceIn(0f, 1f),
            pitchSemitones = pitchSemitones.coerceIn(-6f, 6f),
            pitchFineCents = pitchFineCents.coerceIn(-50f, 50f),
            formantShift = formantShift.coerceIn(-6f, 6f),
            echo = echo.coerceIn(0f, 1f),
            noiseClean = noiseClean,
            enhanceClarity = enhanceClarity
        )
    }

    fun applyCloningTuningToActiveProfile(preferSongVoice: Boolean = false) {
        val candidate = if (preferSongVoice) {
            (_songSelectedVoice.value as? SelectedVoice.Cloned)
                ?: (_selectedVoice.value as? SelectedVoice.Cloned)
        } else {
            (_selectedVoice.value as? SelectedVoice.Cloned)
                ?: (_songSelectedVoice.value as? SelectedVoice.Cloned)
        } ?: run {
            _snackbarMessage.value = "Pilih profil suara kloning terlebih dahulu untuk menyimpan kalibrasi."
            return
        }

        val fx = _voiceEffectSettings.value
        val ratio = 2.0.pow(fx.totalPitchSemitones.toDouble() / 12.0)
        val newPitch = (candidate.profile.pitch * ratio).coerceIn(0.70, 1.40)

        viewModelScope.launch {
            notifyProcessRunning(
                NOTIF_ID_CLONING,
                "Menyimpan Kalibrasi Kloning",
                "Memperbarui pitch profil '${candidate.profile.name}'..."
            )
            val result = repository.updateVoiceProfile(
                profileId = candidate.profile.id,
                name = candidate.profile.name,
                pitch = newPitch,
                speed = candidate.profile.speed
            )
            result.onSuccess {
                val updatedProfile = candidate.profile.copy(pitch = newPitch)
                if ((_selectedVoice.value as? SelectedVoice.Cloned)?.profile?.id == updatedProfile.id) {
                    _selectedVoice.value = SelectedVoice.Cloned(updatedProfile)
                    _pitch.value = newPitch.toFloat()
                }
                if ((_songSelectedVoice.value as? SelectedVoice.Cloned)?.profile?.id == updatedProfile.id) {
                    _songSelectedVoice.value = SelectedVoice.Cloned(updatedProfile)
                }
                val notice = String.format(
                    Locale.US,
                    "Kalibrasi pitch '%s' disimpan (%.2fx).",
                    updatedProfile.name,
                    newPitch
                )
                _snackbarMessage.value = notice
                notifyProcessCompleted(NOTIF_ID_CLONING, "Kalibrasi Disimpan", notice)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Gagal menyimpan kalibrasi profil kloning."
                _snackbarMessage.value = msg
                notifyProcessFailed(NOTIF_ID_CLONING, "Kalibrasi Gagal", msg)
            }
        }
    }

    fun toggleStudioNoiseEnhance(
        noiseClean: Boolean,
        enhanceClarity: Boolean,
        targetAudioKey: String? = null
    ) {
        _voiceEffectSettings.value = _voiceEffectSettings.value.copy(
            noiseClean = noiseClean,
            enhanceClarity = enhanceClarity
        )
        commitEffects(targetAudioKey = targetAudioKey, autoPlay = playbackState.value.isPlaying)
    }

    fun applyEffectPreset(preset: VoiceEffectPreset, targetAudioKey: String? = null) {
        _voiceEffectSettings.value = preset.settings.copy(
            noiseClean = _voiceEffectSettings.value.noiseClean,
            enhanceClarity = _voiceEffectSettings.value.enhanceClarity
        )
        commitEffects(targetAudioKey = targetAudioKey, autoPlay = true)
    }

    fun resetVoiceEffects(targetAudioKey: String? = null) {
        _voiceEffectSettings.value = VoiceEffectSettings()
        commitEffects(targetAudioKey = targetAudioKey, autoPlay = playbackState.value.isPlaying)
    }

    fun selectAmbientTrack(track: AmbientTrackPreset, applyTargetKey: String? = null) {
        val current = _ambientMixSettings.value
        val nextAmbientVol = if (track.id == "none") {
            0f
        } else if (current.trackId == "none" || current.ambientVolume <= 0.02f) {
            track.defaultMixLevel
        } else {
            current.ambientVolume
        }
        _ambientMixSettings.value = current.copy(
            trackId = track.id,
            ambientVolume = nextAmbientVol.coerceIn(0f, 1f),
            autoDucking = if (track.id == "none") current.autoDucking else track.recommendedDucking
        )
        if (!applyTargetKey.isNullOrBlank()) {
            commitEffects(targetAudioKey = applyTargetKey, autoPlay = playbackState.value.isPlaying)
        }
    }

    fun updateAmbientMixVolumes(
        voiceVolume: Float = _ambientMixSettings.value.voiceVolume,
        ambientVolume: Float = _ambientMixSettings.value.ambientVolume,
        autoDucking: Boolean = _ambientMixSettings.value.autoDucking
    ) {
        _ambientMixSettings.value = _ambientMixSettings.value.copy(
            voiceVolume = voiceVolume.coerceIn(0f, 1.5f),
            ambientVolume = ambientVolume.coerceIn(0f, 1f),
            autoDucking = autoDucking
        )
    }

    fun previewAmbientTrack(track: AmbientTrackPreset) {
        if (track.id == "none") {
            if (playbackState.value.activeAudioKey?.startsWith("ambient_preview_") == true) {
                audioEngine.stopPlayback()
            }
            return
        }
        val previewKey = "ambient_preview_${track.id}"
        if (playbackState.value.activeAudioKey == previewKey && playbackState.value.isPlaying) {
            audioEngine.pausePlayback()
            return
        }
        ambientPreviewJob?.cancel()
        ambientPreviewJob = viewModelScope.launch {
            _previewingAmbientId.value = track.id
            val previewFile = audioEngine.getAmbientPreviewFile(track.id)
            val fileRes = if (previewFile.exists() && previewFile.length() > 44L) {
                Result.success(previewFile)
            } else {
                AmbientSoundEngine.generatePreviewWavFile(
                    trackId = track.id,
                    outputFile = previewFile,
                    durationSec = 4.5f
                )
            }
            _previewingAmbientId.value = null
            fileRes.onSuccess { wavFile ->
                audioEngine.playFile(
                    audioKey = previewKey,
                    file = wavFile,
                    title = "Preview Latar: ${track.title}",
                    subtitle = "${track.category.label} • ${track.badgeLabel}",
                    pitch = 1.0f,
                    speed = 1.0f,
                    scope = viewModelScope
                )
            }.onFailure { err ->
                if (err !is CancellationException) {
                    _snackbarMessage.value = err.localizedMessage ?: "Gagal memutar preview ambience."
                }
            }
        }
    }

    fun applyAmbientMixToTake(targetAudioKey: String? = null, autoPlay: Boolean = true) {
        commitEffects(targetAudioKey = targetAudioKey, autoPlay = autoPlay)
    }

    fun resetAmbientMix(targetAudioKey: String? = null) {
        _ambientMixSettings.value = AmbientMixSettings()
        if (!targetAudioKey.isNullOrBlank() || playbackState.value.activeAudioKey != null || _generationState.value is VoiceoverGenState.Ready) {
            commitEffects(targetAudioKey = targetAudioKey, autoPlay = playbackState.value.isPlaying)
        }
    }

    fun commitEffects(targetAudioKey: String? = null, autoPlay: Boolean = false) {
        val audioKey = targetAudioKey
            ?: playbackState.value.activeAudioKey?.takeUnless { it.startsWith("ambient_preview_") || it.startsWith("preview_") }
            ?: (_generationState.value as? VoiceoverGenState.Ready)?.localFileName
            ?: (_songGenState.value as? SongGenState.Ready)?.localFileName
            ?: (_duetGenState.value as? DuetGenState.Ready)?.localFileName
            ?: return

        val snapshot = _voiceEffectSettings.value
        val ambientSnapshot = _ambientMixSettings.value
        val trackTitle = StudioCatalog.ambientTracks.firstOrNull { it.id == ambientSnapshot.trackId }?.title
        effectRenderJob?.cancel()
        effectRenderJob = viewModelScope.launch {
            _isProcessingEffects.value = true
            val isNeutral = snapshot.isDefault && !ambientSnapshot.isActive
            notifyProcessRunning(
                NOTIF_ID_FX,
                if (ambientSnapshot.isActive) "Memproses Mix & Efek Studio" else "Memproses Efek Suara",
                when {
                    isNeutral -> "Mengembalikan audio asli..."
                    ambientSnapshot.trackId != "none" && trackTitle != null ->
                        "Mencampur vokal + $trackTitle (${(ambientSnapshot.voiceVolume * 100).toInt()}% / ${(ambientSnapshot.ambientVolume * 100).toInt()}%)..."
                    else -> "Menerapkan filter reverb, pitch, formant & kejernihan..."
                }
            )
            val result = audioEngine.applyEffectsToTake(audioKey, snapshot, ambientSnapshot)
            _isProcessingEffects.value = false
            result.onSuccess { (file, _) ->
                notifyProcessCompleted(
                    NOTIF_ID_FX,
                    if (ambientSnapshot.isActive) "Mix Audio Diterapkan" else "Efek Suara Diterapkan",
                    when {
                        isNeutral -> "Audio dikembalikan ke profil standar."
                        ambientSnapshot.trackId != "none" && trackTitle != null ->
                            "Latar '$trackTitle' & balancing volume vokal aktif."
                        else -> "Tuning efek & formant studio aktif."
                    }
                )
                if (playbackState.value.activeAudioKey == audioKey) {
                    audioEngine.reloadActiveAudioFile(
                        audioKey = audioKey,
                        file = file,
                        scope = viewModelScope,
                        forcePlay = autoPlay
                    )
                } else if (autoPlay) {
                    val title = (_generationState.value as? VoiceoverGenState.Ready)
                        ?.takeIf { it.localFileName == audioKey }?.take?.title
                        ?: "Hasil Mix Studio"
                    val sub = buildString {
                        append("Mix Studio")
                        if (!trackTitle.isNullOrBlank() && ambientSnapshot.trackId != "none") {
                            append(" • $trackTitle")
                        }
                    }
                    audioEngine.playFile(
                        audioKey = audioKey,
                        file = file,
                        title = title,
                        subtitle = sub,
                        pitch = _pitch.value,
                        speed = _speed.value,
                        scope = viewModelScope
                    )
                }
            }.onFailure { err ->
                if (err !is CancellationException) {
                    val msg = err.localizedMessage ?: "Gagal menerapkan efek & mix suara."
                    _snackbarMessage.value = msg
                    notifyProcessFailed(NOTIF_ID_FX, "Mix Audio Gagal", msg)
                }
            }
        }
    }

    fun buildShareIntent(fileName: String, title: String): Intent? {
        val file = audioEngine.getEffectiveFile(fileName, shouldUseEffectsForFile(fileName))
        return audioEngine.buildShareAudioIntent(file, title)
    }

    fun downloadAudioFile(
        fileName: String,
        title: String,
        onNeedDocumentPicker: (suggestedFileName: String) -> Unit
    ) {
        if (_downloadingKey.value != null) return
        val useFx = shouldUseEffectsForFile(fileName)
        viewModelScope.launch {
            _downloadingKey.value = fileName
            notifyProcessRunning(
                NOTIF_ID_EXPORT,
                "Mengunduh Audio",
                "Menyimpan '$title' ke perangkat...",
                progressPercent = 50
            )
            val result = audioEngine.saveAudioToDownloads(fileName, title, useFx = useFx)
            _downloadingKey.value = null
            result.onSuccess { savedPath ->
                _snackbarMessage.value = "Audio disimpan ke $savedPath"
                notifyProcessCompleted(NOTIF_ID_EXPORT, "Unduhan Selesai", "'$title' tersimpan di $savedPath.")
            }.onFailure { err ->
                if (err is UnsupportedOperationException && err.message == "SAF_REQUIRED") {
                    dismissProcessNotification()
                    onNeedDocumentPicker(audioEngine.buildDownloadFileName(title))
                } else {
                    val msg = err.localizedMessage ?: "Gagal mengunduh audio."
                    _snackbarMessage.value = msg
                    notifyProcessFailed(NOTIF_ID_EXPORT, "Unduhan Gagal", msg)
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
            val isSong = take.emotionPreset.startsWith("Lagu")
            notifyProcessRunning(
                NOTIF_ID_EXPORT,
                "Menyiapkan Unduhan",
                "Merender '${take.title}' sebelum menyimpan...",
                progressPercent = 40
            )
            val saveReady: Result<Unit> = if (isSong) {
                val genreName = take.emotionPreset.removePrefix("Lagu • ").trim()
                val genre = StudioCatalog.songGenrePresets
                    .firstOrNull { it.label.equals(genreName, ignoreCase = true) }
                    ?: StudioCatalog.songGenrePresets.first()
                val vocalResult = voiceAiService.generateSingingVocalAudio(
                    lyrics = take.scriptText,
                    baseVoiceId = take.baseVoiceId,
                    directionPrompt = "Perform in vocal persona ${take.voiceName}.",
                    genre = genre,
                    bpm = genre.defaultBpm,
                    vocalCue = genre.musicalDirection
                )
                vocalResult.fold(
                    onSuccess = { audio ->
                        notifyProcessRunning(
                            NOTIF_ID_EXPORT,
                            "Mixing Lagu untuk Unduhan",
                            "Menggabungkan vokal & musik '${take.title}'...",
                            progressPercent = 75
                        )
                        audioEngine.saveMixedSongWav(
                            vocalRawBytes = audio.audioBytes,
                            vocalMimeType = audio.mimeType,
                            genre = genre,
                            bpm = genre.defaultBpm,
                            chords = genre.defaultChords,
                            instrumentalMixLevel = 0.68f,
                            fileName = fileName
                        ).map { Unit }
                    },
                    onFailure = { Result.failure(it) }
                )
            } else {
                val emotionInstruction = StudioCatalog.emotionPresets
                    .firstOrNull { it.id == take.emotionPreset }?.styleInstruction
                    ?: "natural clear studio delivery"
                val aiResult = voiceAiService.generateVoiceoverAudio(
                    scriptText = take.scriptText,
                    baseVoiceId = take.baseVoiceId,
                    directionPrompt = "Speak matching voice persona ${take.voiceName}.",
                    emotionInstruction = emotionInstruction
                )
                aiResult.map { audio ->
                    audioEngine.saveGeneratedAudioAsWav(
                        rawBytes = audio.audioBytes,
                        mimeType = audio.mimeType,
                        fileName = fileName
                    )
                }
            }

            saveReady.onSuccess {
                val saveResult = audioEngine.saveAudioToDownloads(
                    fileName = fileName,
                    displayTitle = take.title,
                    useFx = shouldUseEffectsForFile(fileName)
                )
                _downloadingKey.value = null
                saveResult.onSuccess { savedPath ->
                    _snackbarMessage.value = "Audio disimpan ke $savedPath"
                    notifyProcessCompleted(NOTIF_ID_EXPORT, "Unduhan Selesai", "'${take.title}' disimpan ke $savedPath.")
                }.onFailure { err ->
                    if (err is UnsupportedOperationException && err.message == "SAF_REQUIRED") {
                        dismissProcessNotification()
                        onNeedDocumentPicker(fileName, audioEngine.buildDownloadFileName(take.title))
                    } else {
                        val msg = err.localizedMessage ?: "Gagal mengunduh audio."
                        _snackbarMessage.value = msg
                        notifyProcessFailed(NOTIF_ID_EXPORT, "Unduhan Gagal", msg)
                    }
                }
            }.onFailure { err ->
                _downloadingKey.value = null
                val msg = err.localizedMessage ?: "Gagal menyiapkan audio untuk diunduh."
                _snackbarMessage.value = msg
                notifyProcessFailed(NOTIF_ID_EXPORT, "Unduhan Gagal", msg)
            }
        }
    }

    fun saveAudioToChosenUri(
        fileName: String,
        targetUri: Uri,
        format: ExportAudioFormat = ExportAudioFormat.WAV
    ) {
        val useFx = shouldUseEffectsForFile(fileName)
        viewModelScope.launch {
            _isTrimOrExportBusy.value = true
            notifyProcessRunning(
                NOTIF_ID_EXPORT,
                "Menyimpan File ${format.name}",
                "Menulis audio ke lokasi pilihan..."
            )
            val result = audioEngine.copyAudioToUri(fileName, targetUri, useFx = useFx, format = format)
            _isTrimOrExportBusy.value = false
            result.onSuccess {
                _snackbarMessage.value = "Audio ${format.name} berhasil disimpan ke perangkat!"
                notifyProcessCompleted(NOTIF_ID_EXPORT, "Ekspor ${format.name} Selesai", "File audio berhasil disimpan.")
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Gagal menyimpan file audio."
                _snackbarMessage.value = msg
                notifyProcessFailed(NOTIF_ID_EXPORT, "Gagal Menyimpan File", msg)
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

    // ---- Song Studio Feature Methods ----

    fun selectSongVoiceMode(mode: SongVoiceSourceMode) {
        _songVoiceMode.value = mode
        if (_songGenState.value is SongGenState.Error) {
            _songGenState.value = SongGenState.Idle
        }
    }

    fun selectSongTemplateVoice(template: TemplateVoice) {
        _songSelectedVoice.value = SelectedVoice.Template(template)
    }

    fun selectSongClonedVoice(profile: VoiceProfile) {
        _songSelectedVoice.value = SelectedVoice.Cloned(profile)
    }

    fun selectSongGenre(genre: SongGenrePreset) {
        _songSelectedGenre.value = genre
        _songBpm.value = genre.defaultBpm
        _songChords.value = genre.defaultChords
        _songVocalCue.value = genre.musicalDirection
    }

    fun updateSongTitle(title: String) {
        _songTitle.value = title.take(80)
    }

    fun updateSongTopicOrLyrics(text: String) {
        _songTopicOrLyrics.value = text.take(1500)
    }

    fun updateSongInstrumentalMix(value: Float) {
        _songInstrumentalMix.value = value.coerceIn(0f, 1f)
    }

    fun handleSongPickedAudioUri(uri: Uri) {
        viewModelScope.launch {
            val result = audioEngine.readAudioFromUri(uri)
            result.onSuccess { sample ->
                _songCustomSample.value = sample
                _songVoiceAnalysisState.value = CloneAnalysisState.Idle
                _snackbarMessage.value = "File suara '${sample.fileName}' dimuat. Menganalisis karakter vokal..."
                analyzeSongSampleInternal(sample)
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal membaca file audio."
            }
        }
    }

    fun startSongMicRecording() {
        val result = audioEngine.startRecordingSample(viewModelScope)
        result.onSuccess {
            _activeRecordingOwner.value = "song_studio"
        }.onFailure { err ->
            _snackbarMessage.value = err.localizedMessage ?: "Gagal memulai perekaman suara."
        }
    }

    fun stopSongMicRecording() {
        viewModelScope.launch {
            val sample = audioEngine.stopRecordingSample()
            _activeRecordingOwner.value = null
            if (sample != null) {
                _songCustomSample.value = sample
                _songVoiceAnalysisState.value = CloneAnalysisState.Idle
                _snackbarMessage.value = "Rekaman selesai. Menganalisis karakter vokal..."
                analyzeSongSampleInternal(sample)
            } else {
                _snackbarMessage.value = "Rekaman terlalu pendek. Rekam minimal 2 detik suara."
            }
        }
    }

    private suspend fun analyzeSongSampleInternal(sample: UploadedAudioSample): VoiceCloneAnalysis? {
        _songVoiceAnalysisState.value = CloneAnalysisState.Analyzing
        val result = voiceAiService.analyzeVoiceSample(
            audioBytes = sample.bytes,
            mimeType = sample.mimeType,
            sampleFileName = sample.fileName
        )
        return result.fold(
            onSuccess = { analysis ->
                _songVoiceAnalysisState.value = CloneAnalysisState.Ready(analysis)
                analysis
            },
            onFailure = { err ->
                _songVoiceAnalysisState.value = CloneAnalysisState.Error(
                    err.localizedMessage ?: "Gagal menganalisis karakter suara dari sampel."
                )
                null
            }
        )
    }

    fun composeSongLyricsWithAi() {
        if (_isComposingSongLyrics.value) return
        val draft = _songTopicOrLyrics.value.trim()
        if (draft.isEmpty()) {
            _snackbarMessage.value = "Tulis tema lagu atau draf lirik singkat terlebih dahulu."
            return
        }
        viewModelScope.launch {
            _isComposingSongLyrics.value = true
            notifyProcessRunning(
                NOTIF_ID_AI_TEXT,
                "Menulis Lirik & Aransemen",
                "Menyusun struktur lagu genre ${_songSelectedGenre.value.label}..."
            )
            val result = voiceAiService.composeSongPlan(
                topicOrDraft = draft,
                genre = _songSelectedGenre.value,
                preferredTitle = _songTitle.value
            )
            _isComposingSongLyrics.value = false
            result.onSuccess { plan ->
                if (_songTitle.value.isBlank()) {
                    _songTitle.value = plan.title
                }
                _songTopicOrLyrics.value = plan.lyrics
                _songBpm.value = plan.bpm
                _songChords.value = plan.chordProgression
                _songMusicalKey.value = plan.musicalKey
                _songVocalCue.value = plan.vocalDeliveryCue
                val msg = "Lirik & aransemen '${plan.title}' (${plan.bpm} BPM) siap!"
                _snackbarMessage.value = msg
                notifyProcessCompleted(NOTIF_ID_AI_TEXT, "Lirik Lagu Siap", msg)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Gagal membuat lirik lagu."
                _snackbarMessage.value = msg
                notifyProcessFailed(NOTIF_ID_AI_TEXT, "Gagal Membuat Lirik", msg)
            }
        }
    }

    fun generateFullSong() {
        val currentState = _songGenState.value
        if (currentState is SongGenState.ComposingLyrics ||
            currentState is SongGenState.AnalyzingVoice ||
            currentState is SongGenState.SynthesizingVocal ||
            currentState is SongGenState.MixingTrack
        ) return

        val rawLyricsOrTopic = _songTopicOrLyrics.value.trim()
        if (rawLyricsOrTopic.isEmpty()) {
            _songGenState.value = SongGenState.Error("Masukkan topik atau lirik lagu terlebih dahulu.")
            return
        }

        val mode = _songVoiceMode.value
        val genre = _songSelectedGenre.value
        val mixLevel = _songInstrumentalMix.value

        if ((mode == SongVoiceSourceMode.UPLOAD || mode == SongVoiceSourceMode.RECORD) &&
            _songCustomSample.value == null
        ) {
            _songGenState.value = SongGenState.Error(
                if (mode == SongVoiceSourceMode.UPLOAD) {
                    "Unggah file audio suara terlebih dahulu."
                } else {
                    "Rekam sampel suara lewat mikrofon terlebih dahulu."
                }
            )
            return
        }

        viewModelScope.launch {
            notifyProcessRunning(
                NOTIF_ID_SONG,
                "Memulai Produksi Lagu AI",
                "Menyiapkan karakter vokal genre ${genre.label}...",
                progressPercent = 20
            )
            // 1. Resolve Voice DNA (either Template/Clone profile or Upload/Record sample)
            var voiceName: String
            var baseVoiceId: String
            var directionPrompt: String
            var pitchMultiplier: Double
            var speedMultiplier: Double
            var sourceType: VoiceSourceType

            if (mode == SongVoiceSourceMode.TEMPLATE) {
                val chosen = _songSelectedVoice.value
                voiceName = chosen.displayName
                baseVoiceId = chosen.baseVoiceId
                directionPrompt = chosen.directionPrompt
                pitchMultiplier = chosen.defaultPitch.toDouble()
                speedMultiplier = chosen.defaultSpeed.toDouble()
                sourceType = chosen.sourceType
            } else {
                val sample = _songCustomSample.value ?: return@launch
                val existingAnalysis = (_songVoiceAnalysisState.value as? CloneAnalysisState.Ready)?.analysis
                val analysis = existingAnalysis ?: run {
                    _songGenState.value = SongGenState.AnalyzingVoice
                    notifyProcessRunning(
                        NOTIF_ID_SONG,
                        "Menganalisis Sampel Vokal",
                        "Memetakan DNA suara dari '${sample.fileName}'...",
                        progressPercent = 25
                    )
                    analyzeSongSampleInternal(sample)
                }
                if (analysis == null) {
                    val errMsg = (_songVoiceAnalysisState.value as? CloneAnalysisState.Error)?.message
                        ?: "Gagal menganalisis sampel suara."
                    _songGenState.value = SongGenState.Error(errMsg)
                    notifyProcessFailed(NOTIF_ID_SONG, "Produksi Lagu Gagal", errMsg)
                    return@launch
                }
                voiceName = if (mode == SongVoiceSourceMode.RECORD) {
                    "Rekaman (${analysis.suggestedName.removePrefix("Clone:").trim()})"
                } else {
                    "Upload (${analysis.suggestedName.removePrefix("Clone:").trim()})"
                }.take(60)
                baseVoiceId = analysis.baseVoiceId
                directionPrompt = analysis.directionPrompt
                pitchMultiplier = analysis.recommendedPitch
                speedMultiplier = analysis.recommendedSpeed
                sourceType = VoiceSourceType.CLONED
            }

            // 2. Ensure singable lyrics & musical plan exist
            val linesCount = rawLyricsOrTopic.lines().count { it.trim().isNotEmpty() }
            var finalTitle = _songTitle.value.trim()
            var finalLyrics = rawLyricsOrTopic
            var finalBpm = _songBpm.value
            var finalChords = _songChords.value
            var finalKey = _songMusicalKey.value
            var finalCue = _songVocalCue.value

            if (linesCount < 3 || finalTitle.isEmpty()) {
                _songGenState.value = SongGenState.ComposingLyrics
                notifyProcessRunning(
                    NOTIF_ID_SONG,
                    "Menyusun Lirik & Melodi",
                    "Merancang progresi chord & bait lagu...",
                    progressPercent = 40
                )
                val planResult = voiceAiService.composeSongPlan(
                    topicOrDraft = rawLyricsOrTopic,
                    genre = genre,
                    preferredTitle = finalTitle
                )
                planResult.onSuccess { plan ->
                    finalTitle = plan.title
                    finalLyrics = plan.lyrics
                    finalBpm = plan.bpm
                    finalChords = plan.chordProgression
                    finalKey = plan.musicalKey
                    finalCue = plan.vocalDeliveryCue
                    _songTitle.value = plan.title
                    _songTopicOrLyrics.value = plan.lyrics
                    _songBpm.value = plan.bpm
                    _songChords.value = plan.chordProgression
                    _songMusicalKey.value = plan.musicalKey
                    _songVocalCue.value = plan.vocalDeliveryCue
                }.onFailure { err ->
                    if (linesCount < 2) {
                        val msg = err.localizedMessage ?: "Gagal menyusun lirik lagu."
                        _songGenState.value = SongGenState.Error(msg)
                        notifyProcessFailed(NOTIF_ID_SONG, "Gagal Menyusun Lirik", msg)
                        return@launch
                    }
                    if (finalTitle.isEmpty()) finalTitle = "Lagu ${genre.label}"
                }
            }

            // 3. Synthesize singing vocal audio via Gemini TTS
            _songGenState.value = SongGenState.SynthesizingVocal
            notifyProcessRunning(
                NOTIF_ID_SONG,
                "Menyintesis Vokal Lagu",
                "Merekam nyanyian '$finalTitle' dengan suara $voiceName...",
                progressPercent = 65
            )
            val vocalResult = voiceAiService.generateSingingVocalAudio(
                lyrics = finalLyrics,
                baseVoiceId = baseVoiceId,
                directionPrompt = directionPrompt,
                genre = genre,
                bpm = finalBpm,
                vocalCue = finalCue
            )

            vocalResult.fold(
                onSuccess = { generatedVocal ->
                    // 4. Synthesize backing track & mix into master WAV
                    _songGenState.value = SongGenState.MixingTrack
                    notifyProcessRunning(
                        NOTIF_ID_SONG,
                        "Mixing Instrumen & Vokal",
                        "Meracik beat ${genre.label} ($finalBpm BPM) + mastering WAV...",
                        progressPercent = 88
                    )
                    val fileName = "song_${System.currentTimeMillis()}.wav"
                    val mixResult = audioEngine.saveMixedSongWav(
                        vocalRawBytes = generatedVocal.audioBytes,
                        vocalMimeType = generatedVocal.mimeType,
                        genre = genre,
                        bpm = finalBpm,
                        chords = finalChords,
                        instrumentalMixLevel = mixLevel,
                        fileName = fileName
                    )

                    mixResult.fold(
                        onSuccess = { (songFile, durationMs) ->
                            val cloudTitle = "[Lagu] $finalTitle".take(100)
                            val take = VoiceoverTake(
                                userId = currentUserId,
                                title = cloudTitle,
                                scriptText = finalLyrics.take(3000),
                                voiceName = voiceName.take(60),
                                voiceSourceType = sourceType.name,
                                baseVoiceId = baseVoiceId,
                                emotionPreset = "Lagu • ${genre.label}".take(40),
                                pitch = pitchMultiplier.coerceIn(0.7, 1.4),
                                speed = speedMultiplier.coerceIn(0.7, 1.5),
                                durationMs = durationMs.coerceIn(0L, 3_600_000L),
                                audioFileName = fileName
                            )
                            _voiceEffectSettings.value = VoiceEffectSettings()
                            val saveResult = repository.saveVoiceoverTake(take)
                            val savedTake = saveResult.getOrNull()?.let { docId ->
                                take.copy(id = docId)
                            } ?: take

                            if (saveResult.isFailure) {
                                _snackbarMessage.value = "Lagu siap diputar (cloud sync tertunda)."
                            }

                            _songGenState.value = SongGenState.Ready(
                                take = savedTake,
                                localFileName = fileName,
                                lyrics = finalLyrics,
                                genreLabel = genre.label,
                                bpm = finalBpm,
                                musicalKey = finalKey,
                                chords = finalChords
                            )

                            notifyProcessCompleted(
                                NOTIF_ID_SONG,
                                "Lagu AI Selesai!",
                                "'$finalTitle' (${genre.label} • $finalBpm BPM) siap diputar."
                            )

                            audioEngine.playFile(
                                audioKey = fileName,
                                file = songFile,
                                title = finalTitle,
                                subtitle = "$voiceName • ${genre.label} (${finalBpm} BPM)",
                                pitch = pitchMultiplier.toFloat().coerceIn(0.7f, 1.4f),
                                speed = speedMultiplier.toFloat().coerceIn(0.7f, 1.5f),
                                scope = viewModelScope
                            )

                            // Auto-generate full chord sheet from the generated song
                            generateChordsForSong(
                                localFileName = fileName,
                                lyrics = finalLyrics,
                                songTitle = finalTitle,
                                genreLabel = genre.label,
                                bpm = finalBpm,
                                hintChords = finalChords
                            )
                        },
                        onFailure = { err ->
                            val msg = err.localizedMessage ?: "Gagal memproses mixing musik & vokal."
                            _songGenState.value = SongGenState.Error(msg)
                            notifyProcessFailed(NOTIF_ID_SONG, "Mixing Lagu Gagal", msg)
                        }
                    )
                },
                onFailure = { err ->
                    val msg = err.localizedMessage ?: "Gagal menyintesis vokal lagu."
                    _songGenState.value = SongGenState.Error(msg)
                    notifyProcessFailed(NOTIF_ID_SONG, "Sintesis Vokal Gagal", msg)
                }
            )
        }
    }

    // ---- 1. Noise Reducer & Voice Enhancer Methods ----

    fun enhanceVoiceLabSample(context: Context) {
        val current = _uploadedSample.value ?: return
        if (_isEnhancingSample.value) return
        viewModelScope.launch {
            _isEnhancingSample.value = true
            notifyProcessRunning(
                NOTIF_ID_CLONING,
                "Menjernihkan Sampel Suara",
                "Mengurangi noise & meningkatkan kejernihan vokal...",
                progressPercent = 50
            )
            val result = AudioEnhancerAndTrimProcessor.enhanceSampleToWav(context, current.bytes, current.mimeType)
            _isEnhancingSample.value = false
            result.onSuccess { stats ->
                val cleanName = current.fileName.substringBeforeLast('.') + "_jernih.wav"
                _uploadedSample.value = UploadedAudioSample(
                    bytes = stats.wavBytes,
                    mimeType = "audio/wav",
                    fileName = cleanName
                )
                val notice = "Noise berkurang ~${stats.estimatedNoiseReductionDb} dB • Vokal lebih jernih"
                _enhancedSampleNotice.value = notice
                _cloneAnalysisState.value = CloneAnalysisState.Idle
                _snackbarMessage.value = "Sampel suara dijernihkan! Siap dianalisis."
                notifyProcessCompleted(NOTIF_ID_CLONING, "Sampel Dijernihkan", notice)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Gagal membersihkan noise sampel."
                _snackbarMessage.value = msg
                notifyProcessFailed(NOTIF_ID_CLONING, "Gagal Menjernihkan Sampel", msg)
            }
        }
    }

    fun enhanceSongCustomSample(context: Context) {
        val current = _songCustomSample.value ?: return
        if (_isEnhancingSample.value) return
        viewModelScope.launch {
            _isEnhancingSample.value = true
            notifyProcessRunning(
                NOTIF_ID_CLONING,
                "Menjernihkan Vokal Lagu",
                "Membersihkan noise sampel '${current.fileName}'...",
                progressPercent = 45
            )
            val result = AudioEnhancerAndTrimProcessor.enhanceSampleToWav(context, current.bytes, current.mimeType)
            _isEnhancingSample.value = false
            result.onSuccess { stats ->
                val cleanName = current.fileName.substringBeforeLast('.') + "_jernih.wav"
                val cleaned = UploadedAudioSample(
                    bytes = stats.wavBytes,
                    mimeType = "audio/wav",
                    fileName = cleanName
                )
                _songCustomSample.value = cleaned
                val notice = "Noise berkurang ~${stats.estimatedNoiseReductionDb} dB • Siap nyanyi"
                _songSampleEnhancedNotice.value = notice
                _snackbarMessage.value = "Sampel vokal lagu dijernihkan! Memperbarui analisis..."
                notifyProcessRunning(
                    NOTIF_ID_CLONING,
                    "Menganalisis Sampel Jernih",
                    "Memperbarui profil DNA vokal lagu...",
                    progressPercent = 80
                )
                val analysis = analyzeSongSampleInternal(cleaned)
                if (analysis != null) {
                    notifyProcessCompleted(NOTIF_ID_CLONING, "Sampel Vokal Siap", notice)
                } else {
                    notifyProcessFailed(NOTIF_ID_CLONING, "Analisis Sampel Gagal", "Gagal menganalisis karakter vokal.")
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Gagal membersihkan noise sampel."
                _snackbarMessage.value = msg
                notifyProcessFailed(NOTIF_ID_CLONING, "Gagal Menjernihkan Sampel", msg)
            }
        }
    }

    // ---- 2. Dubbing & Terjemahan AI Otomatis Methods ----

    fun selectDubbingLanguage(lang: DubbingLanguage) {
        _selectedDubbingLanguage.value = lang
    }

    fun translateScriptForDubbing() {
        if (_isDubbingTranslating.value) return
        val draft = _scriptText.value.trim()
        if (draft.isEmpty()) {
            _snackbarMessage.value = "Tulis naskah yang ingin didubbing terlebih dahulu."
            return
        }
        val targetLang = _selectedDubbingLanguage.value
        val emotionLabel = _selectedEmotion.value.label
        viewModelScope.launch {
            _isDubbingTranslating.value = true
            notifyProcessRunning(
                NOTIF_ID_AI_TEXT,
                "Menerjemahkan Dubbing",
                "Mengadaptasi naskah ke bahasa ${targetLang.label}..."
            )
            val result = voiceAiService.translateScriptForDubbing(
                sourceText = draft,
                targetLanguage = targetLang,
                emotionStyle = emotionLabel
            ) { partial ->
                _scriptText.value = partial.take(3000)
            }
            _isDubbingTranslating.value = false
            result.onSuccess { translated ->
                _scriptText.value = translated.take(3000)
                val msg = "Naskah diadaptasi ke bahasa ${targetLang.label} untuk dubbing!"
                _snackbarMessage.value = msg
                notifyProcessCompleted(NOTIF_ID_AI_TEXT, "Terjemahan Dubbing Selesai", msg)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Gagal menerjemahkan naskah dubbing."
                _snackbarMessage.value = msg
                notifyProcessFailed(NOTIF_ID_AI_TEXT, "Terjemahan Dubbing Gagal", msg)
            }
        }
    }

    fun dubAudioFromUri(uri: Uri) {
        if (_isDubbingTranslating.value) return
        val targetLang = _selectedDubbingLanguage.value
        val emotionLabel = _selectedEmotion.value.label
        viewModelScope.launch {
            _isDubbingTranslating.value = true
            notifyProcessRunning(
                NOTIF_ID_AI_TEXT,
                "Memproses Audio Dubbing",
                "Mentranskrip & menerjemahkan ke bahasa ${targetLang.label}...",
                progressPercent = 40
            )
            val sampleRes = audioEngine.readAudioFromUri(uri)
            sampleRes.fold(
                onSuccess = { sample ->
                    val dubRes = voiceAiService.transcribeAndTranslateAudioForDubbing(
                        audioBytes = sample.bytes,
                        mimeType = sample.mimeType,
                        targetLanguage = targetLang,
                        emotionStyle = emotionLabel
                    )
                    _isDubbingTranslating.value = false
                    dubRes.onSuccess { dub ->
                        if (dub.translatedDubScript.isNotBlank()) {
                            _scriptText.value = dub.translatedDubScript.take(3000)
                        }
                        _takeTitle.value = "Dubbing ${targetLang.label}: ${sample.fileName.substringBeforeLast('.')}".take(100)
                        val matchingTemplate = StudioCatalog.templateVoices
                            .firstOrNull { it.baseVoiceId == dub.baseVoiceId }
                            ?: StudioCatalog.templateVoices.first()
                        _selectedVoice.value = SelectedVoice.Template(
                            matchingTemplate.copy(
                                displayName = "Dub • ${matchingTemplate.displayName}",
                                vocalCharacter = dub.vocalCharacter,
                                directionPrompt = dub.directionPrompt
                            )
                        )
                        _snackbarMessage.value = "Audio ditranskrip & didubbing ke ${targetLang.label}! Tekan Generate Voice Over."
                        notifyProcessCompleted(
                            NOTIF_ID_AI_TEXT,
                            "Dubbing Audio Siap",
                            "Naskah & karakter suara diadaptasi ke ${targetLang.label}."
                        )
                    }.onFailure { err ->
                        val msg = err.localizedMessage ?: "Gagal memproses dubbing audio."
                        _snackbarMessage.value = msg
                        notifyProcessFailed(NOTIF_ID_AI_TEXT, "Dubbing Audio Gagal", msg)
                    }
                },
                onFailure = { err ->
                    _isDubbingTranslating.value = false
                    val msg = err.localizedMessage ?: "Gagal membaca file audio untuk dubbing."
                    _snackbarMessage.value = msg
                    notifyProcessFailed(NOTIF_ID_AI_TEXT, "Gagal Membaca Audio", msg)
                }
            )
        }
    }

    // ---- 3. Duet & Multi-Speaker Methods ----

    fun setDuetMode(mode: DuetMode) {
        _duetMode.value = mode
        if (_duetGenState.value is DuetGenState.Error) _duetGenState.value = DuetGenState.Idle
    }

    fun selectDuetSpeakerA(voice: SelectedVoice) {
        _duetSpeakerA.value = voice
    }

    fun selectDuetSpeakerB(voice: SelectedVoice) {
        _duetSpeakerB.value = voice
    }

    fun swapDuetSpeakers() {
        val a = _duetSpeakerA.value
        val b = _duetSpeakerB.value
        _duetSpeakerA.value = b
        _duetSpeakerB.value = a
    }

    fun updateDuetTitle(title: String) {
        _duetTitle.value = title.take(90)
    }

    fun updateDuetTopic(topic: String) {
        _duetTopicDraft.value = topic.take(400)
    }

    fun selectDuetSongGenre(genre: SongGenrePreset) {
        _duetSongGenre.value = genre
        _duetSongBpm.value = genre.defaultBpm
        _duetSongChords.value = genre.defaultChords
    }

    fun updateDuetInstrumentalMix(mix: Float) {
        _duetInstrumentalMix.value = mix.coerceIn(0f, 1f)
    }

    fun addDuetTurn() {
        val nextSpeaker = if (_duetTurns.value.lastOrNull()?.speaker == SpeakerSlot.A) SpeakerSlot.B else SpeakerSlot.A
        _duetTurns.value = _duetTurns.value + DuetTurnLine(
            id = "turn_${System.currentTimeMillis()}_${_duetTurns.value.size}",
            speaker = nextSpeaker,
            text = ""
        )
    }

    fun toggleDuetTurnSpeaker(turnId: String) {
        _duetTurns.value = _duetTurns.value.map { turn ->
            if (turn.id == turnId) {
                turn.copy(speaker = if (turn.speaker == SpeakerSlot.A) SpeakerSlot.B else SpeakerSlot.A)
            } else {
                turn
            }
        }
    }

    fun updateDuetTurnText(turnId: String, text: String) {
        _duetTurns.value = _duetTurns.value.map { turn ->
            if (turn.id == turnId) turn.copy(text = text.take(500)) else turn
        }
    }

    fun removeDuetTurn(turnId: String) {
        if (_duetTurns.value.size <= 1) return
        _duetTurns.value = _duetTurns.value.filterNot { it.id == turnId }
    }

    fun composeDuetWithAi() {
        if (_isComposingDuet.value) return
        val topic = _duetTopicDraft.value.trim()
        if (topic.isEmpty()) {
            _snackbarMessage.value = "Tulis topik dialog atau tema lagu duet terlebih dahulu."
            return
        }
        viewModelScope.launch {
            _isComposingDuet.value = true
            notifyProcessRunning(
                NOTIF_ID_AI_TEXT,
                "Menyusun Naskah Duet",
                "Membuat dialog ${_duetSpeakerA.value.displayName} & ${_duetSpeakerB.value.displayName}..."
            )
            val result = voiceAiService.composeDuetPlan(
                topic = topic,
                mode = _duetMode.value,
                speakerAName = _duetSpeakerA.value.displayName,
                speakerBName = _duetSpeakerB.value.displayName,
                genre = _duetSongGenre.value
            )
            _isComposingDuet.value = false
            result.onSuccess { plan ->
                _duetTitle.value = plan.title
                _duetTurns.value = plan.turns
                _duetSongBpm.value = plan.bpm
                _duetSongChords.value = plan.chordProgression
                val msg = "Naskah duet '${plan.title}' (${plan.turns.size} bagian) siap!"
                _snackbarMessage.value = msg
                notifyProcessCompleted(NOTIF_ID_AI_TEXT, "Naskah Duet Siap", msg)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Gagal membuat naskah duet."
                _snackbarMessage.value = msg
                notifyProcessFailed(NOTIF_ID_AI_TEXT, "Gagal Menyusun Duet", msg)
            }
        }
    }

    fun generateDuetAudio() {
        if (_duetGenState.value is DuetGenState.Generating) return
        val validTurns = _duetTurns.value.filter { it.text.isNotBlank() }
        if (validTurns.isEmpty()) {
            _duetGenState.value = DuetGenState.Error("Tambahkan minimal 1 baris dialog atau lirik duet.")
            return
        }
        val mode = _duetMode.value
        val speakerA = _duetSpeakerA.value
        val speakerB = _duetSpeakerB.value
        val genre = _duetSongGenre.value
        val bpm = _duetSongBpm.value
        val chords = _duetSongChords.value
        val mixLevel = _duetInstrumentalMix.value
        val rawTitle = _duetTitle.value.trim().ifEmpty {
            if (mode == DuetMode.SONG_DUET) "Lagu Duet" else "Dialog Duet"
        }

        viewModelScope.launch {
            val audioSegments = mutableListOf<Pair<ByteArray, String>>()
            validTurns.forEachIndexed { idx, turn ->
                val voice = if (turn.speaker == SpeakerSlot.A) speakerA else speakerB
                val statusLabel = "Merekam suara ${voice.displayName} (${idx + 1}/${validTurns.size})..."
                _duetGenState.value = DuetGenState.Generating(
                    currentTurn = idx + 1,
                    totalTurns = validTurns.size,
                    statusLabel = statusLabel
                )
                val progress = (((idx + 1) * 80) / validTurns.size.coerceAtLeast(1)).coerceIn(10, 80)
                notifyProcessRunning(
                    NOTIF_ID_DUET,
                    if (mode == DuetMode.SONG_DUET) "Membuat Lagu Duet" else "Membuat Dialog Duet",
                    statusLabel,
                    progressPercent = progress
                )
                val segResult = if (mode == DuetMode.SONG_DUET) {
                    voiceAiService.generateSingingVocalAudio(
                        lyrics = turn.text,
                        baseVoiceId = voice.baseVoiceId,
                        directionPrompt = voice.directionPrompt,
                        genre = genre,
                        bpm = bpm,
                        vocalCue = genre.musicalDirection
                    )
                } else {
                    voiceAiService.generateVoiceoverAudio(
                        scriptText = turn.text,
                        baseVoiceId = voice.baseVoiceId,
                        directionPrompt = voice.directionPrompt,
                        emotionInstruction = "natural conversational duet dialogue"
                    )
                }
                segResult.fold(
                    onSuccess = { audio ->
                        audioSegments.add(audio.audioBytes to audio.mimeType)
                    },
                    onFailure = { err ->
                        val msg = err.localizedMessage ?: "Gagal merender suara ${voice.displayName} pada baris ${idx + 1}."
                        _duetGenState.value = DuetGenState.Error(msg)
                        notifyProcessFailed(NOTIF_ID_DUET, "Render Duet Gagal", msg)
                        return@launch
                    }
                )
            }

            val mergeLabel = if (mode == DuetMode.SONG_DUET) {
                "Menggabungkan vokal duet + beat musik..."
            } else {
                "Menggabungkan percakapan duet..."
            }
            _duetGenState.value = DuetGenState.Generating(
                currentTurn = validTurns.size,
                totalTurns = validTurns.size,
                statusLabel = mergeLabel
            )
            notifyProcessRunning(
                NOTIF_ID_DUET,
                "Finalisasi Duet",
                mergeLabel,
                progressPercent = 90
            )

            val fileName = "duet_${System.currentTimeMillis()}.wav"
            val saveRes = audioEngine.saveDuetAudioAsWav(
                segments = audioSegments,
                pauseMs = if (mode == DuetMode.SONG_DUET) 180 else 280,
                fileName = fileName,
                songGenre = if (mode == DuetMode.SONG_DUET) genre else null,
                songBpm = bpm,
                songChords = chords,
                instrumentalMixLevel = mixLevel
            )

            saveRes.fold(
                onSuccess = { (file, durationMs) ->
                    val prefix = if (mode == DuetMode.SONG_DUET) "[Lagu Duet]" else "[Duet]"
                    val combinedScript = validTurns.joinToString("\n") { t ->
                        val name = if (t.speaker == SpeakerSlot.A) speakerA.displayName else speakerB.displayName
                        "$name: ${t.text}"
                    }
                    val take = VoiceoverTake(
                        userId = currentUserId,
                        title = "$prefix $rawTitle".take(100),
                        scriptText = combinedScript.take(3000),
                        voiceName = "${speakerA.displayName} & ${speakerB.displayName}".take(60),
                        voiceSourceType = if (speakerA.sourceType == VoiceSourceType.CLONED || speakerB.sourceType == VoiceSourceType.CLONED) {
                            VoiceSourceType.CLONED.name
                        } else {
                            VoiceSourceType.TEMPLATE.name
                        },
                        baseVoiceId = speakerA.baseVoiceId,
                        emotionPreset = if (mode == DuetMode.SONG_DUET) "Lagu • ${genre.label}".take(40) else "Duet Dialog",
                        pitch = 1.0,
                        speed = 1.0,
                        durationMs = durationMs.coerceIn(0L, 3_600_000L),
                        audioFileName = fileName
                    )
                    _voiceEffectSettings.value = VoiceEffectSettings()
                    val cloudRes = repository.saveVoiceoverTake(take)
                    val savedTake = cloudRes.getOrNull()?.let { take.copy(id = it) } ?: take
                    _duetGenState.value = DuetGenState.Ready(savedTake, fileName, validTurns.size)

                    notifyProcessCompleted(
                        NOTIF_ID_DUET,
                        "Audio Duet Selesai",
                        "'$rawTitle' (${validTurns.size} giliran) siap diputar."
                    )

                    audioEngine.playFile(
                        audioKey = fileName,
                        file = file,
                        title = rawTitle,
                        subtitle = "${speakerA.displayName} × ${speakerB.displayName}",
                        pitch = 1.0f,
                        speed = 1.0f,
                        scope = viewModelScope
                    )
                },
                onFailure = { err ->
                    val msg = err.localizedMessage ?: "Gagal menggabungkan audio duet."
                    _duetGenState.value = DuetGenState.Error(msg)
                    notifyProcessFailed(NOTIF_ID_DUET, "Duet Gagal", msg)
                }
            )
        }
    }

    // ---- 4. Audio Trimmer & Multi-Format Export (WAV / M4A) Methods ----

    fun openTrimAndExportSheet(fileName: String, title: String, takeId: String? = null) {
        viewModelScope.launch {
            val useFx = shouldUseEffectsForFile(fileName)
            val file = audioEngine.getEffectiveFile(fileName, useFx)
            if (!file.exists() || file.length() <= 44L) {
                _snackbarMessage.value = "Putar audio terlebih dahulu agar file lokal siap dipotong/ekspor."
                return@launch
            }
            val bytes = file.readBytes()
            val (samples, sr) = AudioEnhancerAndTrimProcessor.decodeWavBytesToMonoFloat(bytes)
            val durationMs = ((samples.size.toLong() * 1000L) / sr.coerceAtLeast(8_000)).coerceAtLeast(500L)
            val waveform = audioEngine.extractWaveformFromWavBytes(bytes, 44)
            _trimExportTarget.value = TrimExportTarget(
                fileName = fileName,
                title = title,
                durationMs = durationMs,
                waveform = waveform,
                takeId = takeId
            )
        }
    }

    fun closeTrimAndExportSheet() {
        _trimExportTarget.value = null
    }

    fun applyTrimToAudio(startMs: Long, endMs: Long) {
        val target = _trimExportTarget.value ?: return
        if (_isTrimOrExportBusy.value) return
        val useFx = shouldUseEffectsForFile(target.fileName)
        viewModelScope.launch {
            _isTrimOrExportBusy.value = true
            notifyProcessRunning(
                NOTIF_ID_EXPORT,
                "Memotong Audio",
                "Memangkas '${target.title}' sesuai rentang pilihan...",
                progressPercent = 50
            )
            val res = audioEngine.trimTakeWavFile(
                sourceFileName = target.fileName,
                outputFileName = target.fileName,
                startMs = startMs,
                endMs = endMs,
                useFxSource = useFx
            )
            _isTrimOrExportBusy.value = false
            res.onSuccess { (trimmedFile, newDurationMs) ->
                _voiceEffectSettings.value = VoiceEffectSettings()
                _ambientMixSettings.value = AmbientMixSettings()
                val newWaveform = audioEngine.extractWaveformFromFile(trimmedFile, 44)
                _trimExportTarget.value = target.copy(
                    durationMs = newDurationMs,
                    waveform = newWaveform
                )
                if (playbackState.value.activeAudioKey == target.fileName) {
                    audioEngine.reloadActiveAudioFile(
                        audioKey = target.fileName,
                        file = trimmedFile,
                        scope = viewModelScope,
                        forcePlay = true
                    )
                }
                val durStr = String.format(Locale.US, "%.1f dtk", newDurationMs / 1000.0)
                _snackbarMessage.value = "Audio dipotong menjadi $durStr!"
                notifyProcessCompleted(NOTIF_ID_EXPORT, "Pemotongan Selesai", "'${target.title}' dipotong menjadi $durStr.")
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Gagal memotong audio."
                _snackbarMessage.value = msg
                notifyProcessFailed(NOTIF_ID_EXPORT, "Pemotongan Gagal", msg)
            }
        }
    }

    fun exportAudioWithFormat(
        fileName: String,
        title: String,
        format: ExportAudioFormat,
        onNeedDocumentPicker: (suggestedName: String) -> Unit
    ) {
        if (_isTrimOrExportBusy.value) return
        val useFx = shouldUseEffectsForFile(fileName)
        viewModelScope.launch {
            _isTrimOrExportBusy.value = true
            notifyProcessRunning(
                NOTIF_ID_EXPORT,
                "Mengekspor ${format.name}",
                "Mengonversi & menyimpan '$title' (${format.name})...",
                progressPercent = 55
            )
            val result = audioEngine.saveAudioToDownloads(
                fileName = fileName,
                displayTitle = title,
                useFx = useFx,
                format = format
            )
            _isTrimOrExportBusy.value = false
            result.onSuccess { savedPath ->
                _snackbarMessage.value = "Disimpan (${format.name}) ke $savedPath"
                notifyProcessCompleted(NOTIF_ID_EXPORT, "Ekspor ${format.name} Selesai", "'$title' disimpan ke $savedPath.")
            }.onFailure { err ->
                if (err is UnsupportedOperationException && err.message == "SAF_REQUIRED") {
                    dismissProcessNotification()
                    onNeedDocumentPicker(audioEngine.buildDownloadFileName(title, format))
                } else {
                    val msg = err.localizedMessage ?: "Gagal mengekspor audio ${format.name}."
                    _snackbarMessage.value = msg
                    notifyProcessFailed(NOTIF_ID_EXPORT, "Ekspor ${format.name} Gagal", msg)
                }
            }
        }
    }

    fun shareAudioWithFormat(
        fileName: String,
        title: String,
        format: ExportAudioFormat,
        onShareIntentReady: (Intent) -> Unit
    ) {
        if (_isTrimOrExportBusy.value) return
        val useFx = shouldUseEffectsForFile(fileName)
        viewModelScope.launch {
            _isTrimOrExportBusy.value = true
            notifyProcessRunning(
                NOTIF_ID_EXPORT,
                "Menyiapkan File ${format.name}",
                "Mempersiapkan '$title' untuk dibagikan...",
                progressPercent = 60
            )
            val fileRes = audioEngine.prepareExportFile(fileName, format, useFx)
            _isTrimOrExportBusy.value = false
            fileRes.onSuccess { file ->
                notifyProcessCompleted(NOTIF_ID_EXPORT, "Siap Dibagikan", "'$title' (${format.name}) siap dikirim.")
                val intent = audioEngine.buildShareAudioIntent(file, title, format.mimeType)
                if (intent != null) onShareIntentReady(intent)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Gagal menyiapkan file ${format.name} untuk dibagikan."
                _snackbarMessage.value = msg
                notifyProcessFailed(NOTIF_ID_EXPORT, "Gagal Menyiapkan Share", msg)
            }
        }
    }

    // ---- 5. Auto Generate Chord dari Lagu ----

    fun generateChordsForSong(
        localFileName: String?,
        lyrics: String,
        songTitle: String,
        genreLabel: String,
        bpm: Int,
        hintChords: List<String>
    ) {
        chordGenJob?.cancel()
        chordGenJob = viewModelScope.launch {
            _chordGenState.value = ChordGenState.Generating
            notifyProcessRunning(
                NOTIF_ID_CHORDS,
                "Menganalisis Chord Lagu",
                "Mendeteksi progresi kunci & harmoni '$songTitle'...",
                progressPercent = 45
            )
            val audioBytes = withContext(Dispatchers.IO) {
                if (!localFileName.isNullOrBlank()) {
                    val file = audioEngine.getTakeFile(localFileName)
                    if (file.exists() && file.length() in 45..(17 * 1024 * 1024)) {
                        file.readBytes()
                    } else {
                        null
                    }
                } else {
                    null
                }
            }
            val res = voiceAiService.generateChordsFromSong(
                audioBytes = audioBytes,
                lyrics = lyrics,
                songTitle = songTitle,
                genreLabel = genreLabel,
                bpm = bpm,
                hintChords = hintChords
            )
            res.onSuccess { sheet ->
                _chordGenState.value = ChordGenState.Ready(sheet)
                notifyProcessCompleted(
                    NOTIF_ID_CHORDS,
                    "Chord Lagu Siap",
                    "Nada ${sheet.musicalKey} • ${sheet.progression.joinToString(" - ")}"
                )
            }.onFailure { err ->
                if (err !is CancellationException) {
                    val msg = err.localizedMessage ?: "Gagal mengekstrak chord dari lagu."
                    _chordGenState.value = ChordGenState.Error(msg)
                    notifyProcessFailed(NOTIF_ID_CHORDS, "Analisis Chord Gagal", msg)
                }
            }
        }
    }

    fun generateChordsForLibraryTake(take: VoiceoverTake) {
        _chordSheetModalVisible.value = true
        val cleanTitle = take.title
            .removePrefix("[Lagu Duet]")
            .removePrefix("[Lagu]")
            .trim()
            .ifBlank { take.title }
        val genreLabel = take.emotionPreset.removePrefix("Lagu • ").trim().ifBlank { "Pop Akustik" }
        val genre = StudioCatalog.songGenrePresets.firstOrNull {
            it.label.equals(genreLabel, ignoreCase = true)
        } ?: StudioCatalog.songGenrePresets.first()
        generateChordsForSong(
            localFileName = take.audioFileName.ifBlank { null },
            lyrics = take.scriptText,
            songTitle = cleanTitle,
            genreLabel = genre.label,
            bpm = genre.defaultBpm,
            hintChords = genre.defaultChords
        )
    }

    fun closeChordSheetModal() {
        _chordSheetModalVisible.value = false
    }

    fun auditionSingleChord(chordSymbol: String) {
        viewModelScope.launch {
            val wav = withContext(Dispatchers.Default) {
                SongAudioMixer.generateSingleChordWavBytes(chordSymbol)
            }
            val notes = SongAudioMixer.formatChordNotes(chordSymbol)
            audioEngine.playWavBytesPreview(
                wavBytes = wav,
                previewKey = "chord_single_$chordSymbol",
                title = "Chord $chordSymbol",
                subtitle = "Nada: $notes",
                scope = viewModelScope
            )
        }
    }

    fun auditionChordProgression(sheet: GeneratedChordSheet) {
        viewModelScope.launch {
            val genre = _songSelectedGenre.value
            val wav = withContext(Dispatchers.Default) {
                SongAudioMixer.generateChordProgressionWavBytes(
                    chords = sheet.progression,
                    bpm = sheet.bpm,
                    genre = genre
                )
            }
            audioEngine.playWavBytesPreview(
                wavBytes = wav,
                previewKey = "chord_prog_${sheet.songTitle.hashCode()}",
                title = "Progresi Chord: ${sheet.songTitle}",
                subtitle = "${sheet.musicalKey} • ${sheet.progression.joinToString(" - ")} (${sheet.bpm} BPM)",
                scope = viewModelScope
            )
        }
    }

    fun formatChordSheetText(sheet: GeneratedChordSheet): String = buildString {
        appendLine("Judul: ${sheet.songTitle}")
        appendLine("Nada Dasar: ${sheet.musicalKey} | Tempo: ${sheet.bpm} BPM | Capo: Fret ${sheet.capoFret}")
        appendLine("Pola Genjrengan: ${sheet.strummingPattern}")
        appendLine("Progresi Utama: ${sheet.progression.joinToString(" - ")}")
        appendLine()
        sheet.sections.forEach { sec ->
            appendLine("[${sec.sectionName}] (${sec.chords.joinToString(" - ")})")
            if (sec.lyricWithChords.isNotBlank()) {
                appendLine(sec.lyricWithChords)
            }
            appendLine()
        }
        if (sheet.voicings.isNotEmpty()) {
            appendLine("Panduan Voicing:")
            sheet.voicings.forEach { v ->
                appendLine("- ${v.chord}: Gitar [${v.guitarFrets}] | Piano [${v.pianoNotes}]")
            }
        }
    }

    fun notifyMessage(message: String) {
        _snackbarMessage.value = message
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.stopPlayback()
    }
}
