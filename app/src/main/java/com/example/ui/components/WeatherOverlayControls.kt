package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Cyclone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import com.example.core.GeoMath
import com.example.core.HazardCategory
import com.example.core.HazardEvent
import com.example.core.LocationInfoClient
import com.example.core.MeasurementUnit
import com.example.core.WeatherCachePayload
import com.example.core.WeatherCacheStatus
import com.example.core.WeatherOverlayMode
import com.example.core.WeatherRasterEngine
import com.example.core.WeatherSpotReadout
import com.example.core.WeatherSubModeSelection
import com.example.core.WeatherUnit
import com.example.core.WindSubMode
import com.example.core.TempSubMode
import com.example.core.HumiditySubMode
import com.example.ui.theme.LocalMeasurementUnit
import com.example.ui.theme.LocalWeatherUnit
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val CyclonePink = Color(0xFFEC4899)
private val WildfireOrange = Color(0xFFFF5722)

/**
 * Left-side collapsible stacked list of weather forecast & atmospheric overlays,
 * triggered by the weather chip integrated next to the compass inside the top-left pill.
 */
@Composable
fun WeatherSideLayerStack(
    expanded: Boolean,
    overlayMode: WeatherOverlayMode,
    isLoading: Boolean,
    cacheStatus: WeatherCacheStatus,
    onSelectOverlay: (WeatherOverlayMode) -> Unit,
    onRefreshNow: () -> Unit,
    onOpenDetailsSheet: () -> Unit,
    modifier: Modifier = Modifier,
    subModes: WeatherSubModeSelection = WeatherSubModeSelection(),
    onSelectWindSubMode: (WindSubMode) -> Unit = {},
    onSelectTempSubMode: (TempSubMode) -> Unit = {},
    onSelectHumiditySubMode: (HumiditySubMode) -> Unit = {}
) {
    val hasActiveOverlay = overlayMode != WeatherOverlayMode.NONE

    // Stacked vertical list of weather forecast overlay layers
    AnimatedVisibility(
        visible = expanded,
        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.93f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
            shadowElevation = 6.dp,
            modifier = Modifier
                .width(194.dp)
                .testTag("weather_side_layer_stack")
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                // Primary Weather button at top of forecast layer list (opens Weather dashboard)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenDetailsSheet() }
                        .testTag("weather_stack_weather_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 9.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WbSunny,
                            contentDescription = null,
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Weather",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = "Weather details & forecast",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                )

                // Forecast overlay layers (Clouds lives in Map Overlays; tapping active turns it off)
                WeatherOverlayMode.entries
                    .filter { it != WeatherOverlayMode.NONE && it != WeatherOverlayMode.CLOUDS }
                    .forEach { mode ->
                        val selected = mode == overlayMode
                        WeatherSideStackItem(
                            label = mode.label,
                            icon = overlayIcon(mode),
                            selected = selected,
                            accentColor = MaterialTheme.colorScheme.primary,
                            badgeText = if (selected) "ON" else null,
                            testTag = "weather_stack_mode_${mode.name.lowercase(Locale.US)}",
                            onClick = {
                                onSelectOverlay(if (selected) WeatherOverlayMode.NONE else mode)
                            }
                        )
                        if (selected && (mode == WeatherOverlayMode.WIND || mode == WeatherOverlayMode.TEMP || mode == WeatherOverlayMode.HUMIDITY)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, top = 1.dp, bottom = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                when (mode) {
                                    WeatherOverlayMode.WIND -> WindSubMode.entries.forEach { sub ->
                                        WeatherSideSubModeItem(
                                            label = sub.label,
                                            selected = sub == subModes.wind,
                                            accentColor = MaterialTheme.colorScheme.primary,
                                            testTag = "weather_submode_wind_${sub.name.lowercase(Locale.US)}",
                                            onClick = { onSelectWindSubMode(sub) }
                                        )
                                    }
                                    WeatherOverlayMode.TEMP -> TempSubMode.entries.forEach { sub ->
                                        WeatherSideSubModeItem(
                                            label = sub.label,
                                            selected = sub == subModes.temp,
                                            accentColor = MaterialTheme.colorScheme.primary,
                                            testTag = "weather_submode_temp_${sub.name.lowercase(Locale.US)}",
                                            onClick = { onSelectTempSubMode(sub) }
                                        )
                                    }
                                    WeatherOverlayMode.HUMIDITY -> HumiditySubMode.entries.forEach { sub ->
                                        WeatherSideSubModeItem(
                                            label = sub.shortLabel,
                                            selected = sub == subModes.humidity,
                                            accentColor = MaterialTheme.colorScheme.primary,
                                            testTag = "weather_submode_humidity_${sub.name.lowercase(Locale.US)}",
                                            onClick = { onSelectHumiditySubMode(sub) }
                                        )
                                    }
                                    else -> Unit
                                }
                            }
                        }
                    }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                )

                // Quick actions: Refresh & Cache details sheet
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onOpenDetailsSheet()
                            }
                            .testTag("weather_stack_details_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Forecast",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = onRefreshNow,
                        enabled = !isLoading,
                        modifier = Modifier.testTag("weather_stack_refresh_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh weather data",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (cacheStatus.exists || hasActiveOverlay) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (cacheStatus.exists) cacheStatus.ageLabel() else "Live only",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (cacheStatus.exists) NomadTheme.colors.ok else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (hasActiveOverlay) {
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        onSelectOverlay(WeatherOverlayMode.NONE)
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                    .testTag("weather_stack_clear_all")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherSideStackItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accentColor: Color,
    badgeText: String?,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accentColor.copy(alpha = 0.22f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, accentColor.copy(alpha = 0.75f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (badgeText != null) {
                Surface(
                    shape = CircleShape,
                    color = if (selected) accentColor else accentColor.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = badgeText,
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (selected) Color.White else accentColor,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherSideSubModeItem(
    label: String,
    selected: Boolean,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accentColor.copy(alpha = 0.16f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WeatherLayersSheet(
    overlayMode: WeatherOverlayMode,
    showWildfires: Boolean,
    showCyclones: Boolean,
    autoCacheEnabled: Boolean,
    isLoading: Boolean,
    payload: WeatherCachePayload?,
    cacheStatus: WeatherCacheStatus,
    hourOffset: Int,
    userLat: Double,
    userLon: Double,
    onSelectOverlay: (WeatherOverlayMode) -> Unit,
    onToggleWildfires: () -> Unit,
    onToggleCyclones: () -> Unit,
    onToggleAutoCache: () -> Unit,
    onRefreshNow: () -> Unit,
    onClearCache: () -> Unit,
    onFocusHazard: (HazardEvent) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val unit = LocalMeasurementUnit.current
    val weatherUnit = LocalWeatherUnit.current

    val cyclones = remember(payload?.hazards, userLat, userLon) {
        payload?.hazards.orEmpty()
            .filter { it.category == HazardCategory.CYCLONE }
            .sortedBy { GeoMath.haversineKm(userLat, userLon, it.latitude, it.longitude) }
    }
    val wildfires = remember(payload?.hazards, userLat, userLon) {
        payload?.hazards.orEmpty()
            .filter { it.category == HazardCategory.WILDFIRE }
            .sortedBy { GeoMath.haversineKm(userLat, userLon, it.latitude, it.longitude) }
    }

    // Center grid point for the 24h forecast strip
    val centerPoint = remember(payload?.gridPoints, userLat, userLon) {
        payload?.gridPoints?.minByOrNull { GeoMath.haversineKm(userLat, userLon, it.latitude, it.longitude) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Weather & Hazards",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "Forecast grid, radar, AQI, wildfires & cyclone tracks",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefreshNow,
                    enabled = !isLoading,
                    modifier = Modifier.testTag("weather_refresh_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh weather data")
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close weather layers")
                }
            }

            // Weather Overlay selector grid
            Text(
                text = "Weather overlay layer",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WeatherOverlayMode.entries.forEach { mode ->
                    val selected = mode == overlayMode
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            if (selected) 1.5.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectOverlay(mode) }
                            .testTag("weather_mode_${mode.name.lowercase(Locale.US)}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = overlayIcon(mode),
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = mode.shortLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Hazards toggles: Cyclones & Wildfires
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = showCyclones,
                    onClick = onToggleCyclones,
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Cyclone,
                            contentDescription = null,
                            tint = if (showCyclones) CyclonePink else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = "Cyclones (${cyclones.size})",
                            maxLines = 1
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("toggle_hazard_cyclones")
                )
                FilterChip(
                    selected = showWildfires,
                    onClick = onToggleWildfires,
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = if (showWildfires) WildfireOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = "Wildfires (${wildfires.size})",
                            maxLines = 1
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("toggle_hazard_wildfires")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            // Auto-cache weather prediction card
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (cacheStatus.exists) Icons.Rounded.CloudDone else Icons.Rounded.CloudDownload,
                                contentDescription = null,
                                tint = if (autoCacheEnabled) NomadTheme.colors.ok else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Auto-cache predictions",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = buildString {
                                        if (cacheStatus.exists) {
                                            append("Cached ${cacheStatus.ageLabel()}")
                                            if (cacheStatus.sizeBytes > 0L) {
                                                append(" · ${OfflineMapEstimator.formatBytes(cacheStatus.sizeBytes)}")
                                            }
                                            append(" · Ready offline")
                                        } else {
                                            append("Save 72h forecast, AQI & hazards for offline use")
                                        }
                                    },
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (cacheStatus.exists) NomadTheme.colors.ok else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = autoCacheEnabled,
                            onCheckedChange = { onToggleAutoCache() },
                            modifier = Modifier.testTag("weather_auto_cache_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRefreshNow,
                            enabled = !isLoading,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f).testTag("weather_cache_now_button")
                        ) {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(if (isLoading) "Caching…" else "Cache Now", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onClearCache,
                            enabled = cacheStatus.exists && !isLoading,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f).testTag("weather_clear_cache_button")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Clear", maxLines = 1)
                        }
                    }
                }
            }

            // Local 24h forecast strip (cached offline!)
            if (centerPoint != null && centerPoint.timesIso.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Local forecast (next 24h)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val indices = (0 until minOf(centerPoint.timesIso.size, 25) step 3)
                        indices.forEach { idx ->
                            val isNow = idx == hourOffset
                            val timeShort = centerPoint.timesIso.getOrNull(idx)?.substringAfter('T')?.take(5) ?: "+${idx}h"
                            val tC = centerPoint.tempC.getOrNull(idx)
                            val tempLabel = tC?.let { weatherUnit.formatTempShort(it) } ?: "—"
                            val prob = centerPoint.precipProbPct.getOrNull(idx)
                            val wind = centerPoint.windKmh.getOrNull(idx)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isNow) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    1.dp,
                                    if (isNow) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = if (idx == 0) "Now" else timeShort,
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = tempLabel,
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${prob ?: 0}% rain",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NomadTheme.colors.info
                                    )
                                    Text(
                                        text = wind?.let { weatherUnit.formatWind(it) } ?: "—",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Active Cyclones list
            if (cyclones.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Active cyclones & severe storms",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = CyclonePink
                    )
                    cyclones.take(6).forEach { storm ->
                        val distKm = GeoMath.haversineKm(userLat, userLon, storm.latitude, storm.longitude)
                        HazardListRow(
                            event = storm,
                            distanceLabel = GeoMath.formatDistance(distKm, unit),
                            accent = CyclonePink,
                            icon = Icons.Rounded.Cyclone,
                            onClick = {
                                onFocusHazard(storm)
                                onDismiss()
                            }
                        )
                    }
                }
            }

            // Active Wildfires list
            if (wildfires.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Nearest active wildfires",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = WildfireOrange
                    )
                    wildfires.take(6).forEach { fire ->
                        val distKm = GeoMath.haversineKm(userLat, userLon, fire.latitude, fire.longitude)
                        HazardListRow(
                            event = fire,
                            distanceLabel = GeoMath.formatDistance(distKm, unit),
                            accent = WildfireOrange,
                            icon = Icons.Rounded.LocalFireDepartment,
                            onClick = {
                                onFocusHazard(fire)
                                onDismiss()
                            }
                        )
                    }
                }
            }

            Text(
                text = "Sources: Open-Meteo (forecast & AQI), RainViewer (radar), NASA EONET (cyclones & wildfires).",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HazardListRow(
    event: HazardEvent,
    distanceLabel: String,
    accent: Color,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val magText = event.magnitudeValue?.let { "${it.toInt()} ${event.magnitudeUnit.orEmpty()}" }.orEmpty()
                val pts = if (event.category == HazardCategory.CYCLONE && event.trackPoints.size >= 2) {
                    "${event.trackPoints.size} track pts"
                } else ""
                Text(
                    text = listOf(distanceLabel, magText, pts).filter { it.isNotBlank() }.joinToString(" · "),
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Compact bottom ruler timeline scrubber shown when a weather/radar overlay is active.
 * Keeps the amber indicator needle fixed at the exact horizontal center while the user
 * drags the ruler of exact device-local timestamps left and right underneath it.
 */
@Composable
fun WeatherTimelineBar(
    mode: WeatherOverlayMode,
    hourOffset: Int,
    maxHourOffset: Int,
    radarFrameTimesMs: List<Long> = emptyList(),
    radarForecastStartIdx: Int = Int.MAX_VALUE,
    isPlaying: Boolean,
    isLoading: Boolean,
    cacheStatus: WeatherCacheStatus,
    onHourChange: (Int) -> Unit,
    onTogglePlay: () -> Unit,
    onOpenSheet: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val is24h = remember(context) { DateFormat.is24HourFormat(context) }
    val timeOnlyFmt = remember(is24h) {
        SimpleDateFormat(if (is24h) "HH:mm" else "h:mm a", Locale.getDefault())
    }
    val shortTickFmt = remember(is24h) {
        SimpleDateFormat(if (is24h) "HH:mm" else "ha", Locale.getDefault())
    }
    val dayShortFmt = remember { SimpleDateFormat("EEE", Locale.getDefault()) }

    val baseHourMs = remember(mode, maxHourOffset) {
        (System.currentTimeMillis() / 3_600_000L) * 3_600_000L
    }
    val todayDayKey = remember {
        Calendar.getInstance().let { "${it.get(Calendar.YEAR)}-${it.get(Calendar.DAY_OF_YEAR)}" }
    }
    val isRadarMode = mode == WeatherOverlayMode.RADAR && radarFrameTimesMs.isNotEmpty()
    val effectiveMax = if (isRadarMode) radarFrameTimesMs.lastIndex else maxHourOffset.coerceAtLeast(0)
    val clampedStep = hourOffset.coerceIn(0, effectiveMax)

    val stepEpochMs: (Int) -> Long = remember(isRadarMode, radarFrameTimesMs, baseHourMs) {
        { idx ->
            if (isRadarMode) {
                radarFrameTimesMs.getOrElse(idx.coerceIn(0, radarFrameTimesMs.lastIndex)) { baseHourMs }
            } else {
                baseHourMs + idx * 3_600_000L
            }
        }
    }

    val selectedMs = if (!isRadarMode && clampedStep == 0) System.currentTimeMillis() else stepEpochMs(clampedStep)
    val selectedCal = remember(selectedMs) { Calendar.getInstance().apply { timeInMillis = selectedMs } }
    val selectedDayKey = "${selectedCal.get(Calendar.YEAR)}-${selectedCal.get(Calendar.DAY_OF_YEAR)}"
    val isNowForecast = !isRadarMode && clampedStep == 0
    val isRadarForecast = isRadarMode && clampedStep >= radarForecastStartIdx
    val badgeLabel = buildString {
        when {
            isNowForecast -> append("Now · ")
            selectedDayKey == todayDayKey -> append("Today · ")
            else -> append("${dayShortFmt.format(Date(selectedMs))} · ")
        }
        append(timeOnlyFmt.format(Date(selectedMs)))
        if (isRadarForecast) append(" fc")
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("weather_timeline_bar"),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
        shadowElevation = 5.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenSheet)
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = overlayIcon(mode),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isRadarForecast) NomadTheme.colors.infoContainer
                        else MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = badgeLabel,
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isRadarForecast) NomadTheme.colors.info
                            else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            maxLines = 1
                        )
                    }
                    if (cacheStatus.exists) {
                        Text(
                            text = cacheStatus.ageLabel(),
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = NomadTheme.colors.ok,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (effectiveMax > 0) {
                    IconButton(onClick = onTogglePlay, modifier = Modifier.testTag("weather_timeline_play")) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause forecast loop" else "Play forecast loop",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("weather_timeline_close")) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Turn off weather overlay",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (effectiveMax > 0) {
                WeatherRulerTimeline(
                    currentStep = clampedStep,
                    maxStep = effectiveMax,
                    isRadarMode = isRadarMode,
                    radarForecastStartIdx = radarForecastStartIdx,
                    stepEpochMs = stepEpochMs,
                    shortTickFmt = shortTickFmt,
                    dayShortFmt = dayShortFmt,
                    onStepChange = onHourChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weather_timeline_slider")
                )
            }
        }
    }
}

@Composable
private fun WeatherRulerTimeline(
    currentStep: Int,
    maxStep: Int,
    isRadarMode: Boolean,
    radarForecastStartIdx: Int,
    stepEpochMs: (Int) -> Long,
    shortTickFmt: SimpleDateFormat,
    dayShortFmt: SimpleDateFormat,
    onStepChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val tickSpacingPx = remember(density, isRadarMode) {
        with(density) { (if (isRadarMode) 30.dp else 18.dp).toPx() }
    }
    var dragStep by remember(maxStep) { mutableFloatStateOf(currentStep.toFloat()) }
    var isDragging by remember(maxStep) { mutableStateOf(false) }
    LaunchedEffect(currentStep, isDragging) {
        if (!isDragging && abs(dragStep - currentStep.toFloat()) >= 0.6f) {
            dragStep = currentStep.toFloat()
        }
    }
    val latestOnChange by rememberUpdatedState(onStepChange)
    val latestMax by rememberUpdatedState(maxStep)
    val latestCurrentStep by rememberUpdatedState(currentStep)

    val pointerColor = MaterialTheme.colorScheme.primary
    val majorTickColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
    val minorTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val forecastTint = NomadTheme.colors.info
    val trackBgColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.55f)
    val labelTextColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val midnightTextColor = MaterialTheme.colorScheme.primary.toArgb()
    val labelTextSizePx = with(density) { 10.dp.toPx() }

    val textPaint = remember(labelTextColor, labelTextSizePx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = labelTextColor
            textSize = labelTextSizePx
            textAlign = Paint.Align.CENTER
            typeface = Typeface.MONOSPACE
        }
    }
    val midnightPaint = remember(midnightTextColor, labelTextSizePx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = midnightTextColor
            textSize = labelTextSizePx
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    Box(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(trackBgColor)
            .pointerInput(tickSpacingPx, maxStep) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                    },
                    onDragEnd = {
                        isDragging = false
                        val snapped = dragStep.roundToInt().coerceIn(0, latestMax)
                        dragStep = snapped.toFloat()
                        if (snapped != latestCurrentStep) {
                            latestOnChange(snapped)
                        }
                    },
                    onDragCancel = {
                        isDragging = false
                        val snapped = dragStep.roundToInt().coerceIn(0, latestMax)
                        dragStep = snapped.toFloat()
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val next = (dragStep - dragAmount / tickSpacingPx).coerceIn(0f, latestMax.toFloat())
                        dragStep = next
                        val snapped = next.roundToInt().coerceIn(0, latestMax)
                        if (snapped != latestCurrentStep) {
                            latestOnChange(snapped)
                        }
                    }
                )
            }
            .pointerInput(tickSpacingPx, maxStep) {
                detectTapGestures { offset ->
                    val centerX = size.width / 2f
                    val deltaSteps = (offset.x - centerX) / tickSpacingPx
                    val target = (dragStep + deltaSteps).roundToInt().coerceIn(0, latestMax)
                    dragStep = target.toFloat()
                    if (target != latestCurrentStep) {
                        latestOnChange(target)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(50.dp)) {
            val centerX = size.width / 2f
            val baseLineY = size.height - 20.dp.toPx()
            val labelY = size.height - 5.dp.toPx()

            // Subtle baseline across the ruler
            drawLine(
                color = minorTickColor.copy(alpha = 0.55f),
                start = Offset(0f, baseLineY),
                end = Offset(size.width, baseLineY),
                strokeWidth = 1.dp.toPx()
            )

            // Draw ticks & exact device-time labels scrolling behind the fixed center pointer
            val visibleHalf = (centerX / tickSpacingPx).toInt() + 3
            val startIdx = (dragStep.toInt() - visibleHalf).coerceAtLeast(0)
            val endIdx = (dragStep.toInt() + visibleHalf).coerceAtMost(maxStep)

            val tmpCal = Calendar.getInstance()
            val minLabelSpacingPx = 44.dp.toPx()
            var lastLabelX = Float.NEGATIVE_INFINITY
            for (i in startIdx..endIdx) {
                val x = centerX + (i - dragStep) * tickSpacingPx
                if (x < -40f || x > size.width + 40f) continue

                val epochMs = stepEpochMs(i)
                tmpCal.timeInMillis = epochMs
                val hourOfDay = tmpCal.get(Calendar.HOUR_OF_DAY)
                val isMidnight = !isRadarMode && hourOfDay == 0
                val isMajor = if (isRadarMode) i % 2 == 0 || i == maxStep else (hourOfDay % 6 == 0 || isMidnight)
                val isMedium = if (isRadarMode) true else (hourOfDay % 3 == 0)
                val isFutureRadar = isRadarMode && i >= radarForecastStartIdx

                val tickHeight = when {
                    isMidnight -> 22.dp.toPx()
                    isMajor -> 18.dp.toPx()
                    isMedium -> 12.dp.toPx()
                    else -> 7.dp.toPx()
                }
                val distFromCenter = abs(x - centerX)
                val fade = (1f - (distFromCenter / (centerX * 1.05f))).coerceIn(0.25f, 1f)
                val baseColor = when {
                    isMidnight -> pointerColor
                    isFutureRadar -> forecastTint
                    isMajor -> majorTickColor
                    else -> minorTickColor
                }
                drawLine(
                    color = baseColor.copy(alpha = baseColor.alpha * fade),
                    start = Offset(x, baseLineY - tickHeight),
                    end = Offset(x, baseLineY),
                    strokeWidth = (if (isMajor || isMidnight) 1.75.dp else 1.dp).toPx(),
                    cap = StrokeCap.Round
                )

                if (isMajor && (x - lastLabelX) >= minLabelSpacingPx) {
                    val label = if (isMidnight) {
                        dayShortFmt.format(Date(epochMs))
                    } else {
                        shortTickFmt.format(Date(epochMs))
                    }
                    val p = if (isMidnight) midnightPaint else textPaint
                    val origAlpha = p.alpha
                    p.alpha = (fade * 235f).toInt().coerceIn(50, 255)
                    drawContext.canvas.nativeCanvas.drawText(label, x, labelY, p)
                    p.alpha = origAlpha
                    lastLabelX = x
                }
            }

            // Fixed center pointer needle + downward triangle cap
            val needleTop = 4.dp.toPx()
            drawLine(
                color = pointerColor,
                start = Offset(centerX, needleTop + 4.dp.toPx()),
                end = Offset(centerX, baseLineY + 2.dp.toPx()),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            val tri = Path().apply {
                moveTo(centerX - 5.5.dp.toPx(), 1.dp.toPx())
                lineTo(centerX + 5.5.dp.toPx(), 1.dp.toPx())
                lineTo(centerX, 8.dp.toPx())
                close()
            }
            drawPath(tri, color = pointerColor)
        }
    }
}

@Composable
fun HazardEventDialog(
    event: HazardEvent,
    userLat: Double,
    userLon: Double,
    onZoomToTrack: (() -> Unit)?,
    onOpenLocationInfo: () -> Unit,
    onDismiss: () -> Unit
) {
    val unit = LocalMeasurementUnit.current
    val distKm = GeoMath.haversineKm(userLat, userLon, event.latitude, event.longitude)
    val accent = if (event.category == HazardCategory.CYCLONE) CyclonePink else WildfireOrange
    val dateClean = event.latestDateIso.replace('T', ' ').removeSuffix("Z").take(16)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (event.category == HazardCategory.CYCLONE) Icons.Rounded.Cyclone
                    else Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = accent
                )
                Text(event.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (event.category == HazardCategory.CYCLONE) "Active Cyclone / Severe Storm" else "Active Wildfire",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = accent
                )
                Text(
                    text = "${GeoMath.formatDistance(distKm, unit)} from you · ${GeoMath.formatCoord(event.latitude, event.longitude)}",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (event.magnitudeValue != null) {
                    Text(
                        text = "Magnitude: ${event.magnitudeValue.toInt()} ${event.magnitudeUnit.orEmpty()}",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (event.category == HazardCategory.CYCLONE && event.trackPoints.size >= 2) {
                    Text(
                        text = "Track history: ${event.trackPoints.size} recorded positions",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (dateClean.isNotBlank()) {
                    Text(
                        text = "Last update: $dateClean UTC",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "DMS: ${LocationInfoClient.formatDms(event.latitude, event.longitude)}",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onOpenLocationInfo()
                }
            ) {
                Text("Weather Info")
            }
        },
        dismissButton = {
            Row {
                if (onZoomToTrack != null) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onZoomToTrack()
                        }
                    ) {
                        Text("Full Track")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        }
    )
}

fun overlayIcon(mode: WeatherOverlayMode): ImageVector = when (mode) {
    WeatherOverlayMode.NONE -> Icons.Rounded.LayersClear
    WeatherOverlayMode.RADAR -> Icons.Rounded.Radar
    WeatherOverlayMode.PRECIP -> Icons.Rounded.WaterDrop
    WeatherOverlayMode.TEMP -> Icons.Rounded.Thermostat
    WeatherOverlayMode.WIND -> Icons.Rounded.Air
    WeatherOverlayMode.AQI -> Icons.Rounded.Cloud
    WeatherOverlayMode.CLOUDS -> Icons.Rounded.Cloud
    WeatherOverlayMode.PRESSURE -> Icons.Rounded.Speed
    WeatherOverlayMode.HUMIDITY -> Icons.Rounded.WaterDrop
    WeatherOverlayMode.UV -> Icons.Rounded.WbSunny
}

/**
 * Maps a WMO weather interpretation code to a crisp Material Rounded icon
 * for the live spot weather readout next to the compass.
 */
fun weatherConditionIcon(code: Int?): ImageVector = when (code) {
    0, 1 -> Icons.Rounded.WbSunny
    2, 3, 45, 48 -> Icons.Rounded.Cloud
    71, 73, 75, 77, 85, 86 -> Icons.Rounded.AcUnit
    95, 96, 99 -> Icons.Rounded.Thunderstorm
    51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> Icons.Rounded.WaterDrop
    else -> Icons.Rounded.Cloud
}

/**
 * Returns a semantic, visually accurate tint color for a WMO weather code
 * (sun amber, overcast cool slate, rain sky blue, snow ice cyan, storm violet).
 */
fun weatherConditionColor(code: Int?, isDay: Boolean = true): Color = when (code) {
    0 -> if (isDay) Color(0xFFFBBF24) else Color(0xFFA5B4FC) // Clear sunny gold / night indigo
    1 -> if (isDay) Color(0xFFFCD34D) else Color(0xFFCBD5E1) // Mainly clear
    2 -> if (isDay) Color(0xFFE2E8F0) else Color(0xFF94A3B8) // Partly cloudy
    3 -> Color(0xFF94A3B8)                                   // Overcast cool grey-blue
    45, 48 -> Color(0xFF94A3B8)                              // Fog / mist
    51, 53, 55, 56, 57 -> Color(0xFF60A5FA)                  // Drizzle light blue
    61, 63, 65, 66, 67, 80, 81, 82 -> Color(0xFF38BDF8)      // Rain / showers blue
    71, 73, 75, 77, 85, 86 -> Color(0xFFBAE6FD)              // Snow / ice cyan
    95, 96, 99 -> Color(0xFFA78BFA)                          // Thunderstorm violet
    else -> Color(0xFF94A3B8)
}

/**
 * Compact horizontal color gradient legend placed beside the map scale bar
 * when any weather overlay is active, matching the Zoom Earth continuous ramp.
 */
@Composable
fun WeatherLegendPill(
    mode: WeatherOverlayMode,
    weatherUnit: WeatherUnit,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    subModes: WeatherSubModeSelection = WeatherSubModeSelection()
) {
    val spec = remember(mode, weatherUnit, subModes) {
        WeatherRasterEngine.legendFor(mode, weatherUnit, subModes)
    } ?: return
    Surface(
        color = Color(0xD91A2128),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("weather_legend_pill")
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 8.dp, vertical = 5.dp)
                .width(126.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Brush.horizontalGradient(spec.colors))
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                spec.tickLabels.forEach { tick ->
                    Text(
                        text = tick,
                        fontFamily = MonoFontFamily,
                        fontSize = 8.5.sp,
                        lineHeight = 10.sp,
                        color = Color.White.copy(alpha = 0.90f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun WeatherAllLegendsDialog(
    activeMode: WeatherOverlayMode,
    weatherUnit: WeatherUnit,
    onSelectMode: (WeatherOverlayMode) -> Unit,
    onDismiss: () -> Unit,
    subModes: WeatherSubModeSelection = WeatherSubModeSelection()
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Weather Layer Legends",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close legends")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WeatherOverlayMode.entries
                    .filter { it != WeatherOverlayMode.NONE }
                    .forEach { mode ->
                        val spec = WeatherRasterEngine.legendFor(mode, weatherUnit, subModes) ?: return@forEach
                        val isSelected = mode == activeMode
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectMode(mode)
                                    onDismiss()
                                }
                                .testTag("legend_row_${mode.name.lowercase(Locale.US)}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = overlayIcon(mode),
                                        contentDescription = mode.label,
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = subModes.activeLabel(mode),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = spec.unitLabel.ifBlank { mode.unitHint },
                                        fontFamily = MonoFontFamily,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Brush.horizontalGradient(spec.colors))
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    spec.tickLabels.forEach { tick ->
                                        Text(
                                            text = tick,
                                            fontFamily = MonoFontFamily,
                                            fontSize = 9.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

/**
 * Zoom Earth-style floating dark callout tooltip anchored directly above the tapped
 * map coordinate with a downward triangle pointer. Updates live as the ruler scrubs
 * and follows panning/zooming.
 */
@Composable
fun WeatherSpotCalloutBubble(
    readout: WeatherSpotReadout,
    anchorX: Float,
    anchorY: Float,
    containerWidthPx: Float,
    containerHeightPx: Float,
    onOpenDetails: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var bubbleSize by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current.density
    val pointerHeightPx = (8f * density)
    val pointerHalfW = (7f * density)
    val marginPx = (10f * density)

    // Hide cleanly if the pinned coordinate moves off-screen
    if (anchorX < -40f || anchorX > containerWidthPx + 40f ||
        anchorY < -40f || anchorY > containerHeightPx + 40f
    ) return

    val bw = if (bubbleSize.width > 0) bubbleSize.width.toFloat() else (150f * density)
    val bh = if (bubbleSize.height > 0) bubbleSize.height.toFloat() else (52f * density)

    val rawLeft = anchorX - bw * 0.5f
    val clampedLeft = rawLeft.coerceIn(
        marginPx,
        (containerWidthPx - bw - marginPx).coerceAtLeast(marginPx)
    )
    val topPx = (anchorY - bh - (2f * density)).coerceIn(
        marginPx + 64f * density,
        (containerHeightPx - bh - 90f * density).coerceAtLeast(marginPx)
    )
    val pointerCenterInBubble = (anchorX - clampedLeft).coerceIn(
        18f * density,
        (bw - 18f * density).coerceAtLeast(18f * density)
    )

    val bubbleBg = Color(0xFF1A2027)
    val borderCol = Color.White.copy(alpha = 0.16f)

    Box(
        modifier = modifier
            .offset { IntOffset(clampedLeft.roundToInt(), topPx.roundToInt()) }
            .onSizeChanged { bubbleSize = it }
            .testTag("weather_spot_callout")
    ) {
        Column(
            modifier = Modifier.width(IntrinsicSize.Max),
            horizontalAlignment = Alignment.Start
        ) {
            Surface(
                color = bubbleBg,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, borderCol),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenDetails)
            ) {
                if (readout.mode == WeatherOverlayMode.WIND && readout.windSpeedText != null) {
                    // Single-line compact Zoom Earth wind callout: "12 km/h (↘) NW"
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text(
                            text = readout.windSpeedText,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = Color.Transparent,
                                shape = CircleShape,
                                border = BorderStroke(1.1.dp, Color.White.copy(alpha = 0.72f)),
                                modifier = Modifier.size(20.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    // Rotate upward arrow by (fromDeg + 180) so it points where wind is blowing
                                    val flowDeg = (((readout.windDirDeg ?: 0.0) + 180.0) % 360.0).toFloat()
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowUpward,
                                        contentDescription = "Wind direction",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .size(13.dp)
                                            .rotate(flowDeg)
                                    )
                                }
                            }
                        }
                        Text(
                            text = readout.windCardinal.orEmpty(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.90f),
                            maxLines = 1
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("weather_callout_dismiss")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss spot weather",
                                tint = Color.White.copy(alpha = 0.55f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                } else {
                    // Two-line Zoom Earth precip/temp/humidity/pressure/UV/AQI callout
                    Row(
                        modifier = Modifier.padding(start = 11.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (readout.mode == WeatherOverlayMode.PRECIP || readout.mode == WeatherOverlayMode.RADAR) {
                                        weatherConditionIcon(readout.weatherCode)
                                    } else {
                                        overlayIcon(readout.mode)
                                    },
                                    contentDescription = null,
                                    tint = if (readout.mode == WeatherOverlayMode.PRECIP || readout.mode == WeatherOverlayMode.RADAR) {
                                        weatherConditionColor(readout.weatherCode)
                                    } else {
                                        readout.accentColor
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = readout.headline,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = readout.detail,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.86f),
                                maxLines = 1
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("weather_callout_dismiss")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss spot weather",
                                tint = Color.White.copy(alpha = 0.55f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // Downward triangle pointer aligned to exact tapped coordinate
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
            ) {
                val cx = pointerCenterInBubble.coerceIn(pointerHalfW, (size.width - pointerHalfW).coerceAtLeast(pointerHalfW))
                val p = Path().apply {
                    moveTo(cx - pointerHalfW, 0f)
                    lineTo(cx + pointerHalfW, 0f)
                    lineTo(cx, pointerHeightPx)
                    close()
                }
                drawPath(path = p, color = bubbleBg)
            }
        }
    }
}

/**
 * Compact docked weather readout card displayed directly above the map scale bar
 * when the user pins a spot on the map during an active weather overlay.
 */
@Composable
fun WeatherPinnedInfoPill(
    readout: WeatherSpotReadout,
    onOpenDetails: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val yellowPinTint = Color(0xFFFACC15)
    Surface(
        color = Color(0xEC1A2128),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, yellowPinTint.copy(alpha = 0.55f)),
        shadowElevation = 4.dp,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onOpenDetails)
            .testTag("weather_pinned_info_pill")
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(yellowPinTint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = "Pinned weather spot",
                    tint = yellowPinTint,
                    modifier = Modifier.size(16.dp)
                )
            }
            if (readout.mode == WeatherOverlayMode.WIND && readout.windSpeedText != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = readout.windSpeedText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                    Surface(
                        color = Color.White.copy(alpha = 0.10f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                        modifier = Modifier.size(18.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val flowDeg = (((readout.windDirDeg ?: 0.0) + 180.0) % 360.0).toFloat()
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "Wind direction",
                                tint = Color.White,
                                modifier = Modifier
                                    .size(11.dp)
                                    .rotate(flowDeg)
                            )
                        }
                    }
                    Text(
                        text = readout.windCardinal.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 1
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (readout.mode == WeatherOverlayMode.PRECIP || readout.mode == WeatherOverlayMode.RADAR) {
                                weatherConditionIcon(readout.weatherCode)
                            } else {
                                overlayIcon(readout.mode)
                            },
                            contentDescription = null,
                            tint = if (readout.mode == WeatherOverlayMode.PRECIP || readout.mode == WeatherOverlayMode.RADAR) {
                                weatherConditionColor(readout.weatherCode)
                            } else {
                                readout.accentColor
                            },
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = readout.headline,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = readout.detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("weather_pinned_dismiss")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove weather pin",
                    tint = Color.White.copy(alpha = 0.60f),
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}


