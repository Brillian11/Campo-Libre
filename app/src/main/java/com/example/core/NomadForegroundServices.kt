package com.example.core

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.R
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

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
    @Volatile var onToggleServer: (() -> Unit)? = null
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
        activeInstance = this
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

        val notification = buildNotification(this, title, subtitle, percent)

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
            activeInstance = this
            isRunning = true
            lastNotifUpdateMs = monotonicMs()
            lastNotifPercent = percent
            lastNotifTitle = title
            lastNotifSubtitle = subtitle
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
        activeInstance = null
        isRunning = false
        resetThrottleState()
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

        internal const val MIN_NOTIFY_INTERVAL_MS = 1000L

        @Volatile private var isRunning = false
        @Volatile private var activeInstance: NomadDownloadService? = null
        @Volatile private var lastNotifUpdateMs: Long = 0L
        @Volatile private var lastNotifPercent: Int = -2
        @Volatile private var lastNotifTitle: String = ""
        @Volatile private var lastNotifSubtitle: String = ""

        private fun monotonicMs(): Long = System.nanoTime() / 1_000_000L

        private fun resetThrottleState() {
            lastNotifUpdateMs = 0L
            lastNotifPercent = -2
            lastNotifTitle = ""
            lastNotifSubtitle = ""
        }

        internal fun shouldUpdateNotification(
            nowMs: Long,
            lastMs: Long,
            newPercent: Int,
            lastPercent: Int,
            newTitle: String,
            lastTitle: String,
            newSubtitle: String,
            lastSubtitle: String,
            force: Boolean = false
        ): Boolean {
            if (force || lastMs <= 0L || newTitle != lastTitle) return true
            val newPhase = newSubtitle.substringBefore(" ·").trim()
            val oldPhase = lastSubtitle.substringBefore(" ·").trim()
            if (newPhase != oldPhase) return true
            if (newPercent >= 100 && lastPercent < 100) return true
            if (newPercent < 0 && lastPercent >= 0) return true
            if (nowMs - lastMs < MIN_NOTIFY_INTERVAL_MS) return false
            return newPercent != lastPercent || newSubtitle != lastSubtitle
        }

        private fun buildNotification(
            context: Context,
            title: String,
            subtitle: String,
            percent: Int
        ) = NotificationCompat.Builder(context, NomadNotifications.CHANNEL_DOWNLOADS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setProgress(100, percent.coerceIn(0, 100), percent < 0)
            .setContentIntent(NomadNotifications.contentPendingIntent(context, 201))
            .addAction(
                0,
                "Pause",
                PendingIntent.getService(
                    context,
                    202,
                    Intent(context, NomadDownloadService::class.java).apply { action = ACTION_CANCEL },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .build()

        @SuppressLint("MissingPermission")
        fun startOrUpdate(
            context: Context,
            title: String,
            subtitle: String,
            percent: Int,
            force: Boolean = false
        ) {
            val nowMs = monotonicMs()
            if (isRunning && activeInstance != null) {
                if (!shouldUpdateNotification(
                        nowMs = nowMs,
                        lastMs = lastNotifUpdateMs,
                        newPercent = percent,
                        lastPercent = lastNotifPercent,
                        newTitle = title,
                        lastTitle = lastNotifTitle,
                        newSubtitle = subtitle,
                        lastSubtitle = lastNotifSubtitle,
                        force = force
                    )
                ) {
                    return
                }
                val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                if (canNotify) {
                    runCatching {
                        val notification = buildNotification(context, title, subtitle, percent)
                        NotificationManagerCompat.from(context)
                            .notify(NomadNotifications.NOTIF_ID_DOWNLOAD, notification)
                        lastNotifUpdateMs = nowMs
                        lastNotifPercent = percent
                        lastNotifTitle = title
                        lastNotifSubtitle = subtitle
                    }
                }
                return
            }

            val intent = Intent(context, NomadDownloadService::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_SUBTITLE, subtitle)
                putExtra(EXTRA_PERCENT, percent)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
                isRunning = true
                lastNotifUpdateMs = nowMs
                lastNotifPercent = percent
                lastNotifTitle = title
                lastNotifSubtitle = subtitle
            }
        }

        fun stop(context: Context) {
            if (!isRunning && activeInstance == null) return
            isRunning = false
            activeInstance = null
            resetThrottleState()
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
 * and allowing direct start/stop control from home-screen widgets without opening the app.
 */
class NomadServerService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var hotspotReservation: WifiManager.LocalOnlyHotspotReservation? = null
    private var currentTitle: String = "Campo Libre Server active"
    private var currentSubtitle: String = "Sharing library on local Wi-Fi"
    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO
    )

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        NomadNotifications.ensureChannels(this)
        acquirePowerAndWifiLocks()
    }

    @Suppress("DEPRECATION")
    private fun acquirePowerAndWifiLocks() {
        if (wakeLock?.isHeld != true) {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "NOMAD:FieldServerWakeLock")?.apply {
                setReferenceCounted(false)
                // Hold without auto-timeout while the user explicitly keeps the LAN server active
                runCatching { acquire() }
            }
        }
        if (wifiLock?.isHeld != true) {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wm?.createWifiLock(mode, "NOMAD:FieldServerWifiLock")?.apply {
                setReferenceCounted(false)
                runCatching { acquire() }
            }
        }
    }

    private fun releasePowerAndWifiLocks() {
        stopLocalHotspot()
        runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
        wifiLock = null
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        wakeLock = null
    }

    private fun hasHotspotPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.NEARBY_WIFI_DEVICES) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLocalHotspotIfPermitted(notifyOnError: Boolean = false) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (hotspotReservation != null) {
            isHotspotActive = true
            SharedFieldServerHost.syncHotspotState(applicationContext, true, activeHotspotSsid)
            return
        }
        if (!hasHotspotPermission()) {
            if (notifyOnError) {
                NomadNotifications.postAlert(
                    applicationContext,
                    NOTIF_ID_SERVER_ALERT,
                    "Hotspot permission needed",
                    "Allow Nearby Wi-Fi Devices (or Location) to keep the local hotspot active."
                )
            }
            return
        }
        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return
        runCatching {
            wm.startLocalOnlyHotspot(
                object : WifiManager.LocalOnlyHotspotCallback() {
                    override fun onStarted(reservation: WifiManager.LocalOnlyHotspotReservation?) {
                        hotspotReservation = reservation
                        isHotspotActive = reservation != null
                        val ssid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            reservation?.softApConfiguration?.ssid
                        } else {
                            @Suppress("DEPRECATION")
                            reservation?.wifiConfiguration?.SSID
                        }?.trim('"').orEmpty()
                        activeHotspotSsid = ssid
                        SharedFieldServerHost.syncHotspotState(applicationContext, isHotspotActive, ssid)
                        if (isRunning) {
                            val sub = if (ssid.isNotBlank()) "Hotspot ON ($ssid) · Always awake" else "Hotspot ON · Always awake"
                            currentSubtitle = sub
                            promoteToForeground(currentTitle, sub)
                        }
                    }

                    override fun onStopped() {
                        hotspotReservation = null
                        isHotspotActive = false
                        activeHotspotSsid = ""
                        SharedFieldServerHost.syncHotspotState(applicationContext, false, "")
                    }

                    override fun onFailed(reason: Int) {
                        hotspotReservation = null
                        isHotspotActive = false
                        activeHotspotSsid = ""
                        SharedFieldServerHost.syncHotspotState(applicationContext, false, "")
                        if (notifyOnError) {
                            val msg = when (reason) {
                                WifiManager.LocalOnlyHotspotCallback.ERROR_TETHERING_DISALLOWED ->
                                    "Device policy disallows local hotspot; Wi-Fi lock remains active."
                                WifiManager.LocalOnlyHotspotCallback.ERROR_INCOMPATIBLE_MODE ->
                                    "Disable existing tether/airplane mode first; Wi-Fi lock remains active."
                                else -> "Hotspot unavailable (code $reason); Wi-Fi lock remains active."
                            }
                            NomadNotifications.postAlert(applicationContext, NOTIF_ID_SERVER_ALERT, "Hotspot standby", msg)
                        }
                    }
                },
                mainHandler
            )
        }.onFailure {
            isHotspotActive = false
            activeHotspotSsid = ""
            SharedFieldServerHost.syncHotspotState(applicationContext, false, "")
        }
    }

    private fun stopLocalHotspot() {
        runCatching { hotspotReservation?.close() }
        hotspotReservation = null
        isHotspotActive = false
        activeHotspotSsid = ""
        SharedFieldServerHost.syncHotspotState(applicationContext, false, "")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        acquirePowerAndWifiLocks()
        when (intent?.action) {
            ACTION_STOP -> {
                val cb = NomadServiceBridge.onStopServer
                if (cb != null) {
                    cb.invoke()
                } else {
                    val server = SharedFieldServerHost.existing()
                    server?.stop()
                    val st = server?.status?.value ?: NomadServerStatus(isRunning = false)
                    SharedFieldServerHost.syncWidgetSnapshot(applicationContext, st)
                }
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
            ACTION_ENABLE_HOTSPOT -> {
                if (isRunning) {
                    promoteToForeground(currentTitle, currentSubtitle)
                    startLocalHotspotIfPermitted(notifyOnError = true)
                }
                return START_STICKY
            }
            ACTION_DISABLE_HOTSPOT -> {
                stopLocalHotspot()
                if (isRunning) {
                    currentSubtitle = "Open on local Wi-Fi · Lock active"
                    promoteToForeground(currentTitle, currentSubtitle)
                }
                return START_STICKY
            }
            ACTION_TOGGLE -> {
                // Immediately enter foreground on Android 8+ before async Room/DataStore access
                if (!promoteToForeground("Campo Libre Server", "Updating local Wi-Fi server…")) {
                    return START_NOT_STICKY
                }
                serviceScope.launch {
                    val server = SharedFieldServerHost.getOrCreate(applicationContext)
                    if (server.status.value.isRunning) {
                        server.stop()
                        stopLocalHotspot()
                        SharedFieldServerHost.syncWidgetSnapshot(applicationContext, server.status.value)
                        stopForegroundAndSelf()
                    } else {
                        val cfg = SharedFieldServerHost.loadConfig(applicationContext)
                        if (cfg.lockEnabled && !cfg.hasPassword) {
                            NomadNotifications.postAlert(
                                applicationContext,
                                NOTIF_ID_SERVER_ALERT,
                                "Server password required",
                                "Set a password in Settings before starting in locked mode."
                            )
                            SharedFieldServerHost.syncWidgetSnapshot(applicationContext, server.status.value)
                            stopForegroundAndSelf()
                        } else {
                            val res = server.start(cfg)
                            res.onSuccess { st ->
                                isRunning = true
                                currentTitle = "${cfg.serverName} · ${st.url}"
                                currentSubtitle = if (cfg.isPasswordLocked) "Locked · Wi-Fi always on" else "Wi-Fi & hotspot lock active"
                                promoteToForeground(title = currentTitle, subtitle = currentSubtitle)
                                if (SharedFieldServerHost.isHotspotAlwaysOnPreferred(applicationContext)) {
                                    mainHandler.post { startLocalHotspotIfPermitted(notifyOnError = false) }
                                }
                                SharedFieldServerHost.syncWidgetSnapshot(applicationContext, st)
                            }.onFailure { err ->
                                NomadNotifications.postAlert(
                                    applicationContext,
                                    NOTIF_ID_SERVER_ALERT,
                                    "Could not start LAN server",
                                    err.message ?: "Port ${cfg.port} may already be in use."
                                )
                                SharedFieldServerHost.syncWidgetSnapshot(applicationContext, server.status.value)
                                stopForegroundAndSelf()
                            }
                        }
                    }
                }
                return START_STICKY
            }
        }

        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "Campo Libre Server active"
        val subtitle = intent?.getStringExtra(EXTRA_SUBTITLE) ?: "Sharing library on local Wi-Fi"
        currentTitle = title
        currentSubtitle = subtitle
        if (!promoteToForeground(title, subtitle)) {
            return START_NOT_STICKY
        }
        isRunning = true
        if (SharedFieldServerHost.isHotspotAlwaysOnPreferred(applicationContext)) {
            startLocalHotspotIfPermitted(notifyOnError = false)
        }
        return START_STICKY
    }

    private fun promoteToForeground(title: String, subtitle: String): Boolean {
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

        return runCatching {
            ServiceCompat.startForeground(this, NOTIF_ID_SERVER, notification, fgsType)
        }.onFailure {
            stopSelf()
        }.isSuccess
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        SharedFieldServerHost.stopIfRunning()
        stopForegroundAndSelf()
    }

    override fun onDestroy() {
        isRunning = false
        serviceScope.cancel()
        releasePowerAndWifiLocks()
        super.onDestroy()
    }

    private fun stopForegroundAndSelf() {
        isRunning = false
        releasePowerAndWifiLocks()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        const val ACTION_STOP = "com.example.action.SERVER_STOP"
        const val ACTION_TOGGLE = "com.example.action.SERVER_TOGGLE"
        const val ACTION_ENABLE_HOTSPOT = "com.example.action.SERVER_HOTSPOT_ENABLE"
        const val ACTION_DISABLE_HOTSPOT = "com.example.action.SERVER_HOTSPOT_DISABLE"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_SUBTITLE = "subtitle"
        const val NOTIF_ID_SERVER = 4109
        private const val NOTIF_ID_SERVER_ALERT = 4110

        @Volatile private var isRunning = false
        @Volatile var isHotspotActive: Boolean = false
            private set
        @Volatile var activeHotspotSsid: String = ""
            private set

        fun toggleFromWidget(context: Context) {
            val intent = Intent(context, NomadServerService::class.java).apply {
                action = ACTION_TOGGLE
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun setHotspotActive(context: Context, enable: Boolean) {
            if (!isRunning) return
            val intent = Intent(context, NomadServerService::class.java).apply {
                action = if (enable) ACTION_ENABLE_HOTSPOT else ACTION_DISABLE_HOTSPOT
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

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
