package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.GeoMath
import com.example.core.LiveNavigationSnapshot
import com.example.ui.theme.LocalMeasurementUnit
import com.example.ui.theme.MonoFontFamily

/**
 * Compact Google Maps-style Picture-in-Picture (PiP) navigation overlay.
 * Leaves the center MapLibre viewport open and frames only the essential turn arrow,
 * next-turn distance, and ETA / off-route state so it stays legible in a tiny floating window.
 */
@Composable
fun PipNavigationOverlay(
    snapshot: LiveNavigationSnapshot,
    modifier: Modifier = Modifier
) {
    val unit = LocalMeasurementUnit.current
    val bannerBg = if (snapshot.isOffRoute) Color(0xFF7A3E00) else Color(0xFF0E4D2B)
    val borderColor = if (snapshot.isOffRoute) Color(0xFFF59E0B) else Color(0xFF22C55E)

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(6.dp)
    ) {
        // Top compact turn strip
        Surface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = bannerBg.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, borderColor.copy(alpha = 0.9f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.16f),
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (snapshot.isOffRoute) Icons.Rounded.WarningAmber
                            else navManeuverIcon(snapshot.directionKey),
                            contentDescription = snapshot.instruction,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (snapshot.isOffRoute) {
                            "${snapshot.crossTrackMeters.toInt()} m OFF"
                        } else if (snapshot.isFollowTrack) {
                            "${(snapshot.progressFraction * 100).toInt()}% · ${GeoMath.formatDistance(snapshot.remainingDistanceKm, unit)}"
                        } else {
                            GeoMath.formatDistance(snapshot.nextTurnDistanceKm, unit)
                        },
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                        maxLines = 1
                    )
                    Text(
                        text = if (snapshot.isRerouting) "Rerouting…"
                        else snapshot.streetName.ifBlank { snapshot.instruction.ifBlank { snapshot.targetName } },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Bottom ETA pill (with thin trail progress bar when following a GPX track)
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF0E1211).copy(alpha = 0.86f),
            border = BorderStroke(0.75.dp, borderColor.copy(alpha = 0.65f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = snapshot.etaText.ifBlank { "Live GPS" },
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (snapshot.isOffRoute) Color(0xFFFBBF24) else Color(0xFF4ADE80),
                        maxLines = 1
                    )
                    Text(
                        text = GeoMath.formatDistance(snapshot.remainingDistanceKm, unit),
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1
                    )
                }
                if (snapshot.isFollowTrack) {
                    LinearProgressIndicator(
                        progress = { snapshot.progressFraction.coerceIn(0f, 1f) },
                        color = Color(0xFF22D3EE),
                        trackColor = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

/**
 * Compact pill reminding the user that NOMAD is running over the lockscreen in navigation mode.
 */
@Composable
fun LockscreenModeChip(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = Color(0xFF0E1211).copy(alpha = 0.82f),
        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Lockscreen navigation mode active",
                tint = Color(0xFFFBBF24),
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = "LOCKSCREEN NAV",
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1
            )
        }
    }
}
