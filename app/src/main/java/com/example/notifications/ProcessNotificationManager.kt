package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

interface ProcessNotifier {
    fun notifyProgress(processId: Int, title: String, subtitle: String, progressPercent: Int? = null)
    fun notifyCompleted(processId: Int, title: String, subtitle: String)
    fun notifyFailed(processId: Int, title: String, subtitle: String)
}

object NoOpProcessNotifier : ProcessNotifier {
    override fun notifyProgress(processId: Int, title: String, subtitle: String, progressPercent: Int?) = Unit
    override fun notifyCompleted(processId: Int, title: String, subtitle: String) = Unit
    override fun notifyFailed(processId: Int, title: String, subtitle: String) = Unit
}

class AndroidProcessNotifier(private val appContext: Context) : ProcessNotifier {

    companion object {
        private const val CHANNEL_PROGRESS_ID = "voxstudio_process_progress"
        private const val CHANNEL_RESULT_ID = "voxstudio_process_result"
    }

    init {
        ensureChannels()
    }

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = appContext.getSystemService(NotificationManager::class.java) ?: return

        val progressChannel = NotificationChannel(
            CHANNEL_PROGRESS_ID,
            "Proses Studio Berjalan",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Menampilkan progres pembuatan suara, lagu AI, duet, dan ekspor audio."
            setShowBadge(false)
        }

        val resultChannel = NotificationChannel(
            CHANNEL_RESULT_ID,
            "Status Selesai & Peringatan",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifikasi saat proses audio selesai atau membutuhkan perhatian."
        }

        manager.createNotificationChannel(progressChannel)
        manager.createNotificationChannel(resultChannel)
    }

    private fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(appContext).areNotificationsEnabled()
    }

    private fun contentPendingIntent(): PendingIntent {
        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            appContext,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    override fun notifyProgress(
        processId: Int,
        title: String,
        subtitle: String,
        progressPercent: Int?
    ) {
        if (!canPostNotifications()) return
        ensureChannels()
        val builder = NotificationCompat.Builder(appContext, CHANNEL_PROGRESS_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText(subtitle))
            .setContentIntent(contentPendingIntent())
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (progressPercent != null) {
            builder.setProgress(100, progressPercent.coerceIn(0, 100), false)
        } else {
            builder.setProgress(0, 0, true)
        }

        try {
            NotificationManagerCompat.from(appContext).notify(processId, builder.build())
        } catch (_: SecurityException) {
        }
    }

    override fun notifyCompleted(processId: Int, title: String, subtitle: String) {
        if (!canPostNotifications()) return
        ensureChannels()
        val builder = NotificationCompat.Builder(appContext, CHANNEL_RESULT_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText(subtitle))
            .setContentIntent(contentPendingIntent())
            .setOngoing(false)
            .setAutoCancel(true)
            .setProgress(0, 0, false)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)

        try {
            NotificationManagerCompat.from(appContext).notify(processId, builder.build())
        } catch (_: SecurityException) {
        }
    }

    override fun notifyFailed(processId: Int, title: String, subtitle: String) {
        if (!canPostNotifications()) return
        ensureChannels()
        val builder = NotificationCompat.Builder(appContext, CHANNEL_RESULT_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText(subtitle))
            .setContentIntent(contentPendingIntent())
            .setOngoing(false)
            .setAutoCancel(true)
            .setProgress(0, 0, false)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)

        try {
            NotificationManagerCompat.from(appContext).notify(processId, builder.build())
        } catch (_: SecurityException) {
        }
    }
}
