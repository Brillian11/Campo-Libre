package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.DailyForecastDay
import com.example.core.ExtendedWeatherReport
import com.example.core.GeoMath
import com.example.core.LocationInfoClient
import com.example.core.SolarLunarMath
import com.example.core.WeatherUnit
import com.example.ui.theme.LocalWeatherUnit
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Redesigned Weather Forecast window bound to the active pinned map location
 * (if set) or live GPS location. Contains:
 * - Resolved address & copyable coordinates header
 * - Local 24-hour forecast strip with a weather icon on every hour
 * - "Expand" toggle unveiling full analytics: 7-day forecast, temperature candle chart,
 *   precipitation bars, wind compass, AQI candle chart, pressure sparkline, humidity gauge,
 *   UV arc, sun cycle curve, moon phase graphic, and additional atmospheric stats.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherDashboardSheet(
    report: ExtendedWeatherReport?,
    targetLat: Double,
    targetLon: Double,
    isFromPin: Boolean,
    sourceTitle: String,
    isLoading: Boolean,
    hourOffset: Int,
    initialExpanded: Boolean = false,
    onRefresh: () -> Unit,
    onCopyCoords: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val weatherUnit = LocalWeatherUnit.current
    var expanded by remember(initialExpanded) { mutableStateOf(initialExpanded) }

    val solarLunar = remember(targetLat, targetLon) {
        SolarLunarMath.compute(targetLat, targetLon)
    }

    val startIdx = remember(report?.hourlyTimesIso, report?.timezoneId) {
        val times = report?.hourlyTimesIso.orEmpty()
        if (times.isEmpty()) 0
        else {
            val tz = com.example.widgets.WidgetSnapshotStore.resolveTimeZone(report?.timezoneId)
            val prefix = SimpleDateFormat("yyyy-MM-dd'T'HH", Locale.US).apply { timeZone = tz }.format(Date())
            times.indexOfFirst { it.startsWith(prefix) }.coerceAtLeast(0)
        }
    }

    val coordText = GeoMath.formatCoord(targetLat, targetLon)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar: Location badge, address & coordinates
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isFromPin) Icons.Rounded.LocationOn else Icons.Rounded.MyLocation,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = report?.placeName?.takeIf { it.isNotBlank() } ?: sourceTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isFromPin) Color(0x33FACC15) else MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = if (isFromPin) "PIN" else "GPS",
                                fontFamily = MonoFontFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isFromPin) Color(0xFFFACC15) else MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = report?.addressLine?.takeIf { it.isNotBlank() } ?: "Resolving street address…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Weather Coordinates", coordText))
                                onCopyCoords(coordText)
                            }
                            .padding(vertical = 2.dp)
                            .testTag("weather_copy_coords")
                    ) {
                        Text(
                            text = coordText,
                            fontFamily = MonoFontFamily,
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy coordinates",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onRefresh,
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
                    Icon(Icons.Rounded.Close, contentDescription = "Close weather")
                }
            }

            // Combined Hero Card: 2x weather icon + temp/unit + precip lineup on left,
            // merged Feels like / Visibility / Cloud metrics on right (fills blank space)
            val currentPrecipProb = report?.hourlyPrecipProbPct?.getOrNull(startIdx)
            val currentPrecipMm = report?.hourlyPrecipMm?.getOrNull(startIdx)
            val heroIsDay = report?.isDay != false
            val heroIconTint = weatherConditionColor(report?.weatherCode, heroIsDay)
            val feelsTint = report?.apparentTempC?.let { tempAccentColor(it) } ?: Color(0xFF94A3B8)

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (report?.isOfflineFallback == true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = NomadTheme.colors.warnContainer
                            ) {
                                Text(
                                    text = "Offline Cache",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NomadTheme.colors.warn,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Left: large icon, temp alongside unit beneath it, then condition + precipitation line
                        Column(
                            modifier = Modifier.weight(1.05f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Icon(
                                imageVector = weatherConditionIcon(report?.weatherCode),
                                contentDescription = LocationInfoClient.wmoWeatherLabel(report?.weatherCode ?: -1),
                                tint = heroIconTint,
                                modifier = Modifier.size(54.dp)
                            )
                            Text(
                                text = report?.tempC?.let { weatherUnit.formatTemp(it) } ?: "—",
                                fontFamily = MonoFontFamily,
                                fontSize = 24.sp,
                                lineHeight = 26.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = LocationInfoClient.wmoWeatherLabel(report?.weatherCode ?: -1),
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            // Precipitation label + value on one crisp line beneath temperature
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WaterDrop,
                                    contentDescription = "Precipitation",
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Precip",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = buildString {
                                        append(currentPrecipProb?.let { "$it%" } ?: "—")
                                        if (currentPrecipMm != null && currentPrecipMm > 0.0) {
                                            append(" · ${weatherUnit.formatPrecip(currentPrecipMm)}")
                                        }
                                    },
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF38BDF8),
                                    maxLines = 1
                                )
                            }
                        }

                        // Subtle vertical separator
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(82.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                        )

                        // Right: Merged extra atmospheric details (moved up from bottom-most card)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HeroMetricRow(
                                icon = Icons.Rounded.Thermostat,
                                iconTint = feelsTint,
                                label = "Feels like",
                                value = report?.apparentTempC?.let { weatherUnit.formatTemp(it) } ?: "—"
                            )
                            HeroMetricRow(
                                icon = Icons.Rounded.Visibility,
                                iconTint = Color(0xFF38BDF8),
                                label = "Visibility",
                                value = report?.visibilityM?.let {
                                    "${"%.1f".format(Locale.US, it / 1000.0)} km"
                                } ?: "—"
                            )
                            HeroMetricRow(
                                icon = Icons.Rounded.Cloud,
                                iconTint = Color(0xFF94A3B8),
                                label = "Cloud",
                                value = report?.cloudPct?.let { "$it%" } ?: "—"
                            )
                        }
                    }
                }
            }

            // Local forecast (next 24h) — every single hour with semantically colored weather icon
            val times = report?.hourlyTimesIso.orEmpty()
            if (times.isNotEmpty()) {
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
                        val end = minOf(startIdx + 25, times.size)
                        for (idx in startIdx until end) {
                            val rel = idx - startIdx
                            val isSelected = rel == hourOffset
                            val timeShort = if (rel == 0) "Now" else times[idx].substringAfter('T').take(5)
                            val hourInt = times[idx].substringAfter('T').take(2).toIntOrNull()
                            val isHourDay = if (hourInt != null) hourInt in 6..18 else heroIsDay
                            val tempLabel = report?.hourlyTempC?.getOrNull(idx)?.let { weatherUnit.formatTempShort(it) } ?: "—"
                            val prob = report?.hourlyPrecipProbPct?.getOrNull(idx) ?: 0
                            val wind = report?.hourlyWindKmh?.getOrNull(idx)
                            val code = report?.hourlyWeatherCode?.getOrNull(idx)

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = timeShort,
                                        fontFamily = MonoFontFamily,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Icon(
                                        imageVector = weatherConditionIcon(code),
                                        contentDescription = LocationInfoClient.wmoWeatherLabel(code ?: -1),
                                        tint = weatherConditionColor(code, isHourDay),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = tempLabel,
                                        fontFamily = MonoFontFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "$prob%",
                                        fontFamily = MonoFontFamily,
                                        fontSize = 9.5.sp,
                                        color = Color(0xFF38BDF8)
                                    )
                                    Text(
                                        text = wind?.let { weatherUnit.formatWindCompact(it) } ?: "—",
                                        fontFamily = MonoFontFamily,
                                        fontSize = 9.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Expand button directly beneath the 24h strip
            FilledTonalButton(
                onClick = { expanded = !expanded },
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("weather_expand_button")
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (expanded) "Collapse Full Weather" else "Expand Full Weather",
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Expanded comprehensive telemetry dashboard
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // 1. 7-day forecast
                    if (!report?.dailyForecast.isNullOrEmpty()) {
                        SevenDayForecastCard(days = report!!.dailyForecast, weatherUnit = weatherUnit)
                    }

                    // 2. Wind direction & speed directly under 7-day forecast
                    WindCompassCard(
                        windKmh = report?.windSpeedKmh,
                        gustKmh = report?.windGustKmh,
                        windDirDeg = report?.windDirDeg,
                        weatherUnit = weatherUnit
                    )

                    // 3. Pressure & Humidity directly under Wind
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            PressureSparklineCard(
                                pressureHpa = report?.pressureHpa,
                                trendLabel = report?.pressureTrendLabel ?: "Steady",
                                hourlyPressure = report?.hourlyPressureHpa.orEmpty(),
                                startIdx = startIdx
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            HumidityGaugeCard(
                                humidityPct = report?.humidityPct,
                                dewPointC = report?.dewPointC,
                                weatherUnit = weatherUnit
                            )
                        }
                    }

                    // 4. Temperature interactive hourly bar chart
                    if (report != null && report.hourlyTempC.isNotEmpty()) {
                        TemperatureCandleChartCard(
                            timesIso = report.hourlyTimesIso,
                            tempsC = report.hourlyTempC,
                            apparentC = report.hourlyApparentC,
                            startIdx = startIdx,
                            weatherUnit = weatherUnit
                        )
                    }

                    // 5. Precipitation interactive hourly bar chart
                    if (report != null && (report.hourlyPrecipMm.isNotEmpty() || report.hourlyPrecipProbPct.isNotEmpty())) {
                        PrecipitationBarsChartCard(
                            timesIso = report.hourlyTimesIso,
                            precipMm = report.hourlyPrecipMm,
                            precipProbPct = report.hourlyPrecipProbPct,
                            startIdx = startIdx,
                            weatherUnit = weatherUnit
                        )
                    }

                    // 6. AQI interactive hourly bar chart
                    AqiCandleChartCard(
                        timesIso = report?.hourlyTimesIso.orEmpty(),
                        hourlyAqi = report?.hourlyAqi.orEmpty(),
                        startIdx = startIdx,
                        currentAqi = report?.usAqi,
                        pm25 = report?.pm25,
                        pm10 = report?.pm10
                    )

                    // 7. UV Index arc & curve
                    UvIndexArcCard(
                        uvIndex = report?.uvIndex,
                        hourlyUv = report?.hourlyUvIndex.orEmpty(),
                        startIdx = startIdx
                    )

                    // 8. Sun cycle curve chart (offline NOAA ephemeris)
                    SunCycleCurveCard(
                        lat = targetLat,
                        lon = targetLon,
                        report = solarLunar,
                        timezoneId = report?.timezoneId
                    )

                    // 9. Moon phase graphic (offline synodic calc)
                    MoonPhaseGraphicCard(report = solarLunar)

                    Text(
                        text = "Sources: Open-Meteo (forecast & hourly AQI), OpenStreetMap Nominatim (address), offline NOAA ephemeris (sun & moon).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SevenDayForecastCard(
    days: List<DailyForecastDay>,
    weatherUnit: WeatherUnit
) {
    val allMin = days.mapNotNull { it.tempMinC }.minOrNull() ?: 0.0
    val allMax = days.mapNotNull { it.tempMaxC }.maxOrNull() ?: 15.0
    val span = (allMax - allMin).coerceAtLeast(1.0)
    val inFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val outFmt = remember { SimpleDateFormat("EEE", Locale.getDefault()) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "7-Day Forecast",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
            )
            days.forEachIndexed { idx, day ->
                val dayLabel = if (idx == 0) "Today" else {
                    runCatching { inFmt.parse(day.dateIso)?.let { outFmt.format(it) } }.getOrNull() ?: day.dateIso.takeLast(5)
                }
                val low = day.tempMinC ?: allMin
                val high = day.tempMaxC ?: allMax
                val leftFrac = ((low - allMin) / span).toFloat().coerceIn(0f, 0.9f)
                val rightFrac = ((high - allMin) / span).toFloat().coerceIn(leftFrac + 0.08f, 1f)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = dayLabel,
                        fontSize = 12.sp,
                        fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.width(42.dp)
                    )
                    Icon(
                        imageVector = weatherConditionIcon(day.weatherCode),
                        contentDescription = LocationInfoClient.wmoWeatherLabel(day.weatherCode ?: -1),
                        tint = weatherConditionColor(day.weatherCode, isDay = true),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "${day.precipProbMaxPct ?: 0}%",
                        fontFamily = MonoFontFamily,
                        fontSize = 10.sp,
                        color = Color(0xFF38BDF8),
                        modifier = Modifier.width(30.dp)
                    )
                    Text(
                        text = weatherUnit.formatTempShort(low),
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(28.dp)
                    )
                    androidx.compose.foundation.Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                    ) {
                        val r = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.12f),
                            cornerRadius = r
                        )
                        val startX = size.width * leftFrac
                        val barW = (size.width * (rightFrac - leftFrac)).coerceAtLeast(8.dp.toPx())
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color(0xFF38BDF8), Color(0xFFFBBF24), Color(0xFFF97316)),
                                startX = startX,
                                endX = startX + barW
                            ),
                            topLeft = androidx.compose.ui.geometry.Offset(startX, 0f),
                            size = androidx.compose.ui.geometry.Size(barW, size.height),
                            cornerRadius = r
                        )
                    }
                    Text(
                        text = weatherUnit.formatTempShort(high),
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.width(28.dp)
                    )
                    day.uvMax?.let { uv ->
                        Text(
                            text = "UV${"%.0f".format(Locale.US, uv)}",
                            fontFamily = MonoFontFamily,
                            fontSize = 9.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(30.dp)
                        )
                    }
                }
                if (idx < days.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                }
            }
        }
    }
}

@Composable
private fun HeroMetricRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = iconTint,
            modifier = Modifier.size(15.dp)
        )
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

