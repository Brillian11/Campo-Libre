package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.GnssSatInfo
import com.example.core.GnssSnapshot
import com.example.core.GpsFix
import com.example.core.SolarLunarMath
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun SkyGnssPane(
    gpsLocation: Pair<Double, Double>?,
    gpsFix: GpsFix?,
    gnssSnapshot: GnssSnapshot,
    onStartGnss: () -> Boolean,
    onStopGnss: () -> Unit
) {
    var activeSubTab by remember { mutableIntStateOf(0) } // 0 = GNSS Skyplot, 1 = Sun & Moon
    var dayOffset by remember { mutableIntStateOf(0) }
    var gnssPermissionOk by remember { mutableStateOf(true) }

    LaunchedEffect(activeSubTab) {
        if (activeSubTab == 0) {
            gnssPermissionOk = onStartGnss()
        }
    }
    DisposableEffect(Unit) {
        onDispose { onStopGnss() }
    }

    val lat = gpsFix?.latitude ?: gpsLocation?.first ?: -6.2088
    val lon = gpsFix?.longitude ?: gpsLocation?.second ?: 106.8456
    val solarReport = remember(lat, lon, dayOffset) {
        SolarLunarMath.compute(lat, lon, System.currentTimeMillis() + dayOffset * 86_400_000L)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("sky_gnss_pane"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = activeSubTab == 0,
                    onClick = { activeSubTab = 0 },
                    leadingIcon = { Icon(Icons.Rounded.SatelliteAlt, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    label = { Text("GNSS Satellites") },
                    modifier = Modifier.weight(1f).testTag("tab_gnss_skyplot")
                )
                FilterChip(
                    selected = activeSubTab == 1,
                    onClick = { activeSubTab = 1 },
                    leadingIcon = { Icon(Icons.Rounded.WbSunny, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    label = { Text("Sun & Moon") },
                    modifier = Modifier.weight(1f).testTag("tab_sun_moon")
                )
            }
        }

        if (activeSubTab == 0) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Live GNSS Skyplot",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "${gnssSnapshot.usedCount}/${gnssSnapshot.totalCount} used · ${String.format(Locale.US, "%.1f", gnssSnapshot.avgCn0)} dB-Hz",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = NomadTheme.colors.ok
                            )
                        }

                        if (!gnssPermissionOk) {
                            Text(
                                text = "Location permission required to stream hardware GNSS satellite diagnostics.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NomadTheme.colors.warn
                            )
                        }

                        GnssRadarCanvas(
                            satellites = gnssSnapshot.satellites,
                            modifier = Modifier
                                .fillMaxWidth(0.8f)
                                .aspectRatio(1f)
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LegendDot("GPS", Color(0xFF22C55E))
                            LegendDot("GALILEO", Color(0xFF38BDF8))
                            LegendDot("GLONASS", Color(0xFFF59E0B))
                            LegendDot("BEIDOU", Color(0xFFA855F7))
                        }
                    }
                }
            }

            if (gnssSnapshot.satellites.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Listening for GNSS ephemeris & C/N0 signal frames. Step near open sky or window for live satellite telemetry.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(gnssSnapshot.satellites.take(24), key = { "${it.constellation}_${it.svid}" }) { sat ->
                    SatSignalRow(sat)
                }
            }
        } else {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${solarReport.dateLabel} · ${solarReport.timezoneLabel}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "Pos %.3f, %.3f · Alt %+.1f° · Az %.0f°",
                                        lat,
                                        lon,
                                        solarReport.sunAltitudeDeg,
                                        solarReport.sunAzimuthDeg
                                    ),
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = solarReport.dayLengthLabel,
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(onClick = { dayOffset-- }, modifier = Modifier.weight(1f)) { Text("-1 Day") }
                            OutlinedButton(onClick = { dayOffset = 0 }, modifier = Modifier.weight(1f)) { Text("Today") }
                            OutlinedButton(onClick = { dayOffset++ }, modifier = Modifier.weight(1f)) { Text("+1 Day") }
                        }

                        SolarTimeRow("Nautical Dawn", solarReport.nauticalDawnLocal)
                        SolarTimeRow("Civil Dawn (First Light)", solarReport.civilDawnLocal)
                        SolarTimeRow("Sunrise", solarReport.sunriseLocal, highlight = true)
                        SolarTimeRow("Morning Golden Hour Ends", solarReport.goldenHourMorningEnd)
                        SolarTimeRow("Solar Noon", solarReport.solarNoonLocal)
                        SolarTimeRow("Evening Golden Hour Starts", solarReport.goldenHourEveningStart)
                        SolarTimeRow("Sunset", solarReport.sunsetLocal, highlight = true)
                        SolarTimeRow("Civil Dusk (Last Light)", solarReport.civilDuskLocal)
                        SolarTimeRow("Nautical Dusk", solarReport.nauticalDuskLocal)
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(56.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NightsStay,
                                contentDescription = solarReport.moonPhaseName,
                                tint = Color(0xFFFDE68A),
                                modifier = Modifier.size(40.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = solarReport.moonPhaseName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Illumination ${solarReport.moonIlluminationPct}% · Age ${String.format(Locale.US, "%.1f", solarReport.moonAgeDays)}d (${if (solarReport.moonWaxing) "Waxing" else "Waning"})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GnssRadarCanvas(
    satellites: List<GnssSatInfo>,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier = modifier) {
        val radius = kotlin.math.min(size.width, size.height) * 0.45f
        val cx = size.width / 2f
        val cy = size.height / 2f

        listOf(1f, 0.66f, 0.33f).forEach { frac ->
            drawCircle(
                color = gridColor,
                radius = radius * frac,
                center = Offset(cx, cy),
                style = Stroke(width = 1.5f)
            )
        }
        drawLine(gridColor, Offset(cx - radius, cy), Offset(cx + radius, cy), strokeWidth = 1.5f)
        drawLine(gridColor, Offset(cx, cy - radius), Offset(cx, cy + radius), strokeWidth = 1.5f)

        for (sat in satellites) {
            val elevNorm = ((90f - sat.elevationDeg.coerceIn(0f, 90f)) / 90f)
            val r = radius * elevNorm
            val rad = (sat.azimuthDeg - 90f) * (PI / 180.0)
            val x = cx + (r * cos(rad)).toFloat()
            val y = cy + (r * sin(rad)).toFloat()
            val dotColor = constellationColor(sat.constellation)
            if (sat.usedInFix) {
                drawCircle(color = dotColor, radius = 9f, center = Offset(x, y))
            } else {
                drawCircle(color = dotColor, radius = 7f, center = Offset(x, y), style = Stroke(width = 3f))
            }
        }
    }
}

private fun constellationColor(name: String): Color = when (name) {
    "GPS" -> Color(0xFF22C55E)
    "GALILEO" -> Color(0xFF38BDF8)
    "GLONASS" -> Color(0xFFF59E0B)
    "BEIDOU" -> Color(0xFFA855F7)
    else -> Color(0xFFEC4899)
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Canvas(modifier = Modifier.size(8.dp)) { drawCircle(color = color) }
        Text(text = label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun SatSignalRow(sat: GnssSatInfo) {
    val norm = (sat.cn0DbHz / 50f).coerceIn(0f, 1f)
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "${sat.constellation.take(3)}-${sat.svid}",
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = constellationColor(sat.constellation),
                modifier = Modifier.size(width = 64.dp, height = 20.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LinearProgressIndicator(
                    progress = { norm },
                    color = if (sat.usedInFix) NomadTheme.colors.ok else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.fillMaxWidth().height(6.dp)
                )
                Text(
                    text = "El ${sat.elevationDeg.roundToInt()}° · Az ${sat.azimuthDeg.roundToInt()}°${if (sat.usedInFix) " · FIX" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "${sat.cn0DbHz.roundToInt()} dB",
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
private fun SolarTimeRow(label: String, timeValue: String, highlight: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal
        )
        Text(
            text = timeValue,
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}
