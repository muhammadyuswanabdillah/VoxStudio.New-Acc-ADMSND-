package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.audio.AmbientSoundEngine
import com.example.data.model.AmbientCategory
import com.example.data.model.AmbientMixSettings
import com.example.data.model.AmbientTrackPreset
import com.example.data.model.StudioCatalog
import com.example.ui.components.AmbientMixerStudioPanel
import com.example.ui.theme.VoxStudioTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AmbientMixerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun ambientCatalog_allTracksSynthesizeBoundedNonSilentAudio() = runBlocking {
        val sampleRate = 24_000
        val sampleCount = sampleRate // 1 second
        val nonDryTracks = StudioCatalog.ambientTracks.filter { it.id != "none" }
        assertTrue(nonDryTracks.size >= 10)

        for (track in nonDryTracks) {
            val bed = AmbientSoundEngine.synthesizeAmbientBed(
                trackId = track.id,
                totalSamples = sampleCount,
                sampleRate = sampleRate,
                previewMode = true
            )
            assertEquals(sampleCount, bed.size)
            val rms = sqrt(bed.map { (it * it).toDouble() }.average())
            assertTrue("Expected audible RMS for ${track.id}, got $rms", rms > 0.01)
            assertTrue("Expected bounded samples for ${track.id}", bed.all { abs(it) <= 1.0f })
        }

        val tempWav = File.createTempFile("ambient_preview_test", ".wav")
        try {
            val res = AmbientSoundEngine.generatePreviewWavFile("rain_window", tempWav, durationSec = 1.5f)
            assertTrue(res.isSuccess)
            assertTrue(tempWav.length() > 44L)
        } finally {
            tempWav.delete()
        }
    }

    @Test
    fun mixVoiceAndAmbient_independentVolumesAndAutoDuckingWorkProperly() {
        val sampleRate = 24_000
        val vocal = FloatArray(sampleRate * 2) { i ->
            // First second: strong voice tone; second second: silence
            if (i < sampleRate) {
                0.45f * sin(2.0 * PI * 220.0 * i / sampleRate).toFloat()
            } else {
                0f
            }
        }

        // 1. Voice muted, ambient active -> ambient plays cleanly
        val ambientOnly = AmbientSoundEngine.mixVoiceAndAmbient(
            vocalSamples = vocal,
            sampleRate = sampleRate,
            mixSettings = AmbientMixSettings(
                trackId = "cinematic_drone",
                voiceVolume = 0f,
                ambientVolume = 0.85f,
                autoDucking = true
            )
        )
        val ambientRms = sqrt(ambientOnly.map { (it * it).toDouble() }.average())
        assertTrue("Ambient-only output should be audible ($ambientRms)", ambientRms > 0.05)

        // 2. Ambient muted, voice scaled -> only vocal energy remains
        val voiceOnly = AmbientSoundEngine.mixVoiceAndAmbient(
            vocalSamples = vocal,
            sampleRate = sampleRate,
            mixSettings = AmbientMixSettings(
                trackId = "cinematic_drone",
                voiceVolume = 1.0f,
                ambientVolume = 0f,
                autoDucking = true
            )
        )
        val introSamples = (sampleRate * 0.45f).toInt()
        val silentTailSlice = voiceOnly.copyOfRange(introSamples + sampleRate + 100, voiceOnly.size)
        val silentTailPeak = silentTailSlice.maxOfOrNull { abs(it) } ?: 0f
        assertTrue("Expected silent ambient when ambientVolume=0f, got $silentTailPeak", silentTailPeak < 0.001f)

        // 3. Auto-ducking reduces ambient amplitude during speech vs un-ducked
        val unducked = AmbientSoundEngine.mixVoiceAndAmbient(
            vocalSamples = vocal,
            sampleRate = sampleRate,
            mixSettings = AmbientMixSettings(
                trackId = "rain_window",
                voiceVolume = 1.0f,
                ambientVolume = 0.75f,
                autoDucking = false
            )
        )
        val ducked = AmbientSoundEngine.mixVoiceAndAmbient(
            vocalSamples = vocal,
            sampleRate = sampleRate,
            mixSettings = AmbientMixSettings(
                trackId = "rain_window",
                voiceVolume = 1.0f,
                ambientVolume = 0.75f,
                autoDucking = true
            )
        )

        // Isolate the ambient residual during active speech by subtracting the vocal stem
        var diffSqDucked = 0.0
        var diffSqUnducked = 0.0
        val startCheck = introSamples + sampleRate / 4
        val endCheck = introSamples + (sampleRate * 3) / 4
        for (idx in startCheck until endCheck) {
            val v = vocal[idx - introSamples]
            val resD = ducked[idx] - v
            val resU = unducked[idx] - v
            diffSqDucked += resD * resD
            diffSqUnducked += resU * resU
        }
        assertTrue(
            "Expected auto-ducking to lower ambient energy during active speech ($diffSqDucked < $diffSqUnducked)",
            diffSqDucked < diffSqUnducked * 0.75
        )
    }

    @Test
    fun ambientMixerPanel_rendersCuratedLibraryAndIndependentMixControls() {
        var selectedTrack: AmbientTrackPreset? = null
        var previewedTrack: AmbientTrackPreset? = null
        var updatedDucking = true
        var applyClicked = false

        composeRule.setContent {
            VoxStudioTheme {
                Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    AmbientMixerStudioPanel(
                        mixSettings = AmbientMixSettings(
                            trackId = "rain_window",
                            voiceVolume = 1.1f,
                            ambientVolume = 0.35f,
                            autoDucking = true
                        ),
                        previewingTrackId = null,
                        activePreviewAudioKey = null,
                        isPlaybackPlaying = false,
                        hasActiveVoiceoverTake = true,
                        isProcessingMix = false,
                        onSelectTrack = { selectedTrack = it },
                        onPreviewTrack = { previewedTrack = it },
                        onVolumesChange = { _, _, duck -> updatedDucking = duck },
                        onApplyMixToTake = { applyClicked = true },
                        onResetMix = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("ambient_mixer_panel").assertIsDisplayed()
        composeRule.onNodeWithText("Latar Ambience & Efek Suara").assertIsDisplayed()
        composeRule.onNodeWithTag("ambient_voice_volume_slider").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("ambient_bg_volume_slider").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("110%").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("35%").performScrollTo().assertIsDisplayed()

        // Preview rain track
        composeRule.onNodeWithTag("ambient_preview_rain_window").performScrollTo().performClick()
        assertEquals("rain_window", previewedTrack?.id)

        // Filter by Cinematic category and select Drone Sinematik Dalam
        composeRule.onNodeWithTag("ambient_cat_${AmbientCategory.CINEMATIC.name}").performScrollTo().performClick()
        composeRule.onNodeWithTag("ambient_track_cinematic_drone").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("ambient_track_cinematic_drone").performClick()
        assertEquals("cinematic_drone", selectedTrack?.id)

        // Toggle Auto-Ducking switch
        composeRule.onNodeWithTag("ambient_ducking_switch").performScrollTo().performClick()
        assertFalse(updatedDucking)

        // Apply Mix button
        composeRule.onNodeWithTag("ambient_apply_mix_button").performScrollTo().performClick()
        assertTrue(applyClicked)
    }
}
