package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingFlat
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.SolarLunarMath
import com.example.core.SolarLunarReport
import com.example.core.WeatherUnit
import com.example.ui.theme.MonoFontFamily
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sin

internal fun tempAccentColor(tempC: Double): Color = when {
    tempC <= 0.0 -> Color(0xFF38BDF8)
    tempC <= 10.0 -> Color(0xFF22D3EE)
    tempC <= 18.0 -> Color(0xFF4ADE80)
    tempC <= 26.0 -> Color(0xFFFBBF24)
    tempC <= 33.0 -> Color(0xFFF97316)
    else -> Color(0xFFEF4444)
}

private fun precipRateColor(mmPerHr: Double, probPct: Int): Color = when {
    mmPerHr >= 7.5 -> Color(0xFF7C3AED)   // Heavy violet
    mmPerHr >= 2.5 -> Color(0xFF2563EB)   // Moderate deep blue
    mmPerHr >= 0.4 -> Color(0xFF38BDF8)   // Light sky blue
    mmPerHr > 0.0 -> Color(0xFF7DD3FC)    // Trace mist blue
    probPct >= 40 -> Color(0xFF60A5FA).copy(alpha = 0.45f)
    else -> Color(0xFF38BDF8).copy(alpha = 0.25f)
}

private fun aqiBandColor(aqi: Int): Color = when {
    aqi <= 50 -> Color(0xFF22C55E)   // Good — Green
    aqi <= 100 -> Color(0xFFEAB308)  // Moderate — Yellow
    aqi <= 150 -> Color(0xFFF97316)  // USG — Orange
    aqi <= 200 -> Color(0xFFEF4444)  // Unhealthy — Red
    aqi <= 300 -> Color(0xFF9333EA)  // Very Unhealthy — Purple
    else -> Color(0xFF7F1D1D)        // Hazardous — Dark Maroon
}

private fun aqiBandLabel(aqi: Int): String = when {
    aqi <= 50 -> "Good"
    aqi <= 100 -> "Moderate"
    aqi <= 150 -> "Sensitive"
    aqi <= 200 -> "Unhealthy"
    aqi <= 300 -> "Very Unhealthy"
    else -> "Hazardous"
}

private fun uvBandColor(uv: Double): Color = when {
    uv < 3.0 -> Color(0xFF22C55E)
    uv < 6.0 -> Color(0xFFEAB308)
    uv < 8.0 -> Color(0xFFF97316)
    uv < 11.0 -> Color(0xFFEF4444)
    else -> Color(0xFFA855F7)
}

private fun windCardinal(deg: Double?): String {
    if (deg == null || !deg.isFinite()) return "—"
    val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val idx = (((deg % 360.0) + 360.0) % 360.0 / 45.0).roundToInt() % 8
    return dirs[idx]
}

private data class HourlyBarEntry(
    val timeLabel: String,
    val dateLabel: String,
    val value: Double,
    val color: Color,
    val readoutPrimary: String,
    val readoutSecondary: String
)

/**
 * Clean vertical hourly bar/histogram chart modeled after dense environmental
 * rate monitors: left Y-axis ticks, faint horizontal gridlines, color-coded
 * solid vertical hourly bars, bottom X-axis timestamps + dates, and instant
 * tap or drag-scrubbing to reveal the exact value for any hour.
 */
@Composable
private fun InteractiveHourlyBarChart(
    bars: List<HourlyBarEntry>,
    minY: Double,
    maxY: Double,
    yTickFormatter: (Double) -> String,
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
    chartHeightDp: Int = 128
) {
    if (bars.isEmpty()) return
    val span = (maxY - minY).coerceAtLeast(0.1)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Inline selected-bar readout pill or gentle tap hint
        val activeBar = selectedIndex?.let { bars.getOrNull(it) }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (activeBar != null) activeBar.color.copy(alpha = 0.16f)
            else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
            border = if (activeBar != null) BorderStroke(1.dp, activeBar.color.copy(alpha = 0.55f)) else null
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (activeBar != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(activeBar.color, RoundedCornerShape(2.dp))
                        )
                        Text(
                            text = "${activeBar.dateLabel} · ${activeBar.timeLabel}",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = activeBar.readoutPrimary,
                            fontFamily = MonoFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = activeBar.color
                        )
                        if (activeBar.readoutSecondary.isNotBlank()) {
                            Text(
                                text = activeBar.readoutSecondary,
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TouchApp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Tap or slide across any bar to inspect hourly rate",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Y-axis + vertical hourly bars canvas
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeightDp.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Y-axis ticks (5 ticks from maxY down to minY)
            Column(
                modifier = Modifier
                    .width(34.dp)
                    .fillMaxHeight()
                    .padding(top = 2.dp, bottom = 2.dp, end = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                for (step in 4 downTo 0) {
                    val v = minY + span * (step / 4.0)
                    Text(
                        text = yTickFormatter(v),
                        fontFamily = MonoFontFamily,
                        fontSize = 8.5.sp,
                        color = tickColor,
                        maxLines = 1,
                        textAlign = TextAlign.End
                    )
                }
            }

            // Bars area with tap & horizontal scrub gesture
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(bars.size) {
                        detectTapGestures { offset ->
                            if (size.width <= 0 || bars.isEmpty()) return@detectTapGestures
                            val idx = ((offset.x / size.width.toFloat()) * bars.size)
                                .toInt()
                                .coerceIn(0, bars.lastIndex)
                            onSelectIndex(if (selectedIndex == idx) null else idx)
                        }
                    }
                    .pointerInput(bars.size) {
                        detectHorizontalDragGestures { change, _ ->
                            if (size.width <= 0 || bars.isEmpty()) return@detectHorizontalDragGestures
                            val idx = ((change.position.x / size.width.toFloat()) * bars.size)
                                .toInt()
                                .coerceIn(0, bars.lastIndex)
                            onSelectIndex(idx)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val topPad = 6.dp.toPx()
                val botPad = 2.dp.toPx()
                val plotH = (h - topPad - botPad).coerceAtLeast(16f)
                val baseY = topPad + plotH

                // 5 faint horizontal reference gridlines
                for (step in 0..4) {
                    val y = topPad + plotH * (step / 4f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = if (step == 4) 1.dp.toPx() else 0.7.dp.toPx()
                    )
                }

                val slotW = w / bars.size.coerceAtLeast(1)
                val gap = (slotW * 0.28f).coerceIn(1.5.dp.toPx(), 4.dp.toPx())
                val barW = (slotW - gap).coerceAtLeast(2.dp.toPx())

                bars.forEachIndexed { idx, entry ->
                    val frac = ((entry.value - minY) / span).toFloat().coerceIn(0f, 1f)
                    val barH = if (frac > 0f) (frac * plotH).coerceAtLeast(3.dp.toPx()) else 2.dp.toPx()
                    val x = idx * slotW + gap * 0.5f
                    val y = baseY - barH
                    val isSelected = selectedIndex == idx
                    val alpha = when {
                        selectedIndex == null -> 0.94f
                        isSelected -> 1f
                        else -> 0.35f
                    }

                    // Flat-bottom, slightly rounded-top vertical bar matching Image 2
                    val corner = CornerRadius(1.8.dp.toPx(), 1.8.dp.toPx())
                    drawRoundRect(
                        color = entry.color.copy(alpha = alpha),
                        topLeft = Offset(x, y),
                        size = Size(barW, barH),
                        cornerRadius = corner
                    )

                    if (isSelected) {
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(x - 0.5.dp.toPx(), y - 0.5.dp.toPx()),
                            size = Size(barW + 1.dp.toPx(), barH + 1.dp.toPx()),
                            cornerRadius = corner,
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                    }
                }
            }
        }

        // Bottom X-axis timestamps (evenly spaced)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 34.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val tickPositions = if (bars.size <= 6) bars.indices.toList()
            else listOf(0, bars.size / 4, bars.size / 2, (bars.size * 3) / 4, bars.lastIndex).distinct()
            tickPositions.forEach { pos ->
                Text(
                    text = bars[pos].timeLabel,
                    fontFamily = MonoFontFamily,
                    fontSize = 8.5.sp,
                    color = tickColor,
                    maxLines = 1
                )
            }
        }

        // Corner start / end dates matching Image 2 layout
        val firstDate = bars.first().dateLabel
        val lastDate = bars.last().dateLabel
        if (firstDate.isNotBlank() || lastDate.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 34.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = firstDate,
                    fontFamily = MonoFontFamily,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = tickColor.copy(alpha = 0.8f)
                )
                if (lastDate != firstDate) {
                    Text(
                        text = lastDate,
                        fontFamily = MonoFontFamily,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = tickColor.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

private fun formatShortDate(iso: String): String {
    val datePart = iso.substringBefore('T')
    val parts = datePart.split('-')
    return if (parts.size == 3) "${parts[2]}-${parts[1]}" else datePart
}

@Composable
internal fun TemperatureCandleChartCard(
    timesIso: List<String>,
    tempsC: List<Double?>,
    apparentC: List<Double?>,
    startIdx: Int,
    weatherUnit: WeatherUnit
) {
    val count = minOf(24, (tempsC.size - startIdx).coerceAtLeast(0))
    if (count < 2) return
    var selectedIdx by remember(startIdx, count) { mutableStateOf<Int?>(null) }

    val bars = remember(timesIso, tempsC, apparentC, startIdx, count, weatherUnit) {
        buildList {
            for (i in 0 until count) {
                val idx = startIdx + i
                val rawC = tempsC.getOrNull(idx) ?: continue
                val feelsC = apparentC.getOrNull(idx)
                val iso = timesIso.getOrNull(idx).orEmpty()
                val displayVal = when (weatherUnit) {
                    WeatherUnit.CELSIUS -> rawC
                    WeatherUnit.FAHRENHEIT -> rawC * 9.0 / 5.0 + 32.0
                }
                add(
                    HourlyBarEntry(
                        timeLabel = if (i == 0) "Now" else iso.substringAfter('T').take(5),
                        dateLabel = formatShortDate(iso),
                        value = displayVal,
                        color = tempAccentColor(rawC),
                        readoutPrimary = "${"%.1f".format(Locale.US, displayVal)}${weatherUnit.tempSymbol}",
                        readoutSecondary = feelsC?.let { "Feels ${weatherUnit.formatTempShort(it)}" }.orEmpty()
                    )
                )
            }
        }
    }
    if (bars.size < 2) return

    val minVal = kotlin.math.floor((bars.minOf { it.value } - 2.0) / 2.0) * 2.0
    val maxVal = kotlin.math.ceil((bars.maxOf { it.value } + 2.0) / 2.0) * 2.0
    val avgTempC = (startIdx until (startIdx + count)).mapNotNull { tempsC.getOrNull(it) }.average()

    WeatherChartCard(
        title = "Temperature (Hourly Rate)",
        subtitle = "Low ${weatherUnit.formatTemp((startIdx until (startIdx + count)).mapNotNull { tempsC.getOrNull(it) }.minOrNull() ?: 0.0)} · High ${weatherUnit.formatTemp((startIdx until (startIdx + count)).mapNotNull { tempsC.getOrNull(it) }.maxOrNull() ?: 0.0)}",
        icon = Icons.Rounded.Thermostat,
        accent = tempAccentColor(avgTempC)
    ) {
        InteractiveHourlyBarChart(
            bars = bars,
            minY = minVal,
            maxY = maxVal.coerceAtLeast(minVal + 4.0),
            yTickFormatter = { "${round(it).toInt()}°" },
            selectedIndex = selectedIdx,
            onSelectIndex = { selectedIdx = it }
        )
    }
}

@Composable
internal fun PrecipitationBarsChartCard(
    timesIso: List<String>,
    precipMm: List<Double?>,
    precipProbPct: List<Int?>,
    startIdx: Int,
    weatherUnit: WeatherUnit
) {
    val maxSize = maxOf(precipMm.size, precipProbPct.size)
    val count = minOf(24, (maxSize - startIdx).coerceAtLeast(0))
    if (count < 2) return
    var selectedIdx by remember(startIdx, count) { mutableStateOf<Int?>(null) }

    val bars = remember(timesIso, precipMm, precipProbPct, startIdx, count, weatherUnit) {
        buildList {
            for (i in 0 until count) {
                val idx = startIdx + i
                val mm = (precipMm.getOrNull(idx) ?: 0.0).coerceAtLeast(0.0)
                val prob = (precipProbPct.getOrNull(idx) ?: 0).coerceIn(0, 100)
                val iso = timesIso.getOrNull(idx).orEmpty()
                val displayVal = when (weatherUnit) {
                    WeatherUnit.CELSIUS -> mm
                    WeatherUnit.FAHRENHEIT -> mm / 25.4
                }
                val unitLabel = if (weatherUnit == WeatherUnit.CELSIUS) "mm/h" else "in/h"
                add(
                    HourlyBarEntry(
                        timeLabel = if (i == 0) "Now" else iso.substringAfter('T').take(5),
                        dateLabel = formatShortDate(iso),
                        value = displayVal,
                        color = precipRateColor(mm, prob),
                        readoutPrimary = "${"%.1f".format(Locale.US, displayVal)} $unitLabel",
                        readoutSecondary = "$prob% chance"
                    )
                )
            }
        }
    }
    if (bars.isEmpty()) return

    val total24 = (startIdx until minOf(startIdx + 24, precipMm.size)).sumOf { precipMm.getOrNull(it) ?: 0.0 }
    val rawMax = bars.maxOfOrNull { it.value } ?: 0.0
    val maxY = if (weatherUnit == WeatherUnit.CELSIUS) maxOf(rawMax * 1.15, 2.0) else maxOf(rawMax * 1.15, 0.1)

    WeatherChartCard(
        title = "Precipitation (Hourly Rate)",
        subtitle = "Next 24h total: ${weatherUnit.formatPrecip(total24)}",
        icon = Icons.Rounded.WaterDrop,
        accent = Color(0xFF38BDF8)
    ) {
        InteractiveHourlyBarChart(
            bars = bars,
            minY = 0.0,
            maxY = maxY,
            yTickFormatter = {
                if (weatherUnit == WeatherUnit.CELSIUS) "%.1f".format(Locale.US, it)
                else "%.2f".format(Locale.US, it)
            },
            selectedIndex = selectedIdx,
            onSelectIndex = { selectedIdx = it }
        )
    }
}

@Composable
internal fun AqiCandleChartCard(
    timesIso: List<String>,
    hourlyAqi: List<Int?>,
    startIdx: Int,
    currentAqi: Int?,
    pm25: Double?,
    pm10: Double?
) {
    val count = minOf(24, (hourlyAqi.size - startIdx).coerceAtLeast(0))
    var selectedIdx by remember(startIdx, count) { mutableStateOf<Int?>(null) }

    val bars = remember(timesIso, hourlyAqi, startIdx, count) {
        buildList {
            for (i in 0 until count) {
                val idx = startIdx + i
                val aqi = hourlyAqi.getOrNull(idx) ?: continue
                val iso = timesIso.getOrNull(idx).orEmpty()
                add(
                    HourlyBarEntry(
                        timeLabel = if (i == 0) "Now" else iso.substringAfter('T').take(5),
                        dateLabel = formatShortDate(iso),
                        value = aqi.toDouble(),
                        color = aqiBandColor(aqi),
                        readoutPrimary = "$aqi AQI",
                        readoutSecondary = aqiBandLabel(aqi)
                    )
                )
            }
        }
    }

    val displayAqi = currentAqi ?: bars.firstOrNull()?.value?.roundToInt()
    val aqiColor = displayAqi?.let(::aqiBandColor) ?: Color(0xFF64748B)
    val aqiLabel = displayAqi?.let(::aqiBandLabel) ?: "Unavailable"

    WeatherChartCard(
        title = "Air Quality Index (Hourly US AQI)",
        subtitle = "$aqiLabel · PM2.5 ${pm25?.let { "%.1f".format(Locale.US, it) } ?: "—"} · PM10 ${pm10?.let { "%.1f".format(Locale.US, it) } ?: "—"} µg/m³",
        icon = Icons.Rounded.Air,
        accent = aqiColor
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = displayAqi?.toString() ?: "—",
                fontFamily = MonoFontFamily,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = aqiColor
            )
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = aqiColor.copy(alpha = 0.20f)
            ) {
                Text(
                    text = aqiLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = aqiColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }

        if (bars.size >= 2) {
            val rawMax = bars.maxOfOrNull { it.value } ?: 100.0
            val maxY = maxOf((kotlin.math.ceil(rawMax / 50.0) * 50.0), 100.0)
            InteractiveHourlyBarChart(
                bars = bars,
                minY = 0.0,
                maxY = maxY,
                yTickFormatter = { "${round(it).toInt()}" },
                selectedIndex = selectedIdx,
                onSelectIndex = { selectedIdx = it }
            )
        }
    }
}

@Composable
internal fun WindCompassCard(
    windKmh: Double?,
    gustKmh: Double?,
    windDirDeg: Double?,
    weatherUnit: WeatherUnit
) {
    val accent = Color(0xFF22D3EE)
    val flowDeg = (((windDirDeg ?: 0.0) + 180.0) % 360.0).toFloat()

    WeatherChartCard(
        title = "Wind Direction & Speed",
        subtitle = "From ${windCardinal(windDirDeg)} (${windDirDeg?.roundToInt() ?: 0}°)",
        icon = Icons.Rounded.Air,
        accent = accent
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier.size(64.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(64.dp)) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val r = size.minDimension * 0.45f
                    drawCircle(accent.copy(alpha = 0.14f), radius = r, center = c)
                    drawCircle(accent.copy(alpha = 0.55f), radius = r, center = c, style = Stroke(1.5.dp.toPx()))
                    for (deg in 0 until 360 step 45) {
                        val rad = deg * PI / 180.0
                        val outer = Offset(c.x + (r * sin(rad)).toFloat(), c.y - (r * cos(rad)).toFloat())
                        val inner = Offset(c.x + ((r - 5.dp.toPx()) * sin(rad)).toFloat(), c.y - ((r - 5.dp.toPx()) * cos(rad)).toFloat())
                        drawLine(Color.White.copy(alpha = 0.4f), inner, outer, strokeWidth = 1.2.dp.toPx())
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = "Wind flow direction",
                    tint = accent,
                    modifier = Modifier
                        .size(26.dp)
                        .rotate(flowDeg)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = windKmh?.let { weatherUnit.formatWind(it) } ?: "—",
                    fontFamily = MonoFontFamily,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Gusts: ${gustKmh?.let { weatherUnit.formatWind(it) } ?: "—"}",
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun PressureSparklineCard(
    pressureHpa: Double?,
    trendLabel: String,
    hourlyPressure: List<Double?>,
    startIdx: Int
) {
    val accent = Color(0xFFA78BFA)
    val pts = (startIdx until minOf(startIdx + 24, hourlyPressure.size)).mapNotNull { hourlyPressure.getOrNull(it) }
    val trendIcon = when (trendLabel) {
        "Rising" -> Icons.Rounded.TrendingUp
        "Falling" -> Icons.Rounded.TrendingDown
        else -> Icons.Rounded.TrendingFlat
    }

    WeatherChartCard(
        title = "Pressure",
        subtitle = trendLabel,
        icon = Icons.Rounded.Speed,
        accent = accent
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = pressureHpa?.let { "${"%.0f".format(Locale.US, it)} hPa" } ?: "—",
                fontFamily = MonoFontFamily,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
            Icon(trendIcon, contentDescription = trendLabel, tint = accent, modifier = Modifier.size(20.dp))
        }
        if (pts.size >= 2) {
            val minP = pts.minOrNull() ?: 1000.0
            val maxP = pts.maxOrNull() ?: 1020.0
            val span = (maxP - minP).coerceAtLeast(2.0)
            Canvas(modifier = Modifier.fillMaxWidth().height(42.dp)) {
                val p = Path()
                pts.forEachIndexed { idx, v ->
                    val x = idx.toFloat() / (pts.size - 1).coerceAtLeast(1) * size.width
                    val y = size.height - ((v - minP) / span).toFloat() * (size.height - 6.dp.toPx()) - 3.dp.toPx()
                    if (idx == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                drawPath(p, color = accent, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
            }
        }
    }
}

@Composable
internal fun HumidityGaugeCard(
    humidityPct: Int?,
    dewPointC: Double?,
    weatherUnit: WeatherUnit
) {
    val accent = Color(0xFF06B6D4)
    val frac = ((humidityPct ?: 0) / 100f).coerceIn(0f, 1f)
    WeatherChartCard(
        title = "Humidity",
        subtitle = "Dew point: ${dewPointC?.let { weatherUnit.formatTemp(it) } ?: "—"}",
        icon = Icons.Rounded.WaterDrop,
        accent = accent
    ) {
        Text(
            text = humidityPct?.let { "$it%" } ?: "—",
            fontFamily = MonoFontFamily,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold
        )
        Canvas(modifier = Modifier.fillMaxWidth().height(12.dp)) {
            drawRoundRect(
                color = accent.copy(alpha = 0.2f),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(Color(0xFF38BDF8), Color(0xFF06B6D4), Color(0xFF2563EB))),
                size = Size(size.width * frac, size.height),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
        }
    }
}

@Composable
internal fun UvIndexArcCard(
    uvIndex: Double?,
    hourlyUv: List<Double?>,
    startIdx: Int
) {
    val uv = (uvIndex ?: 0.0).coerceAtLeast(0.0)
    val accent = uvBandColor(uv)
    val risk = when {
        uv < 3.0 -> "Low"
        uv < 6.0 -> "Moderate"
        uv < 8.0 -> "High"
        uv < 11.0 -> "Very High"
        else -> "Extreme"
    }
    WeatherChartCard(
        title = "UV Index",
        subtitle = risk,
        icon = Icons.Rounded.WbSunny,
        accent = accent
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(modifier = Modifier.size(64.dp, 40.dp), contentAlignment = Alignment.BottomCenter) {
                Canvas(modifier = Modifier.size(64.dp)) {
                    val strokeW = 7.dp.toPx()
                    drawArc(
                        color = Color.White.copy(alpha = 0.14f),
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(strokeW / 2f, size.height * 0.28f),
                        size = Size(size.width - strokeW, size.width - strokeW),
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                    val sweep = (uv / 12.0).toFloat().coerceIn(0f, 1f) * 180f
                    drawArc(
                        color = accent,
                        startAngle = 180f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(strokeW / 2f, size.height * 0.28f),
                        size = Size(size.width - strokeW, size.width - strokeW),
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = "%.1f".format(Locale.US, uv),
                    fontFamily = MonoFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            val pts = (startIdx until minOf(startIdx + 12, hourlyUv.size)).mapNotNull { hourlyUv.getOrNull(it) }
            if (pts.size >= 2) {
                val maxU = (pts.maxOrNull() ?: 5.0).coerceAtLeast(3.0)
                Canvas(modifier = Modifier.weight(1f).height(34.dp)) {
                    val p = Path()
                    pts.forEachIndexed { idx, v ->
                        val x = idx.toFloat() / (pts.size - 1).coerceAtLeast(1) * size.width
                        val y = size.height - (v / maxU).toFloat().coerceIn(0f, 1f) * (size.height - 4.dp.toPx()) - 2.dp.toPx()
                        if (idx == 0) p.moveTo(x, y) else p.lineTo(x, y)
                    }
                    drawPath(p, color = accent, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                }
            }
        }
    }
}

@Composable
internal fun SunCycleCurveCard(
    lat: Double,
    lon: Double,
    report: SolarLunarReport,
    timezoneId: String? = null
) {
    val amber = Color(0xFFFBBF24)
    val tz = com.example.widgets.WidgetSnapshotStore.resolveTimeZone(timezoneId)
    val nowCal = Calendar.getInstance(tz)
    val tzHours = tz.getOffset(nowCal.timeInMillis) / 3_600_000.0
    val nowMin = nowCal.get(Calendar.HOUR_OF_DAY) * 60.0 + nowCal.get(Calendar.MINUTE)
    val jdBase = (nowCal.timeInMillis / 86_400_000.0) + 2440587.5 - ((nowMin / 60.0 - tzHours) / 24.0)

    WeatherChartCard(
        title = "Sun Cycle",
        subtitle = "Daylight ${report.dayLengthLabel} · Alt ${"%.0f".format(Locale.US, report.sunAltitudeDeg)}°",
        icon = Icons.Rounded.WbSunny,
        accent = amber
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
        ) {
            val w = size.width
            val h = size.height
            val horizonY = h * 0.62f
            drawLine(
                color = Color.White.copy(alpha = 0.28f),
                start = Offset(0f, horizonY),
                end = Offset(w, horizonY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
            )

            val curve = Path()
            val fillPath = Path()
            val samples = 48
            for (i in 0..samples) {
                val mins = i * (1440.0 / samples)
                val alt = SolarLunarMath.sunPosition(lat, lon, mins, tzHours, jdBase).first
                val x = (mins / 1440.0).toFloat() * w
                val y = horizonY - (alt / 90.0).toFloat().coerceIn(-0.6f, 0.92f) * (h * 0.56f)
                if (i == 0) {
                    curve.moveTo(x, y)
                    fillPath.moveTo(x, horizonY)
                    fillPath.lineTo(x, y)
                } else {
                    curve.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(w, horizonY)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(amber.copy(alpha = 0.28f), Color.Transparent),
                    startY = 0f,
                    endY = horizonY
                )
            )
            drawPath(
                path = curve,
                color = amber.copy(alpha = 0.85f),
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            )

            val curAlt = SolarLunarMath.sunPosition(lat, lon, nowMin, tzHours, jdBase).first
            val sx = (nowMin / 1440.0).toFloat() * w
            val sy = horizonY - (curAlt / 90.0).toFloat().coerceIn(-0.6f, 0.92f) * (h * 0.56f)
            drawCircle(color = amber.copy(alpha = 0.35f), radius = 10.dp.toPx(), center = Offset(sx, sy))
            drawCircle(color = if (curAlt >= -0.83) amber else Color(0xFF94A3B8), radius = 5.dp.toPx(), center = Offset(sx, sy))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MiniStatColumn("Sunrise", report.sunriseLocal)
            MiniStatColumn("Noon", report.solarNoonLocal)
            MiniStatColumn("Sunset", report.sunsetLocal)
            MiniStatColumn("Golden", report.goldenHourEveningStart)
        }
    }
}

@Composable
internal fun MoonPhaseGraphicCard(report: SolarLunarReport) {
    val silver = Color(0xFFE2E8F0)
    WeatherChartCard(
        title = "Moon Phase",
        subtitle = "${report.moonPhaseName} · Age ${"%.1f".format(Locale.US, report.moonAgeDays)}d",
        icon = Icons.Rounded.NightsStay,
        accent = silver
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Canvas(modifier = Modifier.size(56.dp)) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension * 0.44f
                drawCircle(color = Color(0xFF1E293B), radius = r, center = c)
                val frac = (report.moonIlluminationPct / 100f).coerceIn(0f, 1f)
                val startAngle = if (report.moonWaxing) -90f else 90f
                if (frac > 0.02f) {
                    drawArc(
                        color = Color(0xFFF8FAFC),
                        startAngle = startAngle,
                        sweepAngle = 180f * (if (frac > 0.5f) 1f else (frac * 2f).coerceIn(0.15f, 1f)),
                        useCenter = true,
                        topLeft = Offset(c.x - r, c.y - r),
                        size = Size(r * 2f, r * 2f)
                    )
                    if (frac > 0.52f) {
                        val ovalW = r * 2f * ((frac - 0.5f) * 2f)
                        drawOval(
                            color = Color(0xFFF8FAFC),
                            topLeft = Offset(c.x - ovalW / 2f, c.y - r),
                            size = Size(ovalW, r * 2f)
                        )
                    } else if (frac < 0.48f) {
                        val ovalW = r * 2f * (1f - frac * 2f)
                        drawOval(
                            color = Color(0xFF1E293B),
                            topLeft = Offset(c.x - ovalW / 2f, c.y - r),
                            size = Size(ovalW, r * 2f)
                        )
                    }
                }
                drawCircle(color = silver.copy(alpha = 0.45f), radius = r, center = c, style = Stroke(1.2.dp.toPx()))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${report.moonIlluminationPct}% lit",
                    fontFamily = MonoFontFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (report.moonWaxing) "Waxing toward Full Moon" else "Waning toward New Moon",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MiniStatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            fontSize = 9.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun WeatherChartCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    content: @Composable () -> Unit
) {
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            content()
        }
    }
}
