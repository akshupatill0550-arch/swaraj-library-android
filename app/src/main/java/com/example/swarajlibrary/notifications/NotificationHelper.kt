package com.example.swarajlibrary.notifications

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
import com.example.swarajlibrary.MainActivity
import com.example.swarajlibrary.R

object NotificationHelper {

    const val CHANNEL_URGENT = "swaraj_urgent_alerts"
    const val CHANNEL_REMINDERS = "swaraj_membership_reminders"
    const val CHANNEL_NOTICES = "swaraj_library_notices"

    const val EXTRA_OPEN_NOTIFICATIONS = "open_notifications"
    const val EXTRA_TARGET_ROLE = "target_role"

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val urgentChannel = NotificationChannel(
                CHANNEL_URGENT,
                "Fee Due & Urgent Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when monthly membership ends today, fee is pending, or membership is overdue"
                enableVibration(true)
            }

            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDERS,
                "Monthly Renewal Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Advance reminders before a student's monthly library membership expires"
                enableVibration(true)
            }

            val noticeChannel = NotificationChannel(
                CHANNEL_NOTICES,
                "Library Announcements",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "General notices, holidays, and direct messages from Swaraj Library"
            }

            manager.createNotificationChannel(urgentChannel)
            manager.createNotificationChannel(reminderChannel)
            manager.createNotificationChannel(noticeChannel)
        }
    }

    fun showNotification(
        context: Context,
        notificationId: Int,
        title: String,
        message: String,
        channelId: String = CHANNEL_REMINDERS,
        targetRole: String = ""
    ): Boolean {
        if (!DevicePreferences.areNotificationsEnabled(context)) return false
        if (!hasNotificationPermission(context)) return false

        ensureChannels(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_NOTIFICATIONS, true)
            if (targetRole.isNotBlank()) {
                putExtra(EXTRA_TARGET_ROLE, targetRole)
            }
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val priority = if (channelId == CHANNEL_NOTICES) {
            NotificationCompat.PRIORITY_DEFAULT
        } else {
            NotificationCompat.PRIORITY_HIGH
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(priority)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (e: SecurityException) {
            e.printStackTrace()
            false
        }
    }
}
