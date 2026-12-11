package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Forward5
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay5
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.SurroundSound
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.audio.PlaybackState
import com.example.data.model.ExportAudioFormat
import com.example.data.model.StudioCatalog
import com.example.data.model.VoiceEffectPreset
import com.example.data.model.VoiceEffectSettings
import com.example.data.model.VoiceSourceType
import com.example.ui.theme.StudioThemeOption
import com.example.ui.viewmodel.ActionConfirmationRequest
import com.example.ui.viewmodel.ProcessNotificationState
import com.example.ui.viewmodel.ProcessPhase
import com.example.ui.viewmodel.TrimExportTarget
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

fun formatTimecode(ms: Int): String {
    val totalSeconds = (ms.coerceAtLeast(0)) / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

@Composable
fun AsyncDrawableImage(
    @DrawableRes resId: Int,
    contentDescription: String?,
    contentScale: ContentScale = ContentScale.Crop,
    modifier: Modifier = Modifier
) {
    if (LocalInspectionMode.current) {
        Image(
            painter = painterResource(id = resId),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
        return
    }
    val context = LocalContext.current.applicationContext
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = resId) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeResource(context.resources, resId, opts)?.asImageBitmap()
            }.getOrNull()
        }
    }
    val loaded = bitmap
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        Box(modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainer))
    }
}

@Composable
fun StudioAtmosphericBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val primaryGlow = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    val secondaryGlow = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)
    val tertiaryGlow = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.08f)

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .drawWithCache {
                val c1 = Offset(size.width * 0.12f, size.height * 0.08f)
                val r1 = (size.maxDimension * 0.55f).coerceAtLeast(1f)
                val b1 = Brush.radialGradient(
                    colors = listOf(primaryGlow, Color.Transparent),
                    center = c1,
                    radius = r1
                )
                val c2 = Offset(size.width * 0.90f, size.height * 0.24f)
                val r2 = (size.maxDimension * 0.50f).coerceAtLeast(1f)
                val b2 = Brush.radialGradient(
                    colors = listOf(secondaryGlow, Color.Transparent),
                    center = c2,
                    radius = r2
                )
                val c3 = Offset(size.width * 0.50f, size.height * 0.92f)
                val r3 = (size.maxDimension * 0.45f).coerceAtLeast(1f)
                val b3 = Brush.radialGradient(
                    colors = listOf(tertiaryGlow, Color.Transparent),
                    center = c3,
                    radius = r3
                )
                onDrawBehind {
                    drawCircle(brush = b1, center = c1, radius = r1)
                    drawCircle(brush = b2, center = c2, radius = r2)
                    drawCircle(brush = b3, center = c3, radius = r3)
                }
            },
        content = content
    )
}

@Composable
fun LivePulseDot(
    color: Color,
    isActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (isActive) {
        val infiniteTransition = rememberInfiniteTransition(label = "pulseDot")
        val pulse by infiniteTransition.animateFloat(
            initialValue = 0.72f,
            targetValue = 1.18f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulseDotScale"
        )
        Box(
            modifier = modifier
                .size(8.dp)
                .graphicsLayer {
                    scaleX = pulse
                    scaleY = pulse
                }
                .clip(CircleShape)
                .background(color)
        )
    } else {
        Box(
            modifier = modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
fun GradientPrimaryButton(
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    accentPair: Pair<Color, Color> = Pair(
        MaterialTheme.colorScheme.primary,
        lerp(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary, 0.42f)
    ),
    content: @Composable RowScope.() -> Unit
) {
    val shape = MaterialTheme.shapes.large
    val disabledBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val brush = if (enabled) {
        Brush.horizontalGradient(listOf(accentPair.first, accentPair.second))
    } else {
        Brush.horizontalGradient(listOf(disabledBg, disabledBg))
    }
    val borderColor = if (enabled) {
        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = if (enabled) 4.dp else 0.dp,
        shadowElevation = if (enabled) 2.dp else 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(brush)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            content = content
        )
    }
}

@Composable
fun SourceTypeBadge(
    sourceType: VoiceSourceType,
    modifier: Modifier = Modifier
) {
    val isClone = sourceType == VoiceSourceType.CLONED
    val containerColor = if (isClone) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val contentColor = if (isClone) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    val borderColor = if (isClone) {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    }
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        ) {
            Icon(
                imageVector = if (isClone) Icons.Outlined.AutoAwesome else Icons.Outlined.RecordVoiceOver,
                contentDescription = null,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = if (isClone) "CLONE" else "TEMPLATE",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun StudioWaveformVisualizer(
    bars: List<Float>,
    progressFraction: Float,
    isPlaying: Boolean,
    accentColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    activeRangeStart: Float = 0f,
    durationMs: Int = 0,
    liveLevel: Float = 0f,
    interactive: Boolean = false,
    onScrubSeek: ((Float) -> Unit)? = null,
    onScrubStateChanged: ((Boolean, Float) -> Unit)? = null
) {
    val secondaryAccent = MaterialTheme.colorScheme.primary
    val playheadHighlight = MaterialTheme.colorScheme.tertiary
    val surfaceBackdrop = MaterialTheme.colorScheme.surfaceContainerLowest
    val outlineBorder = MaterialTheme.colorScheme.outlineVariant
    val thumbCore = MaterialTheme.colorScheme.surface
    val haptic = LocalHapticFeedback.current

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(progressFraction.coerceIn(0f, 1f)) }
    var containerWidthPx by remember { mutableIntStateOf(0) }
    var pillWidthPx by remember { mutableIntStateOf(0) }

    val latestSeek by rememberUpdatedState(onScrubSeek)
    val latestScrubState by rememberUpdatedState(onScrubStateChanged)
    val effectiveProgress = if (isScrubbing) scrubFraction else progressFraction.coerceIn(0f, 1f)

    val pulsePhase = if (isPlaying && !isScrubbing) {
        val infiniteTransition = rememberInfiniteTransition(label = "waveform")
        val animated by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pulsePhase"
        )
        animated
    } else {
        0f
    }

    val handleScale by animateFloatAsState(
        targetValue = if (isScrubbing) 1.45f else 1f,
        animationSpec = spring(stiffness = 480f),
        label = "playheadHandleScale"
    )

    val displayBars = remember(bars) {
        if (bars.isNotEmpty()) bars else List(56) { idx ->
            0.24f + 0.46f * abs(sin(idx * 0.42f))
        }
    }

    val density = LocalDensity.current
    val horizontalInsetPx = remember(density) { with(density) { 10.dp.toPx() } }

    fun xToFraction(xPx: Float, widthPx: Float): Float {
        val usable = (widthPx - horizontalInsetPx * 2f).coerceAtLeast(1f)
        return ((xPx - horizontalInsetPx) / usable).coerceIn(0f, 1f)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (interactive && durationMs > 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = isScrubbing,
                    enter = fadeIn(tween(120)),
                    exit = fadeOut(tween(160))
                ) {
                    val previewMs = (scrubFraction * durationMs).toInt().coerceIn(0, durationMs)
                    val targetX = horizontalInsetPx +
                        ((containerWidthPx - horizontalInsetPx * 2f).coerceAtLeast(0f) * scrubFraction)
                    val offsetX = (targetX - pillWidthPx / 2f)
                        .toInt()
                        .coerceIn(0, (containerWidthPx - pillWidthPx).coerceAtLeast(0))

                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, playheadHighlight.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .offset { IntOffset(offsetX, 0) }
                            .onSizeChanged { pillWidthPx = it.width }
                    ) {
                        Text(
                            text = "${formatTimecode(previewMs)} / ${formatTimecode(durationMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        val interactiveModifier = if (interactive && onScrubSeek != null) {
            Modifier
                .testTag("interactive_waveform_scrubber")
                .semantics {
                    contentDescription = "Gelombang audio interaktif untuk memutar dan menggeser posisi audio"
                    progressBarRangeInfo = ProgressBarRangeInfo(effectiveProgress, 0f..1f)
                    setProgress { target ->
                        val clamped = target.coerceIn(0f, 1f)
                        latestSeek?.invoke(clamped)
                        true
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val frac = xToFraction(offset.x, size.width.toFloat())
                        scrubFraction = frac
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestSeek?.invoke(frac)
                    }
                }
                .pointerInput(Unit) {
                    var lastLiveSeekMs = 0L
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            val frac = xToFraction(offset.x, size.width.toFloat())
                            isScrubbing = true
                            scrubFraction = frac
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestScrubState?.invoke(true, frac)
                            lastLiveSeekMs = System.currentTimeMillis()
                            latestSeek?.invoke(frac)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val frac = xToFraction(change.position.x, size.width.toFloat())
                            scrubFraction = frac
                            latestScrubState?.invoke(true, frac)
                            val now = System.currentTimeMillis()
                            if (now - lastLiveSeekMs >= 80L) {
                                lastLiveSeekMs = now
                                latestSeek?.invoke(frac)
                            }
                        },
                        onDragEnd = {
                            val finalFrac = scrubFraction
                            isScrubbing = false
                            latestScrubState?.invoke(false, finalFrac)
                            latestSeek?.invoke(finalFrac)
                        },
                        onDragCancel = {
                            val finalFrac = scrubFraction
                            isScrubbing = false
                            latestScrubState?.invoke(false, finalFrac)
                            latestSeek?.invoke(finalFrac)
                        }
                    )
                }
        } else {
            Modifier
        }

        val deckShape = RoundedCornerShape(14.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (interactive) 88.dp else 58.dp)
                .then(
                    if (interactive) {
                        Modifier
                            .clip(deckShape)
                            .background(surfaceBackdrop.copy(alpha = 0.78f))
                            .border(
                                width = 1.dp,
                                color = if (isScrubbing) {
                                    playheadHighlight.copy(alpha = 0.75f)
                                } else {
                                    outlineBorder.copy(alpha = 0.7f)
                                },
                                shape = deckShape
                            )
                    } else {
                        Modifier
                    }
                )
                .onSizeChanged { containerWidthPx = it.width }
                .then(interactiveModifier)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (interactive) 10.dp else 0.dp, vertical = if (interactive) 8.dp else 2.dp)
            ) {
                val count = displayBars.size
                if (count == 0) return@Canvas
                val gap = (if (count > 52) 2.5.dp else 3.5.dp).toPx()
                val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
                val centerY = size.height / 2f
                val playheadX = (size.width * effectiveProgress).coerceIn(0f, size.width)
                val energyFactor = if (isPlaying && !isScrubbing) {
                    0.82f + 0.34f * liveLevel.coerceIn(0f, 1f)
                } else {
                    1f
                }

                if (interactive) {
                    drawLine(
                        color = outlineBorder.copy(alpha = 0.45f),
                        start = Offset(0f, centerY),
                        end = Offset(size.width, centerY),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                displayBars.forEachIndexed { index, rawAmp ->
                    val barFraction = if (count > 1) index.toFloat() / (count - 1).toFloat() else 0f
                    val distFromHead = abs(barFraction - effectiveProgress)
                    val headProximity = (1f - (distFromHead / 0.10f)).coerceIn(0f, 1f)
                    val animBoost = if (isPlaying && !isScrubbing) {
                        val ripple = 0.90f + 0.22f * sin(pulsePhase + index * 0.48f)
                        ripple * (1f + headProximity * 0.20f * energyFactor)
                    } else if (isScrubbing) {
                        1f + headProximity * 0.22f
                    } else {
                        1f
                    }

                    val inActiveRange = barFraction in activeRangeStart..effectiveProgress
                    val barHeight = (size.height * (rawAmp * animBoost).coerceIn(0.14f, 0.96f))
                    val x = index * (barWidth + gap)
                    val top = centerY - barHeight / 2f
                    val basePlayedColor = lerp(secondaryAccent, accentColor, barFraction)
                    val barColor = when {
                        headProximity > 0.55f && (isPlaying || isScrubbing) ->
                            lerp(basePlayedColor, playheadHighlight, 0.55f)
                        inActiveRange -> basePlayedColor
                        else -> trackColor
                    }

                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }

                if (interactive) {
                    val needleColor = if (isScrubbing) playheadHighlight else accentColor
                    if (isPlaying || isScrubbing) {
                        drawRoundRect(
                            color = needleColor.copy(alpha = if (isScrubbing) 0.28f else 0.16f),
                            topLeft = Offset((playheadX - 6.dp.toPx()).coerceAtLeast(0f), 0f),
                            size = Size(12.dp.toPx(), size.height),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                    drawLine(
                        color = needleColor,
                        start = Offset(playheadX, 2.dp.toPx()),
                        end = Offset(playheadX, size.height - 2.dp.toPx()),
                        strokeWidth = (if (isScrubbing) 3.dp else 2.2.dp).toPx()
                    )
                    val knobRadius = 5.5.dp.toPx() * handleScale
                    drawCircle(
                        color = needleColor,
                        radius = knobRadius,
                        center = Offset(playheadX, knobRadius)
                    )
                    drawCircle(
                        color = thumbCore,
                        radius = knobRadius * 0.44f,
                        center = Offset(playheadX, knobRadius)
                    )
                    drawCircle(
                        color = needleColor,
                        radius = knobRadius * 0.85f,
                        center = Offset(playheadX, size.height - knobRadius * 0.85f)
                    )
                }
            }
        }
    }
}

@Composable
fun LiveMicLevelMeter(
    level: Float,
    isRecording: Boolean,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val track = MaterialTheme.colorScheme.surfaceContainerHigh

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
    ) {
        val barCount = 32
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2.5f)
        val centerY = size.height / 2f

        for (i in 0 until barCount) {
            val distFromCenter = kotlin.math.abs(i - (barCount - 1) / 2f) / ((barCount - 1) / 2f)
            val envelope = (1f - distFromCenter * 0.65f)
            val dynamicHeight = if (isRecording) {
                (0.16f + level * envelope * (0.65f + 0.35f * ((i % 3) / 2f))).coerceIn(0.15f, 1f)
            } else {
                0.15f
            }
            val barH = size.height * dynamicHeight
            val x = i * (barWidth + gap)
            val color = when {
                !isRecording -> track
                distFromCenter < 0.45f -> primary
                else -> secondary
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(x, centerY - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun MasterPlayerCard(
    playbackState: PlaybackState,
    onTogglePlayPause: () -> Unit,
    onSeek: (Int) -> Unit,
    onShareClick: (() -> Unit)?,
    onDownloadClick: (() -> Unit)? = null,
    onTrimExportClick: (() -> Unit)? = null,
    isDownloading: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (playbackState.activeAudioKey == null) return

    val duration = playbackState.durationMs.coerceAtLeast(1)
    val progress = (playbackState.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(progress) }
    val displayPosMs = if (isScrubbing) {
        (scrubFraction * duration).toInt().coerceIn(0, duration)
    } else {
        playbackState.positionMs
    }

    val orbScale = if (playbackState.isPlaying) {
        val infiniteTransition = rememberInfiniteTransition(label = "playerOrb")
        val animated by infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1.09f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "playerOrbScale"
        )
        animated
    } else {
        1f
    }

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.25.dp,
            brush = Brush.linearGradient(
                listOf(
                    primary.copy(alpha = 0.65f),
                    secondary.copy(alpha = 0.65f)
                )
            )
        ),
        tonalElevation = 4.dp,
        shadowElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .drawWithCache {
                    val center = Offset(size.width * 0.88f, size.height * 0.15f)
                    val radius = (size.width * 0.65f).coerceAtLeast(1f)
                    val brush = Brush.radialGradient(
                        colors = listOf(secondary.copy(alpha = 0.10f), Color.Transparent),
                        center = center,
                        radius = radius
                    )
                    onDrawBehind {
                        drawCircle(brush = brush, center = center, radius = radius)
                    }
                }
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .graphicsLayer {
                                scaleX = orbScale
                                scaleY = orbScale
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(primary, secondary))
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LivePulseDot(
                                color = when {
                                    isScrubbing -> tertiary
                                    playbackState.isPlaying -> secondary
                                    else -> primary
                                },
                                isActive = playbackState.isPlaying || isScrubbing
                            )
                            Text(
                                text = when {
                                    isScrubbing -> "SCRUBBING AUDIO"
                                    playbackState.isPlaying -> "SEDANG DIPUTAR"
                                    else -> "SIAP DIPUTAR"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    isScrubbing -> tertiary
                                    playbackState.isPlaying -> secondary
                                    else -> primary
                                },
                                fontWeight = FontWeight.Bold
                            )
                            if (playbackState.isPlaying) {
                                LiveEqualizerBadge(
                                    level = playbackState.liveLevel,
                                    color = secondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = playbackState.title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = playbackState.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (onTrimExportClick != null) {
                        FilledTonalIconButton(
                            onClick = onTrimExportClick,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("player_trim_export_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCut,
                                contentDescription = "Potong & Ekspor M4A/WAV"
                            )
                        }
                    }
                    if (onDownloadClick != null) {
                        FilledTonalIconButton(
                            onClick = onDownloadClick,
                            enabled = !isDownloading,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("player_download_button")
                        ) {
                            if (isDownloading) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = "Download audio WAV"
                                )
                            }
                        }
                    }
                    if (onShareClick != null) {
                        FilledTonalIconButton(
                            onClick = onShareClick,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("player_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Bagikan audio WAV"
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            StudioWaveformVisualizer(
                bars = playbackState.waveform,
                progressFraction = progress,
                isPlaying = playbackState.isPlaying,
                accentColor = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.42f),
                durationMs = duration,
                liveLevel = playbackState.liveLevel,
                interactive = true,
                onScrubSeek = { frac -> onSeek((frac * duration).toInt().coerceIn(0, duration)) },
                onScrubStateChanged = { scrubbing, frac ->
                    isScrubbing = scrubbing
                    scrubFraction = frac
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("player_seek_slider")
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = formatTimecode(displayPosMs),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isScrubbing) tertiary else MaterialTheme.colorScheme.onSurface
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            onSeek((playbackState.positionMs - 5_000).coerceIn(0, duration))
                        },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("player_rewind_5s_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Replay5,
                            contentDescription = "Mundur 5 detik"
                        )
                    }

                    FilledIconButton(
                        onClick = onTogglePlayPause,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .size(50.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("player_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (playbackState.isPlaying) "Jeda pemutaran" else "Putar audio"
                        )
                    }

                    FilledTonalIconButton(
                        onClick = {
                            onSeek((playbackState.positionMs + 5_000).coerceIn(0, duration))
                        },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("player_forward_5s_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Forward5,
                            contentDescription = "Maju 5 detik"
                        )
                    }
                }

                Text(
                    text = formatTimecode(playbackState.durationMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Ketuk atau geser gelombang untuk scrub",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = String.format(
                        Locale.US,
                        "PITCH %.2fx  •  SPEED %.2fx",
                        playbackState.pitch,
                        playbackState.speed
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
private fun LiveEqualizerBadge(
    level: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    val safeLevel = level.coerceIn(0.15f, 1f)
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier.height(12.dp)
    ) {
        val weights = listOf(0.55f, 0.95f, 0.72f, 1.0f, 0.62f)
        weights.forEach { w ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((12f * (0.25f + 0.75f * safeLevel * w)).dp)
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
        }
    }
}

@Composable
fun VoiceEffectStudioPanel(
    effectSettings: VoiceEffectSettings,
    isProcessing: Boolean,
    onEffectChange: (
        reverb: Float,
        pitchSemitones: Float,
        pitchFineCents: Float,
        formantShift: Float,
        echo: Float
    ) -> Unit,
    onCommitEffects: () -> Unit,
    onPresetSelected: (VoiceEffectPreset) -> Unit,
    onResetEffects: () -> Unit,
    onPreviewWithEffects: () -> Unit,
    onToggleStudioEnhancer: ((noiseClean: Boolean, enhanceClarity: Boolean) -> Unit)? = null,
    activeClonedVoiceName: String? = null,
    onSaveTuningToClonedVoice: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val hasEffects = !effectSettings.isDefault
    val borderBrush = if (hasEffects) {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.75f),
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.75f)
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
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(if (hasEffects) 1.25.dp else 1.dp, borderBrush),
        tonalElevation = if (hasEffects) 4.dp else 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("voice_effect_studio_panel")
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
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.tertiary,
                                        MaterialTheme.colorScheme.secondary
                                    )
                                )
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Equalizer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Panel Efek Suara",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                color = if (hasEffects) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (hasEffects) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                shape = RoundedCornerShape(50)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    if (hasEffects) {
                                        LivePulseDot(
                                            color = MaterialTheme.colorScheme.tertiary,
                                            isActive = true
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                    }
                                    Text(
                                        text = if (hasEffects) "FX AKTIF" else "DRY",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Pitch granular, formant kloning, reverb & echo",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (isProcessing) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                } else if (hasEffects) {
                    TextButton(
                        onClick = onResetEffects,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("fx_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset")
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(StudioCatalog.voiceEffectPresets, key = { it.id }) { preset ->
                    val selected = effectSettings.presetIdMatches(preset)
                    FilterChip(
                        selected = selected,
                        onClick = { onPresetSelected(preset) },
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
                        modifier = Modifier.testTag("fx_preset_${preset.id}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (onToggleStudioEnhancer != null) {
                val isCleanEnabled = effectSettings.noiseClean || effectSettings.enhanceClarity
                Surface(
                    color = if (isCleanEnabled) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(
                        1.dp,
                        if (isCleanEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoFixHigh,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Noise Reducer & Enhancer",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Bersihkan desis & jernihkan karakter vokal",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = isCleanEnabled,
                            onCheckedChange = { checked ->
                                onToggleStudioEnhancer(checked, checked)
                            },
                            enabled = !isProcessing,
                            modifier = Modifier.testTag("fx_noise_enhancer_switch")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Voice Cloning Fine-Tuning Console: Granular Pitch (Semitones + Cents) & Formant Shift
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fx_cloning_tuning_section")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.RecordVoiceOver,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Fine-Tuning Kloning Vokal",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (!activeClonedVoiceName.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "Kloning: $activeClonedVoiceName",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    val pitchText = if (abs(effectSettings.pitchSemitones) < 0.05f) {
                        "0.0 st"
                    } else {
                        String.format(Locale.US, "%+.1f st", effectSettings.pitchSemitones)
                    }
                    EffectFilterSliderRow(
                        icon = Icons.Filled.Tune,
                        label = "Pitch Kasar (Semitone)",
                        valueLabel = pitchText,
                        value = effectSettings.pitchSemitones,
                        valueRange = -6f..6f,
                        accentColor = MaterialTheme.colorScheme.primary,
                        badgeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        badgeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        onValueChange = { newVal ->
                            onEffectChange(
                                effectSettings.reverb,
                                newVal,
                                effectSettings.pitchFineCents,
                                effectSettings.formantShift,
                                effectSettings.echo
                            )
                        },
                        onValueChangeFinished = onCommitEffects,
                        sliderTag = "fx_pitch_slider"
                    )

                    val fineCentsInt = effectSettings.pitchFineCents.roundToInt()
                    val fineCentsText = if (fineCentsInt == 0) {
                        "0 ct"
                    } else {
                        String.format(Locale.US, "%+d ct", fineCentsInt)
                    }
                    val totalSemitones = effectSettings.totalPitchSemitones
                    val totalReadout = if (abs(totalSemitones) < 0.02f) {
                        "0.00 st"
                    } else {
                        String.format(Locale.US, "%+.2f st", totalSemitones)
                    }
                    EffectFilterSliderRow(
                        icon = Icons.Filled.GraphicEq,
                        label = "Pitch Halus (Cents • Total $totalReadout)",
                        valueLabel = fineCentsText,
                        value = effectSettings.pitchFineCents,
                        valueRange = -50f..50f,
                        accentColor = MaterialTheme.colorScheme.primary,
                        badgeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        badgeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        onValueChange = { newVal ->
                            onEffectChange(
                                effectSettings.reverb,
                                effectSettings.pitchSemitones,
                                newVal,
                                effectSettings.formantShift,
                                effectSettings.echo
                            )
                        },
                        onValueChangeFinished = onCommitEffects,
                        sliderTag = "fx_pitch_fine_cents_slider"
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = {
                                val next = (effectSettings.pitchFineCents - 5f).coerceIn(-50f, 50f)
                                onEffectChange(
                                    effectSettings.reverb,
                                    effectSettings.pitchSemitones,
                                    next,
                                    effectSettings.formantShift,
                                    effectSettings.echo
                                )
                                onCommitEffects()
                            },
                            enabled = !isProcessing,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("fx_pitch_fine_minus_5")
                        ) {
                            Text("-5 ct", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                onEffectChange(
                                    effectSettings.reverb,
                                    effectSettings.pitchSemitones,
                                    0f,
                                    effectSettings.formantShift,
                                    effectSettings.echo
                                )
                                onCommitEffects()
                            },
                            enabled = !isProcessing && abs(effectSettings.pitchFineCents) >= 1f,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("fx_pitch_fine_zero")
                        ) {
                            Text("0 ct", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                val next = (effectSettings.pitchFineCents + 5f).coerceIn(-50f, 50f)
                                onEffectChange(
                                    effectSettings.reverb,
                                    effectSettings.pitchSemitones,
                                    next,
                                    effectSettings.formantShift,
                                    effectSettings.echo
                                )
                                onCommitEffects()
                            },
                            enabled = !isProcessing,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("fx_pitch_fine_plus_5")
                        ) {
                            Text("+5 ct", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    val formantChar = when {
                        effectSettings.formantShift <= -2.5f -> "Dalam"
                        effectSettings.formantShift < -0.25f -> "Hangat"
                        effectSettings.formantShift <= 0.25f -> "Natural"
                        effectSettings.formantShift <= 2.5f -> "Terang"
                        else -> "Cerah"
                    }
                    val formantText = if (abs(effectSettings.formantShift) < 0.1f) {
                        "0.0 st • Natural"
                    } else {
                        String.format(Locale.US, "%+.1f st • %s", effectSettings.formantShift, formantChar)
                    }
                    EffectFilterSliderRow(
                        icon = Icons.Outlined.AutoAwesome,
                        label = "Formant Tuning (Resonansi Vokal)",
                        valueLabel = formantText,
                        value = effectSettings.formantShift,
                        valueRange = -6f..6f,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        badgeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        badgeContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        onValueChange = { newVal ->
                            onEffectChange(
                                effectSettings.reverb,
                                effectSettings.pitchSemitones,
                                effectSettings.pitchFineCents,
                                newVal,
                                effectSettings.echo
                            )
                        },
                        onValueChangeFinished = onCommitEffects,
                        sliderTag = "fx_formant_slider"
                    )

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Dalam (-6 st)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Natural (0)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Cerah (+6 st)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!activeClonedVoiceName.isNullOrBlank() && onSaveTuningToClonedVoice != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        FilledTonalButton(
                            onClick = onSaveTuningToClonedVoice,
                            enabled = !isProcessing && abs(totalSemitones) >= 0.02f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("fx_save_clone_tuning_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Simpan Kalibrasi Pitch ke '$activeClonedVoiceName'",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            EffectFilterSliderRow(
                icon = Icons.Outlined.SurroundSound,
                label = "Reverb (Gema Ruang)",
                valueLabel = "${(effectSettings.reverb * 100f).roundToInt()}%",
                value = effectSettings.reverb,
                valueRange = 0f..1f,
                accentColor = MaterialTheme.colorScheme.secondary,
                badgeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                badgeContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                onValueChange = { newVal ->
                    onEffectChange(
                        newVal,
                        effectSettings.pitchSemitones,
                        effectSettings.pitchFineCents,
                        effectSettings.formantShift,
                        effectSettings.echo
                    )
                },
                onValueChangeFinished = onCommitEffects,
                sliderTag = "fx_reverb_slider"
            )

            EffectFilterSliderRow(
                icon = Icons.Filled.Repeat,
                label = "Echo (Pantulan)",
                valueLabel = "${(effectSettings.echo * 100f).roundToInt()}%",
                value = effectSettings.echo,
                valueRange = 0f..1f,
                accentColor = MaterialTheme.colorScheme.tertiary,
                badgeContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                badgeContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                onValueChange = { newVal ->
                    onEffectChange(
                        effectSettings.reverb,
                        effectSettings.pitchSemitones,
                        effectSettings.pitchFineCents,
                        effectSettings.formantShift,
                        newVal
                    )
                },
                onValueChangeFinished = onCommitEffects,
                sliderTag = "fx_echo_slider"
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Efek otomatis ikut tersimpan saat Download & Share WAV.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = onPreviewWithEffects,
                    enabled = !isProcessing,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("fx_preview_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Putar FX", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun EffectFilterSliderRow(
    icon: ImageVector,
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    badgeContainerColor: Color,
    badgeContentColor: Color,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    sliderTag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Surface(
                color = badgeContainerColor,
                contentColor = badgeContentColor,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = valueLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(sliderTag)
        )
    }
}

@Composable
fun ThemeOptionCard(
    option: StudioThemeOption,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderBrush = if (isSelected) {
        Brush.linearGradient(listOf(option.previewPrimary, option.previewSecondary))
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
        color = if (isSelected) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(if (isSelected) 1.75.dp else 1.dp, borderBrush),
        tonalElevation = if (isSelected) 6.dp else 1.dp,
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .testTag("theme_option_${option.key}")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            // Visual Swatch Preview Strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(option.previewBackground)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(option.previewPrimary)
                        )
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(option.previewSecondary)
                        )
                    }
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Tema aktif",
                            tint = option.previewPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = option.displayName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = option.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StudioThemeStripCard(
    selectedTheme: StudioThemeOption,
    onSelectTheme: (StudioThemeOption) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Tema Studio",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = selectedTheme.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(StudioThemeOption.entries, key = { it.key }) { option ->
                    ThemeOptionCard(
                        option = option,
                        isSelected = option == selectedTheme,
                        onClick = { onSelectTheme(option) },
                        modifier = Modifier.width(142.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemePickerBottomSheet(
    selectedTheme: StudioThemeOption,
    onSelectTheme: (StudioThemeOption) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Palette,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "Pilih Tema Tampilan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Sesuaikan suasana visual VoxStudio sesuai gayamu",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val rows = StudioThemeOption.entries.chunked(2)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { pair ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        pair.forEach { option ->
                            ThemeOptionCard(
                                option = option,
                                isSelected = option == selectedTheme,
                                onClick = {
                                    onSelectTheme(option)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportAndTrimBottomSheet(
    target: TrimExportTarget,
    isBusy: Boolean,
    onApplyTrim: (startMs: Long, endMs: Long) -> Unit,
    onExportDownload: (ExportAudioFormat) -> Unit,
    onExportShare: (ExportAudioFormat) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var trimRange by remember(target.fileName, target.durationMs) { mutableStateOf(0f..1f) }
    var selectedFormat by remember { mutableStateOf(ExportAudioFormat.M4A) }

    val startMs = (trimRange.start * target.durationMs).toLong().coerceIn(0L, target.durationMs)
    val endMs = (trimRange.endInclusive * target.durationMs).toLong().coerceIn(startMs + 200L, target.durationMs.coerceAtLeast(200L))
    val isTrimModified = trimRange.start > 0.01f || trimRange.endInclusive < 0.99f

    LaunchedEffect(target.durationMs) {
        trimRange = 0f..1f
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCut,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Potong & Ekspor Audio",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${target.title} • Durasi ${formatTimecode(target.durationMs.toInt())}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Audio Trimmer Card
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Pemotong Awal & Akhir",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${formatTimecode(startMs.toInt())} - ${formatTimecode(endMs.toInt())}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    StudioWaveformVisualizer(
                        bars = target.waveform,
                        progressFraction = trimRange.endInclusive,
                        isPlaying = false,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                        activeRangeStart = trimRange.start
                    )

                    RangeSlider(
                        value = trimRange,
                        onValueChange = { range ->
                            val minSpan = (250f / target.durationMs.coerceAtLeast(1000L).toFloat()).coerceIn(0.03f, 0.4f)
                            if (range.endInclusive - range.start >= minSpan) {
                                trimRange = range
                            }
                        },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.tertiary,
                            activeTrackColor = MaterialTheme.colorScheme.tertiary,
                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("trim_range_slider")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Durasi baru: ${formatTimecode((endMs - startMs).toInt())}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalButton(
                            onClick = { onApplyTrim(startMs, endMs) },
                            enabled = isTrimModified && !isBusy,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("trim_apply_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCut,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isBusy) "Memotong..." else "Terapkan Potong")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Multi-Format Export Picker
            Text(
                text = "Pilih Format Ekspor",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ExportAudioFormat.entries.forEach { format ->
                    val selected = format == selectedFormat
                    FilterChip(
                        selected = selected,
                        onClick = { selectedFormat = format },
                        label = {
                            Text(
                                text = format.label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            selectedBorderColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_format_${format.extension}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { onExportDownload(selectedFormat) },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("export_download_button")
                ) {
                    if (isBusy) {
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
                    Text("Unduh ${selectedFormat.name}", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = { onExportShare(selectedFormat) },
                    enabled = !isBusy,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("export_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Bagikan")
                }
            }
        }
    }
}

@Composable
fun ProcessNotificationBanner(
    state: ProcessNotificationState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = when (state.phase) {
        ProcessPhase.RUNNING -> MaterialTheme.colorScheme.primaryContainer
        ProcessPhase.COMPLETED -> MaterialTheme.colorScheme.secondaryContainer
        ProcessPhase.FAILED -> MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = when (state.phase) {
        ProcessPhase.RUNNING -> MaterialTheme.colorScheme.onPrimaryContainer
        ProcessPhase.COMPLETED -> MaterialTheme.colorScheme.onSecondaryContainer
        ProcessPhase.FAILED -> MaterialTheme.colorScheme.onErrorContainer
    }
    val accentColor = when (state.phase) {
        ProcessPhase.RUNNING -> MaterialTheme.colorScheme.primary
        ProcessPhase.COMPLETED -> MaterialTheme.colorScheme.secondary
        ProcessPhase.FAILED -> MaterialTheme.colorScheme.error
    }
    val statusIcon = when (state.phase) {
        ProcessPhase.RUNNING -> Icons.Filled.NotificationsActive
        ProcessPhase.COMPLETED -> Icons.Filled.CheckCircle
        ProcessPhase.FAILED -> Icons.Filled.ErrorOutline
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
        tonalElevation = 4.dp,
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("process_notification_banner")
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.16f),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = state.title,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = state.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (state.phase == ProcessPhase.RUNNING && state.progressPercent != null) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = accentColor.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "${state.progressPercent.coerceIn(0, 100)}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = state.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.88f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("process_notification_dismiss_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Tutup notifikasi proses",
                        tint = contentColor.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (state.phase == ProcessPhase.RUNNING) {
                Spacer(modifier = Modifier.height(8.dp))
                val pct = state.progressPercent
                if (pct != null) {
                    LinearProgressIndicator(
                        progress = { pct.coerceIn(0, 100) / 100f },
                        color = accentColor,
                        trackColor = contentColor.copy(alpha = 0.16f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                    )
                } else {
                    LinearProgressIndicator(
                        color = accentColor,
                        trackColor = contentColor.copy(alpha = 0.16f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }
            }
        }
    }
}

@Composable
fun ActionConfirmationDialog(
    request: ActionConfirmationRequest,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = if (request.isDestructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }
    val containerAccent = if (request.isDestructive) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val onContainerAccent = if (request.isDestructive) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            Surface(
                shape = CircleShape,
                color = containerAccent,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (request.isDestructive) Icons.Filled.WarningAmber else Icons.AutoMirrored.Filled.HelpOutline,
                        contentDescription = null,
                        tint = onContainerAccent,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        },
        title = {
            Text(
                text = request.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!request.detailChip.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = containerAccent.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = request.detailChip,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = onContainerAccent,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                Text(
                    text = request.question,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = if (request.isDestructive) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("confirm_action_proceed_button")
            ) {
                Text(request.confirmLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("confirm_action_cancel_button")
            ) {
                Text(request.cancelLabel)
            }
        }
    )
}

