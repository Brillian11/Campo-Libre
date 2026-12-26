package com.example.core

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import coil.imageLoader
import com.example.ui.components.clearLibraryThumbnailMemoryCache

data class MaxModeActivationResult(
    val notificationsPaused: Boolean,
    val needsDndPermission: Boolean,
    val freedHeapMb: Float
)

/**
 * Manages real, Android-compliant resource focus for local AI Max Mode:
 * - Pauses non-critical notifications using official Do Not Disturb policy access (when granted)
 *   and restores the user's exact previous interruption filter when deactivated.
 * - Clears in-app image & thumbnail memory caches and hints GC to reclaim app heap.
 * - Exposes shortcuts to Android's DND access and Apps settings so the user can close heavy apps.
 *
 * Note: Standard Android apps cannot force-kill other apps or throttle OS system processes.
 */
object MaxModeController {

    private var savedInterruptionFilter: Int? = null
    private var didPauseNotifications: Boolean = false

    fun hasDndAccess(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        return nm.isNotificationPolicyAccessGranted
    }

    fun activate(context: Context): MaxModeActivationResult {
        val runtime = Runtime.getRuntime()
        val beforeUsed = runtime.totalMemory() - runtime.freeMemory()

        // Clear all in-app bitmap & image caches to maximize free RAM for llama.cpp
        runCatching { context.imageLoader.memoryCache?.clear() }
        runCatching { clearLibraryThumbnailMemoryCache() }
        runCatching { System.gc() }

        val afterUsed = runtime.totalMemory() - runtime.freeMemory()
        val freedMb = ((beforeUsed - afterUsed).coerceAtLeast(0L)) / (1024f * 1024f)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val hasPolicy = nm?.isNotificationPolicyAccessGranted == true
        var paused = false
        if (hasPolicy && nm != null) {
            runCatching {
                if (!didPauseNotifications) {
                    savedInterruptionFilter = nm.currentInterruptionFilter
                }
                // Priority-only/alarms keeps alarms safe while silencing distracting alerts
                if (nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_PRIORITY &&
                    nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_NONE &&
                    nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALARMS
                ) {
                    nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                    didPauseNotifications = true
                    paused = true
                } else {
                    paused = true
                }
            }
        }

        return MaxModeActivationResult(
            notificationsPaused = paused,
            needsDndPermission = !hasPolicy,
            freedHeapMb = freedMb
        )
    }

    fun deactivate(context: Context) {
        if (!didPauseNotifications) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val restoreFilter = savedInterruptionFilter
        if (nm != null && restoreFilter != null && nm.isNotificationPolicyAccessGranted) {
            runCatching { nm.setInterruptionFilter(restoreFilter) }
        }
        didPauseNotifications = false
        savedInterruptionFilter = null
    }

    private fun launchFirstResolvable(context: Context, intents: List<Intent>) {
        val pm = context.packageManager
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(pm) != null) {
                if (runCatching { context.startActivity(intent) }.isSuccess) return
            }
        }
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun openDndAccessSettings(context: Context) {
        launchFirstResolvable(
            context,
            listOf(
                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            )
        )
    }

    fun openAppManagementSettings(context: Context) {
        launchFirstResolvable(
            context,
            listOf(
                Intent(Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS),
                Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS),
                Intent(Settings.ACTION_APPLICATION_SETTINGS)
            )
        )
    }

    fun openThisAppDetailsSettings(context: Context) {
        launchFirstResolvable(
            context,
            listOf(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = android.net.Uri.fromParts("package", context.packageName, null)
                },
                Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS)
            )
        )
    }

    fun openBatteryOptimizationSettings(context: Context) {
        launchFirstResolvable(
            context,
            listOf(
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = android.net.Uri.fromParts("package", context.packageName, null)
                }
            )
        )
    }
}
