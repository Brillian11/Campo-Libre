package com.example.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object NomadNotifications {
    const val CHANNEL_NAVIGATION = "nomad_navigation"
    const val CHANNEL_DOWNLOADS = "nomad_downloads"
    const val CHANNEL_ALERTS = "nomad_alerts"

    const val NOTIF_ID_LOCATION = 4101
    const val NOTIF_ID_DOWNLOAD = 4102
    const val NOTIF_ID_ALERT_BASE = 4200

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val navChannel = NotificationChannel(
            CHANNEL_NAVIGATION,
            "Navigation & GPS Tracking",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Live turn-by-turn guidance and GPS track logging while your phone is locked."
            setShowBadge(false)
        }

        val dlChannel = NotificationChannel(
            CHANNEL_DOWNLOADS,
            "Offline Downloads",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Background progress for offline maps, knowledge packs, and local AI models."
            setShowBadge(false)
        }

        val alertChannel = NotificationChannel(
            CHANNEL_ALERTS,
            "Arrival & Completion Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Alerts when you reach a waypoint or when an offline download completes."
        }

        nm.createNotificationChannel(navChannel)
        nm.createNotificationChannel(dlChannel)
        nm.createNotificationChannel(alertChannel)
    }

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

    fun areNotificationsEnabled(context: Context): Boolean =
        hasNotificationPermission(context) && NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun openNotificationSettings(context: Context) {
        runCatching {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun contentPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun postAlert(context: Context, idOffset: Int, title: String, message: String) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val notif = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent(context, 900 + idOffset))
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_ALERT_BASE + idOffset, notif)
        }
    }
}
