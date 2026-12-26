package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RoundaboutLeft
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Straight
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TurnLeft
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.TurnSharpLeft
import androidx.compose.material.icons.rounded.TurnSharpRight
import androidx.compose.material.icons.rounded.TurnSlightLeft
import androidx.compose.material.icons.rounded.TurnSlightRight
import androidx.compose.material.icons.rounded.UTurnLeft
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.FollowTrackTarget
import com.example.core.GeoMath
import com.example.core.NavigationTarget
import com.example.core.RoadRouter
import com.example.core.RouteProfile
import com.example.core.RouteState
import com.example.core.TrackProgressSnapshot
import com.example.core.TrackRecordingState
import com.example.ui.theme.LocalMeasurementUnit
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme

/**
 * Prominent top turn-by-turn guidance card shown during Active Navigation Mode.
 * Supports Valhalla/OSRM maneuvers, Follow-Track GPX guidance, Off-Route amber alerts,
 * Voice Mute toggle, and offline direct bearing fallback.
 */
@Composable
fun ActiveNavigationTopCard(
    target: NavigationTarget,
    originLat: Double,
    originLon: Double,
    routeState: RouteState,
    routeProfile: RouteProfile,
    isRecording: Boolean,
    isPaused: Boolean,
    followTrack: FollowTrackTarget? = null,
    trackProgress: TrackProgressSnapshot? = null,
    isOffRoute: Boolean = false,
    crossTrackMeters: Double = 0.0,
    isRerouting: Boolean = false,
    voiceEnabled: Boolean = true,
    onToggleVoice: () -> Unit = {},
    onToggleReverseTrack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val unit = LocalMeasurementUnit.current
    val activeRoute = (routeState as? RouteState.Ready)?.route
    val upcoming = remember(originLat, originLon, activeRoute) {
        if (activeRoute != null) {
            RoadRouter.findUpcomingManeuver(originLat, originLon, activeRoute.maneuvers)
        } else null
    }
    val directKm = remember(originLat, originLon, target) {
        GeoMath.haversineKm(originLat, originLon, target.latitude, target.longitude)
    }
    val directBearing = remember(originLat, originLon, target) {
        GeoMath.bearingDegrees(originLat, originLon, target.latitude, target.longitude)
    }

    val bannerBg = if (isOffRoute) Color(0xFF7A3E00) else Color(0xFF0E4D2B)
    val borderAccent = if (isOffRoute) Color(0xFFF59E0B) else Color(0xFF22C55E)
    val onBanner = Color.White
    val mutedOnBanner = Color.White.copy(alpha = 0.84f)

    val turnIcon = when {
        isOffRoute -> Icons.Rounded.WarningAmber
        followTrack != null -> Icons.Rounded.Straight
        else -> navManeuverIcon(upcoming?.first?.directionKey)
    }
    val primaryDistText = when {
        followTrack != null && trackProgress != null -> {
            if (isOffRoute) "${crossTrackMeters.toInt()} m OFF"
            else GeoMath.formatDistance(trackProgress.remainingKm, unit)
        }
        isOffRoute -> "${crossTrackMeters.toInt()} m OFF"
        else -> GeoMath.formatDistance(upcoming?.second ?: directKm, unit)
    }
    val primaryInstruction = when {
        followTrack != null && trackProgress != null -> when {
            trackProgress.hasArrived -> "Arrived at end of ${followTrack.name}"
            isOffRoute -> "Head ${GeoMath.cardinal(trackProgress.rejoinBearingDeg)} to rejoin trail"
            else -> "Follow ${followTrack.name} · ${GeoMath.cardinal(trackProgress.lookaheadBearingDeg)}"
        }
        isRerouting -> "Recalculating route…"
        isOffRoute -> "Off route · Return toward path"
        else -> upcoming?.first?.instruction ?: "Head ${GeoMath.cardinal(directBearing)} toward ${target.name}"
    }
    val isNoRoadRoute = (routeState as? RouteState.OfflineFallback)?.isNoRoadRoute == true
    val secondaryLine = when {
        followTrack != null && trackProgress != null -> {
            val dir = if (followTrack.isReversed) "Reversed" else "Forward"
            "${(trackProgress.progressFraction * 100).toInt()}% done · $dir · ${trackProgress.crossTrackMeters.toInt()} m offset"
        }
        upcoming?.first?.streetName?.isNotBlank() == true -> upcoming.first.streetName
        activeRoute != null -> "${routeProfile.label} · ${activeRoute.sourceLabel}"
        isNoRoadRoute -> "No road path · Great-circle ${"%.0f".format(directBearing)}° ${GeoMath.cardinal(directBearing)}"
        else -> "Offline direct bearing · ${"%.0f".format(directBearing)}° ${GeoMath.cardinal(directBearing)}"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = bannerBg,
        border = BorderStroke(1.25.dp, borderAccent.copy(alpha = 0.9f)),
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.16f),
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isRerouting) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(24.dp)
                            )
                        } else {
                            Icon(
                                imageVector = turnIcon,
                                contentDescription = primaryInstruction,
                                tint = onBanner,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = primaryDistText,
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = onBanner,
                            maxLines = 1
                        )
                        if (isRecording) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isPaused) NomadTheme.colors.warn else MaterialTheme.colorScheme.error
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.FiberManualRecord,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(8.dp)
                                    )
                                    Text(
                                        text = if (isPaused) "PAUSED" else "REC",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = primaryInstruction,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = onBanner,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = secondaryLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedOnBanner,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = onToggleVoice,
                        modifier = Modifier.testTag("nav_toggle_voice_button")
                    ) {
                        Icon(
                            imageVector = if (voiceEnabled) Icons.AutoMirrored.Rounded.VolumeUp
                            else Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = if (voiceEnabled) "Mute voice guidance" else "Unmute voice guidance",
                            tint = if (voiceEnabled) onBanner else Color.White.copy(alpha = 0.55f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    if (followTrack != null) {
                        IconButton(
                            onClick = onToggleReverseTrack,
                            modifier = Modifier.testTag("nav_reverse_track_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = "Reverse track direction",
                                tint = onBanner,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            if (followTrack != null && trackProgress != null) {
                LinearProgressIndicator(
                    progress = { trackProgress.progressFraction.coerceIn(0f, 1f) },
                    color = if (isOffRoute) Color(0xFFFBBF24) else Color(0xFF22D3EE),
                    trackColor = Color.White.copy(alpha = 0.22f),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * Bottom live navigation dock showing remaining ETA/distance/steps,
 * inline controls to record/pause/save the navigation trip, Re-center, and Exit.
 */
@Composable
fun ActiveNavigationBottomBar(
    target: NavigationTarget,
    originLat: Double,
    originLon: Double,
    routeState: RouteState,
    routeProfile: RouteProfile,
    recording: TrackRecordingState,
    isFollowingCamera: Boolean,
    onRecenter: () -> Unit,
    onStartRecording: () -> Unit,
    onTogglePauseRecording: () -> Unit,
    onStopAndSaveRecording: () -> Unit,
    onExit: () -> Unit,
    followTrack: FollowTrackTarget? = null,
    trackProgress: TrackProgressSnapshot? = null,
    onEnterPip: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val unit = LocalMeasurementUnit.current
    val activeRoute = (routeState as? RouteState.Ready)?.route
    val isNoRoadRoute = (routeState as? RouteState.OfflineFallback)?.isNoRoadRoute == true
    val directKm = remember(originLat, originLon, target) {
        GeoMath.haversineKm(originLat, originLon, target.latitude, target.longitude)
    }
    val remainingKm = when {
        followTrack != null && trackProgress != null -> trackProgress.remainingKm
        activeRoute != null -> activeRoute.distanceKm
        else -> directKm
    }
    val steps = GeoMath.estimateSteps(remainingKm)
    val etaText = when {
        followTrack != null -> "${RoadRouter.formatEta(GeoMath.estimateDirectDurationSec(remainingKm, RouteProfile.WALK))} walk"
        activeRoute != null -> "${RoadRouter.formatEta(activeRoute.durationSec)} ${activeRoute.profile.etaUnit}"
        isNoRoadRoute -> "${RoadRouter.formatEta(GeoMath.estimateFlightDurationSec(remainingKm))} air"
        else -> "${RoadRouter.formatEta(GeoMath.estimateDirectDurationSec(remainingKm, routeProfile))} est."
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!isFollowingCamera) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Start)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onRecenter)
                    .testTag("recenter_navigation_button"),
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.MyLocation,
                        contentDescription = "Re-center on navigation",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Re-center",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 10.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${etaText} · ${GeoMath.formatDistance(remainingKm, unit)}",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = NomadTheme.colors.ok
                        )
                        val metaLine = when {
                            recording.isRecording -> "Recorded ${GeoMath.formatDistance(recording.distanceKm, unit)} · ${GeoMath.formatDuration(recording.elapsedSec)} · ${recording.points.size} pts"
                            isNoRoadRoute -> "Sea ${RoadRouter.formatEta(GeoMath.estimateSeaDurationSec(remainingKm))} · ${target.name}"
                            routeProfile == RouteProfile.WALK -> "${GeoMath.formatSteps(steps)} steps · ${target.name}"
                            else -> target.name
                        }
                        Text(
                            text = metaLine,
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (recording.isRecording) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = onEnterPip,
                        modifier = Modifier.testTag("enter_pip_navigation_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureInPictureAlt,
                            contentDescription = "Minimize to PiP window",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    IconButton(
                        onClick = onExit,
                        modifier = Modifier.testTag("exit_navigation_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Exit navigation mode",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Inline Navigation Recording + Exit controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!recording.isRecording) {
                        Button(
                            onClick = onStartRecording,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("nav_start_recording_button")
                        ) {
                            Icon(
                                Icons.Rounded.FiberManualRecord,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Record Nav", maxLines = 1)
                        }
                    } else {
                        OutlinedButton(
                            onClick = onTogglePauseRecording,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("nav_pause_recording_button")
                        ) {
                            Icon(
                                if (recording.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (recording.isPaused) "Resume" else "Pause", maxLines = 1)
                        }
                        Button(
                            onClick = onStopAndSaveRecording,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("nav_stop_save_recording_button")
                        ) {
                            Icon(
                                Icons.Rounded.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Save Track", maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = onExit,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("nav_exit_button_pill")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ExitToApp,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Exit", maxLines = 1)
                    }
                }
            }
        }
    }
}

fun navManeuverIcon(directionKey: String?): ImageVector = when (directionKey) {
    "left" -> Icons.Rounded.TurnLeft
    "slight_left" -> Icons.Rounded.TurnSlightLeft
    "sharp_left" -> Icons.Rounded.TurnSharpLeft
    "right", "exit" -> Icons.Rounded.TurnRight
    "slight_right" -> Icons.Rounded.TurnSlightRight
    "sharp_right" -> Icons.Rounded.TurnSharpRight
    "uturn" -> Icons.Rounded.UTurnLeft
    "merge" -> Icons.AutoMirrored.Rounded.MergeType
    "roundabout" -> Icons.Rounded.RoundaboutLeft
    "arrive" -> Icons.Rounded.Flag
    else -> Icons.Rounded.Straight
}

/**
 * Google Maps-style top turn preview card displaying the current maneuver, distance,
 * street name, and step index while stepping through a route before departing.
 */
@Composable
fun RoutePreviewTopCard(
    maneuver: com.example.core.RouteManeuver,
    stepIndex: Int,
    totalSteps: Int,
    targetName: String,
    onClosePreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val unit = LocalMeasurementUnit.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0E4D2B),
        border = BorderStroke(1.25.dp, Color(0xFF22C55E).copy(alpha = 0.9f)),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.16f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = navManeuverIcon(maneuver.directionKey),
                        contentDescription = maneuver.instruction,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Step ${stepIndex + 1} of $totalSteps · ${GeoMath.formatDistance(maneuver.distanceKm, unit)}",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFFA7F3D0),
                    maxLines = 1
                )
                Text(
                    text = maneuver.instruction,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = maneuver.streetName.ifBlank { targetName },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onClosePreview,
                modifier = Modifier.testTag("preview_close_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Exit route preview",
                    tint = Color.White
                )
            }
        }
    }
}

/**
 * Compact bottom control bar for Google Maps-style step-by-step Route Preview.
 */
@Composable
fun RoutePreviewBottomBar(
    stepIndex: Int,
    totalSteps: Int,
    onPrevStep: () -> Unit,
    onNextStep: () -> Unit,
    onStartNavigation: () -> Unit,
    onExitPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onPrevStep,
                enabled = stepIndex > 0,
                modifier = Modifier.testTag("preview_prev_step_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronLeft,
                    contentDescription = "Previous turn"
                )
            }
            IconButton(
                onClick = onNextStep,
                enabled = stepIndex < totalSteps - 1,
                modifier = Modifier.testTag("preview_next_step_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Next turn"
                )
            }
            OutlinedButton(
                onClick = onExitPreview,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("preview_exit_button")
            ) {
                Text("Exit", maxLines = 1)
            }
            Button(
                onClick = onStartNavigation,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NomadTheme.colors.ok,
                    contentColor = Color(0xFF06210F)
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("preview_start_nav_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Navigation,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "Start",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
            }
        }
    }
}

