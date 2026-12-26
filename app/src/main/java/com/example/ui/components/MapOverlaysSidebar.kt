package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Cyclone
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FilterCenterFocus
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Signpost
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.GeoMath
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme

private val SidebarSurfaceColor = Color(0xEC1B2434)
private val SidebarBorderColor = Color(0x30FFFFFF)
private val OverlayActiveColor = Color(0xFFFFFFFF)
private val OverlayInactiveColor = Color(0xFF8B96A8)

/**
 * Combined right-side vertical icon-only sidebar rail merged directly with its
 * expand/collapse toggle arrow button. Sized to 56.dp wide so it sits centered
 * on the exact same vertical axis as the circular 56.dp GPS button beneath it.
 * Displays a bottom gradient fade with a small down chevron whenever additional
 * tool icons are scrolled out of view.
 */
@Composable
fun MapToolsAndOverlaysSidebar(
    expanded: Boolean,
    anyMenuOpen: Boolean,
    hasActiveIndicator: Boolean,
    isRecordingTrack: Boolean,
    maxHeight: Dp,
    activeOverlaysCount: Int,
    onToggleMenu: () -> Unit,
    onOpenMapOverlaysWindow: () -> Unit,
    nightVisionEnabled: Boolean,
    expeditionPowerModeEnabled: Boolean,
    rulerModeEnabled: Boolean,
    hasOfflineRegions: Boolean,
    onOpenEmergencyHub: () -> Unit,
    onOpenSitrep: () -> Unit,
    onToggleNightVision: () -> Unit,
    onToggleExpeditionPower: () -> Unit,
    onOpenLocationInfo: () -> Unit,
    onToggleRuler: () -> Unit,
    onOpenOfflineRegions: () -> Unit,
    onOpenTracksPins: () -> Unit,
    onToggleRecordTrack: () -> Unit,
    onDropPin: () -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val hasHiddenBelow by remember {
        derivedStateOf { scrollState.canScrollForward }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SidebarSurfaceColor,
        border = BorderStroke(1.dp, SidebarBorderColor),
        shadowElevation = 8.dp,
        modifier = modifier
            .width(56.dp)
            .pointerInput(expanded) {
                if (!expanded) return@pointerInput
                var dragAccum = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        dragAccum += dragAmount
                        if (dragAccum > 48f) {
                            onCollapse()
                        }
                    }
                )
            }
            .testTag("map_overlays_sidebar")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = (maxHeight - 56.dp).coerceAtLeast(160.dp))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(scrollState)
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            SidebarToolIconButton(
                                icon = Icons.Rounded.Layers,
                                contentDescription = if (activeOverlaysCount > 0) {
                                    "Map Overlays ($activeOverlaysCount active)"
                                } else {
                                    "Map Overlays"
                                },
                                active = activeOverlaysCount > 0,
                                accentTint = OverlayActiveColor,
                                countBadge = if (activeOverlaysCount > 0) activeOverlaysCount.toString() else null,
                                testTag = "sidebar_open_map_overlays_button",
                                onClick = onOpenMapOverlaysWindow
                            )

                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                                color = Color.White.copy(alpha = 0.12f)
                            )

                            SidebarToolIconButton(
                                icon = Icons.Rounded.MedicalServices,
                                contentDescription = "Emergency Hub",
                                active = false,
                                accentTint = OverlayActiveColor,
                                testTag = "map_emergency_ice_shortcut",
                                onClick = onOpenEmergencyHub
                            )
                            SidebarToolIconButton(
                                icon = Icons.Rounded.ReportProblem,
                                contentDescription = "Field SITREP",
                                active = false,
                                accentTint = OverlayActiveColor,
                                testTag = "map_sitrep_shortcut",
                                onClick = onOpenSitrep
                            )
                            SidebarToolIconButton(
                                icon = Icons.Rounded.NightsStay,
                                contentDescription = if (nightVisionEnabled) "Red Night-Vision (ON)" else "Red Night-Vision",
                                active = nightVisionEnabled,
                                accentTint = OverlayActiveColor,
                                testTag = "map_night_vision_toggle",
                                onClick = onToggleNightVision
                            )
                            SidebarToolIconButton(
                                icon = Icons.Rounded.BatterySaver,
                                contentDescription = if (expeditionPowerModeEnabled) "Expedition Power (ON)" else "Expedition Power",
                                active = expeditionPowerModeEnabled,
                                accentTint = OverlayActiveColor,
                                testTag = "map_expedition_power_toggle",
                                onClick = onToggleExpeditionPower
                            )
                            SidebarToolIconButton(
                                icon = Icons.Outlined.Info,
                                contentDescription = "Location Info",
                                active = false,
                                accentTint = OverlayActiveColor,
                                testTag = "map_location_info_button",
                                onClick = onOpenLocationInfo
                            )
                            SidebarToolIconButton(
                                icon = Icons.Rounded.Straighten,
                                contentDescription = if (rulerModeEnabled) "Distance Ruler (ON)" else "Distance Ruler",
                                active = rulerModeEnabled,
                                accentTint = OverlayActiveColor,
                                testTag = "map_ruler_toggle_button",
                                onClick = onToggleRuler
                            )
                            SidebarToolIconButton(
                                icon = if (hasOfflineRegions) Icons.Rounded.DownloadDone else Icons.Outlined.CloudDownload,
                                contentDescription = "Offline Regions",
                                active = hasOfflineRegions,
                                accentTint = OverlayActiveColor,
                                testTag = "open_offline_regions_button",
                                onClick = onOpenOfflineRegions
                            )
                            SidebarToolIconButton(
                                icon = Icons.Rounded.Route,
                                contentDescription = "Routes & Pins",
                                active = false,
                                accentTint = OverlayActiveColor,
                                testTag = "open_tracks_pins_button",
                                onClick = onOpenTracksPins
                            )
                            SidebarToolIconButton(
                                icon = if (isRecordingTrack) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                                contentDescription = if (isRecordingTrack) "Stop Recording" else "Record Track",
                                active = isRecordingTrack,
                                accentTint = Color(0xFFEF4444),
                                testTag = "record_track_fab",
                                onClick = onToggleRecordTrack
                            )
                            SidebarToolIconButton(
                                icon = Icons.Rounded.AddLocationAlt,
                                contentDescription = "Drop Pin",
                                active = false,
                                accentTint = OverlayActiveColor,
                                testTag = "add_pin_fab",
                                onClick = onDropPin
                            )
                        }

                        // Subtle bottom gradient fade + small down chevron signaling hidden tools below
                        androidx.compose.animation.AnimatedVisibility(
                            visible = hasHiddenBelow,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier.align(Alignment.BottomCenter)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                SidebarSurfaceColor.copy(alpha = 0.92f),
                                                SidebarSurfaceColor
                                            )
                                        )
                                    )
                                    .testTag("sidebar_more_tools_hint"),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "More tools below",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier
                                        .padding(bottom = 2.dp)
                                        .size(16.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        color = Color.White.copy(alpha = 0.14f)
                    )
                }
            }

            // Combined expand/collapse arrow button centered directly above the GPS FAB
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onToggleMenu)
                    .testTag("map_tools_dropdown_toggle"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (anyMenuOpen) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                    contentDescription = if (anyMenuOpen) "Collapse map menu" else "Expand map menu",
                    tint = OverlayActiveColor,
                    modifier = Modifier.size(24.dp)
                )
                if (!anyMenuOpen && hasActiveIndicator) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 10.dp, end = 10.dp)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(
                                if (isRecordingTrack) MaterialTheme.colorScheme.error
                                else NomadTheme.colors.info
                            )
                    )
                }
            }
        }
    }
}

/**
 * Dedicated floating window for Map Overlays opened from the Layers button
 * inside the sidebar menu. Rows are grey when inactive and crisp white when active.
 * Active Fires and Tropical Systems expose trailing arrow buttons to open their
 * dedicated searchable hazard windows.
 */
@Composable
fun MapOverlaysWindow(
    expanded: Boolean,
    maxHeight: Dp,
    windAnimationEnabled: Boolean,
    showClouds: Boolean,
    showWildfires: Boolean,
    showCyclones: Boolean,
    showLabels: Boolean,
    showValues: Boolean,
    showNightBoundary: Boolean,
    showCoordinateGrid: Boolean,
    showCrosshair: Boolean,
    wildfiresCount: Int,
    cyclonesCount: Int,
    onToggleWindAnimation: () -> Unit,
    onToggleClouds: () -> Unit,
    onToggleWildfires: () -> Unit,
    onOpenFiresWindow: () -> Unit,
    onToggleCyclones: () -> Unit,
    onOpenTropicalWindow: () -> Unit,
    onToggleLabels: () -> Unit,
    onToggleValues: () -> Unit,
    onToggleNightBoundary: () -> Unit,
    onToggleCoordinateGrid: () -> Unit,
    onToggleCrosshair: () -> Unit,
    onBackToSidebar: () -> Unit,
    onCloseAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = expanded,
        enter = slideInHorizontally(initialOffsetX = { it / 2 }) + fadeIn(),
        exit = slideOutHorizontally(targetOffsetX = { it / 2 }) + fadeOut(),
        modifier = modifier
    ) {
        val scrollState = rememberScrollState()

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = SidebarSurfaceColor,
            border = BorderStroke(1.dp, SidebarBorderColor),
            shadowElevation = 10.dp,
            modifier = Modifier
                .width(248.dp)
                .heightIn(max = maxHeight)
                .pointerInput(Unit) {
                    var dragAccum = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccum = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            dragAccum += dragAmount
                            if (dragAccum > 68f) {
                                onCloseAll()
                            }
                        }
                    )
                }
                .testTag("map_overlays_window")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBackToSidebar,
                        modifier = Modifier.testTag("map_overlays_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to tools menu",
                            tint = OverlayActiveColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "MAP OVERLAYS",
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                        color = Color(0xFF94A3B8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onCloseAll,
                        modifier = Modifier.testTag("map_overlays_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close map overlays",
                            tint = OverlayInactiveColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    MapOverlayRow(
                        label = "Clouds",
                        icon = Icons.Rounded.Cloud,
                        active = showClouds,
                        testTag = "map_overlay_clouds",
                        onClick = onToggleClouds
                    )
                    MapOverlayRow(
                        label = "Wind Animation",
                        icon = Icons.Rounded.Air,
                        active = windAnimationEnabled,
                        testTag = "map_overlay_wind_anim",
                        onClick = onToggleWindAnimation
                    )
                    MapOverlayRow(
                        label = if (wildfiresCount > 0) "Active Fires ($wildfiresCount)" else "Active Fires",
                        icon = Icons.Rounded.LocalFireDepartment,
                        active = showWildfires,
                        testTag = "map_overlay_fires",
                        trailingArrowTag = "map_overlay_fires_open_list",
                        trailingArrowDesc = "Open Active Fires list",
                        onTrailingArrowClick = onOpenFiresWindow,
                        onClick = onToggleWildfires
                    )
                    MapOverlayRow(
                        label = if (cyclonesCount > 0) "Tropical Systems ($cyclonesCount)" else "Tropical Systems",
                        icon = Icons.Rounded.Cyclone,
                        active = showCyclones,
                        testTag = "map_overlay_cyclones",
                        trailingArrowTag = "map_overlay_cyclones_open_list",
                        trailingArrowDesc = "Open Tropical Systems schedule",
                        onTrailingArrowClick = onOpenTropicalWindow,
                        onClick = onToggleCyclones
                    )
                    MapOverlayRow(
                        label = "Labels",
                        icon = Icons.Rounded.Signpost,
                        active = showLabels,
                        testTag = "map_overlay_labels",
                        onClick = onToggleLabels
                    )
                    MapOverlayRow(
                        label = "Values",
                        icon = Icons.Rounded.Pin,
                        active = showValues,
                        testTag = "map_overlay_values",
                        onClick = onToggleValues
                    )
                    MapOverlayRow(
                        label = "Night Boundary",
                        icon = Icons.Rounded.WbTwilight,
                        active = showNightBoundary,
                        testTag = "map_overlay_night",
                        onClick = onToggleNightBoundary
                    )
                    MapOverlayRow(
                        label = "Coordinate Grid",
                        icon = Icons.Rounded.GridOn,
                        active = showCoordinateGrid,
                        testTag = "map_overlay_grid",
                        onClick = onToggleCoordinateGrid
                    )
                    MapOverlayRow(
                        label = "Crosshair",
                        icon = Icons.Rounded.FilterCenterFocus,
                        active = showCrosshair,
                        testTag = "map_overlay_crosshair",
                        onClick = onToggleCrosshair
                    )
                }
            }
        }
    }
}

/**
 * Windowed Map Overlay toggle row:
 * - Grey icon & label when NOT activated
 * - Crisp White icon & label when ACTIVATED
 * - Optional trailing arrow button to open dedicated hazard windows.
 */
@Composable
private fun MapOverlayRow(
    label: String,
    icon: ImageVector,
    active: Boolean,
    testTag: String,
    trailingArrowTag: String? = null,
    trailingArrowDesc: String? = null,
    onTrailingArrowClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val contentTint = if (active) OverlayActiveColor else OverlayInactiveColor
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (active) Color.White.copy(alpha = 0.08f) else Color.Transparent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onClick)
                    .padding(start = 12.dp, end = if (onTrailingArrowClick != null) 4.dp else 12.dp, top = 12.dp, bottom = 12.dp)
                    .testTag(testTag),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentTint,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    fontSize = 13.5.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    color = contentTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            if (onTrailingArrowClick != null) {
                IconButton(
                    onClick = onTrailingArrowClick,
                    modifier = Modifier.testTag(trailingArrowTag.orEmpty())
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = trailingArrowDesc ?: "Open details",
                        tint = if (active) OverlayActiveColor else OverlayInactiveColor.copy(alpha = 0.9f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SidebarToolIconButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    accentTint: Color,
    testTag: String,
    countBadge: String? = null,
    onClick: () -> Unit
) {
    val iconTint = if (active) OverlayActiveColor else accentTint
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (active) accentTint.copy(alpha = 0.20f) else Color.Transparent,
        border = if (active) BorderStroke(1.dp, accentTint.copy(alpha = 0.55f)) else null,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
            if (countBadge != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp, end = 4.dp)
                        .background(color = accentTint, shape = CircleShape)
                        .padding(horizontal = 4.5.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = countBadge,
                        fontFamily = MonoFontFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A),
                        maxLines = 1
                    )
                }
            } else if (active) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 7.dp, end = 7.dp)
                        .size(7.dp)
                        .background(color = accentTint, shape = CircleShape)
                )
            }
        }
    }
}

/**
 * Non-touch-blocking center crosshair reticle & live coordinate readout chip
 * toggled via the Crosshair row inside MAP OVERLAYS.
 */
@Composable
fun MapCrosshairOverlay(
    centerLat: Double,
    centerLon: Double,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(44.dp)) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val r = 11.dp.toPx()
            val gap = 5.dp.toPx()
            val arm = 18.dp.toPx()
            val shadowCol = Color.Black.copy(alpha = 0.55f)
            val strokeCol = Color.White.copy(alpha = 0.94f)

            drawCircle(color = shadowCol, radius = r, center = Offset(cx, cy), style = Stroke(width = 3.2.dp.toPx()))
            drawCircle(color = strokeCol, radius = r, center = Offset(cx, cy), style = Stroke(width = 1.6.dp.toPx()))

            val lines = listOf(
                Offset(cx - arm, cy) to Offset(cx - gap, cy),
                Offset(cx + gap, cy) to Offset(cx + arm, cy),
                Offset(cx, cy - arm) to Offset(cx, cy - gap),
                Offset(cx, cy + gap) to Offset(cx, cy + arm)
            )
            for ((s, e) in lines) {
                drawLine(color = shadowCol, start = s, end = e, strokeWidth = 3.2.dp.toPx(), cap = StrokeCap.Round)
                drawLine(color = strokeCol, start = s, end = e, strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
            }
            drawCircle(color = Color(0xFFFACC15), radius = 2.dp.toPx(), center = Offset(cx, cy))
        }

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0xCC151C28),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
            modifier = Modifier
                .padding(top = 64.dp)
                .testTag("map_crosshair_coords")
        ) {
            Text(
                text = GeoMath.formatCoord(centerLat, centerLon),
                fontFamily = MonoFontFamily,
                fontSize = 10.5.sp,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                maxLines = 1
            )
        }
    }
}
