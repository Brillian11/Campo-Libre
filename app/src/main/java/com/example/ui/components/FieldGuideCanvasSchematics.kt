package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.ui.theme.MonoFontFamily
import kotlin.math.cos
import kotlin.math.sin

data class SchematicPalette(
    val bg: Color,
    val panelBg: Color,
    val ink: Color,
    val muted: Color,
    val grid: Color,
    val amber: Color,
    val sage: Color,
    val cyan: Color,
    val red: Color
)

@Composable
fun FieldGuideVectorSchematic(
    key: String,
    palette: SchematicPalette,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        drawGridBackdrop(palette.grid)
        when (key) {
            "firstaid_cpr_rhythm" -> drawCprRhythm(measurer, palette)
            "firstaid_hypothermia_wrap" -> drawHypothermiaWrap(measurer, palette)
            "shelter_thermal_profile" -> drawThermalProfile(measurer, palette)
            "water_edibility_flow" -> drawEdibilityFlow(measurer, palette)
            "knots_tautline_rigging" -> drawTautLineRigging(measurer, palette)
            "comms_morse_sos" -> drawMorseSos(measurer, palette)
            "nav_topo_contours" -> drawTopoContours(measurer, palette)
            "nav_weather_clouds" -> drawWeatherClouds(measurer, palette)
            "nav_solar_celestial" -> drawSolarCelestial(measurer, palette)
        }
    }
}

private fun DrawScope.drawGridBackdrop(gridColor: Color) {
    val step = size.width / 16f
    var x = step
    while (x < size.width) {
        drawLine(gridColor.copy(alpha = 0.28f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        x += step
    }
    var y = step
    while (y < size.height) {
        drawLine(gridColor.copy(alpha = 0.28f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        y += step
    }
}

private fun DrawScope.drawTag(
    measurer: TextMeasurer,
    text: String,
    offset: Offset,
    color: Color,
    fontSizeSp: Float = 10f,
    bold: Boolean = true
) {
    drawText(
        textMeasurer = measurer,
        text = text,
        topLeft = offset,
        style = TextStyle(
            color = color,
            fontFamily = MonoFontFamily,
            fontSize = fontSizeSp.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
    )
}

private fun DrawScope.drawCprRhythm(measurer: TextMeasurer, p: SchematicPalette) {
    val w = size.width
    val h = size.height
    drawTag(measurer, "CPR CADENCE: 30 COMPRESSIONS : 2 BREATHS", Offset(w * 0.05f, h * 0.07f), p.amber, 10.5f)

    // Left panel: compression depth profile
    val boxL = w * 0.05f
    val boxW = w * 0.42f
    val boxT = h * 0.22f
    val boxH = h * 0.65f
    drawRoundRect(p.panelBg, Offset(boxL, boxT), Size(boxW, boxH), CornerRadius(14f, 14f))
    drawRoundRect(p.red.copy(alpha = 0.55f), Offset(boxL, boxT), Size(boxW, boxH), CornerRadius(14f, 14f), style = Stroke(2f))
    drawTag(measurer, "STERNUM DEPTH", Offset(boxL + 14f, boxT + 12f), p.ink, 9.5f)
    drawTag(measurer, "5-6 CM (2-2.4 IN)", Offset(boxL + 14f, boxT + 30f), p.red, 9.5f)

    val chestY = boxT + boxH * 0.56f
    drawRoundRect(p.ink.copy(alpha = 0.2f), Offset(boxL + 22f, chestY), Size(boxW - 44f, 28f), CornerRadius(12f, 12f))
    // Downward compression arrow & recoil arrow
    val midX = boxL + boxW * 0.5f
    drawLine(p.red, Offset(midX - 18f, boxT + boxH * 0.34f), Offset(midX - 18f, chestY + 12f), strokeWidth = 4f, cap = StrokeCap.Round)
    drawLine(p.sage, Offset(midX + 18f, chestY + 12f), Offset(midX + 18f, boxT + boxH * 0.34f), strokeWidth = 4f, cap = StrokeCap.Round)
    drawTag(measurer, "PUSH", Offset(midX - 38f, boxT + boxH * 0.74f), p.red, 8.5f)
    drawTag(measurer, "RECOIL", Offset(midX + 6f, boxT + boxH * 0.74f), p.sage, 8.5f)

    // Right panel: 100-120 BPM pulse & recovery position
    val rL = w * 0.52f
    val rW = w * 0.43f
    drawRoundRect(p.panelBg, Offset(rL, boxT), Size(rW, boxH), CornerRadius(14f, 14f))
    drawRoundRect(p.amber.copy(alpha = 0.55f), Offset(rL, boxT), Size(rW, boxH), CornerRadius(14f, 14f), style = Stroke(2f))
    drawTag(measurer, "100-120 BPM RATE", Offset(rL + 14f, boxT + 12f), p.ink, 9.5f)

    // Beat bars
    val barBaseY = boxT + boxH * 0.44f
    val stepX = (rW - 32f) / 10f
    for (i in 0 until 10) {
        val barH = if (i % 3 == 0) 32f else 22f
        val barColor = if (i < 8) p.amber else p.cyan
        drawRoundRect(
            barColor,
            Offset(rL + 16f + i * stepX, barBaseY - barH),
            Size(stepX * 0.65f, barH),
            CornerRadius(4f, 4f)
        )
    }
    drawTag(measurer, "30 PUSH -> 2 RESCUE BREATHS", Offset(rL + 14f, barBaseY + 12f), p.muted, 8.5f)
    drawTag(measurer, "IF BREATHING: RECOVERY SIDE", Offset(rL + 14f, boxT + boxH * 0.72f), p.sage, 8.5f)
    drawTag(measurer, "TILT CHIN · CLEAR AIRWAY", Offset(rL + 14f, boxT + boxH * 0.84f), p.ink, 8.5f)
}

private fun DrawScope.drawHypothermiaWrap(measurer: TextMeasurer, p: SchematicPalette) {
    val w = size.width
    val h = size.height
    drawTag(measurer, "HYPOTHERMIA VAPOR-BARRIER BURRITO WRAP", Offset(w * 0.05f, h * 0.07f), p.cyan, 10.5f)

    // Concentric cross-section layers
    val cx = w * 0.34f
    val cy = h * 0.56f
    val radii = listOf(h * 0.34f to p.amber, h * 0.27f to p.cyan, h * 0.20f to p.sage, h * 0.12f to p.red)
    for ((rad, col) in radii) {
        drawCircle(col.copy(alpha = 0.22f), radius = rad, center = Offset(cx, cy))
        drawCircle(col, radius = rad, center = Offset(cx, cy), style = Stroke(3f))
    }
    // Ground insulation pad underneath
    drawRoundRect(p.ink.copy(alpha = 0.25f), Offset(w * 0.06f, h * 0.86f), Size(w * 0.56f, 12f), CornerRadius(6f, 6f))

    val legX = w * 0.62f
    drawTag(measurer, "1. WINDPROOF TARP SHELL", Offset(legX, h * 0.23f), p.amber, 9f)
    drawTag(measurer, "2. FOIL / VAPOR BARRIER", Offset(legX, h * 0.36f), p.cyan, 9f)
    drawTag(measurer, "3. DRY FLEECE / LOFT", Offset(legX, h * 0.49f), p.sage, 9f)
    drawTag(measurer, "4. WARM CORE PACKS", Offset(legX, h * 0.62f), p.red, 9f)
    drawTag(measurer, "   (CHEST, NECK, GROIN)", Offset(legX, h * 0.72f), p.muted, 8.5f)
    drawTag(measurer, "5. R-4+ FOAM GROUND PAD", Offset(legX, h * 0.84f), p.ink, 9f)
}

private fun DrawScope.drawThermalProfile(measurer: TextMeasurer, p: SchematicPalette) {
    val w = size.width
    val h = size.height
    drawTag(measurer, "SHELTER HEAT RETENTION & REFLECTOR GEOMETRY", Offset(w * 0.05f, h * 0.07f), p.amber, 10.5f)

    // Ground line
    val groundY = h * 0.82f
    drawLine(p.ink.copy(alpha = 0.5f), Offset(w * 0.05f, groundY), Offset(w * 0.95f, groundY), strokeWidth = 3f)

    // Lean-to frame on left
    val roofPath = Path().apply {
        moveTo(w * 0.10f, groundY)
        lineTo(w * 0.36f, h * 0.30f)
    }
    drawPath(roofPath, p.sage, style = Stroke(8f, cap = StrokeCap.Round))
    // Raised bed under lean-to
    drawRoundRect(p.sage.copy(alpha = 0.55f), Offset(w * 0.15f, groundY - 18f), Size(w * 0.18f, 12f), CornerRadius(4f, 4f))
    drawTag(measurer, "10CM DRY BED", Offset(w * 0.12f, groundY + 8f), p.sage, 8.5f)

    // Fire in center-right
    val fireX = w * 0.56f
    val firePath = Path().apply {
        moveTo(fireX - 18f, groundY)
        lineTo(fireX, h * 0.56f)
        lineTo(fireX + 18f, groundY)
        close()
    }
    drawPath(firePath, p.amber.copy(alpha = 0.85f))

    // Log reflector wall on far right
    for (i in 0..4) {
        drawCircle(p.amber.copy(alpha = 0.45f), 11f, Offset(w * 0.72f, groundY - 12f - i * 22f))
        drawCircle(p.ink, 11f, Offset(w * 0.72f, groundY - 12f - i * 22f), style = Stroke(2.2f))
    }
    // Radiant heat wave arrows
    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
    drawLine(p.red, Offset(w * 0.70f, h * 0.52f), Offset(w * 0.28f, h * 0.66f), strokeWidth = 3f, pathEffect = dash)
    drawLine(p.amber, Offset(fireX - 12f, h * 0.65f), Offset(w * 0.30f, groundY - 16f), strokeWidth = 3f, pathEffect = dash)

    drawTag(measurer, "RADIANT BOUNCE", Offset(w * 0.38f, h * 0.37f), p.red, 9f)
    drawTag(measurer, "GREEN LOG", Offset(w * 0.76f, h * 0.44f), p.ink, 9f)
    drawTag(measurer, "BACKSTOP", Offset(w * 0.76f, h * 0.55f), p.ink, 9f)
    drawTag(measurer, "FACE SMOKE DOWNWIND", Offset(w * 0.48f, groundY + 8f), p.muted, 8.5f)
}

private fun DrawScope.drawEdibilityFlow(measurer: TextMeasurer, p: SchematicPalette) {
    val w = size.width
    val h = size.height
    drawTag(measurer, "24-HOUR UNIVERSAL EDIBILITY TEST SEQUENCE", Offset(w * 0.05f, h * 0.07f), p.sage, 10.5f)

    val steps = listOf(
        "1. SEPARATE" to "1 part only",
        "2. SKIN 15m" to "Inner wrist",
        "3. LIP 15m" to "No burn/tingle",
        "4. CHEW 15m" to "Spit if bitter",
        "5. SWALLOW 8h" to "1 tsp -> wait"
    )
    val cardW = w * 0.165f
    val gap = w * 0.02f
    val startX = w * 0.05f
    val topY = h * 0.24f
    val cardH = h * 0.40f

    steps.forEachIndexed { i, (title, sub) ->
        val x = startX + i * (cardW + gap)
        val col = if (i == 4) p.amber else p.sage
        drawRoundRect(p.panelBg, Offset(x, topY), Size(cardW, cardH), CornerRadius(10f, 10f))
        drawRoundRect(col, Offset(x, topY), Size(cardW, cardH), CornerRadius(10f, 10f), style = Stroke(2f))
        drawTag(measurer, title, Offset(x + 8f, topY + 14f), col, 8.5f)
        drawTag(measurer, sub, Offset(x + 8f, topY + 38f), p.ink, 8f, bold = false)
    }

    drawRoundRect(p.red.copy(alpha = 0.16f), Offset(w * 0.05f, h * 0.72f), Size(w * 0.90f, h * 0.20f), CornerRadius(10f, 10f))
    drawRoundRect(p.red, Offset(w * 0.05f, h * 0.72f), Size(w * 0.90f, h * 0.20f), CornerRadius(10f, 10f), style = Stroke(2f))
    drawTag(measurer, "AVOID IMMEDIATELY: MILKY SAP · 3-LEAF CLUSTERS · ALMOND ODOR · MUSHROOMS", Offset(w * 0.08f, h * 0.78f), p.red, 8.5f)
}

private fun DrawScope.drawTautLineRigging(measurer: TextMeasurer, p: SchematicPalette) {
    val w = size.width
    val h = size.height
    drawTag(measurer, "TAUT-LINE GUYLINE HITCH (SLIDES & LOCKS)", Offset(w * 0.05f, h * 0.07f), p.amber, 10.5f)

    // Tree / stake on right
    drawCircle(p.sage, 24f, Offset(w * 0.85f, h * 0.54f), style = Stroke(6f))
    drawTag(measurer, "STAKE", Offset(w * 0.80f, h * 0.71f), p.sage, 9f)

    // Standing line horizontal
    val lineY = h * 0.54f
    drawLine(p.ink, Offset(w * 0.06f, lineY), Offset(w * 0.82f, lineY), strokeWidth = 6f, cap = StrokeCap.Round)
    drawLine(p.ink, Offset(w * 0.58f, lineY), Offset(w * 0.83f, lineY - 18f), strokeWidth = 5f)

    // Inside 2 coils
    drawRoundRect(p.amber, Offset(w * 0.30f, lineY - 14f), Size(14f, 28f), CornerRadius(7f, 7f), style = Stroke(5f))
    drawRoundRect(p.amber, Offset(w * 0.36f, lineY - 14f), Size(14f, 28f), CornerRadius(7f, 7f), style = Stroke(5f))
    // Locking coil outside
    drawRoundRect(p.red, Offset(w * 0.21f, lineY - 14f), Size(14f, 28f), CornerRadius(7f, 7f), style = Stroke(5f))

    drawTag(measurer, "<- SLIDE TO TENSION", Offset(w * 0.14f, h * 0.28f), p.amber, 9f)
    drawTag(measurer, "1 OUTER LOCK", Offset(w * 0.14f, h * 0.73f), p.red, 9f)
    drawTag(measurer, "2 INNER COILS", Offset(w * 0.36f, h * 0.73f), p.amber, 9f)
    drawTag(measurer, "TO TARP GROMMET <-", Offset(w * 0.06f, h * 0.42f), p.muted, 8.5f)
}

private fun DrawScope.drawMorseSos(measurer: TextMeasurer, p: SchematicPalette) {
    val w = size.width
    val h = size.height
    drawTag(measurer, "INTERNATIONAL SOS & GROUND-TO-AIR SYMBOLS", Offset(w * 0.05f, h * 0.07f), p.cyan, 10.5f)

    // Morse sequence bar
    val yM = h * 0.32f
    var x = w * 0.06f
    val dot = w * 0.032f
    val dash = w * 0.088f
    val gap = w * 0.022f
    val parts = listOf(dot, dot, dot, -1f, dash, dash, dash, -1f, dot, dot, dot)
    parts.forEachIndexed { idx, width ->
        if (width < 0f) {
            x += w * 0.045f
        } else {
            val col = if (idx in 4..6) p.red else p.amber
            drawRoundRect(col, Offset(x, yM), Size(width, 20f), CornerRadius(8f, 8f))
            x += width + gap
        }
    }
    drawTag(measurer, "S (. . .)   O (- - -)   S (. . .)   | 3-COUNT FLASH OR WHISTLE BURSTS", Offset(w * 0.06f, yM + 30f), p.ink, 8.5f)

    // 3 Ground-to-air symbols at bottom
    val symY = h * 0.56f
    val symH = h * 0.32f
    val cols = listOf(Triple("V", "NEED AID", p.amber), Triple("X", "MEDICAL HELP", p.red), Triple("->", "HEADING DIR", p.sage))
    cols.forEachIndexed { i, (sym, label, col) ->
        val bx = w * (0.06f + i * 0.31f)
        val bw = w * 0.27f
        drawRoundRect(p.panelBg, Offset(bx, symY), Size(bw, symH), CornerRadius(12f, 12f))
        drawRoundRect(col, Offset(bx, symY), Size(bw, symH), CornerRadius(12f, 12f), style = Stroke(2f))
        drawTag(measurer, sym, Offset(bx + bw * 0.38f, symY + 14f), col, 16f)
        drawTag(measurer, label, Offset(bx + 12f, symY + symH - 28f), p.ink, 8.5f)
    }
}

private fun DrawScope.drawTopoContours(measurer: TextMeasurer, p: SchematicPalette) {
    val w = size.width
    val h = size.height
    drawTag(measurer, "TOPOGRAPHIC CONTOURS & COMPASS DECLINATION", Offset(w * 0.05f, h * 0.07f), p.sage, 10.5f)

    // Concentric hill + saddle contour on left
    val cx1 = w * 0.28f
    val cy1 = h * 0.55f
    listOf(w * 0.20f, w * 0.14f, w * 0.08f).forEachIndexed { i, r ->
        drawOval(
            color = if (i == 2) p.amber else p.sage,
            topLeft = Offset(cx1 - r, cy1 - r * 0.72f),
            size = Size(r * 2f, r * 1.44f),
            style = Stroke(if (i == 0) 3.5f else 2.2f)
        )
    }
    drawTag(measurer, "SUMMIT", Offset(cx1 - 24f, cy1 - 10f), p.amber, 8.5f)
    drawTag(measurer, "TIGHT = STEEP", Offset(w * 0.06f, h * 0.85f), p.ink, 8.5f)

    // Compass declination dial on right
    val cx2 = w * 0.73f
    val cy2 = h * 0.56f
    val rad = h * 0.28f
    drawCircle(p.panelBg, rad, Offset(cx2, cy2))
    drawCircle(p.amber, rad, Offset(cx2, cy2), style = Stroke(3f))
    // True North vertical
    drawLine(p.ink, Offset(cx2, cy2 + rad * 0.65f), Offset(cx2, cy2 - rad * 0.85f), strokeWidth = 3f)
    // Magnetic North tilted 15 deg East
    val radAngle = Math.toRadians(-72.0)
    val mx = cx2 + (rad * 0.85f * cos(radAngle)).toFloat()
    val my = cy2 + (rad * 0.85f * sin(radAngle)).toFloat()
    drawLine(p.red, Offset(cx2, cy2), Offset(mx, my), strokeWidth = 4f, cap = StrokeCap.Round)
    drawTag(measurer, "TN", Offset(cx2 - 14f, cy2 - rad - 16f), p.ink, 9f)
    drawTag(measurer, "MN", Offset(mx + 4f, my - 10f), p.red, 9f)
    drawTag(measurer, "RED IN SHED", Offset(cx2 - 44f, cy2 + rad + 4f), p.amber, 8.5f)
}

private fun DrawScope.drawWeatherClouds(measurer: TextMeasurer, p: SchematicPalette) {
    val w = size.width
    val h = size.height
    drawTag(measurer, "CLOUD WARNING & BAROMETER STORM LADDER", Offset(w * 0.05f, h * 0.07f), p.cyan, 10.5f)

    // Fair Cumulus (left), Shifting Altocumulus (mid), Storm Anvil (right)
    val baseY = h * 0.76f
    drawLine(p.sage, Offset(w * 0.05f, baseY), Offset(w * 0.95f, baseY), strokeWidth = 2.5f)

    // Cumulus fair
    drawRoundRect(p.sage.copy(alpha = 0.25f), Offset(w * 0.06f, h * 0.44f), Size(w * 0.24f, h * 0.20f), CornerRadius(30f, 30f))
    drawRoundRect(p.sage, Offset(w * 0.06f, h * 0.44f), Size(w * 0.24f, h * 0.20f), CornerRadius(30f, 30f), style = Stroke(2.5f))
    drawTag(measurer, "FLAT CUMULUS", Offset(w * 0.06f, h * 0.67f), p.sage, 8.5f)
    drawTag(measurer, "FAIR WEATHER", Offset(w * 0.06f, h * 0.80f), p.ink, 8.5f)

    // Cirrostratus / Halo warning
    val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
    drawLine(p.amber, Offset(w * 0.36f, h * 0.34f), Offset(w * 0.60f, h * 0.34f), strokeWidth = 4f, pathEffect = dash)
    drawLine(p.amber, Offset(w * 0.38f, h * 0.44f), Offset(w * 0.58f, h * 0.44f), strokeWidth = 4f, pathEffect = dash)
    drawTag(measurer, "LOWERING DECK", Offset(w * 0.36f, h * 0.67f), p.amber, 8.5f)
    drawTag(measurer, "RAIN 12-24H", Offset(w * 0.36f, h * 0.80f), p.ink, 8.5f)

    // Cumulonimbus Anvil
    val anvil = Path().apply {
        moveTo(w * 0.72f, h * 0.64f)
        lineTo(w * 0.74f, h * 0.32f)
        lineTo(w * 0.65f, h * 0.24f)
        lineTo(w * 0.94f, h * 0.24f)
        lineTo(w * 0.86f, h * 0.34f)
        lineTo(w * 0.84f, h * 0.64f)
        close()
    }
    drawPath(anvil, p.red.copy(alpha = 0.25f))
    drawPath(anvil, p.red, style = Stroke(3f, join = StrokeJoin.Round))
    drawTag(measurer, "ANVIL / 30-30", Offset(w * 0.68f, h * 0.67f), p.red, 8.5f)
    drawTag(measurer, "SEEK LOW SHELTER", Offset(w * 0.66f, h * 0.80f), p.red, 8.5f)
}

private fun DrawScope.drawSolarCelestial(measurer: TextMeasurer, p: SchematicPalette) {
    val w = size.width
    val h = size.height
    drawTag(measurer, "SHADOW-STICK EAST-WEST & POLARIS NORTH", Offset(w * 0.05f, h * 0.07f), p.amber, 10.5f)

    // Left: Shadow-stick method
    val stickBase = Offset(w * 0.24f, h * 0.70f)
    drawLine(p.ink, stickBase, Offset(w * 0.24f, h * 0.36f), strokeWidth = 5f, cap = StrokeCap.Round)
    val mark1 = Offset(w * 0.10f, h * 0.56f)
    val mark2 = Offset(w * 0.39f, h * 0.56f)
    drawLine(p.amber, mark1, mark2, strokeWidth = 3.5f)
    drawCircle(p.amber, 7f, mark1)
    drawCircle(p.red, 7f, mark2)
    drawTag(measurer, "W", Offset(mark1.x - 16f, mark1.y - 20f), p.amber, 9.5f)
    drawTag(measurer, "E (15m)", Offset(mark2.x + 4f, mark2.y - 20f), p.red, 9.5f)
    drawTag(measurer, "N IS PERP ABOVE", Offset(w * 0.07f, h * 0.81f), p.sage, 8.5f)

    // Right: Big Dipper pointer -> Polaris
    val stars = listOf(
        Offset(w * 0.56f, h * 0.76f),
        Offset(w * 0.62f, h * 0.68f),
        Offset(w * 0.68f, h * 0.66f),
        Offset(w * 0.74f, h * 0.70f),
        Offset(w * 0.76f, h * 0.82f),
        Offset(w * 0.86f, h * 0.80f),
        Offset(w * 0.86f, h * 0.68f)
    )
    for (i in 0 until stars.lastIndex) {
        drawLine(p.cyan.copy(alpha = 0.55f), stars[i], stars[i + 1], strokeWidth = 2f)
    }
    stars.forEach { drawCircle(p.ink, 5f, it) }
    val polaris = Offset(w * 0.86f, h * 0.28f)
    val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
    drawLine(p.amber, stars.last(), polaris, strokeWidth = 2.5f, pathEffect = dash)
    drawCircle(p.amber, 9f, polaris)
    drawTag(measurer, "POLARIS (TRUE N)", Offset(w * 0.56f, h * 0.24f), p.amber, 9.5f)
    drawTag(measurer, "5X POINTER GAP", Offset(w * 0.58f, h * 0.44f), p.muted, 8.5f)
}
