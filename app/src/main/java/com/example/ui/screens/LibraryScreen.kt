package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.VoiceSourceType
import com.example.data.model.VoiceoverTake
import com.example.ui.components.ChordSheetBottomSheet
import com.example.ui.components.LivePulseDot
import com.example.ui.components.MasterPlayerCard
import com.example.ui.components.SourceTypeBadge
import com.example.ui.components.StudioAtmosphericBackground
import com.example.ui.components.StudioThemeStripCard
import com.example.ui.components.VoiceEffectStudioPanel
import com.example.ui.components.formatTimecode
import com.example.ui.theme.StudioThemeOption
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.StudioViewModel

@Composable
fun LibraryScreen(
    viewModel: StudioViewModel,
    userEmail: String,
    selectedTheme: StudioThemeOption,
    onSelectTheme: (StudioThemeOption) -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val takesState by viewModel.takesState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val renderingTakeId by viewModel.renderingTakeId.collectAsStateWithLifecycle()
    val downloadingKey by viewModel.downloadingKey.collectAsStateWithLifecycle()
    val voiceEffectSettings by viewModel.voiceEffectSettings.collectAsStateWithLifecycle()
    val isProcessingEffects by viewModel.isProcessingEffects.collectAsStateWithLifecycle()
    val chordGenState by viewModel.chordGenState.collectAsStateWithLifecycle()
    val chordSheetModalVisible by viewModel.chordSheetModalVisible.collectAsStateWithLifecycle()
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    var lastChordTake by remember { mutableStateOf<VoiceoverTake?>(null) }
    var showEffectsPanel by remember { mutableStateOf(false) }
    var editingTake by remember { mutableStateOf<VoiceoverTake?>(null) }
    var editTitleDraft by remember { mutableStateOf("") }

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

    val takeCount = (takesState as? DataUiState.Success<List<VoiceoverTake>>)?.data?.size ?: 0

    StudioAtmosphericBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Account & Cloud Sync Strip
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                        )
                    )
                ),
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "KOLEKSI VOICE OVER",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "$takeCount Take",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = userEmail.ifBlank { "Akun Google Aktif" },
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onSignOutClick,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Keluar")
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            StudioThemeStripCard(
                selectedTheme = selectedTheme,
                onSelectTheme = onSelectTheme
            )

            if (playbackState.activeAudioKey != null) {
                val activeKey = playbackState.activeAudioKey.orEmpty()
                Spacer(modifier = Modifier.height(12.dp))
                MasterPlayerCard(
                    playbackState = playbackState,
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onSeek = { viewModel.seekTo(it) },
                    onDownloadClick = {
                        viewModel.downloadAudioFile(activeKey, playbackState.title) { suggestedName ->
                            pendingSafSourceFile = activeKey
                            safDownloadLauncher.launch(suggestedName)
                        }
                    },
                    isDownloading = downloadingKey == activeKey,
                    onShareClick = {
                        val shareIntent = viewModel.buildShareIntent(activeKey, playbackState.title)
                        if (shareIntent != null) {
                            context.startActivity(Intent.createChooser(shareIntent, "Bagikan Audio Voice Over"))
                        }
                    },
                    onTrimExportClick = {
                        viewModel.openTrimAndExportSheet(activeKey, playbackState.title)
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showEffectsPanel = !showEffectsPanel },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("library_toggle_fx_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Equalizer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (showEffectsPanel) {
                            "Sembunyikan Panel Efek Suara"
                        } else if (!voiceEffectSettings.isDefault) {
                            "Panel Efek Suara (FX Aktif)"
                        } else {
                            "Efek Suara: Reverb, Pitch Shift & Echo"
                        }
                    )
                }

                AnimatedVisibility(visible = showEffectsPanel) {
                    Column {
                        Spacer(modifier = Modifier.height(8.dp))
                        VoiceEffectStudioPanel(
                            effectSettings = voiceEffectSettings,
                            isProcessing = isProcessingEffects,
                            onEffectChange = { reverb, pitchSemitones, echo ->
                                viewModel.updateEffectDraft(
                                    reverb = reverb,
                                    pitchSemitones = pitchSemitones,
                                    echo = echo
                                )
                            },
                            onCommitEffects = {
                                viewModel.commitEffects(
                                    targetAudioKey = activeKey,
                                    autoPlay = playbackState.isPlaying
                                )
                            },
                            onPresetSelected = { preset ->
                                viewModel.applyEffectPreset(preset, targetAudioKey = activeKey)
                            },
                            onResetEffects = {
                                viewModel.resetVoiceEffects(targetAudioKey = activeKey)
                            },
                            onPreviewWithEffects = {
                                viewModel.commitEffects(targetAudioKey = activeKey, autoPlay = true)
                            },
                            onToggleStudioEnhancer = { clean, clarity ->
                                viewModel.toggleStudioNoiseEnhance(
                                    noiseClean = clean,
                                    enhanceClarity = clarity,
                                    targetAudioKey = activeKey
                                )
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            when (val state = takesState) {
                is DataUiState.Loading -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        CircularProgressIndicator()
                    }
                }
                is DataUiState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                is DataUiState.Success -> {
                    if (state.data.isEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LibraryMusic,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Belum ada rekaman Voice Over",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Buat Voice Over pertamamu di tab Studio lalu unduh ke perangkat.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 24.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(state.data, key = { it.id }) { take ->
                                val isActive = playbackState.activeAudioKey == take.audioFileName
                                val isPlayingThis = isActive && playbackState.isPlaying
                                val isRenderingThis = renderingTakeId == take.id
                                val isDownloadingThis = downloadingKey == take.id ||
                                    downloadingKey == take.audioFileName
                                TakeItemCard(
                                    take = take,
                                    isPlaying = isPlayingThis,
                                    isRendering = isRenderingThis,
                                    isDownloading = isDownloadingThis,
                                    onPlayClick = { viewModel.playOrRenderTake(take) },
                                    onDownloadClick = {
                                        viewModel.downloadOrRenderTake(take) { fileName, suggestedName ->
                                            pendingSafSourceFile = fileName
                                            safDownloadLauncher.launch(suggestedName)
                                        }
                                    },
                                    onShareClick = {
                                        val shareIntent = viewModel.buildShareIntent(take.audioFileName, take.title)
                                        if (shareIntent != null) {
                                            context.startActivity(
                                                Intent.createChooser(shareIntent, "Bagikan ${take.title}")
                                            )
                                        }
                                    },
                                    onRenameClick = {
                                        editingTake = take
                                        editTitleDraft = take.title
                                    },
                                    onTrimExportClick = {
                                        val fileName = take.audioFileName.ifBlank { "take_${take.id}.wav" }
                                        val localFile = viewModel.audioEngine.getTakeFile(fileName)
                                        if (localFile.exists() && localFile.length() > 44L) {
                                            viewModel.openTrimAndExportSheet(fileName, take.title, take.id)
                                        } else {
                                            viewModel.playOrRenderTake(take)
                                        }
                                    },
                                    onAutoChordClick = if (take.emotionPreset.startsWith("Lagu")) {
                                        {
                                            lastChordTake = take
                                            viewModel.generateChordsForLibraryTake(take)
                                        }
                                    } else {
                                        null
                                    },
                                    onDeleteClick = { viewModel.deleteTake(take) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val targetTake = editingTake
    if (targetTake != null) {
        AlertDialog(
            onDismissRequest = { editingTake = null },
            title = { Text("Ubah Judul Take") },
            text = {
                OutlinedTextField(
                    value = editTitleDraft,
                    onValueChange = { editTitleDraft = it.take(100) },
                    label = { Text("Judul") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameTake(targetTake, editTitleDraft)
                        editingTake = null
                    }
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingTake = null }) {
                    Text("Batal")
                }
            }
        )
    }

    if (chordSheetModalVisible) {
        ChordSheetBottomSheet(
            chordState = chordGenState,
            onRegenerateClick = {
                lastChordTake?.let { viewModel.generateChordsForLibraryTake(it) }
            },
            onPlayChordClick = { chord -> viewModel.auditionSingleChord(chord) },
            onPlayProgressionClick = { sheet -> viewModel.auditionChordProgression(sheet) },
            onCopySheetClick = { sheet ->
                clipboardManager.setText(AnnotatedString(viewModel.formatChordSheetText(sheet)))
                viewModel.notifyMessage("Chord lagu disalin ke clipboard!")
            },
            onDismiss = { viewModel.closeChordSheetModal() }
        )
    }
}

@Composable
private fun TakeItemCard(
    take: VoiceoverTake,
    isPlaying: Boolean,
    isRendering: Boolean,
    isDownloading: Boolean,
    onPlayClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onShareClick: () -> Unit,
    onRenameClick: () -> Unit,
    onTrimExportClick: () -> Unit,
    onAutoChordClick: (() -> Unit)?,
    onDeleteClick: () -> Unit
) {
    val sourceType = if (take.voiceSourceType == VoiceSourceType.CLONED.name) {
        VoiceSourceType.CLONED
    } else {
        VoiceSourceType.TEMPLATE
    }
    val borderBrush = if (isPlaying) {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.secondary,
                MaterialTheme.colorScheme.primary
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.outlineVariant,
                MaterialTheme.colorScheme.outlineVariant
            )
        )
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (isPlaying) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(if (isPlaying) 1.5.dp else 1.dp, borderBrush),
        tonalElevation = if (isPlaying) 6.dp else 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isPlaying) {
                            LivePulseDot(color = MaterialTheme.colorScheme.secondary)
                        }
                        Text(
                            text = take.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SourceTypeBadge(sourceType = sourceType)
                        Text(
                            text = "${take.voiceName} • ${take.emotionPreset} • ${formatTimecode(take.durationMs.toInt())}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                FilledIconButton(
                    onClick = onPlayClick,
                    enabled = !isRendering,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isPlaying) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        contentColor = if (isPlaying) {
                            MaterialTheme.colorScheme.onSecondary
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        }
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("take_play_button_${take.id}")
                ) {
                    if (isRendering) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Jeda ${take.title}" else "Putar ${take.title}"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = take.scriptText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                FilledTonalButton(
                    onClick = onDownloadClick,
                    enabled = !isDownloading && !isRendering,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("take_download_button_${take.id}")
                ) {
                    if (isDownloading) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isDownloading) "Mengunduh..." else "Download WAV",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onAutoChordClick != null) {
                        IconButton(
                            onClick = onAutoChordClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("take_chord_button_${take.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Piano,
                                contentDescription = "Auto chord lagu ${take.title}",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onTrimExportClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("take_trim_export_button_${take.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCut,
                            contentDescription = "Potong atau ekspor M4A ${take.title}",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onRenameClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("take_rename_button_${take.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Ubah judul ${take.title}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onShareClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("take_share_button_${take.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "Bagikan ${take.title}",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("take_delete_button_${take.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Hapus ${take.title}",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
