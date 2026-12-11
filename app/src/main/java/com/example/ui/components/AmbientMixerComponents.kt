package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Forest
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VoiceOverOff
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AmbientCategory
import com.example.data.model.AmbientMixSettings
import com.example.data.model.AmbientTrackPreset
import com.example.data.model.StudioCatalog
import kotlin.math.roundToInt

@Composable
fun AmbientMixerStudioPanel(
    mixSettings: AmbientMixSettings,
    tracks: List<AmbientTrackPreset> = StudioCatalog.ambientTracks,
    previewingTrackId: String?,
    activePreviewAudioKey: String?,
    isPlaybackPlaying: Boolean,
    hasActiveVoiceoverTake: Boolean,
    isProcessingMix: Boolean,
    onSelectTrack: (AmbientTrackPreset) -> Unit,
    onPreviewTrack: (AmbientTrackPreset) -> Unit,
    onVolumesChange: (voiceVolume: Float, ambientVolume: Float, autoDucking: Boolean) -> Unit,
    onApplyMixToTake: () -> Unit,
    onResetMix: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf(AmbientCategory.ALL) }

    val filteredTracks = remember(tracks, selectedCategory) {
        if (selectedCategory == AmbientCategory.ALL) {
            tracks
        } else {
            tracks.filter { it.id == "none" || it.category == selectedCategory }
        }
    }

    val selectedTrack = remember(tracks, mixSettings.trackId) {
        tracks.firstOrNull { it.id == mixSettings.trackId } ?: tracks.first()
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (mixSettings.isActive) {
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        tonalElevation = 3.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("ambient_mixer_panel")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiaryContainer)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Latar Ambience & Efek Suara",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Kurasi suara latar dengan kontrol volume terpisah",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (mixSettings.isActive) {
                    TextButton(
                        onClick = onResetMix,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ambient_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = "Reset latar ambience",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset")
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Category filter chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(AmbientCategory.entries, key = { it.name }) { category ->
                    val isSelected = selectedCategory == category
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedCategory = category },
                        label = {
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                        ),
                        modifier = Modifier.testTag("ambient_cat_${category.name}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Curated Ambient & SFX Cards
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(end = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(filteredTracks, key = { it.id }) { track ->
                    val isSelected = track.id == mixSettings.trackId
                    val isSynthesizing = previewingTrackId == track.id
                    val isPreviewPlaying =
                        activePreviewAudioKey == "ambient_preview_${track.id}" && isPlaybackPlaying

                    AmbientTrackCard(
                        track = track,
                        isSelected = isSelected,
                        isSynthesizing = isSynthesizing,
                        isPreviewPlaying = isPreviewPlaying,
                        onSelect = { onSelectTrack(track) },
                        onPreview = { onPreviewTrack(track) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Active Ambient Status + Independent Volume Mixing Controls
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Mixer Volume Independen",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = CircleShape,
                            color = if (mixSettings.trackId != "none") {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            }
                        ) {
                            Text(
                                text = selectedTrack.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (mixSettings.trackId != "none") {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Voice Volume Slider (0% - 150%)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.RecordVoiceOver,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Volume Suara (VO)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "${(mixSettings.voiceVolume * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = mixSettings.voiceVolume,
                        onValueChange = { nextVoice ->
                            onVolumesChange(
                                nextVoice,
                                mixSettings.ambientVolume,
                                mixSettings.autoDucking
                            )
                        },
                        valueRange = 0f..1.5f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("ambient_voice_volume_slider")
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Ambient / SFX Volume Slider (0% - 100%)
                    val hasAmbientTrack = mixSettings.trackId != "none"
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null,
                                tint = if (hasAmbientTrack) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Volume Latar / SFX",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (hasAmbientTrack) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        Text(
                            text = if (hasAmbientTrack) {
                                "${(mixSettings.ambientVolume * 100f).roundToInt()}%"
                            } else {
                                "Nonaktif"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasAmbientTrack) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = mixSettings.ambientVolume,
                        onValueChange = { nextBg ->
                            onVolumesChange(
                                mixSettings.voiceVolume,
                                nextBg,
                                mixSettings.autoDucking
                            )
                        },
                        enabled = hasAmbientTrack,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.tertiary,
                            activeTrackColor = MaterialTheme.colorScheme.tertiary
                        ),
                        modifier = Modifier.testTag("ambient_bg_volume_slider")
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Smart Auto-Ducking Toggle
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Auto-Ducking Vokal",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Kecilkan suara latar otomatis saat vokal berbicara",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = mixSettings.autoDucking,
                            onCheckedChange = { enabled ->
                                onVolumesChange(
                                    mixSettings.voiceVolume,
                                    mixSettings.ambientVolume,
                                    enabled
                                )
                            },
                            enabled = hasAmbientTrack,
                            modifier = Modifier.testTag("ambient_ducking_switch")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (hasActiveVoiceoverTake) {
                Button(
                    onClick = onApplyMixToTake,
                    enabled = !isProcessingMix,
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("ambient_apply_mix_button")
                ) {
                    if (isProcessingMix) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Mencampur Audio Studio...",
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Terapkan Mix ke Voice Over",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (mixSettings.trackId != "none") {
                                "Latar '${selectedTrack.title}' akan langsung dicampur saat Generate Voice Over."
                            } else {
                                "Pilih latar ambience atau atur volume vokal sebelum atau sesudah Generate."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AmbientTrackCard(
    track: AmbientTrackPreset,
    isSelected: Boolean,
    isSynthesizing: Boolean,
    isPreviewPlaying: Boolean,
    onSelect: () -> Unit,
    onPreview: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.tertiary
    val borderColor = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant
    val container = if (isSelected) {
        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.42f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = container,
        border = BorderStroke(if (isSelected) 1.75.dp else 1.dp, borderColor),
        tonalElevation = if (isSelected) 4.dp else 1.dp,
        modifier = Modifier
            .width(204.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onSelect)
            .testTag("ambient_track_${track.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) accent else MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                    ) {
                        Icon(
                            imageVector = iconForAmbientTrack(track.id),
                            contentDescription = null,
                            tint = if (isSelected) {
                                MaterialTheme.colorScheme.onTertiary
                            } else {
                                accent
                            },
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                    ) {
                        Text(
                            text = track.badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                if (track.id != "none") {
                    IconButton(
                        onClick = onPreview,
                        enabled = !isSynthesizing,
                        modifier = Modifier
                            .size(40.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("ambient_preview_${track.id}")
                    ) {
                        when {
                            isSynthesizing -> CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = accent,
                                modifier = Modifier.size(16.dp)
                            )
                            isPreviewPlaying -> Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = "Hentikan preview ${track.title}",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            else -> Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Putar preview ${track.title}",
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = track.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = track.durationHintLabel,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun iconForAmbientTrack(trackId: String): ImageVector = when (trackId) {
    "none" -> Icons.Filled.VoiceOverOff
    "rain_window" -> Icons.Filled.WaterDrop
    "office_chatter" -> Icons.Filled.WorkOutline
    "night_forest" -> Icons.Filled.Forest
    "ocean_waves" -> Icons.Filled.Waves
    "cozy_fireplace" -> Icons.Filled.LocalFireDepartment
    "cinematic_drone" -> Icons.Filled.Movie
    "suspense_pulse" -> Icons.Filled.Bolt
    "uplifting_pad" -> Icons.Filled.AutoAwesome
    "sfx_whoosh" -> Icons.Filled.GraphicEq
    "sfx_chime" -> Icons.Filled.NotificationsActive
    "sfx_lofi_crackle" -> Icons.Filled.Album
    "sfx_clock_tick" -> Icons.Filled.AccessTime
    else -> Icons.Filled.GraphicEq
}
