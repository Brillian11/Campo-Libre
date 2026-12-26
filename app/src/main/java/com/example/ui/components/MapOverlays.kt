package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsBoat
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.TripOrigin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CustomRouteOrigin
import com.example.core.GeoMath
import com.example.core.GpsFix
import com.example.core.NavigationTarget
import com.example.core.PinMarkerHelper
import com.example.core.RoadRouter
import com.example.core.RouteProfile
import com.example.core.RouteState
import com.example.core.TrackPoint
import com.example.core.TrackRecordingState
import com.example.data.db.FieldPinEntity
import com.example.data.db.FieldTrackEntity
import com.example.ui.theme.LocalMeasurementUnit
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PinCategories = listOf("BASECAMP", "WATER", "SHELTER", "MEDICAL", "CACHE")

@Composable
fun NavigationBanner(
    target: NavigationTarget,
    originLat: Double?,
    originLon: Double?,
    hasLiveGps: Boolean,
    routeProfile: RouteProfile,
    routeState: RouteState,
    recordNavOnStart: Boolean,
    onToggleRecordNavOnStart: () -> Unit,
    onSelectRouteProfile: (RouteProfile) -> Unit,
    onSelectRouteIndex: (Int) -> Unit = {},
    onStartNavigation: () -> Unit,
    onStop: () -> Unit,
    onPreviewRoute: (() -> Unit)? = null,
    customOrigin: CustomRouteOrigin? = null,
    onChangeOrigin: (() -> Unit)? = null,
    onResetOriginToGps: (() -> Unit)? = null,
    onSwapEndpoints: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val straightMetrics = remember(target, originLat, originLon) {
        if (originLat == null || originLon == null) null
        else {
            val km = GeoMath.haversineKm(originLat, originLon, target.latitude, target.longitude)
            val brng = GeoMath.bearingDegrees(originLat, originLon, target.latitude, target.longitude)
            Triple(km, brng, GeoMath.cardinal(brng))
        }
    }
    val activeRoute = (routeState as? RouteState.Ready)?.route
    val isLoading = routeState is RouteState.Loading
    val fallbackState = routeState as? RouteState.OfflineFallback
    val isNoRoadRoute = fallbackState?.isNoRoadRoute == true
    val isOffline = fallbackState != null && !isNoRoadRoute
    val accentColor = when {
        isNoRoadRoute -> NomadTheme.colors.info
        isOffline -> NomadTheme.colors.warn
        else -> NomadTheme.colors.ok
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
        border = BorderStroke(
            1.25.dp,
            accentColor.copy(alpha = if (fallbackState != null) 0.78f else 0.7f)
        ),
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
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
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = NomadTheme.colors.ok
                        )
                    } else {
                        Icon(
                            imageVector = if (isNoRoadRoute) Icons.Rounded.Explore else Icons.Rounded.Navigation,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = target.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = when {
                            isLoading -> "Finding fastest ${routeProfile.label.lowercase(Locale.US)} route…"
                            activeRoute != null -> {
                                val modeName = when (activeRoute.profile) {
                                    RouteProfile.DRIVE -> "Fastest road"
                                    RouteProfile.WALK -> "Walking / trail"
                                    RouteProfile.BIKE -> "Bike route"
                                }
                                val originTag = when {
                                    customOrigin != null -> "custom start"
                                    hasLiveGps -> "live GPS"
                                    else -> "map center"
                                }
                                "$modeName · ${activeRoute.sourceLabel} · $originTag"
                            }
                            isNoRoadRoute -> "No road path · Great-circle air/sea route"
                            isOffline -> "Offline — estimated direct path"
                            hasLiveGps -> "Calculating route · live GPS"
                            else -> "Direct path from map center"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                isNoRoadRoute -> NomadTheme.colors.info
                                isOffline -> NomadTheme.colors.warn
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onStop,
                    modifier = Modifier.testTag("stop_navigation_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Stop navigation",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Custom starting point row with Reset & Swap controls
            if (onChangeOrigin != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        0.75.dp,
                        if (customOrigin != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onChangeOrigin)
                                .padding(vertical = 4.dp)
                                .testTag("nav_change_origin_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (customOrigin != null) Icons.Rounded.TripOrigin else Icons.Rounded.MyLocation,
                                contentDescription = "Starting point",
                                tint = if (customOrigin != null) MaterialTheme.colorScheme.primary else NomadTheme.colors.info,
                                modifier = Modifier.size(16.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "FROM",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = customOrigin?.name ?: if (hasLiveGps) "Your location (GPS)" else "Map center (tap to set)",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (customOrigin != null) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (customOrigin != null) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (customOrigin != null && onResetOriginToGps != null) {
                            IconButton(
                                onClick = onResetOriginToGps,
                                modifier = Modifier.testTag("nav_reset_origin_gps_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Reset start to GPS",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (onSwapEndpoints != null) {
                            IconButton(
                                onClick = onSwapEndpoints,
                                modifier = Modifier.testTag("nav_swap_endpoints_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapVert,
                                    contentDescription = "Swap start and destination",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Compact Road / Walk / Bike profile selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RouteProfile.entries.forEach { profile ->
                    val selected = profile == routeProfile
                    val icon = when (profile) {
                        RouteProfile.DRIVE -> Icons.Rounded.DirectionsCar
                        RouteProfile.WALK -> Icons.AutoMirrored.Rounded.DirectionsWalk
                        RouteProfile.BIKE -> Icons.AutoMirrored.Rounded.DirectionsBike
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onSelectRouteProfile(profile) }
                            .testTag("route_profile_${profile.name.lowercase(Locale.US)}"),
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            0.75.dp,
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = profile.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            val readyRoutes = (routeState as? RouteState.Ready)?.allRoutes.orEmpty()
            val selectedRouteIdx = (routeState as? RouteState.Ready)?.selectedIndex ?: 0
            if (readyRoutes.size > 1) {
                val unit = LocalMeasurementUnit.current
                val fastestSec = readyRoutes.firstOrNull()?.durationSec ?: 0L
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("alternate_route_selector_row"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    readyRoutes.forEachIndexed { idx, candidate ->
                        val isSelected = idx == selectedRouteIdx
                        val deltaMin = ((candidate.durationSec - fastestSec) / 60L).coerceAtLeast(0L)
                        val etaText = RoadRouter.formatEta(candidate.durationSec)
                        val badgeLabel = if (idx == 0 || deltaMin <= 0L) {
                            "Route ${idx + 1} · $etaText"
                        } else {
                            "Route ${idx + 1} · +${deltaMin}m"
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectRouteIndex(idx) }
                                .testTag("select_route_chip_$idx"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) NomadTheme.colors.ok.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) NomadTheme.colors.ok
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = badgeLabel,
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) NomadTheme.colors.ok
                                    else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = GeoMath.formatDistance(candidate.distanceKm, unit),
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
            }

            if (activeRoute != null || straightMetrics != null) {
                val unit = LocalMeasurementUnit.current
                val displayKm = activeRoute?.distanceKm ?: straightMetrics!!.first
                val bearingText = straightMetrics?.let { (_, brng, cardinal) ->
                    "${"%.0f".format(brng)}° $cardinal"
                }

                if (isNoRoadRoute) {
                    val flightEta = GeoMath.formatCompactDuration(GeoMath.estimateFlightDurationSec(displayKm))
                    val seaEta = GeoMath.formatCompactDuration(GeoMath.estimateSeaDurationSec(displayKm))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = GeoMath.formatDistance(displayKm, unit),
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = NomadTheme.colors.info,
                                maxLines = 1
                            )
                            Text(
                                text = listOfNotNull(bearingText, "Great-circle").joinToString(" · "),
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                color = NomadTheme.colors.info.copy(alpha = 0.14f),
                                border = BorderStroke(0.75.dp, NomadTheme.colors.info.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Flight,
                                        contentDescription = "Estimated flight time",
                                        tint = NomadTheme.colors.info,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "$flightEta flight",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DirectionsBoat,
                                        contentDescription = "Estimated sea transit time",
                                        tint = NomadTheme.colors.info,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "$seaEta sea",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val etaDurationSec = activeRoute?.durationSec
                        ?: GeoMath.estimateDirectDurationSec(displayKm, routeProfile)
                    val etaLabel = RoadRouter.formatEta(etaDurationSec)
                    val arrivalClock = RoadRouter.formatArrivalClock(etaDurationSec)
                    val showSteps = routeProfile == RouteProfile.WALK
                    val steps = if (showSteps) GeoMath.estimateSteps(displayKm) else 0

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = "Estimated travel time",
                                        tint = accentColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (activeRoute != null) etaLabel else "$etaLabel est.",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = accentColor,
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    text = GeoMath.formatDistance(displayKm, unit),
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            val trailingMeta = when {
                                showSteps -> "${GeoMath.formatSteps(steps)} steps"
                                arrivalClock != null && activeRoute != null -> "ETA $arrivalClock"
                                else -> bearingText.orEmpty()
                            }
                            if (trailingMeta.isNotBlank()) {
                                Text(
                                    text = trailingMeta,
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (isOffline && displayKm > 500.0) {
                            val flightEta = GeoMath.formatCompactDuration(GeoMath.estimateFlightDurationSec(displayKm))
                            val seaEta = GeoMath.formatCompactDuration(GeoMath.estimateSeaDurationSec(displayKm))
                            Text(
                                text = "Air $flightEta · Sea $seaEta · ${bearingText.orEmpty()}",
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

            // Start active navigation mode + optional automatic recording toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onToggleRecordNavOnStart)
                        .testTag("toggle_record_nav_chip"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (recordNavOnStart) MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (recordNavOnStart) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FiberManualRecord,
                            contentDescription = "Record navigation track when starting",
                            tint = if (recordNavOnStart) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (recordNavOnStart) "Rec" else "Rec",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (recordNavOnStart) MaterialTheme.colorScheme.onErrorContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                if (onPreviewRoute != null) {
                    OutlinedButton(
                        onClick = onPreviewRoute,
                        enabled = !isLoading,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("preview_route_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Route,
                            contentDescription = "Preview route steps",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Preview",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1
                        )
                    }
                }

                Button(
                    onClick = onStartNavigation,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isNoRoadRoute) NomadTheme.colors.info else NomadTheme.colors.ok,
                        contentColor = if (isNoRoadRoute) androidx.compose.ui.graphics.Color(0xFF042230)
                        else androidx.compose.ui.graphics.Color(0xFF06210F)
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("start_navigation_mode_button")
                ) {
                    Icon(
                        imageVector = if (isNoRoadRoute) Icons.Rounded.Explore else Icons.Rounded.Navigation,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = when {
                            recordNavOnStart -> "Start & Rec"
                            isNoRoadRoute -> "Guide"
                            else -> "Start"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun TrackingHudPill(
    recording: TrackRecordingState,
    onTogglePause: () -> Unit,
    onStopAndSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val unit = LocalMeasurementUnit.current
    val steps = GeoMath.estimateSteps(recording.distanceKm)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
        border = BorderStroke(
            1.25.dp,
            if (recording.isPaused) NomadTheme.colors.warn else MaterialTheme.colorScheme.error
        ),
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FiberManualRecord,
                        contentDescription = null,
                        tint = if (recording.isPaused) NomadTheme.colors.warn else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (recording.isPaused) "PAUSED" else "RECORDING TRACK",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (recording.isPaused) NomadTheme.colors.warn else MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = GeoMath.formatDuration(recording.elapsedSec),
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${GeoMath.formatDistance(recording.distanceKm, unit)} · ${GeoMath.formatSteps(steps)} steps · +${GeoMath.formatElevation(recording.elevationGainM, unit)} · ${recording.points.size} pts",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onTogglePause,
                    modifier = Modifier.testTag("pause_track_button")
                ) {
                    Icon(
                        imageVector = if (recording.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = if (recording.isPaused) "Resume recording" else "Pause recording",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onStopAndSave,
                    modifier = Modifier.testTag("stop_save_track_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = "Stop and save track",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
fun ElevationSparkline(
    points: List<TrackPoint>,
    modifier: Modifier = Modifier
) {
    val elevations = remember(points) { points.filter { it.hasEle }.map { it.eleM } }
    if (elevations.size < 2) return
    val minEle = elevations.minOrNull() ?: 0.0
    val maxEle = elevations.maxOrNull() ?: 1.0
    val span = (maxEle - minEle).coerceAtLeast(1.0)
    val lineColor = NomadTheme.colors.ok

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "ELEVATION PROFILE",
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val unit = LocalMeasurementUnit.current
            Text(
                text = "${GeoMath.formatElevation(minEle.toInt(), unit)} – ${GeoMath.formatElevation(maxEle.toInt(), unit)}",
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = lineColor
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
        ) {
            val path = Path()
            elevations.forEachIndexed { idx, ele ->
                val x = (idx.toFloat() / (elevations.size - 1).coerceAtLeast(1)) * size.width
                val norm = ((ele - minEle) / span).toFloat().coerceIn(0f, 1f)
                val y = size.height - norm * (size.height - 6f) - 3f
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawLine(
                color = lineColor.copy(alpha = 0.25f),
                start = Offset(0f, size.height - 2f),
                end = Offset(size.width, size.height - 2f),
                strokeWidth = 1.5f
            )
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapItemsSheet(
    pins: List<FieldPinEntity>,
    tracks: List<FieldTrackEntity>,
    selectedTrackId: Long?,
    onSelectPin: (FieldPinEntity) -> Unit,
    onNavigatePin: (FieldPinEntity) -> Unit,
    onDeletePin: (FieldPinEntity) -> Unit,
    onSelectTrack: (FieldTrackEntity?) -> Unit,
    onNavigateTrackStart: (FieldTrackEntity) -> Unit,
    onFollowTrack: (FieldTrackEntity, Boolean) -> Unit = { _, _ -> },
    onShareTrack: (FieldTrackEntity) -> Unit,
    onShareAllGpx: () -> Unit,
    onImportBackup: () -> Unit,
    onExportBackup: () -> Unit,
    onDeleteTrack: (FieldTrackEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val unit = LocalMeasurementUnit.current
    var tabIndex by remember { mutableIntStateOf(0) }
    var pendingDeleteTrack by remember { mutableStateOf<FieldTrackEntity?>(null) }
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }

    pendingDeleteTrack?.let { track ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTrack = null },
            title = { Text("Delete Saved Track?") },
            text = {
                Text(
                    "Remove \"${track.name}\" (${GeoMath.formatDistance(track.distanceKm, unit)} · ${track.pointCount} pts)? This cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTrack(track)
                        pendingDeleteTrack = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_track_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTrack = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Routes & Waypoints", style = MaterialTheme.typography.titleLarge)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onImportBackup,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).testTag("import_map_data_button")
                ) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Import", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onExportBackup,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).testTag("export_map_data_button")
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onShareAllGpx,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).testTag("share_all_gpx_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
            }

            TabRow(selectedTabIndex = tabIndex) {
                Tab(
                    selected = tabIndex == 0,
                    onClick = { tabIndex = 0 },
                    text = { Text("Tracks (${tracks.size})") }
                )
                Tab(
                    selected = tabIndex == 1,
                    onClick = { tabIndex = 1 },
                    text = { Text("Pins (${pins.size})") }
                )
            }

            if (tabIndex == 0) {
                if (tracks.isEmpty()) {
                    Text(
                        text = "No saved tracks yet. Tap the Record button on the map to trace a jungle or remote trail offline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.height(340.dp)
                    ) {
                        items(tracks, key = { it.id }) { track ->
                            val pts = remember(track.pointsJson) { TrackPoint.deserializeList(track.pointsJson) }
                            val selected = track.id == selectedTrackId
                            val steps = GeoMath.estimateSteps(track.distanceKm)
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (selected) {
                                                onSelectTrack(null)
                                            } else {
                                                onSelectTrack(track)
                                                onDismiss()
                                            }
                                        }
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Route,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = track.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${dateFmt.format(Date(track.finishedAtMs))} · ${track.pointCount} pts",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        IconButton(onClick = { pendingDeleteTrack = track }) {
                                            Icon(
                                                Icons.Outlined.DeleteOutline,
                                                contentDescription = "Delete track",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${GeoMath.formatDistance(track.distanceKm, unit)} · ${GeoMath.formatSteps(steps)} steps · +${GeoMath.formatElevation(track.elevationGainM, unit)} · ${GeoMath.formatDuration(track.durationSec)}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NomadTheme.colors.ok
                                    )
                                    ElevationSparkline(points = pts)
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (selected) {
                                            Button(
                                                onClick = { onSelectTrack(null) },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                modifier = Modifier.testTag("hide_track_${track.id}")
                                            ) {
                                                Text("Hide")
                                            }
                                        } else {
                                            OutlinedButton(
                                                onClick = {
                                                    onSelectTrack(track)
                                                    onDismiss()
                                                },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                modifier = Modifier.testTag("view_track_${track.id}")
                                            ) {
                                                Text("View")
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                onFollowTrack(track, false)
                                                onDismiss()
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.testTag("follow_track_${track.id}")
                                        ) {
                                            Icon(Icons.Rounded.Route, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Follow", maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                onNavigateTrackStart(track)
                                                onDismiss()
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Rounded.Navigation, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Start", maxLines = 1)
                                        }
                                        Button(
                                            onClick = { onShareTrack(track) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.testTag("share_track_${track.id}")
                                        ) {
                                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Share", maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (pins.isEmpty()) {
                    Text(
                        text = "No waypoints saved yet. Long-press anywhere on the map or tap + to add a pin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(340.dp)
                    ) {
                        items(pins, key = { it.id }) { pin ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onSelectPin(pin)
                                            onDismiss()
                                        }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        PinMarkerBadge(
                                            glyph = pin.markerGlyph,
                                            colorHex = pin.markerColor,
                                            size = 32.dp
                                        )
                                        Column {
                                            Text(
                                                text = pin.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${pin.category} · ${GeoMath.formatCoord(pin.latitude, pin.longitude)}",
                                                fontFamily = MonoFontFamily,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            onNavigatePin(pin)
                                            onDismiss()
                                        }
                                    ) {
                                        Icon(
                                            Icons.Rounded.Navigation,
                                            contentDescription = "Navigate to ${pin.name}",
                                            tint = NomadTheme.colors.ok
                                        )
                                    }
                                    IconButton(onClick = { onDeletePin(pin) }) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete waypoint",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LongPressMapDialog(
    lat: Double,
    lon: Double,
    onAddPin: () -> Unit,
    onNavigateHere: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Selected Map Spot") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = GeoMath.formatCoord(lat, lon),
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Button(
                    onClick = onNavigateHere,
                    modifier = Modifier.fillMaxWidth().testTag("long_press_navigate_button")
                ) {
                    Icon(Icons.Rounded.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Go Here (Distance & Steps)")
                }
                OutlinedButton(
                    onClick = onAddPin,
                    modifier = Modifier.fillMaxWidth().testTag("long_press_add_pin_button")
                ) {
                    Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Drop Pin Here")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun SaveTrackDialog(
    recording: TrackRecordingState,
    onDiscard: () -> Unit,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    suggestedName: String? = null
) {
    val defaultName = remember(suggestedName) {
        suggestedName?.takeIf { it.isNotBlank() }
            ?: "Trail ${SimpleDateFormat("MMM d HH:mm", Locale.US).format(Date())}"
    }
    var name by remember(defaultName) { mutableStateOf(defaultName) }
    val steps = GeoMath.estimateSteps(recording.distanceKm)
    val unit = LocalMeasurementUnit.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save Recorded Track") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${GeoMath.formatDistance(recording.distanceKm, unit)} · ${GeoMath.formatSteps(steps)} steps · +${GeoMath.formatElevation(recording.elevationGainM, unit)} · ${recording.points.size} GPS pts",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = NomadTheme.colors.ok
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Route / Trail Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("save_track_name_input")
                )
                Text(
                    text = "Saved locally for offline viewing and sharing via Bluetooth or Wi-Fi as a GPX file.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name) },
                modifier = Modifier.testTag("confirm_save_track_button")
            ) {
                Text("Save Track")
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = onDiscard,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Discard")
                }
                TextButton(onClick = onDismiss) {
                    Text("Keep Recording")
                }
            }
        }
    )
}

@Composable
fun AddPinDialog(
    defaultLat: Double,
    defaultLon: Double,
    gpsFix: GpsFix?,
    initialName: String = "",
    onDismiss: () -> Unit,
    onSave: (FieldPinEntity) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var category by remember { mutableStateOf("WATER") }
    var latText by remember { mutableStateOf(String.format(Locale.US, "%.5f", defaultLat)) }
    var lonText by remember { mutableStateOf(String.format(Locale.US, "%.5f", defaultLon)) }
    var elevText by remember {
        mutableStateOf(
            if (gpsFix?.hasAltitude == true && defaultLat == gpsFix.latitude) gpsFix.altitudeM.toInt().toString()
            else "0"
        )
    }
    var notes by remember { mutableStateOf("") }
    var markerGlyph by remember { mutableStateOf("") }
    var markerColor by remember { mutableStateOf(PinMarkerHelper.DEFAULT_COLOR) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Field Waypoint") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Waypoint Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("pin_name_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PinCategories) { cat ->
                        val sel = cat == category
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { category = cat },
                            color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                if (gpsFix != null) {
                    TextButton(
                        onClick = {
                            latText = String.format(Locale.US, "%.5f", gpsFix.latitude)
                            lonText = String.format(Locale.US, "%.5f", gpsFix.longitude)
                            if (gpsFix.hasAltitude) elevText = gpsFix.altitudeM.toInt().toString()
                        },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Use Current GPS Fix")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latText,
                        onValueChange = { latText = it },
                        label = { Text("Lat") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lonText,
                        onValueChange = { lonText = it },
                        label = { Text("Lon") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = elevText,
                    onValueChange = { elevText = it },
                    label = { Text("Elevation (m)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Field Notes") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                PinStylePickerSection(
                    selectedGlyph = markerGlyph,
                    selectedColor = markerColor,
                    onGlyphChange = { markerGlyph = it },
                    onColorChange = { markerColor = it }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val lat = latText.toDoubleOrNull()?.coerceIn(-90.0, 90.0) ?: return@Button
                    val lon = lonText.toDoubleOrNull()?.coerceIn(-180.0, 180.0) ?: return@Button
                    onSave(
                        FieldPinEntity(
                            name = name.trim().ifBlank { "Waypoint" },
                            category = category,
                            latitude = lat,
                            longitude = lon,
                            elevationM = elevText.toIntOrNull() ?: 0,
                            notes = notes.trim(),
                            markerGlyph = markerGlyph,
                            markerColor = markerColor
                        )
                    )
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_add_pin_button")
            ) {
                Text("Save Pin")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun SelectedPinCard(
    pin: FieldPinEntity,
    originLat: Double?,
    originLon: Double?,
    onNavigate: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
    onAddPhotos: () -> Unit = {},
    onOpenPhoto: (String) -> Unit = {},
    onCustomizeMarker: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val unit = LocalMeasurementUnit.current
    val photos = remember(pin.photoUrisJson) {
        PinMarkerHelper.deserializePhotos(pin.photoUrisJson)
    }
    val metrics = remember(pin, originLat, originLon) {
        if (originLat == null || originLon == null) null
        else {
            val km = GeoMath.haversineKm(originLat, originLon, pin.latitude, pin.longitude)
            val brng = GeoMath.bearingDegrees(originLat, originLon, pin.latitude, pin.longitude)
            Triple(km, brng, GeoMath.cardinal(brng))
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    PinMarkerBadge(
                        glyph = pin.markerGlyph,
                        colorHex = pin.markerColor,
                        size = 36.dp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onCustomizeMarker)
                            .testTag("pin_marker_badge_button")
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = pin.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            StatusTag(
                                pin.category,
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.primaryContainer
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = GeoMath.formatCoord(pin.latitude, pin.longitude),
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (pin.elevationM != 0) {
                                Icon(
                                    Icons.Rounded.Terrain,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = GeoMath.formatElevation(pin.elevationM, unit),
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (metrics != null) {
                            val (km, brng, cardinal) = metrics
                            Text(
                                text = "${GeoMath.formatDistance(km, unit)} · ${GeoMath.formatSteps(GeoMath.estimateSteps(km))} steps · ${"%.0f".format(brng)}° $cardinal",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = NomadTheme.colors.ok
                            )
                        }
                    }
                }
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close pin details",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (pin.notes.isNotBlank()) {
                Text(
                    text = pin.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Horizontal spot image preview gallery (add & view photos offline)
            PinPhotoGalleryRow(
                photos = photos,
                onAddPhotos = onAddPhotos,
                onOpenPhoto = onOpenPhoto
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onNavigate,
                    modifier = Modifier.weight(1f).testTag("navigate_pin_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Go")
                }
                OutlinedButton(
                    onClick = onCustomizeMarker,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("customize_pin_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        Icons.Rounded.Palette,
                        contentDescription = "Customize spot icon or emoji",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                OutlinedButton(
                    onClick = onDelete,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("delete_pin_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete waypoint",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
