package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cyclone
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import com.example.core.GeoMath
import com.example.core.MapStyleMode
import com.example.core.MeasurementUnit
import com.example.core.RulerMetrics
import com.example.core.TrackRecordingState
import com.example.core.WeatherOverlayMode
import com.example.core.WeatherUnit
import com.example.data.db.FieldTrackEntity
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import androidx.compose.ui.graphics.Color

enum class MapInlineStatusKind {
    LOADING_PLACES,
    LOADING_TRAFFIC,
    PLACES_NOTICE,
    TRAFFIC_NOTICE,
    MAX_ZOOM
}

data class MapInlineStatus(
    val text: String,
    val kind: MapInlineStatusKind,
    val badge: String? = null
) {
    val isLoading: Boolean
        get() = kind == MapInlineStatusKind.LOADING_PLACES || kind == MapInlineStatusKind.LOADING_TRAFFIC
}

/**
 * Unified top map chrome combining the Compass button (left), Spot Weather + inline status
 * (loading places/traffic, traffic notices, max resolution), live morphing menu pills
 * (downloading, recording, measuring, or viewing a saved track), and the Map View selector (right).
 */
@Composable
fun MapUnifiedTopBar(
    cameraBearing: Float,
    onResetNorth: () -> Unit,
    styleMode: MapStyleMode,
    activePreviewRes: Int,
    onOpenLayersSheet: () -> Unit,
    downloadProgress: Float,
    downloadStatusLabel: String,
    trackRecording: TrackRecordingState,
    onTogglePauseRecording: () -> Unit,
    onStopAndSaveRecording: () -> Unit,
    rulerModeEnabled: Boolean,
    rulerPointCount: Int,
    rulerMetrics: RulerMetrics,
    viewedTrack: FieldTrackEntity?,
    onClearViewedTrack: () -> Unit,
    measurementUnit: MeasurementUnit,
    hasNavigation: Boolean = false,
    spotTempC: Double? = null,
    spotWeatherCode: Int? = null,
    weatherUnit: WeatherUnit = WeatherUnit.CELSIUS,
    weatherOverlayMode: WeatherOverlayMode = WeatherOverlayMode.NONE,
    showWildfiresLayer: Boolean = false,
    showCyclonesLayer: Boolean = false,
    weatherStackExpanded: Boolean = false,
    isLoadingWeather: Boolean = false,
    onToggleWeatherStack: () -> Unit = {},
    inlineStatus: MapInlineStatus? = null,
    showFullscreenSearchButton: Boolean = false,
    isFullscreenSearchOpen: Boolean = false,
    onToggleFullscreenSearch: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val hasDownload = downloadProgress >= 0f
    val hasRecording = trackRecording.isRecording
    val hasTrackView = viewedTrack != null
    val hasCenterMenu = hasRecording || hasDownload || rulerModeEnabled || hasTrackView
    val hasActiveWeather = weatherOverlayMode != WeatherOverlayMode.NONE || showWildfiresLayer || showCyclonesLayer

    @Composable
    fun InlineStatusChipContent(status: MapInlineStatus, compact: Boolean = false) {
        val accent = when (status.kind) {
            MapInlineStatusKind.MAX_ZOOM -> NomadTheme.colors.warn
            MapInlineStatusKind.TRAFFIC_NOTICE -> NomadTheme.colors.warn
            MapInlineStatusKind.LOADING_TRAFFIC -> NomadTheme.colors.info
            MapInlineStatusKind.LOADING_PLACES -> MaterialTheme.colorScheme.primary
            MapInlineStatusKind.PLACES_NOTICE -> MaterialTheme.colorScheme.primary
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 6.dp)
        ) {
            when {
                status.isLoading -> CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    strokeWidth = 2.dp,
                    color = accent
                )
                status.kind == MapInlineStatusKind.MAX_ZOOM -> Icon(
                    imageVector = Icons.Rounded.ZoomIn,
                    contentDescription = "Max resolution reached",
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
                status.kind == MapInlineStatusKind.TRAFFIC_NOTICE -> Icon(
                    imageVector = Icons.Rounded.Traffic,
                    contentDescription = "Traffic notice",
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
                else -> Icon(
                    imageVector = Icons.Rounded.Place,
                    contentDescription = "Places notice",
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = status.text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (!status.badge.isNullOrBlank()) {
                Text(
                    text = status.badge,
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                    maxLines = 1
                )
            }
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Rotating Compass combined into a single pill with Spot Weather & inline status
        if (hasCenterMenu) {
            MapCompassButton(
                bearingDegrees = cameraBearing,
                onResetNorth = onResetNorth
            )
        } else {
            val pillBorderColor = when {
                inlineStatus?.kind == MapInlineStatusKind.MAX_ZOOM ||
                    inlineStatus?.kind == MapInlineStatusKind.TRAFFIC_NOTICE ->
                    NomadTheme.colors.warn.copy(alpha = 0.7f)
                weatherStackExpanded || hasActiveWeather ->
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                    border = BorderStroke(
                        if (weatherStackExpanded || hasActiveWeather || inlineStatus != null) 1.25.dp else 1.dp,
                        pillBorderColor
                    ),
                    shadowElevation = 4.dp,
                    modifier = Modifier.testTag("map_compass_weather_pill")
                ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.height(48.dp)
                ) {
                    MapCompassButton(
                        bearingDegrees = cameraBearing,
                        onResetNorth = onResetNorth,
                        showContainer = false
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(24.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    )
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .clip(
                                if (inlineStatus != null) RoundedCornerShape(0.dp)
                                else RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
                            )
                            .background(
                                if (weatherStackExpanded || hasActiveWeather) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                } else Color.Transparent
                            )
                            .clickable(onClick = onToggleWeatherStack)
                            .padding(
                                start = 10.dp,
                                end = if (inlineStatus != null) 10.dp else 14.dp
                            )
                            .testTag("weather_side_toggle_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (isLoadingWeather && spotTempC == null) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            val chipIcon = when {
                                weatherOverlayMode != WeatherOverlayMode.NONE -> overlayIcon(weatherOverlayMode)
                                showCyclonesLayer -> Icons.Rounded.Cyclone
                                showWildfiresLayer -> Icons.Rounded.LocalFireDepartment
                                else -> weatherConditionIcon(spotWeatherCode)
                            }
                            Icon(
                                imageVector = chipIcon,
                                contentDescription = if (weatherStackExpanded) "Collapse weather layers" else "Expand weather layers",
                                tint = when {
                                    showCyclonesLayer && weatherOverlayMode == WeatherOverlayMode.NONE -> Color(0xFFEC4899)
                                    showWildfiresLayer && weatherOverlayMode == WeatherOverlayMode.NONE -> Color(0xFFFF5722)
                                    weatherOverlayMode == WeatherOverlayMode.NONE && !weatherStackExpanded -> weatherConditionColor(spotWeatherCode)
                                    weatherStackExpanded || hasActiveWeather -> MaterialTheme.colorScheme.onPrimaryContainer
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = spotTempC?.let { weatherUnit.formatTempShort(it) } ?: "--°",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (weatherStackExpanded || hasActiveWeather) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1
                        )
                        if (showCyclonesLayer || showWildfiresLayer) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (showCyclonesLayer) Color(0xFFEC4899) else Color(0xFFFF5722))
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = inlineStatus != null,
                        enter = fadeIn() + expandHorizontally(expandFrom = Alignment.Start),
                        exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.Start)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .height(48.dp)
                                .padding(end = 12.dp)
                                .testTag("map_inline_status_segment")
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(22.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                            )
                            Spacer(Modifier.width(8.dp))
                            AnimatedContent(
                                targetState = inlineStatus,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "inline_status_content"
                            ) { st ->
                                if (st != null) {
                                    InlineStatusChipContent(status = st, compact = true)
                                }
                            }
                        }
                    }
                }
            }
            }
        }

        // Center: Unified live status pill (Recording / Downloading / Measuring / Viewed Track)
        Column(
            modifier = if (hasCenterMenu) Modifier.weight(1f) else Modifier,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            when {
                hasRecording -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.25.dp,
                            if (trackRecording.isPaused) NomadTheme.colors.warn else MaterialTheme.colorScheme.error
                        ),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("top_recording_status_pill")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FiberManualRecord,
                                contentDescription = if (trackRecording.isPaused) "Recording paused" else "Recording",
                                tint = if (trackRecording.isPaused) NomadTheme.colors.warn else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(10.dp)
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(
                                    text = "${if (trackRecording.isPaused) "PAUSED" else "REC"} ${GeoMath.formatDuration(trackRecording.elapsedSec)}",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (trackRecording.isPaused) NomadTheme.colors.warn else MaterialTheme.colorScheme.error,
                                    maxLines = 1
                                )
                                Text(
                                    text = GeoMath.formatDistance(trackRecording.distanceKm, measurementUnit) +
                                        " · +${GeoMath.formatElevation(trackRecording.elevationGainM, measurementUnit)}",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = onTogglePauseRecording,
                                modifier = Modifier.testTag("pause_track_button")
                            ) {
                                Icon(
                                    imageVector = if (trackRecording.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                    contentDescription = if (trackRecording.isPaused) "Resume recording" else "Pause recording",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = onStopAndSaveRecording,
                                modifier = Modifier.testTag("stop_save_track_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = "Stop and save track",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                hasDownload -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.25.dp, NomadTheme.colors.ok.copy(alpha = 0.7f)),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("top_download_status_pill")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CloudDownload,
                                    contentDescription = "Downloading offline map",
                                    tint = NomadTheme.colors.ok,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = downloadStatusLabel.ifBlank { "${(downloadProgress * 100).toInt()}% downloading" },
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = NomadTheme.colors.ok,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            LinearProgressIndicator(
                                progress = { downloadProgress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = NomadTheme.colors.ok
                            )
                        }
                    }
                }
                rulerModeEnabled -> {
                    RulerHudPill(
                        pointCount = rulerPointCount,
                        metrics = rulerMetrics,
                        measurementUnit = measurementUnit
                    )
                }
                hasTrackView -> {
                    val track = viewedTrack!!
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("top_track_view_pill")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Route,
                                contentDescription = "Viewing saved track",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(
                                    text = track.name,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${GeoMath.formatDistance(track.distanceKm, measurementUnit)} · +${GeoMath.formatElevation(track.elevationGainM, measurementUnit)}",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NomadTheme.colors.ok,
                                    maxLines = 1
                                )
                            }
                            IconButton(
                                onClick = onClearViewedTrack,
                                modifier = Modifier.testTag("top_track_view_close")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Hide track overlay",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // If BOTH recording AND downloading happen simultaneously, show compact slim bar underneath
            if (hasRecording && hasDownload) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, NomadTheme.colors.ok.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { downloadProgress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = NomadTheme.colors.ok
                        )
                        Text(
                            text = "${(downloadProgress * 100).toInt()}%",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = NomadTheme.colors.ok
                        )
                    }
                }
            }

            if (hasCenterMenu && inlineStatus != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(
                        1.dp,
                        if (inlineStatus.kind == MapInlineStatusKind.MAX_ZOOM ||
                            inlineStatus.kind == MapInlineStatusKind.TRAFFIC_NOTICE
                        ) NomadTheme.colors.warn.copy(alpha = 0.65f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.testTag("map_inline_status_segment")
                ) {
                    Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)) {
                        InlineStatusChipContent(status = inlineStatus, compact = true)
                    }
                }
            }
        }

        if (showFullscreenSearchButton) {
            Surface(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onToggleFullscreenSearch)
                    .testTag("map_fullscreen_search_button"),
                color = if (isFullscreenSearchOpen) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.96f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f)
                },
                border = BorderStroke(
                    1.25.dp,
                    if (isFullscreenSearchOpen) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                shape = RoundedCornerShape(14.dp),
                shadowElevation = 4.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = if (isFullscreenSearchOpen) "Close map search" else "Search map or paste map link",
                        tint = if (isFullscreenSearchOpen) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Right: Map View selector button (no label, exact 48.dp height matching left weather pill)
        Surface(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenLayersSheet)
                .testTag("map_style_toggle"),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f),
            border = BorderStroke(
                1.25.dp,
                if (styleMode != MapStyleMode.STREET) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant
            ),
            shape = RoundedCornerShape(14.dp),
            shadowElevation = 4.dp
        ) {
            Box(modifier = Modifier.padding(3.dp)) {
                Image(
                    painter = painterResource(id = activePreviewRes),
                    contentDescription = "Open map layers (${styleMode.label})",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(10.dp))
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(2.dp)
                        .size(18.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xD9101826)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Layers,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}
