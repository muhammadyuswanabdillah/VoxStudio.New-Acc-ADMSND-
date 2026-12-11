package com.example

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.notifications.AndroidProcessNotifier
import com.example.ui.components.ActionConfirmationDialog
import com.example.ui.components.ProcessNotificationBanner
import com.example.ui.theme.VoxStudioTheme
import com.example.ui.viewmodel.ActionConfirmationRequest
import com.example.ui.viewmodel.ProcessNotificationState
import com.example.ui.viewmodel.ProcessPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProcessNotificationAndConfirmTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun confirmationDialog_displaysQuestionAndTriggersConfirmOrCancel() {
        var confirmedCount = 0
        var dismissedCount = 0
        val request = ActionConfirmationRequest(
            title = "Generate Lagu AI Sekarang?",
            question = "Produksi lagu Pop Akustik beserta mixing musik?",
            detailChip = "Pop Akustik • 108 BPM",
            confirmLabel = "Ya, Buat Lagu",
            cancelLabel = "Batal",
            onConfirm = { confirmedCount++ }
        )

        composeRule.setContent {
            VoxStudioTheme {
                ActionConfirmationDialog(
                    request = request,
                    onConfirm = { request.onConfirm() },
                    onDismiss = { dismissedCount++ }
                )
            }
        }

        composeRule.onNodeWithText("Generate Lagu AI Sekarang?").assertIsDisplayed()
        composeRule.onNodeWithText("Produksi lagu Pop Akustik beserta mixing musik?").assertIsDisplayed()
        composeRule.onNodeWithText("Pop Akustik • 108 BPM").assertIsDisplayed()

        composeRule.onNodeWithTag("confirm_action_proceed_button").performClick()
        assertEquals(1, confirmedCount)

        composeRule.onNodeWithTag("confirm_action_cancel_button").performClick()
        assertEquals(1, dismissedCount)
    }

    @Test
    fun processNotificationBanner_showsProgressAndAllowsDismiss() {
        var dismissed = false
        val runningState = ProcessNotificationState(
            id = 2002,
            title = "Menyintesis Vokal Lagu",
            subtitle = "Merekam nyanyian dengan suara Studio...",
            phase = ProcessPhase.RUNNING,
            progressPercent = 65
        )

        composeRule.setContent {
            VoxStudioTheme {
                ProcessNotificationBanner(
                    state = runningState,
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeRule.onNodeWithTag("process_notification_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Menyintesis Vokal Lagu").assertIsDisplayed()
        composeRule.onNodeWithText("65%").assertIsDisplayed()

        composeRule.onNodeWithTag("process_notification_dismiss_button").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun androidProcessNotifier_createsChannelsAndPostsSystemNotificationsWhenPermitted() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context as android.app.Application
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        val notifier = AndroidProcessNotifier(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        assertNotNull(manager.getNotificationChannel("voxstudio_process_progress"))
        assertNotNull(manager.getNotificationChannel("voxstudio_process_result"))

        notifier.notifyProgress(2001, "Membuat Voice Over", "Merender suara...", 45)
        notifier.notifyCompleted(2001, "Voice Over Selesai", "Audio siap diputar.")

        val shadowManager = shadowOf(manager)
        val posted = shadowManager.getNotification(2001)
        assertNotNull(posted)
    }
}
