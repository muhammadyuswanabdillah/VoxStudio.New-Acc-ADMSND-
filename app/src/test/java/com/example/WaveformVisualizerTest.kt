package com.example

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AudioEngine
import com.example.audio.PlaybackState
import com.example.ui.components.MasterPlayerCard
import com.example.ui.theme.VoxStudioTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WaveformVisualizerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun audioEngine_extractWaveformAndSampleLiveLevel_returnsNormalized64Bars() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = AudioEngine(context)

        val sampleCount = 8000
        val wavBuffer = ByteBuffer.allocate(44 + sampleCount * 2).order(ByteOrder.LITTLE_ENDIAN)
        wavBuffer.position(44)
        for (i in 0 until sampleCount) {
            val envelope = if (i < sampleCount / 2) 0.25 else 0.95
            val pcm = (sin(i * 0.12) * 32000.0 * envelope).toInt().toShort()
            wavBuffer.putShort(pcm)
        }

        val bars = engine.extractWaveformFromWavBytes(wavBuffer.array(), barCount = 64)
        assertEquals(64, bars.size)
        assertTrue(bars.all { it in 0.12f..1.0f })
        assertTrue(bars.last() > bars.first())

        val earlyLevel = engine.sampleWaveformLevel(bars, positionMs = 200, durationMs = 2000)
        val lateLevel = engine.sampleWaveformLevel(bars, positionMs = 1800, durationMs = 2000)
        assertTrue(lateLevel > earlyLevel)
    }

    @Test
    fun masterPlayerCard_interactiveWaveformScrubbingAndNudgeButtons_seekAccurately() {
        val seeks = mutableListOf<Int>()
        var toggleCount = 0

        val state = PlaybackState(
            activeAudioKey = "studio_take_1.wav",
            title = "Narasi Studio #1",
            subtitle = "Clone Studio • Hangat",
            isPlaying = true,
            positionMs = 10_000,
            durationMs = 30_000,
            pitch = 1.0f,
            speed = 1.0f,
            waveform = List(64) { idx -> 0.2f + (idx % 8) * 0.1f },
            liveLevel = 0.78f
        )

        composeRule.setContent {
            VoxStudioTheme {
                MasterPlayerCard(
                    playbackState = state,
                    onTogglePlayPause = { toggleCount++ },
                    onSeek = { seeks.add(it) },
                    onShareClick = {}
                )
            }
        }

        composeRule.onNodeWithTag("player_seek_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("interactive_waveform_scrubber").assertIsDisplayed()
        composeRule.onNodeWithText("SEDANG DIPUTAR").assertIsDisplayed()
        composeRule.onNodeWithText("00:10").assertIsDisplayed()
        composeRule.onNodeWithText("00:30").assertIsDisplayed()

        // Tap right half of interactive waveform to scrub forward
        composeRule.onNodeWithTag("interactive_waveform_scrubber").performTouchInput {
            click(Offset(width * 0.75f, height * 0.5f))
        }
        assertTrue(seeks.isNotEmpty())
        assertTrue(seeks.last() in 19_000..26_000)

        // Horizontal drag across waveform updates seek position
        seeks.clear()
        composeRule.onNodeWithTag("interactive_waveform_scrubber").performTouchInput {
            swipeRight(startX = width * 0.2f, endX = width * 0.85f, durationMillis = 180L)
        }
        assertTrue(seeks.isNotEmpty())
        assertTrue(seeks.last() > 20_000)

        // -5s and +5s transport controls
        seeks.clear()
        composeRule.onNodeWithTag("player_rewind_5s_button").performClick()
        assertEquals(5_000, seeks.last())

        composeRule.onNodeWithTag("player_forward_5s_button").performClick()
        assertEquals(15_000, seeks.last())

        composeRule.onNodeWithTag("player_play_pause_button").performClick()
        assertEquals(1, toggleCount)
    }
}
