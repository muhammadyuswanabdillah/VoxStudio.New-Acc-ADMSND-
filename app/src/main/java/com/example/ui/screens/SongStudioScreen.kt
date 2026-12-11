package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.SongVoiceSourceMode
import com.example.data.model.StudioCatalog
import com.example.data.model.VoiceProfile
import com.example.data.model.VoiceSourceType
import com.example.ui.components.AutoChordSheetCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.LiveMicLevelMeter
import com.example.ui.components.LivePulseDot
import com.example.ui.components.MasterPlayerCard
import com.example.ui.components.SourceTypeBadge
import com.example.ui.components.StudioAtmosphericBackground
import com.example.ui.components.VoiceEffectStudioPanel
import com.example.ui.components.formatTimecode
import com.example.ui.viewmodel.ChordGenState
import com.example.ui.viewmodel.CloneAnalysisState
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.SelectedVoice
import com.example.ui.viewmodel.SongGenState
import com.example.ui.viewmodel.StudioViewModel
import kotlin.math.roundToInt

@Composable
fun SongStudioScreen(
    viewModel: StudioViewModel,
    onOpenThemePicker: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val profilesState by viewModel.voiceProfilesState.collectAsStateWithLifecycle()
    val songVoiceMode by viewModel.songVoiceMode.collectAsStateWithLifecycle()
    val songSelectedVoice by viewModel.songSelectedVoice.collectAsStateWithLifecycle()
    val songCustomSample by viewModel.songCustomSample.collectAsStateWithLifecycle()
    val songVoiceAnalysis by viewModel.songVoiceAnalysisState.collectAsStateWithLifecycle()
    val songTitle by viewModel.songTitle.collectAsStateWithLifecycle()
    val songTopicOrLyrics by viewModel.songTopicOrLyrics.collectAsStateWithLifecycle()
    val songGenre by viewModel.songSelectedGenre.collectAsStateWithLifecycle()
    val instrumentalMix by viewModel.songInstrumentalMix.collectAsStateWithLifecycle()
    val songBpm by viewModel.songBpm.collectAsStateWithLifecycle()
    val songChords by viewModel.songChords.collectAsStateWithLifecycle()
    val songMusicalKey by viewModel.songMusicalKey.collectAsStateWithLifecycle()
    val isComposingLyrics by viewModel.isComposingSongLyrics.collectAsStateWithLifecycle()
    val songGenState by viewModel.songGenState.collectAsStateWithLifecycle()

    val isRecordingSample by viewModel.isRecordingSample.collectAsStateWithLifecycle()
    val activeRecordingOwner by viewModel.activeRecordingOwner.collectAsStateWithLifecycle()
    val recordingLevel by viewModel.recordingLevel.collectAsStateWithLifecycle()
    val recordingElapsedMs by viewModel.recordingElapsedMs.collectAsStateWithLifecycle()

    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val previewingVoiceId by viewModel.previewingVoiceId.collectAsStateWithLifecycle()
    val downloadingKey by viewModel.downloadingKey.collectAsStateWithLifecycle()
    val voiceEffectSettings by viewModel.voiceEffectSettings.collectAsStateWithLifecycle()
    val isProcessingEffects by viewModel.isProcessingEffects.collectAsStateWithLifecycle()
    val isEnhancingSample by viewModel.isEnhancingSample.collectAsStateWithLifecycle()
    val songSampleEnhancedNotice by viewModel.songSampleEnhancedNotice.collectAsStateWithLifecycle()
    val chordGenState by viewModel.chordGenState.collectAsStateWithLifecycle()
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    val isRecordingForSong = isRecordingSample && (activeRecordingOwner == "song_studio" || activeRecordingOwner == null)

    var micPermissionNotice by remember { mutableStateOf<String?>(null) }
    var pendingSafSourceFile by remember { mutableStateOf<String?>(null) }

    val safDownloadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/wav")
    ) { uri ->
        val source = pendingSafSourceFile
        pendingSafSourceFile = null
        if (uri != null && source != null) {
            viewModel.saveAudioToChosenUri(source, uri)
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.handleSongPickedAudioUri(uri)
        }
    }

    val recordPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionNotice = null
            viewModel.startSongMicRecording()
        } else {
            micPermissionNotice = "Izin mikrofon ditolak. Kamu tetap bisa memilih Template atau Upload File."
        }
    }

    val triggerDownload: (String, String) -> Unit = { fileName, title ->
        viewModel.requestConfirmation(
            title = "Unduh Lagu AI (WAV)?",
            question = "Simpan lagu '$title' ke folder Download perangkat kamu?",
            detailChip = "WAV Studio Master",
            confirmLabel = "Ya, Unduh"
        ) {
            viewModel.downloadAudioFile(fileName, title) { suggestedName ->
                pendingSafSourceFile = fileName
                safDownloadLauncher.launch(suggestedName)
            }
        }
    }

    val clonedProfiles = (profilesState as? DataUiState.Success<List<VoiceProfile>>)?.data.orEmpty()
    val isSongBusy = songGenState is SongGenState.ComposingLyrics ||
        songGenState is SongGenState.AnalyzingVoice ||
        songGenState is SongGenState.SynthesizingVocal ||
        songGenState is SongGenState.MixingTrack

    StudioAtmosphericBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Hero Studio Lagu AI Banner
            val primaryGlow = MaterialTheme.colorScheme.primary
            val tertiaryGlow = MaterialTheme.colorScheme.tertiary
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    width = 1.25.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            primaryGlow.copy(alpha = 0.75f),
                            tertiaryGlow.copy(alpha = 0.75f)
                        )
                    )
                ),
                tonalElevation = 4.dp,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawWithCache {
                            val c1 = Offset(size.width * 0.86f, size.height * 0.22f)
                            val r1 = (size.width * 0.55f).coerceAtLeast(1f)
                            val b1 = Brush.radialGradient(
                                colors = listOf(tertiaryGlow.copy(alpha = 0.22f), Color.Transparent),
                                center = c1,
                                radius = r1
                            )
                            val c2 = Offset(size.width * 0.15f, size.height * 0.85f)
                            val r2 = (size.width * 0.45f).coerceAtLeast(1f)
                            val b2 = Brush.radialGradient(
                                colors = listOf(primaryGlow.copy(alpha = 0.16f), Color.Transparent),
                                center = c2,
                                radius = r2
                            )
                            onDrawBehind {
                                drawCircle(brush = b1, center = c1, radius = r1)
                                drawCircle(brush = b2, center = c2, radius = r2)
                            }
                        }
                        .padding(18.dp)
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
                                )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    LivePulseDot(
                                        color = MaterialTheme.colorScheme.tertiary,
                                        isActive = isSongBusy || isRecordingForSong
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "STUDIO LAGU AI • VOKAL + BEAT",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.90f),
                                contentColor = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = onOpenThemePicker)
                                    .minimumInteractiveComponentSize()
                                    .testTag("song_theme_picker_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Palette,
                                        contentDescription = "Pilih tema tampilan",
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Tema",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary,
                                                MaterialTheme.colorScheme.tertiary
                                            )
                                        )
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MusicNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Generate Lagu AI",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Ciptakan lagu dengan suara dari Template, Upload File, atau Rekam Suara langsung.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 01: Voice Source Section (Template / Upload / Record)
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    StepHeaderRow(
                        stepNumber = "01",
                        title = "Sumber Suara Penyanyi",
                        badgeContainer = MaterialTheme.colorScheme.primaryContainer,
                        badgeContent = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        VoiceSourceTabButton(
                            label = "Template",
                            icon = Icons.Filled.RecordVoiceOver,
                            selected = songVoiceMode == SongVoiceSourceMode.TEMPLATE,
                            onClick = { viewModel.selectSongVoiceMode(SongVoiceSourceMode.TEMPLATE) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("song_source_template")
                        )
                        VoiceSourceTabButton(
                            label = "Upload File",
                            icon = Icons.Filled.UploadFile,
                            selected = songVoiceMode == SongVoiceSourceMode.UPLOAD,
                            onClick = { viewModel.selectSongVoiceMode(SongVoiceSourceMode.UPLOAD) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("song_source_upload")
                        )
                        VoiceSourceTabButton(
                            label = "Record",
                            icon = Icons.Filled.Mic,
                            selected = songVoiceMode == SongVoiceSourceMode.RECORD,
                            onClick = { viewModel.selectSongVoiceMode(SongVoiceSourceMode.RECORD) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("song_source_record")
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    when (songVoiceMode) {
                        SongVoiceSourceMode.TEMPLATE -> {
                            if (clonedProfiles.isNotEmpty()) {
                                Text(
                                    text = "SUARA KLONING TERSIMPAN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(clonedProfiles, key = { it.id }) { profile ->
                                        val isSelected = songSelectedVoice is SelectedVoice.Cloned &&
                                            (songSelectedVoice as SelectedVoice.Cloned).profile.id == profile.id
                                        SongVoiceCard(
                                            name = profile.name,
                                            subtitle = profile.accentStyle.ifBlank { "Kloning Suara" },
                                            sourceType = VoiceSourceType.CLONED,
                                            isSelected = isSelected,
                                            isPreviewing = false,
                                            onSelect = { viewModel.selectSongClonedVoice(profile) },
                                            onPreview = null,
                                            modifier = Modifier.testTag("song_clone_voice_${profile.id}")
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                            }

                            Text(
                                text = "PILIH VOKALIS TEMPLATE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(StudioCatalog.templateVoices, key = { it.baseVoiceId }) { template ->
                                    val isSelected = songSelectedVoice is SelectedVoice.Template &&
                                        (songSelectedVoice as SelectedVoice.Template).template.baseVoiceId == template.baseVoiceId
                                    SongVoiceCard(
                                        name = template.displayName,
                                        subtitle = template.roleTag,
                                        sourceType = VoiceSourceType.TEMPLATE,
                                        isSelected = isSelected,
                                        isPreviewing = previewingVoiceId == template.baseVoiceId,
                                        onSelect = { viewModel.selectSongTemplateVoice(template) },
                                        onPreview = { viewModel.previewTemplateVoice(template) },
                                        modifier = Modifier.testTag("song_template_voice_${template.baseVoiceId}")
                                    )
                                }
                            }
                        }

                        SongVoiceSourceMode.UPLOAD -> {
                            Text(
                                text = "Unggah rekaman suara (.mp3, .wav, .m4a) berdurasi 5–30 detik untuk dijadikan suara vokalis lagu.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                                enabled = !isRecordingSample && !isSongBusy,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("song_upload_audio_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.UploadFile,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (songCustomSample != null) "Ganti File Audio Suara" else "Pilih File Audio Suara",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            CustomSampleStatusBlock(
                                sampleName = songCustomSample?.fileName,
                                sampleSizeKb = songCustomSample?.bytes?.size?.div(1024),
                                analysisState = songVoiceAnalysis,
                                isEnhancing = isEnhancingSample,
                                enhancedNotice = songSampleEnhancedNotice,
                                onEnhanceClick = {
                                    viewModel.requestConfirmation(
                                        title = "Jernihkan Sampel Vokal?",
                                        question = "Bersihkan noise latar dan tingkatkan kejernihan '${songCustomSample?.fileName ?: "sampel suara"}'?",
                                        detailChip = songCustomSample?.fileName,
                                        confirmLabel = "Ya, Jernihkan"
                                    ) {
                                        viewModel.enhanceSongCustomSample(context)
                                    }
                                }
                            )
                        }

                        SongVoiceSourceMode.RECORD -> {
                            Text(
                                text = "Rekam suara nyanyian atau bicaramu secara langsung (5–25 detik) sebagai identitas vokal lagu.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    if (isRecordingForSong) {
                                        viewModel.stopSongMicRecording()
                                    } else {
                                        val hasPermission = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasPermission) {
                                            micPermissionNotice = null
                                            viewModel.startSongMicRecording()
                                        } else {
                                            recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                                enabled = !isSongBusy,
                                shape = MaterialTheme.shapes.medium,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isRecordingForSong) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    },
                                    contentColor = if (isRecordingForSong) {
                                        MaterialTheme.colorScheme.onError
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("song_record_mic_button")
                            ) {
                                Icon(
                                    imageVector = if (isRecordingForSong) Icons.Filled.Stop else Icons.Filled.Mic,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isRecordingForSong) "Stop Rekam Suara" else "Mulai Rekam Suara",
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (isRecordingForSong) {
                                Spacer(modifier = Modifier.height(12.dp))
                                LiveMicLevelMeter(level = recordingLevel, isRecording = true)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Merekam sampel vokal lagu...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${formatTimecode(recordingElapsedMs.toInt())} / 00:25",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }

                            if (micPermissionNotice != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = micPermissionNotice.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            if (!isRecordingForSong) {
                                CustomSampleStatusBlock(
                                    sampleName = songCustomSample?.fileName,
                                    sampleSizeKb = songCustomSample?.bytes?.size?.div(1024),
                                    analysisState = songVoiceAnalysis,
                                    isEnhancing = isEnhancingSample,
                                    enhancedNotice = songSampleEnhancedNotice,
                                    onEnhanceClick = {
                                        viewModel.requestConfirmation(
                                            title = "Jernihkan Sampel Vokal?",
                                            question = "Bersihkan noise latar dan tingkatkan kejernihan '${songCustomSample?.fileName ?: "sampel rekaman"}'?",
                                            detailChip = songCustomSample?.fileName,
                                            confirmLabel = "Ya, Jernihkan"
                                        ) {
                                            viewModel.enhanceSongCustomSample(context)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 02: Genre, Chords & Lyrics Composer
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        StepHeaderRow(
                            stepNumber = "02",
                            title = "Genre & Lirik Lagu",
                            badgeContainer = MaterialTheme.colorScheme.tertiaryContainer,
                            badgeContent = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = {
                                if (songTopicOrLyrics.isBlank()) {
                                    viewModel.composeSongLyricsWithAi()
                                } else {
                                    viewModel.requestConfirmation(
                                        title = "Buat Lirik & Aransemen AI?",
                                        question = "Susun lirik lengkap, BPM, dan progresi chord genre ${songGenre.label} dari draf saat ini?",
                                        detailChip = "${songGenre.label} • $songBpm BPM",
                                        confirmLabel = "Ya, Buat Lirik"
                                    ) {
                                        viewModel.composeSongLyricsWithAi()
                                    }
                                }
                            },
                            enabled = !isComposingLyrics && !isSongBusy,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("song_compose_lyrics_button")
                        ) {
                            if (isComposingLyrics) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isComposingLyrics) "Menulis..." else "Buat Lirik AI",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(StudioCatalog.songGenrePresets, key = { it.id }) { preset ->
                            val selected = preset.id == songGenre.id
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.selectSongGenre(preset) },
                                label = {
                                    Column(modifier = Modifier.padding(vertical = 2.dp)) {
                                        Text(preset.label, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = preset.tagline,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    selectedBorderColor = MaterialTheme.colorScheme.tertiary
                                ),
                                modifier = Modifier.testTag("song_genre_${preset.id}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Arrangement Info Strip
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Album,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "$songBpm BPM  •  $songMusicalKey  •  Chord: ${songChords.joinToString(" - ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = songTitle,
                        onValueChange = { viewModel.updateSongTitle(it) },
                        label = { Text("Judul Lagu (Opsional)") },
                        placeholder = { Text("Otomatis dibuat AI jika kosong") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("song_title_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = songTopicOrLyrics,
                        onValueChange = { viewModel.updateSongTopicOrLyrics(it) },
                        label = { Text("Tema Lagu atau Lirik Lengkap") },
                        placeholder = { Text("Tulis topik (mis. 'senja di pantai bersama sahabat') atau langsung tempel lirik lagu...") },
                        minLines = 4,
                        maxLines = 9,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("song_lyrics_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Volume Instrumen & Beat", style = MaterialTheme.typography.bodyMedium)
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "${(instrumentalMix * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Slider(
                        value = instrumentalMix,
                        onValueChange = { viewModel.updateSongInstrumentalMix(it) },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.tertiary,
                            activeTrackColor = MaterialTheme.colorScheme.tertiary
                        ),
                        modifier = Modifier.testTag("song_mix_slider")
                    )
                }
            }

            if (songGenState is SongGenState.Error) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = (songGenState as SongGenState.Error).message,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            val canGenerateSong = !isSongBusy && !isRecordingForSong && songTopicOrLyrics.isNotBlank()
            val statusText = when (songGenState) {
                SongGenState.AnalyzingVoice -> "Menganalisis Sampel Suara..."
                SongGenState.ComposingLyrics -> "Menyusun Lirik & Chord AI..."
                SongGenState.SynthesizingVocal -> "Menyanyikan Vokal Lagu..."
                SongGenState.MixingTrack -> "Mixing Musik & Beat..."
                else -> "Generate Lagu Sekarang"
            }

            GradientPrimaryButton(
                onClick = {
                    val missingCustomSample = songVoiceMode != SongVoiceSourceMode.TEMPLATE && songCustomSample == null
                    if (missingCustomSample) {
                        viewModel.generateFullSong()
                    } else {
                        val voiceLabel = when (songVoiceMode) {
                            SongVoiceSourceMode.TEMPLATE -> songSelectedVoice.displayName
                            SongVoiceSourceMode.UPLOAD -> songCustomSample?.fileName ?: "File Upload"
                            SongVoiceSourceMode.RECORD -> "Rekaman Mikrofon"
                        }
                        viewModel.requestConfirmation(
                            title = "Generate Lagu AI Sekarang?",
                            question = "Produksi lagu ${songGenre.label} dengan suara '$voiceLabel' beserta mixing musik dan auto-chord?",
                            detailChip = "${songGenre.label} • $voiceLabel",
                            confirmLabel = "Ya, Buat Lagu"
                        ) {
                            viewModel.generateFullSong()
                        }
                    }
                },
                enabled = canGenerateSong,
                accentPair = Pair(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.tertiary
                ),
                modifier = Modifier.testTag("generate_song_button")
            ) {
                val contentTint = if (canGenerateSong) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                if (isSongBusy) {
                    CircularProgressIndicator(
                        color = contentTint,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelLarge,
                        color = contentTint,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.MusicNote,
                        contentDescription = null,
                        tint = contentTint,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelLarge,
                        color = contentTint,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Ready Song Card
            AnimatedVisibility(
                visible = songGenState is SongGenState.Ready,
                enter = fadeIn() + slideInVertically { it / 4 }
            ) {
                val readyState = songGenState as? SongGenState.Ready
                if (readyState != null) {
                    val isDownloadingSong = downloadingKey == readyState.localFileName
                    Column {
                        Spacer(modifier = Modifier.height(16.dp))
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(
                                1.25.dp,
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Lagu AI Siap Diputar!",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.tertiary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${readyState.take.title.removePrefix("[Lagu] ")} • ${readyState.genreLabel} (${readyState.bpm} BPM)",
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${readyState.musicalKey} • ${readyState.chords.joinToString(" - ")} • ${formatTimecode(readyState.take.durationMs.toInt())}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Button(
                                        onClick = {
                                            triggerDownload(
                                                readyState.localFileName,
                                                readyState.take.title.removePrefix("[Lagu] ")
                                            )
                                        },
                                        enabled = !isDownloadingSong,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.tertiary,
                                            contentColor = MaterialTheme.colorScheme.onTertiary
                                        ),
                                        shape = MaterialTheme.shapes.medium,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .minimumInteractiveComponentSize()
                                            .testTag("song_download_button")
                                    ) {
                                        if (isDownloadingSong) {
                                            CircularProgressIndicator(
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onTertiary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.Download,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isDownloadingSong) "Menyimpan..." else "Download WAV",
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }

                                    FilledTonalButton(
                                        onClick = {
                                            viewModel.openTrimAndExportSheet(
                                                readyState.localFileName,
                                                readyState.take.title.removePrefix("[Lagu] "),
                                                readyState.take.id
                                            )
                                        },
                                        shape = MaterialTheme.shapes.medium,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .minimumInteractiveComponentSize()
                                            .testTag("song_trim_export_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ContentCut,
                                            contentDescription = "Potong atau ekspor M4A",
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Potong/M4A", maxLines = 1)
                                    }

                                    IconButton(
                                        onClick = {
                                            val shareIntent = viewModel.buildShareIntent(
                                                readyState.localFileName,
                                                readyState.take.title
                                            )
                                            if (shareIntent != null) {
                                                context.startActivity(
                                                    Intent.createChooser(shareIntent, "Bagikan Lagu AI")
                                                )
                                            }
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .minimumInteractiveComponentSize()
                                            .testTag("song_share_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Share,
                                            contentDescription = "Bagikan Lagu AI",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        AutoChordSheetCard(
                            chordState = chordGenState,
                            onRegenerateClick = {
                                val songLabel = readyState.take.title.removePrefix("[Lagu] ")
                                viewModel.requestConfirmation(
                                    title = "Analisis Ulang Chord Lagu?",
                                    question = "Ekstrak ulang progresi chord dan panduan voicing untuk lagu '$songLabel'?",
                                    detailChip = "${readyState.genreLabel} • ${readyState.bpm} BPM",
                                    confirmLabel = "Ya, Analisis"
                                ) {
                                    viewModel.generateChordsForSong(
                                        localFileName = readyState.localFileName,
                                        lyrics = readyState.lyrics,
                                        songTitle = songLabel,
                                        genreLabel = readyState.genreLabel,
                                        bpm = readyState.bpm,
                                        hintChords = readyState.chords
                                    )
                                }
                            },
                            onPlayChordClick = { chord ->
                                viewModel.auditionSingleChord(chord)
                            },
                            onPlayProgressionClick = { sheet ->
                                viewModel.auditionChordProgression(sheet)
                            },
                            onCopySheetClick = { sheet ->
                                clipboardManager.setText(AnnotatedString(viewModel.formatChordSheetText(sheet)))
                                viewModel.notifyMessage("Chord lagu disalin ke clipboard!")
                            }
                        )
                    }
                }
            }

            if (playbackState.activeAudioKey != null) {
                val activeKey = playbackState.activeAudioKey.orEmpty()
                Spacer(modifier = Modifier.height(16.dp))
                MasterPlayerCard(
                    playbackState = playbackState,
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onSeek = { viewModel.seekTo(it) },
                    onDownloadClick = {
                        triggerDownload(activeKey, playbackState.title)
                    },
                    isDownloading = downloadingKey == activeKey,
                    onShareClick = {
                        val shareIntent = viewModel.buildShareIntent(activeKey, playbackState.title)
                        if (shareIntent != null) {
                            context.startActivity(Intent.createChooser(shareIntent, "Bagikan Lagu AI"))
                        }
                    },
                    onTrimExportClick = {
                        viewModel.openTrimAndExportSheet(activeKey, playbackState.title)
                    }
                )
            }

            val activeEffectTarget = playbackState.activeAudioKey
                ?: (songGenState as? SongGenState.Ready)?.localFileName

            if (activeEffectTarget != null) {
                Spacer(modifier = Modifier.height(16.dp))
                val activeClonedName = (songSelectedVoice as? SelectedVoice.Cloned)?.profile?.name
                VoiceEffectStudioPanel(
                    effectSettings = voiceEffectSettings,
                    isProcessing = isProcessingEffects,
                    onEffectChange = { reverb, pitchSemitones, pitchFineCents, formantShift, echo ->
                        viewModel.updateEffectDraft(
                            reverb = reverb,
                            pitchSemitones = pitchSemitones,
                            pitchFineCents = pitchFineCents,
                            formantShift = formantShift,
                            echo = echo
                        )
                    },
                    onCommitEffects = {
                        viewModel.commitEffects(
                            targetAudioKey = activeEffectTarget,
                            autoPlay = playbackState.isPlaying
                        )
                    },
                    onPresetSelected = { preset ->
                        viewModel.applyEffectPreset(preset, targetAudioKey = activeEffectTarget)
                    },
                    onResetEffects = {
                        viewModel.requestConfirmation(
                            title = "Reset Efek Suara?",
                            question = "Kembalikan semua slider Pitch, Formant, Reverb, dan Echo ke pengaturan standar?",
                            confirmLabel = "Ya, Reset",
                            isDestructive = true
                        ) {
                            viewModel.resetVoiceEffects(targetAudioKey = activeEffectTarget)
                        }
                    },
                    onPreviewWithEffects = {
                        viewModel.commitEffects(targetAudioKey = activeEffectTarget, autoPlay = true)
                    },
                    onToggleStudioEnhancer = { clean, clarity ->
                        viewModel.toggleStudioNoiseEnhance(
                            noiseClean = clean,
                            enhanceClarity = clarity,
                            targetAudioKey = activeEffectTarget
                        )
                    },
                    activeClonedVoiceName = activeClonedName,
                    onSaveTuningToClonedVoice = if (activeClonedName != null) {
                        {
                            viewModel.requestConfirmation(
                                title = "Simpan Kalibrasi Kloning?",
                                question = "Simpan tuning pitch saat ini secara permanen ke profil suara '$activeClonedName'?",
                                detailChip = activeClonedName,
                                confirmLabel = "Ya, Simpan"
                            ) {
                                viewModel.applyCloningTuningToActiveProfile(preferSongVoice = true)
                            }
                        }
                    } else {
                        null
                    }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StepHeaderRow(
    stepNumber: String,
    title: String,
    badgeContainer: Color,
    badgeContent: Color,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
    ) {
        Surface(
            color = badgeContainer,
            contentColor = badgeContent,
            shape = CircleShape
        ) {
            Text(
                text = stepNumber,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun VoiceSourceTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val container = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val content = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = container,
        contentColor = content,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        tonalElevation = if (selected) 4.dp else 0.dp,
        modifier = modifier
            .height(54.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SongVoiceCard(
    name: String,
    subtitle: String,
    sourceType: VoiceSourceType,
    isSelected: Boolean,
    isPreviewing: Boolean,
    onSelect: () -> Unit,
    onPreview: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val accent = if (sourceType == VoiceSourceType.CLONED) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.primary
    }
    val borderBrush = if (isSelected) {
        Brush.linearGradient(listOf(accent, MaterialTheme.colorScheme.tertiary))
    } else {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.outlineVariant,
                MaterialTheme.colorScheme.outlineVariant
            )
        )
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(if (isSelected) 1.75.dp else 1.dp, borderBrush),
        tonalElevation = if (isSelected) 4.dp else 1.dp,
        modifier = modifier
            .width(196.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onSelect)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                SourceTypeBadge(sourceType = sourceType)
                if (onPreview != null) {
                    IconButton(
                        onClick = onPreview,
                        modifier = Modifier
                            .size(34.dp)
                            .minimumInteractiveComponentSize()
                    ) {
                        if (isPreviewing) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                                contentDescription = "Dengar sampel $name",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CustomSampleStatusBlock(
    sampleName: String?,
    sampleSizeKb: Int?,
    analysisState: CloneAnalysisState,
    isEnhancing: Boolean,
    enhancedNotice: String?,
    onEnhanceClick: () -> Unit
) {
    if (sampleName == null) return
    Spacer(modifier = Modifier.height(12.dp))
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sampleName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (sampleSizeKb != null) {
                        Text(
                            text = "${sampleSizeKb} KB • Sampel suara aktif",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = onEnhanceClick,
                enabled = !isEnhancing && analysisState !is CloneAnalysisState.Analyzing,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("song_enhance_sample_button")
            ) {
                if (isEnhancing) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Menjernihkan Audio...", style = MaterialTheme.typography.labelMedium)
                } else {
                    Icon(
                        imageVector = Icons.Filled.AutoFixHigh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Jernihkan & Hapus Noise", style = MaterialTheme.typography.labelMedium)
                }
            }

            if (!enhancedNotice.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = enhancedNotice,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            when (analysisState) {
                is CloneAnalysisState.Analyzing -> {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Mendeteksi karakter & warna vokal...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                is CloneAnalysisState.Ready -> {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Karakter terdeteksi: ${analysisState.analysis.vocalCharacter} (${analysisState.analysis.baseVoiceId})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                is CloneAnalysisState.Error -> {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = analysisState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                CloneAnalysisState.Idle -> Unit
            }
        }
    }
}
