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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.VoiceProfile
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
import com.example.ui.viewmodel.StudioTargetTab
import com.example.ui.viewmodel.StudioViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LibraryScreen(
    viewModel: StudioViewModel,
    userEmail: String,
    selectedTheme: StudioThemeOption,
    onSelectTheme: (StudioThemeOption) -> Unit,
    onSignOutClick: () -> Unit,
    onOpenInVoStudio: () -> Unit = {},
    onOpenInSongStudio: () -> Unit = {},
    onOpenInDuetStudio: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val takesState by viewModel.takesState.collectAsStateWithLifecycle()
    val voiceProfilesState by viewModel.voiceProfilesState.collectAsStateWithLifecycle()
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
    var showThemeCard by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(HistoryFilterCategory.ALL) }
    var sortOption by remember { mutableStateOf(HistorySortOption.NEWEST) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var expandedTakeIds by remember { mutableStateOf(emptySet<String>()) }

    var editingTake by remember { mutableStateOf<VoiceoverTake?>(null) }
    var editTitleDraft by remember { mutableStateOf("") }
    var editPitchDraft by remember { mutableFloatStateOf(1.0f) }
    var editSpeedDraft by remember { mutableFloatStateOf(1.0f) }

    var pendingDeleteTake by remember { mutableStateOf<VoiceoverTake?>(null) }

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

    val allTakes = (takesState as? DataUiState.Success<List<VoiceoverTake>>)?.data.orEmpty()
    val profileCount = (voiceProfilesState as? DataUiState.Success<List<VoiceProfile>>)?.data?.size ?: 0
    val stats = remember(allTakes) { TakeHistoryClassifier.computeStats(allTakes) }
    val filteredTakes = remember(allTakes, searchQuery, selectedCategory, sortOption) {
        TakeHistoryClassifier.filterAndSortTakes(
            takes = allTakes,
            query = searchQuery,
            category = selectedCategory,
            sortOption = sortOption
        )
    }

    StudioAtmosphericBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Top Studio History & Account Header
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
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "PROYEK & RIWAYAT",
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
                                    text = "${stats.totalCount} Proyek",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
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

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = { showThemeCard = !showThemeCard },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("library_theme_toggle_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Palette,
                                contentDescription = "Pilih tema tampilan studio",
                                tint = if (showThemeCard) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }

                        OutlinedButton(
                            onClick = onSignOutClick,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Keluar", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (showThemeCard) {
                    item(key = "theme_strip") {
                        StudioThemeStripCard(
                            selectedTheme = selectedTheme,
                            onSelectTheme = onSelectTheme
                        )
                    }
                }

                // Active Replay Master Player + FX Panel
                if (playbackState.activeAudioKey != null) {
                    item(key = "master_player") {
                        val activeKey = playbackState.activeAudioKey.orEmpty()
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            MasterPlayerCard(
                                playbackState = playbackState,
                                onTogglePlayPause = { viewModel.togglePlayPause() },
                                onSeek = { viewModel.seekTo(it) },
                                onDownloadClick = {
                                    viewModel.requestConfirmation(
                                        title = "Unduh Audio WAV?",
                                        question = "Simpan '${playbackState.title}' ke folder Download perangkat kamu?",
                                        detailChip = "WAV Studio",
                                        confirmLabel = "Ya, Unduh"
                                    ) {
                                        viewModel.downloadAudioFile(activeKey, playbackState.title) { suggestedName ->
                                            pendingSafSourceFile = activeKey
                                            safDownloadLauncher.launch(suggestedName)
                                        }
                                    }
                                },
                                isDownloading = downloadingKey == activeKey,
                                onShareClick = {
                                    val shareIntent = viewModel.buildShareIntent(activeKey, playbackState.title)
                                    if (shareIntent != null) {
                                        context.startActivity(
                                            Intent.createChooser(shareIntent, "Bagikan Audio Studio")
                                        )
                                    }
                                },
                                onTrimExportClick = {
                                    viewModel.openTrimAndExportSheet(activeKey, playbackState.title)
                                }
                            )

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
                                        "Efek Suara: Pitch Granular, Formant, Reverb & Echo"
                                    }
                                )
                            }

                            AnimatedVisibility(visible = showEffectsPanel) {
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
                                            targetAudioKey = activeKey,
                                            autoPlay = playbackState.isPlaying
                                        )
                                    },
                                    onPresetSelected = { preset ->
                                        viewModel.applyEffectPreset(preset, targetAudioKey = activeKey)
                                    },
                                    onResetEffects = {
                                        viewModel.requestConfirmation(
                                            title = "Reset Efek Suara?",
                                            question = "Kembalikan semua slider Pitch, Formant, Reverb, dan Echo ke pengaturan standar?",
                                            confirmLabel = "Ya, Reset",
                                            isDestructive = true
                                        ) {
                                            viewModel.resetVoiceEffects(targetAudioKey = activeKey)
                                        }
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
                }

                // Summary Stats Row
                item(key = "library_stats_card") {
                    LibrarySummaryStatsCard(
                        stats = stats,
                        clonedProfileCount = profileCount
                    )
                }

                // Search, Category Filter & Sort Toolbar
                item(key = "search_and_filter_controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Cari judul, naskah, lirik, atau suara...") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = "Cari proyek"
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { searchQuery = "" },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("library_search_clear_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Hapus pencarian"
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("library_search_input")
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                items(HistoryFilterCategory.entries) { category ->
                                    val count = remember(allTakes, category) {
                                        TakeHistoryClassifier.countForCategory(allTakes, category)
                                    }
                                    val selected = selectedCategory == category
                                    FilterChip(
                                        selected = selected,
                                        onClick = { selectedCategory = category },
                                        label = {
                                            Text(
                                                text = "${category.label} ($count)",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("library_filter_${category.name}")
                                    )
                                }
                            }

                            Box {
                                AssistChip(
                                    onClick = { sortMenuExpanded = true },
                                    label = {
                                        Text(
                                            text = sortOption.label,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Sort,
                                            contentDescription = "Urutkan riwayat",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("library_sort_button")
                                )

                                DropdownMenu(
                                    expanded = sortMenuExpanded,
                                    onDismissRequest = { sortMenuExpanded = false }
                                ) {
                                    HistorySortOption.entries.forEach { option ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = option.label,
                                                    fontWeight = if (option == sortOption) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            onClick = {
                                                sortOption = option
                                                sortMenuExpanded = false
                                            },
                                            modifier = Modifier.testTag("library_sort_option_${option.name}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                when (val state = takesState) {
                    is DataUiState.Loading -> {
                        item(key = "loading_state") {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp)
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    is DataUiState.Error -> {
                        item(key = "error_state") {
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
                    }

                    is DataUiState.Success -> {
                        if (allTakes.isEmpty()) {
                            item(key = "empty_library") {
                                EmptyLibraryCard(
                                    onCreateVoClick = onOpenInVoStudio,
                                    onCreateSongClick = onOpenInSongStudio
                                )
                            }
                        } else if (filteredTakes.isEmpty()) {
                            item(key = "empty_filter") {
                                EmptyFilterResultCard(
                                    query = searchQuery,
                                    categoryLabel = selectedCategory.label,
                                    onResetClick = {
                                        searchQuery = ""
                                        selectedCategory = HistoryFilterCategory.ALL
                                    }
                                )
                            }
                        } else {
                            items(filteredTakes, key = { it.id }) { take ->
                                val fileName = take.audioFileName.ifBlank { "take_${take.id}.wav" }
                                val isLocallyCached = remember(fileName, playbackState.activeAudioKey, renderingTakeId) {
                                    val local = viewModel.audioEngine.getTakeFile(fileName)
                                    local.exists() && local.length() > 44L
                                }
                                val isActive = playbackState.activeAudioKey == fileName
                                val isPlayingThis = isActive && playbackState.isPlaying
                                val isRenderingThis = renderingTakeId == take.id
                                val isDownloadingThis = downloadingKey == take.id || downloadingKey == fileName
                                val isExpanded = expandedTakeIds.contains(take.id)

                                TakeItemCard(
                                    take = take,
                                    isLocallyCached = isLocallyCached,
                                    isPlaying = isPlayingThis,
                                    isRendering = isRenderingThis,
                                    isDownloading = isDownloadingThis,
                                    isExpanded = isExpanded,
                                    onToggleExpand = {
                                        expandedTakeIds = if (isExpanded) {
                                            expandedTakeIds - take.id
                                        } else {
                                            expandedTakeIds + take.id
                                        }
                                    },
                                    onPlayClick = { viewModel.playOrRenderTake(take) },
                                    onLoadIntoStudioClick = {
                                        viewModel.requestConfirmation(
                                            title = "Muat Proyek ke Studio?",
                                            question = "Muat naskah dan pengaturan '${take.title}' ke studio aktif? Perubahan draf sebelumnya di tab tujuan akan terganti.",
                                            detailChip = take.title,
                                            confirmLabel = "Ya, Muat"
                                        ) {
                                            when (viewModel.loadTakeIntoStudio(take)) {
                                                StudioTargetTab.VOICE_OVER -> onOpenInVoStudio()
                                                StudioTargetTab.SONG -> onOpenInSongStudio()
                                                StudioTargetTab.DUET -> onOpenInDuetStudio()
                                            }
                                        }
                                    },
                                    onDownloadClick = {
                                        viewModel.requestConfirmation(
                                            title = "Unduh Proyek Audio?",
                                            question = "Simpan '${take.title}' ke folder Download perangkat kamu?",
                                            detailChip = take.title,
                                            confirmLabel = "Ya, Unduh"
                                        ) {
                                            viewModel.downloadOrRenderTake(take) { targetFileName, suggestedName ->
                                                pendingSafSourceFile = targetFileName
                                                safDownloadLauncher.launch(suggestedName)
                                            }
                                        }
                                    },
                                    onShareClick = {
                                        val shareIntent = viewModel.buildShareIntent(fileName, take.title)
                                        if (shareIntent != null) {
                                            context.startActivity(
                                                Intent.createChooser(shareIntent, "Bagikan ${take.title}")
                                            )
                                        } else {
                                            viewModel.playOrRenderTake(take)
                                        }
                                    },
                                    onEditProjectClick = {
                                        editingTake = take
                                        editTitleDraft = take.title
                                        editPitchDraft = take.pitch.toFloat().coerceIn(0.70f, 1.40f)
                                        editSpeedDraft = take.speed.toFloat().coerceIn(0.70f, 1.50f)
                                    },
                                    onTrimExportClick = {
                                        val localFile = viewModel.audioEngine.getTakeFile(fileName)
                                        if (localFile.exists() && localFile.length() > 44L) {
                                            viewModel.openTrimAndExportSheet(fileName, take.title, take.id)
                                        } else {
                                            viewModel.playOrRenderTake(take)
                                        }
                                    },
                                    onAutoChordClick = if (TakeHistoryClassifier.isSongTake(take)) {
                                        {
                                            viewModel.requestConfirmation(
                                                title = "Generate Chord Lagu?",
                                                question = "Analisis audio dan lirik '${take.title}' untuk membuat panduan chord gitar & piano?",
                                                detailChip = take.title,
                                                confirmLabel = "Ya, Buat Chord"
                                            ) {
                                                lastChordTake = take
                                                viewModel.generateChordsForLibraryTake(take)
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                    onDeleteClick = { pendingDeleteTake = take }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Enhanced Edit Saved Project Dialog (Title + Pitch + Speed)
    val targetTake = editingTake
    if (targetTake != null) {
        AlertDialog(
            onDismissRequest = { editingTake = null },
            title = { Text("Edit Proyek Tersimpan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = editTitleDraft,
                        onValueChange = { editTitleDraft = it.take(100) },
                        label = { Text("Judul Proyek") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_project_title_input")
                    )

                    Column {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Pitch Putar", style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = String.format(Locale.US, "%.2fx", editPitchDraft),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Slider(
                            value = editPitchDraft,
                            onValueChange = { editPitchDraft = it },
                            valueRange = 0.70f..1.40f,
                            modifier = Modifier.testTag("edit_project_pitch_slider")
                        )
                    }

                    Column {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Kecepatan Putar", style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = String.format(Locale.US, "%.2fx", editSpeedDraft),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Slider(
                            value = editSpeedDraft,
                            onValueChange = { editSpeedDraft = it },
                            valueRange = 0.70f..1.50f,
                            modifier = Modifier.testTag("edit_project_speed_slider")
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateTakeDetails(
                            take = targetTake,
                            newTitle = editTitleDraft,
                            newPitch = editPitchDraft,
                            newSpeed = editSpeedDraft
                        )
                        editingTake = null
                    },
                    enabled = editTitleDraft.trim().isNotEmpty(),
                    modifier = Modifier.testTag("edit_project_save_button")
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

    // Delete Confirmation Dialog
    val takeToDelete = pendingDeleteTake
    if (takeToDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteTake = null },
            title = { Text("Hapus Proyek dari Riwayat?") },
            text = {
                Text(
                    "Proyek \"${takeToDelete.title}\" beserta file audio lokalnya akan dihapus permanen dari akunmu."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteTake(takeToDelete)
                        pendingDeleteTake = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_delete_take_button")
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTake = null }) {
                    Text("Batal")
                }
            }
        )
    }

    if (chordSheetModalVisible) {
        ChordSheetBottomSheet(
            chordState = chordGenState,
            onRegenerateClick = {
                lastChordTake?.let { take ->
                    viewModel.requestConfirmation(
                        title = "Analisis Ulang Chord?",
                        question = "Ekstrak ulang progresi chord untuk '${take.title}'?",
                        detailChip = take.title,
                        confirmLabel = "Ya, Analisis"
                    ) {
                        viewModel.generateChordsForLibraryTake(take)
                    }
                }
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
private fun LibrarySummaryStatsCard(
    stats: LibraryStats,
    clonedProfileCount: Int
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            StatMiniBadge(
                label = "Voice Over",
                value = "${stats.voiceOverCount}",
                icon = Icons.Filled.GraphicEq
            )
            StatMiniBadge(
                label = "Lagu AI",
                value = "${stats.songCount}",
                icon = Icons.Filled.MusicNote
            )
            StatMiniBadge(
                label = "Duet",
                value = "${stats.duetCount}",
                icon = Icons.Filled.Groups
            )
            StatMiniBadge(
                label = "Kloning",
                value = "$clonedProfileCount",
                icon = Icons.Filled.Equalizer
            )
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = TakeHistoryClassifier.formatTotalDurationSummary(stats.totalDurationMs),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Total Audio",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StatMiniBadge(
    label: String,
    value: String,
    icon: ImageVector
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptyLibraryCard(
    onCreateVoClick: () -> Unit,
    onCreateSongClick: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.LibraryMusic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Belum ada proyek atau riwayat generasi",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Voice over dan lagu AI yang kamu buat akan tersimpan otomatis di sini agar mudah diputar ulang, diedit, atau diunduh.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onCreateVoClick,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("empty_library_create_vo_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Buat VO")
                }
                FilledTonalButton(
                    onClick = onCreateSongClick,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("empty_library_create_song_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MusicNote,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Buat Lagu AI")
                }
            }
        }
    }
}

@Composable
private fun EmptyFilterResultCard(
    query: String,
    categoryLabel: String,
    onResetClick: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.SearchOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Tidak ada proyek yang cocok",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (query.isNotBlank()) {
                    "Pencarian \"$query\" pada kategori $categoryLabel tidak ditemukan."
                } else {
                    "Belum ada proyek tersimpan di kategori $categoryLabel."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onResetClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("library_reset_filter_button")
            ) {
                Text("Tampilkan Semua Proyek")
            }
        }
    }
}

@Composable
private fun TakeItemCard(
    take: VoiceoverTake,
    isLocallyCached: Boolean,
    isPlaying: Boolean,
    isRendering: Boolean,
    isDownloading: Boolean,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onPlayClick: () -> Unit,
    onLoadIntoStudioClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onShareClick: () -> Unit,
    onEditProjectClick: () -> Unit,
    onTrimExportClick: () -> Unit,
    onAutoChordClick: (() -> Unit)?,
    onDeleteClick: () -> Unit
) {
    val sourceType = if (take.voiceSourceType == VoiceSourceType.CLONED.name) {
        VoiceSourceType.CLONED
    } else {
        VoiceSourceType.TEMPLATE
    }
    val categoryLabel = remember(take.emotionPreset, take.title) {
        TakeHistoryClassifier.categoryBadgeLabel(take)
    }
    val category = remember(take.emotionPreset, take.title) {
        TakeHistoryClassifier.primaryCategory(take)
    }
    val formattedDate = remember(take.createdAt) {
        formatTakeTimestamp(take.createdAt?.toDate())
    }
    val hasCustomTuning = kotlin.math.abs(take.pitch - 1.0) > 0.015 ||
        kotlin.math.abs(take.speed - 1.0) > 0.015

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

    val (catContainerColor, catContentColor) = when (category) {
        HistoryFilterCategory.SONG -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        HistoryFilterCategory.DUET -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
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
        modifier = Modifier
            .fillMaxWidth()
            .testTag("take_card_${take.id}")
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
                        Surface(
                            color = catContainerColor,
                            contentColor = catContentColor,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = categoryLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        SourceTypeBadge(sourceType = sourceType)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = if (isLocallyCached) {
                                        Icons.Filled.OfflinePin
                                    } else {
                                        Icons.Filled.CloudDone
                                    },
                                    contentDescription = null,
                                    tint = if (isLocallyCached) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = if (isLocallyCached) "Siap" else "Cloud",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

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

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = buildString {
                            append("${take.voiceName} • ${take.emotionPreset} • ${formatTimecode(take.durationMs.toInt())}")
                            if (formattedDate.isNotEmpty()) {
                                append(" • $formattedDate")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (hasCustomTuning) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = String.format(
                                Locale.US,
                                "Tuning: Pitch %.2fx • Tempo %.2fx",
                                take.pitch,
                                take.speed
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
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
                maxLines = if (isExpanded) 12 else 2,
                overflow = TextOverflow.Ellipsis
            )

            if (take.scriptText.length > 90 || take.scriptText.contains('\n')) {
                TextButton(
                    onClick = onToggleExpand,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("take_expand_script_button_${take.id}")
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isExpanded) "Ringkas naskah" else "Lihat naskah lengkap",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                        .weight(1f)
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
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onLoadIntoStudioClick,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("take_load_project_button_${take.id}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Muat ke Studio",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isLocallyCached) "Tersedia offline di perangkat" else "Ketuk putar untuk unduh ulang",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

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
                        onClick = onEditProjectClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("take_rename_button_${take.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit proyek ${take.title}",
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

private fun formatTakeTimestamp(date: Date?): String {
    if (date == null) return ""
    val formatter = SimpleDateFormat("dd MMM, HH:mm", Locale.forLanguageTag("id-ID"))
    return formatter.format(date)
}
