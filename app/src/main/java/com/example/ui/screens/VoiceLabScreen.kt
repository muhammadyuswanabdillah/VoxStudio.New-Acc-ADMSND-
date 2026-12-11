package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.VoiceProfile
import com.example.data.model.VoiceSourceType
import com.example.ui.components.AsyncDrawableImage
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.LiveMicLevelMeter
import com.example.ui.components.LivePulseDot
import com.example.ui.components.SourceTypeBadge
import com.example.ui.components.StudioAtmosphericBackground
import com.example.ui.components.formatTimecode
import com.example.ui.viewmodel.CloneAnalysisState
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.StudioViewModel
import java.util.Locale

@Composable
fun VoiceLabScreen(
    viewModel: StudioViewModel,
    onUseClonedVoiceInStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uploadedSample by viewModel.uploadedSample.collectAsStateWithLifecycle()
    val analysisState by viewModel.cloneAnalysisState.collectAsStateWithLifecycle()
    val cloneNameDraft by viewModel.cloneNameDraft.collectAsStateWithLifecycle()
    val clonePitchDraft by viewModel.clonePitchDraft.collectAsStateWithLifecycle()
    val cloneSpeedDraft by viewModel.cloneSpeedDraft.collectAsStateWithLifecycle()
    val isSavingClone by viewModel.isSavingClone.collectAsStateWithLifecycle()
    val isRecordingRaw by viewModel.isRecordingSample.collectAsStateWithLifecycle()
    val activeRecordingOwner by viewModel.activeRecordingOwner.collectAsStateWithLifecycle()
    val isRecording = isRecordingRaw && (activeRecordingOwner == "voice_lab" || activeRecordingOwner == null)
    val recordingLevel by viewModel.recordingLevel.collectAsStateWithLifecycle()
    val recordingElapsedMs by viewModel.recordingElapsedMs.collectAsStateWithLifecycle()
    val profilesState by viewModel.voiceProfilesState.collectAsStateWithLifecycle()
    val isEnhancingSample by viewModel.isEnhancingSample.collectAsStateWithLifecycle()
    val enhancedSampleNotice by viewModel.enhancedSampleNotice.collectAsStateWithLifecycle()

    var permissionNotice by remember { mutableStateOf<String?>(null) }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.handlePickedAudioUri(uri)
        }
    }

    val recordPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionNotice = null
            viewModel.startMicSampleRecording()
        } else {
            permissionNotice = "Izin mikrofon ditolak. Kamu masih bisa mengunggah file audio (.mp3, .wav, .m4a)."
        }
    }

    val isAnalyzing = analysisState is CloneAnalysisState.Analyzing
    val orbPulse = if (isRecording || isAnalyzing) {
        val orbTransition = rememberInfiniteTransition(label = "cloneOrb")
        val animated by orbTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(850, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "cloneOrbPulse"
        )
        animated
    } else {
        1f
    }

    StudioAtmosphericBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Hero Vocal Resonance Card
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    width = 1.25.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.75f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                        )
                    )
                ),
                tonalElevation = 4.dp,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(86.dp)
                            .graphicsLayer {
                                scaleX = orbPulse
                                scaleY = orbPulse
                            }
                            .clip(CircleShape)
                            .border(
                                width = 2.dp,
                                brush = Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.secondary,
                                        MaterialTheme.colorScheme.primary
                                    )
                                ),
                                shape = CircleShape
                            )
                            .padding(3.dp)
                    ) {
                        AsyncDrawableImage(
                            resId = R.drawable.img_clone_orb,
                            contentDescription = "Ilustrasi kloning DNA vokal",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                LivePulseDot(
                                    color = MaterialTheme.colorScheme.secondary,
                                    isActive = isRecording || isAnalyzing
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "LAB KLONING DNA VOKAL",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Kloning Karakter Suara",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Unggah rekaman atau rekam 5–25 detik untuk menangkap timbre, intonasi, dan ritme bicara.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Step 1: Source Input Console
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
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "01",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = "Sumber Sampel Suara",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                            enabled = !isRecording,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("upload_audio_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.UploadFile,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Upload Audio", maxLines = 1)
                        }

                        Button(
                            onClick = {
                                if (isRecording) {
                                    viewModel.stopMicSampleRecording()
                                } else {
                                    val hasPermission = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasPermission) {
                                        permissionNotice = null
                                        viewModel.startMicSampleRecording()
                                    } else {
                                        recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRecording) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                                contentColor = if (isRecording) {
                                    MaterialTheme.colorScheme.onError
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("record_sample_button")
                        ) {
                            Icon(
                                imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isRecording) "Stop Rekam" else "Rekam Suara", maxLines = 1)
                        }
                    }

                    if (isRecording) {
                        Spacer(modifier = Modifier.height(14.dp))
                        LiveMicLevelMeter(level = recordingLevel, isRecording = true)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Merekam suara jernih...",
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

                    if (permissionNotice != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = permissionNotice.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    val currentSample = uploadedSample
                    if (currentSample != null && !isRecording) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = currentSample.fileName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${(currentSample.bytes.size / 1024)} KB • ${currentSample.mimeType}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedButton(
                            onClick = {
                                viewModel.requestConfirmation(
                                    title = "Jernihkan & Hapus Noise?",
                                    question = "Proses sampel '${currentSample.fileName}' untuk mengurangi noise latar sebelum kloning?",
                                    detailChip = currentSample.fileName,
                                    confirmLabel = "Ya, Jernihkan"
                                ) {
                                    viewModel.enhanceVoiceLabSample(context)
                                }
                            },
                            enabled = !isEnhancingSample && !isAnalyzing,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("enhance_sample_button")
                        ) {
                            if (isEnhancingSample) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Membersihkan Noise...", fontWeight = FontWeight.SemiBold)
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.AutoFixHigh,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Jernihkan & Hapus Noise", fontWeight = FontWeight.SemiBold)
                            }
                        }

                        if (!enhancedSampleNotice.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = enhancedSampleNotice.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        GradientPrimaryButton(
                            onClick = {
                                viewModel.requestConfirmation(
                                    title = "Analisis & Kloning Suara?",
                                    question = "Petakan DNA vokal, intonasi, dan karakter suara dari '${currentSample.fileName}' menggunakan AI?",
                                    detailChip = currentSample.fileName,
                                    confirmLabel = "Ya, Analisis"
                                ) {
                                    viewModel.analyzeUploadedSample()
                                }
                            },
                            enabled = !isAnalyzing,
                            accentPair = Pair(
                                MaterialTheme.colorScheme.secondary,
                                MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("analyze_voice_button")
                        ) {
                            val tint = MaterialTheme.colorScheme.onPrimary
                            if (isAnalyzing) {
                                CircularProgressIndicator(
                                    color = tint,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Menganalisis DNA Vokal dengan AI...",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tint
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Analisis & Kloning Suara",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tint,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (analysisState is CloneAnalysisState.Error) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = (analysisState as CloneAnalysisState.Error).message,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            // Step 2: Analysis Result Blueprint Card
            if (analysisState is CloneAnalysisState.Ready) {
                val analysis = (analysisState as CloneAnalysisState.Ready).analysis
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.secondary,
                                MaterialTheme.colorScheme.primary
                            )
                        )
                    ),
                    tonalElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "02",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = "Blueprint Kloning Terdeteksi",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = cloneNameDraft,
                            onValueChange = { viewModel.updateCloneNameDraft(it) },
                            label = { Text("Nama Profil Suara Kloning") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("clone_name_input")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Karakter Vokal: ${analysis.vocalCharacter}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Aksen & Ritme: ${analysis.accentStyle} • Model Resonansi: ${analysis.baseVoiceId}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Kalibrasi Pitch", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = String.format(Locale.US, "%.2fx", clonePitchDraft),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Slider(
                            value = clonePitchDraft,
                            onValueChange = { viewModel.updateClonePitchDraft(it) },
                            valueRange = 0.75f..1.35f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.secondary,
                                activeTrackColor = MaterialTheme.colorScheme.secondary
                            )
                        )

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Kalibrasi Speed", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = String.format(Locale.US, "%.2fx", cloneSpeedDraft),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Slider(
                            value = cloneSpeedDraft,
                            onValueChange = { viewModel.updateCloneSpeedDraft(it) },
                            valueRange = 0.75f..1.40f
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        val canSaveClone = !isSavingClone && cloneNameDraft.isNotBlank()
                        GradientPrimaryButton(
                            onClick = {
                                val profileLabel = cloneNameDraft.trim().ifEmpty { analysis.suggestedName }
                                viewModel.requestConfirmation(
                                    title = "Simpan Profil Suara Kloning?",
                                    question = "Simpan '$profileLabel' ke akun kamu dan langsung aktifkan di Studio Voice Over?",
                                    detailChip = profileLabel,
                                    confirmLabel = "Ya, Simpan"
                                ) {
                                    viewModel.saveClonedVoiceProfile(onUseClonedVoiceInStudio)
                                }
                            },
                            enabled = canSaveClone,
                            modifier = Modifier.testTag("save_clone_button")
                        ) {
                            val tint = MaterialTheme.colorScheme.onPrimary
                            if (isSavingClone) {
                                CircularProgressIndicator(
                                    color = tint,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Text(
                                    text = "Simpan & Pakai di Studio",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tint,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Saved Cloned Voices List
            Text(
                text = "Profil Suara Kloning Tersimpan",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(8.dp))

            when (val state = profilesState) {
                is DataUiState.Loading -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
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
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                is DataUiState.Success -> {
                    if (state.data.isEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Belum ada suara kloning tersimpan. Unggah atau rekam sampel suara di atas untuk membuat suara kloning pertamamu.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            state.data.forEach { profile ->
                                SavedCloneCard(
                                    profile = profile,
                                    onUseClick = {
                                        viewModel.selectClonedVoice(profile)
                                        onUseClonedVoiceInStudio()
                                    },
                                    onDeleteClick = {
                                        viewModel.requestConfirmation(
                                            title = "Hapus Profil Suara Kloning?",
                                            question = "Profil kloning '${profile.name}' akan dihapus permanen dari akun kamu. Lanjutkan?",
                                            detailChip = profile.name,
                                            confirmLabel = "Ya, Hapus",
                                            isDestructive = true
                                        ) {
                                            viewModel.deleteVoiceProfile(profile.id)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SavedCloneCard(
    profile: VoiceProfile,
    onUseClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    SourceTypeBadge(sourceType = VoiceSourceType.CLONED)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = profile.vocalCharacter,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = String.format(
                        Locale.US,
                        "Base: %s • Pitch %.2fx • Speed %.2fx",
                        profile.baseVoiceId,
                        profile.pitch,
                        profile.speed
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = onUseClick,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Pakai")
            }
            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Hapus profil ${profile.name}",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
