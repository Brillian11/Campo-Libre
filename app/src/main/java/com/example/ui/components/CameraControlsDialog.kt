package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Grid3x3
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Iso
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.MonoFontFamily

enum class CameraGridMode(val label: String) {
    OFF("Off"),
    RULE_OF_THIRDS("3×3"),
    FOUR_BY_FOUR("4×4"),
    GOLDEN("Golden"),
    CROSSHAIR("Cross")
}

enum class CameraVideoQuality(val label: String) {
    FHD("1080p"),
    HD("720p"),
    SD("480p")
}

data class CameraCaptureSettings(
    val iso: Int? = null,
    val exposureIndex: Int = 0,
    val timerSec: Int = 0,
    val gridMode: CameraGridMode = CameraGridMode.OFF,
    val showLevel: Boolean = false,
    val videoQuality: CameraVideoQuality = CameraVideoQuality.HD
) {
    val hasActiveOverride: Boolean
        get() = iso != null ||
            exposureIndex != 0 ||
            timerSec > 0 ||
            gridMode != CameraGridMode.OFF ||
            showLevel

    companion object {
        val ISO_OPTIONS: List<Int?> = listOf(null, 100, 200, 400, 800, 1600, 3200)
        val TIMER_OPTIONS: List<Int> = listOf(0, 3, 5, 10)
        val DEFAULT = CameraCaptureSettings()
    }
}

object CameraCaptureSettingsStore {
    private const val PREFS_NAME = "field_camera_capture_prefs"

    fun load(context: Context): CameraCaptureSettings {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val gridName = p.getString("grid_mode", CameraGridMode.OFF.name)
        val qualityName = p.getString("video_quality", CameraVideoQuality.HD.name)
        val rawIso = p.getInt("iso", -1)
        return CameraCaptureSettings(
            iso = rawIso.takeIf { it > 0 },
            exposureIndex = 0,
            timerSec = p.getInt("timer_sec", 0).takeIf { it in CameraCaptureSettings.TIMER_OPTIONS } ?: 0,
            gridMode = runCatching { CameraGridMode.valueOf(gridName ?: "") }.getOrDefault(CameraGridMode.OFF),
            showLevel = p.getBoolean("show_level", false),
            videoQuality = runCatching { CameraVideoQuality.valueOf(qualityName ?: "") }.getOrDefault(CameraVideoQuality.HD)
        )
    }

    fun save(context: Context, settings: CameraCaptureSettings) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putInt("iso", settings.iso ?: -1)
            .putInt("timer_sec", settings.timerSec)
            .putString("grid_mode", settings.gridMode.name)
            .putBoolean("show_level", settings.showLevel)
            .putString("video_quality", settings.videoQuality.name)
            .apply()
    }
}

@Composable
fun CameraControlsDialog(
    settings: CameraCaptureSettings,
    supportedIsoRange: IntRange?,
    onSettingsChange: (CameraCaptureSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val isoChoices = remember(supportedIsoRange) {
        listOf<Int?>(null) + resolveIsoStops(supportedIsoRange)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF0E1714),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .heightIn(max = 600.dp)
                .testTag("camera_controls_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Camera Controls",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = "ISO, self-timer, grid & video quality",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8)
                        )
                    }
                    if (settings.hasActiveOverride || settings.videoQuality != CameraVideoQuality.HD) {
                        TextButton(
                            onClick = { onSettingsChange(CameraCaptureSettings.DEFAULT) },
                            modifier = Modifier.testTag("camera_controls_reset_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = "Reset camera controls",
                                tint = Color(0xFFFCD34D),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Reset",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFFCD34D)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("camera_controls_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close camera controls",
                            tint = Color.White
                        )
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // ISO Sensitivity — Exposure (EV) control lives on the viewfinder focus slider
                    ControlSectionLabel(
                        icon = Icons.Rounded.Iso,
                        title = "ISO Sensitivity",
                        trailing = settings.iso?.let { "ISO $it" } ?: "AUTO"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        isoChoices.forEach { stop ->
                            ControlChoicePill(
                                label = stop?.toString() ?: "Auto",
                                selected = settings.iso == stop,
                                testTag = "camera_iso_${stop ?: "auto"}",
                                onClick = {
                                    onSettingsChange(
                                        settings.copy(
                                            iso = stop,
                                            exposureIndex = if (stop != null) 0 else settings.exposureIndex
                                        )
                                    )
                                }
                            )
                        }
                    }

                    // Self-Timer
                    ControlSectionLabel(
                        icon = Icons.Rounded.Timer,
                        title = "Self-Timer",
                        trailing = if (settings.timerSec > 0) "${settings.timerSec}s" else "OFF"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CameraCaptureSettings.TIMER_OPTIONS.forEach { sec ->
                            ControlChoicePill(
                                label = if (sec == 0) "Off" else "${sec}s",
                                selected = settings.timerSec == sec,
                                testTag = "camera_timer_$sec",
                                modifier = Modifier.weight(1f),
                                onClick = { onSettingsChange(settings.copy(timerSec = sec)) }
                            )
                        }
                    }

                    // Composition Grid
                    ControlSectionLabel(
                        icon = Icons.Rounded.Grid3x3,
                        title = "Grid Overlay",
                        trailing = settings.gridMode.label.uppercase()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CameraGridMode.entries.forEach { mode ->
                            ControlChoicePill(
                                label = mode.label,
                                selected = settings.gridMode == mode,
                                testTag = "camera_grid_${mode.name.lowercase()}",
                                onClick = { onSettingsChange(settings.copy(gridMode = mode)) }
                            )
                        }
                    }

                    // Video Quality
                    ControlSectionLabel(
                        icon = Icons.Rounded.HighQuality,
                        title = "Video Quality",
                        trailing = settings.videoQuality.label
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CameraVideoQuality.entries.forEach { q ->
                            ControlChoicePill(
                                label = q.label,
                                selected = settings.videoQuality == q,
                                testTag = "camera_video_q_${q.name.lowercase()}",
                                modifier = Modifier.weight(1f),
                                onClick = { onSettingsChange(settings.copy(videoQuality = q)) }
                            )
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                    // Spirit Level Toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("camera_level_toggle_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Straighten,
                            contentDescription = null,
                            tint = if (settings.showLevel) Color(0xFFFBBF24) else Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Horizon Spirit Level",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                            Text(
                                text = "Show live tilt angle line on viewfinder",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF94A3B8)
                            )
                        }
                        Switch(
                            checked = settings.showLevel,
                            onCheckedChange = { onSettingsChange(settings.copy(showLevel = it)) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF1F1300),
                                checkedTrackColor = Color(0xFFF59E0B),
                                uncheckedThumbColor = Color(0xFF94A3B8),
                                uncheckedTrackColor = Color(0xFF1E293B)
                            ),
                            modifier = Modifier.testTag("camera_level_switch")
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
private fun ControlSectionLabel(
    icon: ImageVector,
    title: String,
    trailing: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xFFFCD34D),
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = trailing,
            fontFamily = MonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFFCD34D)
        )
    }
}

@Composable
private fun ControlChoicePill(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Color(0xFFF59E0B) else Color.White.copy(alpha = 0.08f),
        border = BorderStroke(
            width = 0.8.dp,
            color = if (selected) Color(0xFFFCD34D) else Color.White.copy(alpha = 0.16f)
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                fontFamily = MonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color(0xFF1F1300) else Color.White,
                maxLines = 1
            )
        }
    }
}
