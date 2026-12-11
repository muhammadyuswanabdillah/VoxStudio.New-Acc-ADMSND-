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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Tune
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.StudioCatalog
import com.example.data.model.VoiceProfile
import com.example.data.model.VoiceSourceType
import com.example.ui.components.AmbientMixerStudioPanel
import com.example.ui.components.AsyncDrawableImage
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.LivePulseDot
import com.example.ui.components.MasterPlayerCard
import com.example.ui.components.SourceTypeBadge
import com.example.ui.components.StudioAtmosphericBackground
import com.example.ui.components.VoiceEffectStudioPanel
import com.example.ui.components.formatTimecode
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.SelectedVoice
import com.example.ui.viewmodel.StudioViewModel
import com.example.ui.viewmodel.VoiceoverGenState
import java.util.Locale

@Composable
fun StudioHomeScreen(
    viewModel: StudioViewModel,
    onNavigateToVoiceLab: () -> Unit,
    onOpenThemePicker: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val profilesState by viewModel.voiceProfilesState.collectAsStateWithLifecycle()
    val selectedVoice by viewModel.selectedVoice.collectAsStateWithLifecycle()
    val selectedEmotion by viewModel.selectedEmotion.collectAsStateWithLifecycle()
    val takeTitle by viewModel.takeTitle.collectAsStateWithLifecycle()
    val scriptText by viewModel.scriptText.collectAsStateWithLifecycle()
    val pitch by viewModel.pitch.collectAsStateWithLifecycle()
    val speed by viewModel.speed.collectAsStateWithLifecycle()
    val isPolishing by viewModel.isPolishingScript.collectAsStateWithLifecycle()
    val generationState by viewModel.generationState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val previewingVoiceId by viewModel.previewingVoiceId.collectAsStateWithLifecycle()
    val downloadingKey by viewModel.downloadingKey.collectAsStateWithLifecycle()
    val voiceEffectSettings by viewModel.voiceEffectSettings.collectAsStateWithLifecycle()
    val ambientMixSettings by viewModel.ambientMixSettings.collectAsStateWithLifecycle()
    val previewingAmbientId by viewModel.previewingAmbientId.collectAsStateWithLifecycle()
    val isProcessingEffects by viewModel.isProcessingEffects.collectAsStateWithLifecycle()
    val selectedDubbingLang by viewModel.selectedDubbingLanguage.collectAsStateWithLifecycle()
    val isDubbingTranslating by viewModel.isDubbingTranslating.collectAsStateWithLifecycle()

    val dubAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.dubAudioFromUri(uri)
        }
    }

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
            title = "Unduh Audio WAV?",
            question = "Simpan '$title' ke folder Download perangkat kamu?",
            detailChip = "WAV Studio 24kHz",
            confirmLabel = "Ya, Unduh"
        ) {
            viewModel.downloadAudioFile(fileName, title) { suggestedName ->
                pendingSafSourceFile = fileName
                safDownloadLauncher.launch(suggestedName)
            }
        }
    }

    val clonedProfiles = (profilesState as? DataUiState.Success<List<VoiceProfile>>)?.data.orEmpty()

    StudioAtmosphericBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Eye-Catching Hero Studio Banner
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    width = 1.25.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                        )
                    )
                ),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(156.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncDrawableImage(
                        resId = R.drawable.img_studio_banner,
                        contentDescription = "Studio Voice Over VoxStudio",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.42f)
                                    )
                                )
                            )
                    )
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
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
                                        isActive = generationState is VoiceoverGenState.Generating
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "LIVE AI STUDIO  •  WAV HD 24KHZ",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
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
                                    .testTag("open_theme_picker_button")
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

                        Column {
                            Text(
                                text = "Studio Voice Over",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Pilih suara kloning atau template, render audio, lalu unduh WAV.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Active Voice Header + Clone Shortcut
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Pilih Karakter Suara",
                    style = MaterialTheme.typography.titleMedium
                )
                FilledTonalButton(
                    onClick = onNavigateToVoiceLab,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("shortcut_clone_voice_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddCircleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Kloning Suara", style = MaterialTheme.typography.labelMedium)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Cloned Voices Row (if user has created clones)
            if (clonedProfiles.isNotEmpty()) {
                Text(
                    text = "SUARA KLONING SAYA",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(clonedProfiles, key = { it.id }) { profile ->
                        val isSelected = selectedVoice is SelectedVoice.Cloned &&
                            (selectedVoice as SelectedVoice.Cloned).profile.id == profile.id
                        VoiceChoiceCard(
                            name = profile.name,
                            roleOrAccent = profile.accentStyle.ifBlank { "Kloning Audio" },
                            description = profile.vocalCharacter,
                            sourceType = VoiceSourceType.CLONED,
                            isSelected = isSelected,
                            isPreviewing = false,
                            onSelect = { viewModel.selectClonedVoice(profile) },
                            onPreview = null,
                            modifier = Modifier.testTag("cloned_voice_card_${profile.id}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Template Voices Row
            Text(
                text = "SUARA TEMPLATE STUDIO",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(StudioCatalog.templateVoices, key = { it.baseVoiceId }) { template ->
                    val isSelected = selectedVoice is SelectedVoice.Template &&
                        (selectedVoice as SelectedVoice.Template).template.baseVoiceId == template.baseVoiceId
                    VoiceChoiceCard(
                        name = template.displayName,
                        roleOrAccent = template.roleTag,
                        description = template.vocalCharacter,
                        sourceType = VoiceSourceType.TEMPLATE,
                        isSelected = isSelected,
                        isPreviewing = previewingVoiceId == template.baseVoiceId,
                        onSelect = { viewModel.selectTemplateVoice(template) },
                        onPreview = { viewModel.previewTemplateVoice(template) },
                        modifier = Modifier.testTag("template_voice_card_${template.baseVoiceId}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Active Voice Summary Strip
            val activeAccent = if (selectedVoice.sourceType == VoiceSourceType.CLONED) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.primary
            }
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, activeAccent.copy(alpha = 0.45f)),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(14.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(activeAccent.copy(alpha = 0.16f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RecordVoiceOver,
                            contentDescription = null,
                            tint = activeAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = selectedVoice.displayName,
                                style = MaterialTheme.typography.titleSmall
                            )
                            SourceTypeBadge(sourceType = selectedVoice.sourceType)
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = selectedVoice.vocalCharacter,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Script Console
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
                        Text(
                            text = "Naskah Voice Over",
                            style = MaterialTheme.typography.titleMedium
                        )
                        FilledTonalButton(
                            onClick = {
                                if (scriptText.isBlank()) {
                                    viewModel.polishScriptWithAi()
                                } else {
                                    viewModel.requestConfirmation(
                                        title = "Sempurnakan Naskah dengan AI?",
                                        question = "Ubah dan rapikan naskah saat ini agar lebih natural dengan gaya '${selectedEmotion.label}'?",
                                        detailChip = "Gaya: ${selectedEmotion.label}",
                                        confirmLabel = "Ya, Sempurnakan"
                                    ) {
                                        viewModel.polishScriptWithAi()
                                    }
                                }
                            },
                            enabled = !isPolishing,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("polish_script_button")
                        ) {
                            if (isPolishing) {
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
                                text = if (isPolishing) "Menulis..." else "Sempurnakan AI",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = takeTitle,
                        onValueChange = { viewModel.updateTitle(it) },
                        label = { Text("Judul Proyek / Take") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vo_title_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = scriptText,
                        onValueChange = { viewModel.updateScript(it) },
                        label = { Text("Teks atau Topik Naskah") },
                        placeholder = { Text("Tulis naskah voice over di sini...") },
                        minLines = 4,
                        maxLines = 8,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vo_script_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Tip: Tulis topik singkat lalu ketuk 'Sempurnakan AI'",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${scriptText.length}/3000",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Dubbing & Terjemahan AI Otomatis Panel
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Translate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Dubbing & Terjemahan AI",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Adaptasi naskah atau file audio ke bahasa target",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(StudioCatalog.dubbingLanguages, key = { it.code }) { lang ->
                            val selected = lang.code == selectedDubbingLang.code
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.selectDubbingLanguage(lang) },
                                label = { Text("${lang.label} (${lang.nativeLabel})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    selectedBorderColor = MaterialTheme.colorScheme.secondary
                                ),
                                modifier = Modifier.testTag("dub_lang_${lang.code}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilledTonalButton(
                            onClick = {
                                viewModel.requestConfirmation(
                                    title = "Terjemahkan & Adaptasi Dubbing?",
                                    question = "Terjemahkan naskah saat ini ke bahasa ${selectedDubbingLang.label} untuk dubbing?",
                                    detailChip = "${selectedDubbingLang.label} (${selectedDubbingLang.nativeLabel})",
                                    confirmLabel = "Ya, Terjemahkan"
                                ) {
                                    viewModel.translateScriptForDubbing()
                                }
                            },
                            enabled = !isDubbingTranslating && scriptText.isNotBlank(),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("dub_translate_button")
                        ) {
                            if (isDubbingTranslating) {
                                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Menerjemahkan...", maxLines = 1)
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Translate,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Terjemahkan", maxLines = 1)
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                viewModel.requestConfirmation(
                                    title = "Dubbing dari File Audio?",
                                    question = "Pilih file audio untuk ditranskrip dan diterjemahkan otomatis ke bahasa ${selectedDubbingLang.label}?",
                                    detailChip = selectedDubbingLang.label,
                                    confirmLabel = "Pilih File"
                                ) {
                                    dubAudioLauncher.launch(arrayOf("audio/*"))
                                }
                            },
                            enabled = !isDubbingTranslating,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("dub_audio_file_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.UploadFile,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Dubbing Audio", maxLines = 1)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Emotion & Mastering Controls
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Gaya & Kontrol Mastering",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(StudioCatalog.emotionPresets, key = { it.id }) { preset ->
                            val selected = preset.id == selectedEmotion.id
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.selectEmotion(preset) },
                                label = { Text(preset.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    selectedBorderColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("emotion_chip_${preset.id}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Nada / Pitch", style = MaterialTheme.typography.bodyMedium)
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.2fx", pitch),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Slider(
                        value = pitch,
                        onValueChange = { viewModel.updatePitch(it) },
                        valueRange = 0.75f..1.35f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("pitch_slider")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Kecepatan / Speed", style = MaterialTheme.typography.bodyMedium)
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.2fx", speed),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Slider(
                        value = speed,
                        onValueChange = { viewModel.updateSpeed(it) },
                        valueRange = 0.75f..1.40f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.secondary,
                            activeTrackColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier.testTag("speed_slider")
                    )
                }
            }

            if (generationState is VoiceoverGenState.Error) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = (generationState as VoiceoverGenState.Error).message,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val activeEffectTarget = playbackState.activeAudioKey
                ?.takeUnless { it.startsWith("ambient_preview_") || it.startsWith("preview_") }
                ?: (generationState as? VoiceoverGenState.Ready)?.localFileName

            AmbientMixerStudioPanel(
                mixSettings = ambientMixSettings,
                previewingTrackId = previewingAmbientId,
                activePreviewAudioKey = playbackState.activeAudioKey,
                isPlaybackPlaying = playbackState.isPlaying,
                hasActiveVoiceoverTake = activeEffectTarget != null,
                isProcessingMix = isProcessingEffects,
                onSelectTrack = { track ->
                    viewModel.selectAmbientTrack(track)
                },
                onPreviewTrack = { track ->
                    viewModel.previewAmbientTrack(track)
                },
                onVolumesChange = { voiceVol, bgVol, ducking ->
                    viewModel.updateAmbientMixVolumes(
                        voiceVolume = voiceVol,
                        ambientVolume = bgVol,
                        autoDucking = ducking
                    )
                },
                onApplyMixToTake = {
                    val activeKey = activeEffectTarget ?: return@AmbientMixerStudioPanel
                    viewModel.applyAmbientMixToTake(
                        targetAudioKey = activeKey,
                        autoPlay = true
                    )
                },
                onResetMix = {
                    viewModel.resetAmbientMix(targetAudioKey = activeEffectTarget)
                }
            )

            Spacer(modifier = Modifier.height(18.dp))

            val isGenerating = generationState is VoiceoverGenState.Generating
            val canGenerate = !isGenerating && scriptText.isNotBlank()
            GradientPrimaryButton(
                onClick = {
                    val previewTitle = takeTitle.trim().ifEmpty { "Voiceover ${selectedVoice.displayName}" }
                    viewModel.requestConfirmation(
                        title = "Generate Voice Over?",
                        question = "Render audio '$previewTitle' menggunakan suara ${selectedVoice.displayName} (${selectedEmotion.label})?",
                        detailChip = "${selectedVoice.displayName} • ${selectedEmotion.label}",
                        confirmLabel = "Ya, Generate"
                    ) {
                        viewModel.generateVoiceover()
                    }
                },
                enabled = canGenerate,
                modifier = Modifier.testTag("generate_vo_button")
            ) {
                val contentTint = if (canGenerate) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                if (isGenerating) {
                    CircularProgressIndicator(
                        color = contentTint,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Merender Suara Studio...",
                        style = MaterialTheme.typography.labelLarge,
                        color = contentTint,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = contentTint,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Generate Voice Over",
                        style = MaterialTheme.typography.labelLarge,
                        color = contentTint,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Dedicated Ready-to-Download Result Card right after generation
            AnimatedVisibility(
                visible = generationState is VoiceoverGenState.Ready,
                enter = fadeIn() + slideInVertically { it / 4 }
            ) {
                val readyState = generationState as? VoiceoverGenState.Ready
                if (readyState != null) {
                    val isDownloadingLatest = downloadingKey == readyState.localFileName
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
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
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
                                                text = "Hasil Voice Over Siap!",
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
                                                readyState.take.title
                                            )
                                        },
                                        enabled = !isDownloadingLatest,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.secondary,
                                            contentColor = MaterialTheme.colorScheme.onSecondary
                                        ),
                                        shape = MaterialTheme.shapes.medium,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .minimumInteractiveComponentSize()
                                            .testTag("latest_download_button")
                                    ) {
                                        if (isDownloadingLatest) {
                                            CircularProgressIndicator(
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onSecondary,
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
                                            text = if (isDownloadingLatest) "Menyimpan..." else "Download WAV",
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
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
                                            .testTag("latest_trim_export_button")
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
                                                    Intent.createChooser(shareIntent, "Bagikan Audio Voice Over")
                                                )
                                            }
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .minimumInteractiveComponentSize()
                                            .testTag("latest_share_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Share,
                                            contentDescription = "Bagikan Voice Over",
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
                            context.startActivity(Intent.createChooser(shareIntent, "Bagikan Audio Voice Over"))
                        }
                    },
                    onTrimExportClick = {
                        viewModel.openTrimAndExportSheet(activeKey, playbackState.title)
                    }
                )
            }

            if (activeEffectTarget != null) {
                Spacer(modifier = Modifier.height(16.dp))
                val activeClonedName = (selectedVoice as? SelectedVoice.Cloned)?.profile?.name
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
                                viewModel.applyCloningTuningToActiveProfile(preferSongVoice = false)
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
private fun VoiceChoiceCard(
    name: String,
    roleOrAccent: String,
    description: String,
    sourceType: VoiceSourceType,
    isSelected: Boolean,
    isPreviewing: Boolean,
    onSelect: () -> Unit,
    onPreview: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val isClone = sourceType == VoiceSourceType.CLONED
    val accentColor = if (isClone) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.primary
    }
    val borderBrush = if (isSelected) {
        Brush.linearGradient(
            listOf(
                accentColor,
                MaterialTheme.colorScheme.tertiary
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
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(if (isSelected) 1.75.dp else 1.dp, borderBrush),
        tonalElevation = if (isSelected) 6.dp else 1.dp,
        shadowElevation = if (isSelected) 4.dp else 0.dp,
        modifier = modifier
            .width(220.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onSelect)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        accentColor,
                                        accentColor.copy(alpha = 0.55f)
                                    )
                                )
                            )
                    ) {
                        Text(
                            text = name.firstOrNull()?.uppercase() ?: "V",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isClone) {
                                MaterialTheme.colorScheme.onSecondary
                            } else {
                                MaterialTheme.colorScheme.onPrimary
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                    SourceTypeBadge(sourceType = sourceType)
                }

                if (onPreview != null) {
                    IconButton(
                        onClick = onPreview,
                        enabled = !isPreviewing,
                        modifier = Modifier
                            .size(40.dp)
                            .minimumInteractiveComponentSize()
                    ) {
                        if (isPreviewing) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                                contentDescription = "Audisi suara $name",
                                tint = accentColor,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = roleOrAccent,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
