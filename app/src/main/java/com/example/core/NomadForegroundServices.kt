package com.example.core

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.R

/**
 * Lightweight in-process bridge connecting lock-screen notification action buttons
 * back to the active ViewModel without leaking Activity references.
 */
object NomadServiceBridge {
    @Volatile var onTogglePauseTrack: (() -> Unit)? = null
    @Volatile var onStopNavigation: (() -> Unit)? = null
    @Volatile var onToggleNavVoice: (() -> Unit)? = null
    @Volatile var onCancelDownload: (() -> Unit)? = null
    @Volatile var onStopServer: (() -> Unit)? = null
}

/**
 * Foreground location service so live turn-by-turn navigation and GPS track logging
 * continue accurately when the screen is locked or the user switches apps — just like Google Maps.
 */
class NomadLocationService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        NomadNotifications.ensureChannels(this)
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "NOMAD:LocationWakeLock")?.apply {
            setReferenceCounted(false)
            runCatching { acquire(6 * 60 * 60 * 1000L) } // 6-hour safety cap
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PAUSE -> {
                NomadServiceBridge.onTogglePauseTrack?.invoke()
                return START_STICKY
            }
            ACTION_STOP_NAV -> {
                NomadServiceBridge.onStopNavigation?.invoke()
                return START_STICKY
            }
            ACTION_TOGGLE_VOICE -> {
                NomadServiceBridge.onToggleNavVoice?.invoke()
                return START_STICKY
            }
        }

        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "Campo Libre GPS active"
        val subtitle = intent?.getStringExtra(EXTRA_SUBTITLE) ?: "Keeping location active while locked"
        val showPause = intent?.getBooleanExtra(EXTRA_SHOW_PAUSE, false) == true
        val isPaused = intent?.getBooleanExtra(EXTRA_IS_PAUSED, false) == true
        val showStopNav = intent?.getBooleanExtra(EXTRA_SHOW_STOP_NAV, false) == true
        val showVoice = intent?.getBooleanExtra(EXTRA_SHOW_VOICE, false) == true
        val voiceEnabled = intent?.getBooleanExtra(EXTRA_VOICE_ENABLED, true) == true
        val isOffRoute = intent?.getBooleanExtra(EXTRA_IS_OFF_ROUTE, false) == true

        val notification = buildNotification(
            title = title,
            subtitle = subtitle,
            showPause = showPause,
            isPaused = isPaused,
            showStopNav = showStopNav,
            showVoice = showVoice,
            voiceEnabled = voiceEnabled,
            isOffRoute = isOffRoute
        )
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        } else 0

        runCatching {
            ServiceCompat.startForeground(
                this,
                NomadNotifications.NOTIF_ID_LOCATION,
                notification,
                fgsType
            )
        }.onFailure {
            stopSelf()
            return START_NOT_STICKY
        }

        return START_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        stopForegroundAndSelf()
    }

    override fun onDestroy() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
        super.onDestroy()
    }

    private fun stopForegroundAndSelf() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(
        title: String,
        subtitle: String,
        showPause: Boolean,
        isPaused: Boolean,
        showStopNav: Boolean,
        showVoice: Boolean,
        voiceEnabled: Boolean,
        isOffRoute: Boolean
    ) = NotificationCompat.Builder(this, NomadNotifications.CHANNEL_NAVIGATION)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(title)
        .setContentText(subtitle)
        .setStyle(NotificationCompat.BigTextStyle().bigText(subtitle).setBigContentTitle(title))
        .setColor(if (isOffRoute) 0xFFF59E0B.toInt() else 0xFF0E4D2B.toInt())
        .setColorized(isOffRoute)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
        .setPriority(if (isOffRoute) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_LOW)
        .setContentIntent(NomadNotifications.contentPendingIntent(this, 101))
        .apply {
            if (showVoice) {
                val voiceIntent = Intent(this@NomadLocationService, NomadLocationService::class.java).apply {
                    action = ACTION_TOGGLE_VOICE
                }
                val voicePi = PendingIntent.getService(
                    this@NomadLocationService,
                    104,
                    voiceIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                addAction(0, if (voiceEnabled) "Mute" else "Unmute", voicePi)
            }
            if (showPause) {
                val pauseIntent = Intent(this@NomadLocationService, NomadLocationService::class.java).apply {
                    action = ACTION_TOGGLE_PAUSE
                }
                val pausePi = PendingIntent.getService(
                    this@NomadLocationService,
                    102,
                    pauseIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                addAction(0, if (isPaused) "Resume" else "Pause", pausePi)
            }
            if (showStopNav) {
                val stopNavIntent = Intent(this@NomadLocationService, NomadLocationService::class.java).apply {
                    action = ACTION_STOP_NAV
                }
                val stopNavPi = PendingIntent.getService(
                    this@NomadLocationService,
                    103,
                    stopNavIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                addAction(0, "End Nav", stopNavPi)
            }
        }
        .build()

    companion object {
        private const val ACTION_STOP = "com.example.action.LOC_STOP"
        private const val ACTION_TOGGLE_PAUSE = "com.example.action.LOC_TOGGLE_PAUSE"
        private const val ACTION_STOP_NAV = "com.example.action.LOC_STOP_NAV"
        private const val ACTION_TOGGLE_VOICE = "com.example.action.LOC_TOGGLE_VOICE"

        private const val EXTRA_TITLE = "title"
        private const val EXTRA_SUBTITLE = "subtitle"
        private const val EXTRA_SHOW_PAUSE = "show_pause"
        private const val EXTRA_IS_PAUSED = "is_paused"
        private const val EXTRA_SHOW_STOP_NAV = "show_stop_nav"
        private const val EXTRA_SHOW_VOICE = "show_voice"
        private const val EXTRA_VOICE_ENABLED = "voice_enabled"
        private const val EXTRA_IS_OFF_ROUTE = "is_off_route"

        @Volatile private var isRunning = false

        fun startOrUpdate(
            context: Context,
            title: String,
            subtitle: String,
            showPause: Boolean,
            isPaused: Boolean,
            showStopNav: Boolean,
            showVoice: Boolean = false,
            voiceEnabled: Boolean = true,
            isOffRoute: Boolean = false
        ) {
            val intent = Intent(context, NomadLocationService::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_SUBTITLE, subtitle)
                putExtra(EXTRA_SHOW_PAUSE, showPause)
                putExtra(EXTRA_IS_PAUSED, isPaused)
                putExtra(EXTRA_SHOW_STOP_NAV, showStopNav)
                putExtra(EXTRA_SHOW_VOICE, showVoice)
                putExtra(EXTRA_VOICE_ENABLED, voiceEnabled)
                putExtra(EXTRA_IS_OFF_ROUTE, isOffRoute)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
                isRunning = true
            }
        }

        fun stop(context: Context) {
            if (!isRunning) return
            isRunning = false
            runCatching {
                context.stopService(Intent(context, NomadLocationService::class.java))
            }
            runCatching {
                NotificationManagerCompat.from(context).cancel(NomadNotifications.NOTIF_ID_LOCATION)
            }
        }
    }
}

/**
 * Foreground dataSync service so large offline OpenZIM packs and GGUF models
 * continue downloading reliably while the phone is locked or in another app.
 */
class NomadDownloadService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        NomadNotifications.ensureChannels(this)
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "NOMAD:DownloadWakeLock")?.apply {
            setReferenceCounted(false)
            runCatching { acquire(2 * 60 * 60 * 1000L) } // 2-hour safety cap
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
            ACTION_CANCEL -> {
                NomadServiceBridge.onCancelDownload?.invoke()
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
        }

        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "Downloading offline pack"
        val subtitle = intent?.getStringExtra(EXTRA_SUBTITLE) ?: "Preparing…"
        val percent = intent?.getIntExtra(EXTRA_PERCENT, -1) ?: -1

        val cancelIntent = Intent(this, NomadDownloadService::class.java).apply {
            action = ACTION_CANCEL
        }
        val cancelPi = PendingIntent.getService(
            this,
            202,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, NomadNotifications.CHANNEL_DOWNLOADS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setProgress(100, percent.coerceIn(0, 100), percent < 0)
            .setContentIntent(NomadNotifications.contentPendingIntent(this, 201))
            .addAction(0, "Pause", cancelPi)
            .build()

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else 0

        runCatching {
            ServiceCompat.startForeground(
                this,
                NomadNotifications.NOTIF_ID_DOWNLOAD,
                notification,
                fgsType
            )
        }.onFailure {
            stopSelf()
            return START_NOT_STICKY
        }

        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        stopForegroundAndSelf()
    }

    override fun onDestroy() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
        super.onDestroy()
    }

    private fun stopForegroundAndSelf() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        private const val ACTION_STOP = "com.example.action.DL_STOP"
        private const val ACTION_CANCEL = "com.example.action.DL_CANCEL"

        private const val EXTRA_TITLE = "title"
        private const val EXTRA_SUBTITLE = "subtitle"
        private const val EXTRA_PERCENT = "percent"

        @Volatile private var isRunning = false

        fun startOrUpdate(context: Context, title: String, subtitle: String, percent: Int) {
            val intent = Intent(context, NomadDownloadService::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_SUBTITLE, subtitle)
                putExtra(EXTRA_PERCENT, percent)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
                isRunning = true
            }
        }

        fun stop(context: Context) {
            if (!isRunning) return
            isRunning = false
            runCatching {
                context.stopService(Intent(context, NomadDownloadService::class.java))
            }
            runCatching {
                NotificationManagerCompat.from(context).cancel(NomadNotifications.NOTIF_ID_DOWNLOAD)
            }
        }
    }
}

/**
 * Foreground dataSync service keeping the local Wi-Fi NOMAD Field Server alive
 * when the user switches apps or locks the screen.
 */
class NomadServerService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        NomadNotifications.ensureChannels(this)
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "NOMAD:FieldServerWakeLock")?.apply {
            setReferenceCounted(false)
            runCatching { acquire(8 * 60 * 60 * 1000L) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                NomadServiceBridge.onStopServer?.invoke()
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
        }

        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "Campo Libre Server active"
        val subtitle = intent?.getStringExtra(EXTRA_SUBTITLE) ?: "Sharing library on local Wi-Fi"

        val stopIntent = Intent(this, NomadServerService::class.java).apply { action = ACTION_STOP }
        val stopPi = PendingIntent.getService(
            this,
            302,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, NomadNotifications.CHANNEL_DOWNLOADS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(NomadNotifications.contentPendingIntent(this, 301))
            .addAction(0, "Stop Server", stopPi)
            .build()

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else 0

        runCatching {
            ServiceCompat.startForeground(this, NOTIF_ID_SERVER, notification, fgsType)
        }.onFailure {
            stopSelf()
            return START_NOT_STICKY
        }

        return START_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        NomadServiceBridge.onStopServer?.invoke()
        stopForegroundAndSelf()
    }

    override fun onDestroy() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        wakeLock = null
        super.onDestroy()
    }

    private fun stopForegroundAndSelf() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        private const val ACTION_STOP = "com.example.action.SERVER_STOP"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_SUBTITLE = "subtitle"
        const val NOTIF_ID_SERVER = 4109

        @Volatile private var isRunning = false

        fun startOrUpdate(context: Context, title: String, subtitle: String) {
            val intent = Intent(context, NomadServerService::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_SUBTITLE, subtitle)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
                isRunning = true
            }
        }

        fun stop(context: Context) {
            if (!isRunning) return
            isRunning = false
            runCatching { context.stopService(Intent(context, NomadServerService::class.java)) }
            runCatching { NotificationManagerCompat.from(context).cancel(NOTIF_ID_SERVER) }
        }
    }
}
