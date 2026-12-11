package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.DuetMode
import com.example.data.model.SpeakerSlot
import com.example.data.model.StudioCatalog
import com.example.data.model.VoiceProfile
import com.example.data.model.VoiceSourceType
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.LivePulseDot
import com.example.ui.components.MasterPlayerCard
import com.example.ui.components.SourceTypeBadge
import com.example.ui.components.StudioAtmosphericBackground
import com.example.ui.components.VoiceEffectStudioPanel
import com.example.ui.components.formatTimecode
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.DuetGenState
import com.example.ui.viewmodel.SelectedVoice
import com.example.ui.viewmodel.StudioViewModel
import kotlin.math.roundToInt

@Composable
fun DuetStudioScreen(
    viewModel: StudioViewModel,
    onOpenThemePicker: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val profilesState by viewModel.voiceProfilesState.collectAsStateWithLifecycle()
    val duetMode by viewModel.duetMode.collectAsStateWithLifecycle()
    val speakerA by viewModel.duetSpeakerA.collectAsStateWithLifecycle()
    val speakerB by viewModel.duetSpeakerB.collectAsStateWithLifecycle()
    val duetTitle by viewModel.duetTitle.collectAsStateWithLifecycle()
    val duetTopicDraft by viewModel.duetTopicDraft.collectAsStateWithLifecycle()
    val duetTurns by viewModel.duetTurns.collectAsStateWithLifecycle()
    val duetSongGenre by viewModel.duetSongGenre.collectAsStateWithLifecycle()
    val duetSongBpm by viewModel.duetSongBpm.collectAsStateWithLifecycle()
    val duetSongChords by viewModel.duetSongChords.collectAsStateWithLifecycle()
    val duetInstrumentalMix by viewModel.duetInstrumentalMix.collectAsStateWithLifecycle()
    val isComposingDuet by viewModel.isComposingDuet.collectAsStateWithLifecycle()
    val duetGenState by viewModel.duetGenState.collectAsStateWithLifecycle()

    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val previewingVoiceId by viewModel.previewingVoiceId.collectAsStateWithLifecycle()
    val downloadingKey by viewModel.downloadingKey.collectAsStateWithLifecycle()
    val voiceEffectSettings by viewModel.voiceEffectSettings.collectAsStateWithLifecycle()
    val isProcessingEffects by viewModel.isProcessingEffects.collectAsStateWithLifecycle()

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

    val triggerDownload: (String, String) -> Unit = { fileName, title ->
        viewModel.requestConfirmation(
            title = "Unduh Audio Duet (WAV)?",
            question = "Simpan audio duet '$title' ke folder Download perangkat kamu?",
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
    val allVoices: List<SelectedVoice> = remember(clonedProfiles) {
        clonedProfiles.map { SelectedVoice.Cloned(it) } +
            StudioCatalog.templateVoices.map { SelectedVoice.Template(it) }
    }
    val isGenerating = duetGenState is DuetGenState.Generating

    StudioAtmosphericBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Hero Studio Duet Banner
            val primaryGlow = MaterialTheme.colorScheme.primary
            val secondaryGlow = MaterialTheme.colorScheme.secondary
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    width = 1.25.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            secondaryGlow.copy(alpha = 0.75f),
                            primaryGlow.copy(alpha = 0.75f)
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
                            val center = Offset(size.width * 0.85f, size.height * 0.25f)
                            val radius = (size.width * 0.55f).coerceAtLeast(1f)
                            val brush = Brush.radialGradient(
                                colors = listOf(secondaryGlow.copy(alpha = 0.20f), Color.Transparent),
                                center = center,
                                radius = radius
                            )
                            onDrawBehind {
                                drawCircle(brush = brush, center = center, radius = radius)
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
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                                )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    LivePulseDot(
                                        color = MaterialTheme.colorScheme.secondary,
                                        isActive = isGenerating
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "STUDIO DUET & DIALOG • MULTI-SPEAKER",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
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
                                    .testTag("duet_theme_picker_button")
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
                                                MaterialTheme.colorScheme.secondary,
                                                MaterialTheme.colorScheme.primary
                                            )
                                        )
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Groups,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Studio Duet & Dialog",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Gabungkan 2 karakter suara untuk podcast, drama audio, atau lagu duet + beat.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Mode Switcher
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                DuetModeTab(
                    label = "Dialog 2 Pembicara",
                    icon = Icons.Filled.Forum,
                    selected = duetMode == DuetMode.DIALOG,
                    onClick = { viewModel.setDuetMode(DuetMode.DIALOG) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("duet_mode_dialog")
                )
                DuetModeTab(
                    label = "Lagu Duet + Beat",
                    icon = Icons.Filled.MusicNote,
                    selected = duetMode == DuetMode.SONG_DUET,
                    onClick = { viewModel.setDuetMode(DuetMode.SONG_DUET) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("duet_mode_song")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Speaker A & Speaker B Pair Selector
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Pilih Pasangan Suara (A & B)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        FilledTonalButton(
                            onClick = { viewModel.swapDuetSpeakers() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("duet_swap_speakers_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SwapHoriz,
                                contentDescription = "Tukar pembicara A dan B",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Tukar A/B", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "PEMBICARA A • ${speakerA.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(allVoices, key = { "A_${it.sourceType}_${it.displayName}_${it.baseVoiceId}" }) { voice ->
                            val selected = isSameVoice(speakerA, voice)
                            DuetVoicePill(
                                voice = voice,
                                isSelected = selected,
                                accentColor = MaterialTheme.colorScheme.primary,
                                isPreviewing = voice is SelectedVoice.Template &&
                                    previewingVoiceId == voice.template.baseVoiceId,
                                onSelect = { viewModel.selectDuetSpeakerA(voice) },
                                onPreview = if (voice is SelectedVoice.Template) {
                                    { viewModel.previewTemplateVoice(voice.template) }
                                } else {
                                    null
                                },
                                modifier = Modifier.testTag("duet_speaker_a_${voice.displayName}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "PEMBICARA B • ${speakerB.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(allVoices, key = { "B_${it.sourceType}_${it.displayName}_${it.baseVoiceId}" }) { voice ->
                            val selected = isSameVoice(speakerB, voice)
                            DuetVoicePill(
                                voice = voice,
                                isSelected = selected,
                                accentColor = MaterialTheme.colorScheme.secondary,
                                isPreviewing = voice is SelectedVoice.Template &&
                                    previewingVoiceId == voice.template.baseVoiceId,
                                onSelect = { viewModel.selectDuetSpeakerB(voice) },
                                onPreview = if (voice is SelectedVoice.Template) {
                                    { viewModel.previewTemplateVoice(voice.template) }
                                } else {
                                    null
                                },
                                modifier = Modifier.testTag("duet_speaker_b_${voice.displayName}")
                            )
                        }
                    }
                }
            }

            if (duetMode == DuetMode.SONG_DUET) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Musik Pengiring Lagu Duet",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(StudioCatalog.songGenrePresets, key = { it.id }) { preset ->
                                val selected = preset.id == duetSongGenre.id
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.selectDuetSongGenre(preset) },
                                    label = { Text(preset.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        selectedBorderColor = MaterialTheme.colorScheme.tertiary
                                    ),
                                    modifier = Modifier.testTag("duet_song_genre_${preset.id}")
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "$duetSongBpm BPM • Chord: ${duetSongChords.joinToString(" - ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Volume Beat & Instrumen", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "${(duetInstrumentalMix * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Slider(
                            value = duetInstrumentalMix,
                            onValueChange = { viewModel.updateDuetInstrumentalMix(it) },
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.tertiary,
                                activeTrackColor = MaterialTheme.colorScheme.tertiary
                            ),
                            modifier = Modifier.testTag("duet_mix_slider")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // AI Duet Script Composer & Turn List
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Naskah Duet & Giliran Suara",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = duetTitle,
                        onValueChange = { viewModel.updateDuetTitle(it) },
                        label = { Text("Judul Proyek Duet") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("duet_title_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = duetTopicDraft,
                            onValueChange = { viewModel.updateDuetTopic(it) },
                            label = { Text("Topik untuk AI") },
                            placeholder = { Text("Mis. 'Bahas gadget terbaru sambil bercanda'") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("duet_topic_input")
                        )
                        FilledTonalButton(
                            onClick = {
                                if (duetTopicDraft.isBlank()) {
                                    viewModel.composeDuetWithAi()
                                } else {
                                    viewModel.requestConfirmation(
                                        title = "Buat Naskah Duet AI?",
                                        question = "Susun dialog atau lirik duet otomatis untuk ${speakerA.displayName} dan ${speakerB.displayName}?",
                                        detailChip = "${speakerA.displayName} × ${speakerB.displayName}",
                                        confirmLabel = "Ya, Buat Naskah"
                                    ) {
                                        viewModel.composeDuetWithAi()
                                    }
                                }
                            },
                            enabled = !isComposingDuet && !isGenerating,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier
                                .height(52.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("duet_compose_button")
                        ) {
                            if (isComposingDuet) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = "Buat naskah duet dengan AI",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isComposingDuet) "Menulis..." else "Buat AI")
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        duetTurns.forEachIndexed { index, turn ->
                            val isSpeakerA = turn.speaker == SpeakerSlot.A
                            val slotAccent = if (isSpeakerA) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.secondary
                            }
                            val slotContainer = if (isSpeakerA) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            }
                            val speakerLabel = if (isSpeakerA) {
                                "A • ${speakerA.displayName}"
                            } else {
                                "B • ${speakerB.displayName}"
                            }

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, slotAccent.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Surface(
                                            color = slotContainer,
                                            contentColor = slotAccent,
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .clickable(enabled = !isGenerating) {
                                                    viewModel.toggleDuetTurnSpeaker(turn.id)
                                                }
                                                .minimumInteractiveComponentSize()
                                                .testTag("duet_turn_speaker_${turn.id}")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.RecordVoiceOver,
                                                    contentDescription = "Ganti pembicara baris ${index + 1}",
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "#${index + 1} $speakerLabel (Ketuk ganti)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        if (duetTurns.size > 1) {
                                            IconButton(
                                                onClick = { viewModel.removeDuetTurn(turn.id) },
                                                enabled = !isGenerating,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("duet_remove_turn_${turn.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.DeleteOutline,
                                                    contentDescription = "Hapus baris ${index + 1}",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    OutlinedTextField(
                                        value = turn.text,
                                        onValueChange = { viewModel.updateDuetTurnText(turn.id, it) },
                                        placeholder = { Text("Tulis kalimat atau lirik bagian ini...") },
                                        minLines = 2,
                                        maxLines = 4,
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("duet_turn_input_${turn.id}")
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = { viewModel.addDuetTurn() },
                        enabled = !isGenerating && duetTurns.size < 12,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("duet_add_turn_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tambah Baris Dialog / Lirik")
                    }
                }
            }

            if (duetGenState is DuetGenState.Error) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = (duetGenState as DuetGenState.Error).message,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (duetGenState is DuetGenState.Generating) {
                val progress = duetGenState as DuetGenState.Generating
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = progress.statusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = {
                                (progress.currentTurn.toFloat() / progress.totalTurns.coerceAtLeast(1).toFloat())
                                    .coerceIn(0f, 1f)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            val hasNonEmptyTurn = duetTurns.any { it.text.isNotBlank() }
            val canGenerate = !isGenerating && hasNonEmptyTurn
            GradientPrimaryButton(
                onClick = {
                    val activeTurns = duetTurns.count { it.text.isNotBlank() }
                    val modeLabel = if (duetMode == DuetMode.SONG_DUET) "Lagu Duet" else "Dialog Duet"
                    viewModel.requestConfirmation(
                        title = "Generate $modeLabel?",
                        question = "Render $activeTurns giliran suara antara ${speakerA.displayName} dan ${speakerB.displayName} menjadi satu audio?",
                        detailChip = "$modeLabel • $activeTurns bagian",
                        confirmLabel = "Ya, Generate"
                    ) {
                        viewModel.generateDuetAudio()
                    }
                },
                enabled = canGenerate,
                accentPair = Pair(
                    MaterialTheme.colorScheme.secondary,
                    MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("generate_duet_button")
            ) {
                val tint = if (canGenerate) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                if (isGenerating) {
                    CircularProgressIndicator(
                        color = tint,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Merender Suara Duet...",
                        style = MaterialTheme.typography.labelLarge,
                        color = tint,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Groups,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (duetMode == DuetMode.SONG_DUET) "Generate Lagu Duet" else "Generate Dialog Duet",
                        style = MaterialTheme.typography.labelLarge,
                        color = tint,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            AnimatedVisibility(
                visible = duetGenState is DuetGenState.Ready,
                enter = fadeIn() + slideInVertically { it / 4 }
            ) {
                val readyState = duetGenState as? DuetGenState.Ready
                if (readyState != null) {
                    val isDownloadingDuet = downloadingKey == readyState.localFileName
                    Column {
                        Spacer(modifier = Modifier.height(16.dp))
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(
                                1.25.dp,
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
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
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Audio Duet Siap (${readyState.turnsCount} bagian)!",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${readyState.take.title} • ${formatTimecode(readyState.take.durationMs.toInt())}",
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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
                                            triggerDownload(readyState.localFileName, readyState.take.title)
                                        },
                                        enabled = !isDownloadingDuet,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.secondary,
                                            contentColor = MaterialTheme.colorScheme.onSecondary
                                        ),
                                        shape = MaterialTheme.shapes.medium,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .minimumInteractiveComponentSize()
                                            .testTag("duet_download_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Download,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (isDownloadingDuet) "Menyimpan..." else "Download WAV", maxLines = 1)
                                    }

                                    FilledTonalButton(
                                        onClick = {
                                            viewModel.openTrimAndExportSheet(
                                                readyState.localFileName,
                                                readyState.take.title,
                                                readyState.take.id
                                            )
                                        },
                                        shape = MaterialTheme.shapes.medium,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .minimumInteractiveComponentSize()
                                            .testTag("duet_trim_export_button")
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
                                                    Intent.createChooser(shareIntent, "Bagikan Audio Duet")
                                                )
                                            }
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .minimumInteractiveComponentSize()
                                            .testTag("duet_share_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Share,
                                            contentDescription = "Bagikan Duet",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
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
                            context.startActivity(Intent.createChooser(shareIntent, "Bagikan Audio Duet"))
                        }
                    },
                    onTrimExportClick = {
                        viewModel.openTrimAndExportSheet(activeKey, playbackState.title)
                    }
                )
            }

            val activeEffectTarget = playbackState.activeAudioKey
                ?: (duetGenState as? DuetGenState.Ready)?.localFileName

            if (activeEffectTarget != null) {
                Spacer(modifier = Modifier.height(16.dp))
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
                    }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

private fun isSameVoice(a: SelectedVoice, b: SelectedVoice): Boolean {
    return when {
        a is SelectedVoice.Template && b is SelectedVoice.Template ->
            a.template.baseVoiceId == b.template.baseVoiceId
        a is SelectedVoice.Cloned && b is SelectedVoice.Cloned ->
            a.profile.id == b.profile.id
        else -> false
    }
}

@Composable
private fun DuetModeTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .height(52.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DuetVoicePill(
    voice: SelectedVoice,
    isSelected: Boolean,
    accentColor: Color,
    isPreviewing: Boolean,
    onSelect: () -> Unit,
    onPreview: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (isSelected) 1.75.dp else 1.dp,
            color = if (isSelected) accentColor else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .width(178.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onSelect)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                SourceTypeBadge(sourceType = voice.sourceType)
                if (onPreview != null) {
                    IconButton(
                        onClick = onPreview,
                        modifier = Modifier
                            .size(32.dp)
                            .minimumInteractiveComponentSize()
                    ) {
                        if (isPreviewing) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                                contentDescription = "Dengar sampel ${voice.displayName}",
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = voice.displayName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = voice.accentStyle.ifBlank { voice.vocalCharacter },
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
