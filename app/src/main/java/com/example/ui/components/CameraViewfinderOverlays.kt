package com.example.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.WbSunny
import java.util.Locale
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.MonoFontFamily
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt

/**
 * Crisp non-interactive composition grid overlay for the live camera viewfinder.
 */
@Composable
fun CameraGridOverlay(
    mode: CameraGridMode,
    modifier: Modifier = Modifier
) {
    if (mode == CameraGridMode.OFF) return
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val lineColor = Color.White.copy(alpha = 0.42f)
        val stroke = 1.dp.toPx()

        when (mode) {
            CameraGridMode.OFF -> Unit
            CameraGridMode.RULE_OF_THIRDS -> {
                for (i in 1..2) {
                    val x = w * (i / 3f)
                    val y = h * (i / 3f)
                    drawLine(lineColor, Offset(x, 0f), Offset(x, h), stroke)
                    drawLine(lineColor, Offset(0f, y), Offset(w, y), stroke)
                }
            }
            CameraGridMode.FOUR_BY_FOUR -> {
                for (i in 1..3) {
                    val x = w * (i / 4f)
                    val y = h * (i / 4f)
                    drawLine(lineColor, Offset(x, 0f), Offset(x, h), stroke)
                    drawLine(lineColor, Offset(0f, y), Offset(w, y), stroke)
                }
            }
            CameraGridMode.GOLDEN -> {
                val g1 = 0.382f
                val g2 = 0.618f
                drawLine(lineColor, Offset(w * g1, 0f), Offset(w * g1, h), stroke)
                drawLine(lineColor, Offset(w * g2, 0f), Offset(w * g2, h), stroke)
                drawLine(lineColor, Offset(0f, h * g1), Offset(w, h * g1), stroke)
                drawLine(lineColor, Offset(0f, h * g2), Offset(w, h * g2), stroke)
            }
            CameraGridMode.CROSSHAIR -> {
                val cx = w * 0.5f
                val cy = h * 0.5f
                val arm = size.minDimension * 0.08f
                val accent = Color(0xFFFCD34D).copy(alpha = 0.72f)
                drawLine(accent, Offset(cx - arm, cy), Offset(cx + arm, cy), stroke * 1.4f)
                drawLine(accent, Offset(cx, cy - arm), Offset(cx, cy + arm), stroke * 1.4f)
                drawCircle(
                    color = accent,
                    radius = arm * 0.45f,
                    center = Offset(cx, cy),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke * 1.2f)
                )
            }
        }
    }
}

/**
 * Live horizon spirit level reading gravity/accelerometer with display rotation remapping.
 */
@Composable
fun CameraLevelOverlay(
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    if (!enabled) return
    val context = LocalContext.current
    val view = LocalView.current
    var rollDeg by remember { mutableFloatStateOf(0f) }

    DisposableEffect(context) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sm == null || sensor == null) {
            return@DisposableEffect onDispose { }
        }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rawX = event.values[0]
                val rawY = event.values[1]
                val rotation = view.display?.rotation ?: Surface.ROTATION_0
                val (gx, gy) = when (rotation) {
                    Surface.ROTATION_90 -> -rawY to rawX
                    Surface.ROTATION_180 -> -rawX to -rawY
                    Surface.ROTATION_270 -> rawY to -rawX
                    else -> rawX to rawY
                }
                val angle = Math.toDegrees(atan2(gx.toDouble(), gy.toDouble())).toFloat()
                val clamped = angle.coerceIn(-45f, 45f)
                rollDeg = rollDeg * 0.72f + clamped * 0.28f
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }

    val isLevel = abs(rollDeg) < 1.5f
    val color = if (isLevel) Color(0xFF4ADE80) else Color(0xFFFCD34D)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val halfSpan = size.minDimension * 0.22f
            val stroke = (if (isLevel) 2.6.dp else 1.8.dp).toPx()
            val gap = 16.dp.toPx()

            drawLine(Color.White.copy(alpha = 0.55f), Offset(cx - halfSpan - 12.dp.toPx(), cy), Offset(cx - halfSpan, cy), 1.4.dp.toPx())
            drawLine(Color.White.copy(alpha = 0.55f), Offset(cx + halfSpan, cy), Offset(cx + halfSpan + 12.dp.toPx(), cy), 1.4.dp.toPx())

            rotate(degrees = -rollDeg, pivot = Offset(cx, cy)) {
                drawLine(color, Offset(cx - halfSpan, cy), Offset(cx - gap, cy), stroke)
                drawLine(color, Offset(cx + gap, cy), Offset(cx + halfSpan, cy), stroke)
                drawCircle(color, radius = 3.dp.toPx(), center = Offset(cx, cy))
            }
        }
        Surface(
            color = Color.Black.copy(alpha = 0.52f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = 42.dp)
        ) {
            Text(
                text = if (isLevel) "0° LEVEL" else "${rollDeg.roundToInt()}°",
                fontFamily = MonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = color,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

/**
 * Standard photographic ISO stops filtered to the device's real supported sensor range.
 */
fun resolveIsoStops(supportedIsoRange: IntRange?): List<Int> {
    val baseStops = listOf(100, 125, 160, 200, 250, 320, 400, 500, 640, 800, 1000, 1250, 1600, 2000, 2500, 3200, 6400)
    if (supportedIsoRange == null) return listOf(100, 200, 400, 800, 1600, 3200)
    val filtered = baseStops.filter { it in supportedIsoRange }
    return if (filtered.size >= 2) filtered else listOf(supportedIsoRange.first, supportedIsoRange.last).distinct()
}

/**
 * Formats a CameraX exposure compensation index and step into a concise EV label (e.g., "+1.0", "0.0", "-0.7").
 */
fun formatExposureEv(exposureIndex: Int, exposureStepEv: Float): String {
    val raw = exposureIndex * exposureStepEv
    val normalized = if (abs(raw) < 0.05f) 0f else raw
    return if (normalized == 0f) "0.0" else String.format(Locale.US, "%+.1f", normalized)
}

/**
 * Maps a vertical slider fraction (0f = bottom/min EV, 1f = top/max EV) to a clamped hardware exposure index.
 */
fun exposureIndexFromFraction(fraction: Float, range: IntRange): Int {
    if (range.first >= range.last) return 0
    val clamped = fraction.coerceIn(0f, 1f)
    val raw = range.first + clamped * (range.last - range.first)
    return raw.roundToInt().coerceIn(range.first, range.last)
}

/**
 * Interactive tap-to-focus reticle with an inline AE/AF Lock toggle and vertical Exposure (EV) slider
 * that appears right beside the tapped focus point on the viewfinder.
 */
@Composable
fun CameraFocusExposureOverlay(
    visible: Boolean,
    focusPointPx: Offset?,
    isFocusLocked: Boolean,
    exposureIndex: Int,
    exposureRange: IntRange,
    exposureStepEv: Float,
    onToggleLock: () -> Unit,
    onExposureChange: (Int) -> Unit,
    onInteract: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val evSupported = exposureRange.first < exposureRange.last && exposureStepEv > 0f
    val clampedIndex = if (evSupported) exposureIndex.coerceIn(exposureRange.first, exposureRange.last) else 0
    val evLabel = if (evSupported) formatExposureEv(clampedIndex, exposureStepEv) else "AUTO"
    val evModified = evSupported && clampedIndex != 0

    AnimatedVisibility(
        visible = visible && focusPointPx != null,
        enter = fadeIn(tween(140)),
        exit = fadeOut(tween(220)),
        modifier = modifier.fillMaxSize()
    ) {
        val pt = focusPointPx ?: return@AnimatedVisibility
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val containerWpx = with(density) { maxWidth.toPx() }
            val containerHpx = with(density) { maxHeight.toPx() }

            val reticleSize = if (isFocusLocked) 60.dp else 66.dp
            val animatedSize by animateDpAsState(targetValue = reticleSize, label = "focus_reticle_size")
            val reticlePx = with(density) { animatedSize.toPx() }
            val halfReticle = reticlePx * 0.5f

            val topSafePx = with(density) { 10.dp.toPx() }
            val bottomSafePx = with(density) { 10.dp.toPx() }

            val cx = pt.x.coerceIn(halfReticle + 8f, (containerWpx - halfReticle - 8f).coerceAtLeast(halfReticle))
            val cy = pt.y.coerceIn(halfReticle + topSafePx, (containerHpx - halfReticle - bottomSafePx).coerceAtLeast(halfReticle + topSafePx))

            val reticleColor = if (isFocusLocked) Color(0xFFF59E0B) else Color(0xFFFCD34D)

            // Focus reticle square centered on the tapped point
            Box(
                modifier = Modifier
                    .offset { IntOffset((cx - halfReticle).roundToInt(), (cy - halfReticle).roundToInt()) }
                    .size(animatedSize)
                    .border(
                        width = if (isFocusLocked) 2.2.dp else 1.5.dp,
                        color = reticleColor,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .testTag("camera_focus_reticle")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val tick = 7.dp.toPx()
                    val stroke = 1.6.dp.toPx()
                    val midX = size.width * 0.5f
                    val midY = size.height * 0.5f
                    drawLine(reticleColor, Offset(midX, 0f), Offset(midX, tick), stroke)
                    drawLine(reticleColor, Offset(midX, size.height), Offset(midX, size.height - tick), stroke)
                    drawLine(reticleColor, Offset(0f, midY), Offset(tick, midY), stroke)
                    drawLine(reticleColor, Offset(size.width, midY), Offset(size.width - tick, midY), stroke)
                    if (isFocusLocked) {
                        drawCircle(reticleColor, radius = 3.dp.toPx(), center = Offset(midX, midY))
                    }
                }
            }

            // AE/AF Lock toggle pill above (or below if near top edge) the focus square
            val lockWpx = with(density) { 104.dp.toPx() }
            val lockHpx = with(density) { 48.dp.toPx() }
            val placeLockAbove = (cy - halfReticle - lockHpx - 6f) > topSafePx
            val lockX = (cx - lockWpx * 0.5f).coerceIn(10f, (containerWpx - lockWpx - 10f).coerceAtLeast(10f))
            val lockY = if (placeLockAbove) cy - halfReticle - lockHpx - 4f else cy + halfReticle + 4f

            Box(
                modifier = Modifier
                    .offset { IntOffset(lockX.roundToInt(), lockY.roundToInt()) }
                    .heightIn(min = 48.dp)
                    .width(104.dp)
                    .clickable {
                        onInteract()
                        onToggleLock()
                    }
                    .testTag("camera_focus_lock_btn"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isFocusLocked) Color(0xFFF59E0B) else Color.Black.copy(alpha = 0.62f),
                    border = BorderStroke(
                        width = 0.9.dp,
                        color = if (isFocusLocked) Color(0xFFFDE68A) else Color.White.copy(alpha = 0.35f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isFocusLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = if (isFocusLocked) "Unlock focus" else "Lock focus",
                            tint = if (isFocusLocked) Color(0xFF1F1300) else Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isFocusLocked) "LOCKED" else "AF LOCK",
                            fontFamily = MonoFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isFocusLocked) Color(0xFF1F1300) else Color.White,
                            maxLines = 1
                        )
                    }
                }
            }

            // Vertical Exposure (EV) Slider beside the focus reticle (auto-flips left if near right edge)
            val sliderColW = with(density) { 54.dp.toPx() }
            val sliderColH = with(density) { 232.dp.toPx() }
            val gapPx = with(density) { 10.dp.toPx() }
            val fitsOnRight = (cx + halfReticle + gapPx + sliderColW) < (containerWpx - 8f)
            val sliderX = if (fitsOnRight) {
                cx + halfReticle + gapPx
            } else {
                (cx - halfReticle - gapPx - sliderColW).coerceAtLeast(8f)
            }
            val sliderY = (cy - sliderColH * 0.5f).coerceIn(
                topSafePx,
                (containerHpx - bottomSafePx - sliderColH).coerceAtLeast(topSafePx)
            )

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.Black.copy(alpha = 0.58f),
                border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.2f)),
                modifier = Modifier
                    .offset { IntOffset(sliderX.roundToInt(), sliderY.roundToInt()) }
                    .width(54.dp)
                    .height(232.dp)
                    .testTag("camera_focus_exposure_slider_panel")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WbSunny,
                        contentDescription = "Exposure",
                        tint = if (evModified) Color(0xFFFCD34D) else Color.White.copy(alpha = 0.88f),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = evLabel,
                        fontFamily = MonoFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (evModified) Color(0xFFFCD34D) else Color.White,
                        maxLines = 1
                    )

                    // Vertical draggable EV track (bottom = darker/-EV, center = 0.0 EV, top = brighter/+EV)
                    val trackFraction = if (evSupported) {
                        ((clampedIndex - exposureRange.first).toFloat() /
                            (exposureRange.last - exposureRange.first).toFloat()).coerceIn(0f, 1f)
                    } else {
                        0.5f
                    }
                    val zeroFraction = if (evSupported) {
                        ((0 - exposureRange.first).toFloat() /
                            (exposureRange.last - exposureRange.first).toFloat()).coerceIn(0f, 1f)
                    } else {
                        0.5f
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .width(48.dp)
                            .semantics { contentDescription = "Exposure slider" }
                            .pointerInput(evSupported, exposureRange) {
                                if (!evSupported) return@pointerInput
                                detectTapGestures { pos ->
                                    onInteract()
                                    val f = (1f - (pos.y / size.height.coerceAtLeast(1))).coerceIn(0f, 1f)
                                    onExposureChange(exposureIndexFromFraction(f, exposureRange))
                                }
                            }
                            .pointerInput(evSupported, exposureRange) {
                                if (!evSupported) return@pointerInput
                                detectVerticalDragGestures(
                                    onDragStart = { onInteract() },
                                    onVerticalDrag = { change, _ ->
                                        change.consume()
                                        onInteract()
                                        val f = (1f - (change.position.y / size.height.coerceAtLeast(1))).coerceIn(0f, 1f)
                                        onExposureChange(exposureIndexFromFraction(f, exposureRange))
                                    }
                                )
                            }
                            .testTag("camera_focus_exposure_slider"),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val padV = size.height * 0.08f
                            val usable = (size.height - padV * 2f).coerceAtLeast(1f)
                            val midX = size.width * 0.5f
                            val trackAlpha = if (evSupported) 0.28f else 0.14f

                            // Background track
                            drawLine(
                                color = Color.White.copy(alpha = trackAlpha),
                                start = Offset(midX, padV),
                                end = Offset(midX, padV + usable),
                                strokeWidth = 3.dp.toPx(),
                                cap = androidx.compose.ui.graphics.StrokeCap.Round
                            )

                            val zeroY = padV + usable * (1f - zeroFraction)
                            val thumbY = padV + usable * (1f - trackFraction)

                            // Zero EV reference tick mark
                            drawLine(
                                color = Color.White.copy(alpha = if (evSupported) 0.65f else 0.25f),
                                start = Offset(midX - 5.dp.toPx(), zeroY),
                                end = Offset(midX + 5.dp.toPx(), zeroY),
                                strokeWidth = 1.4.dp.toPx(),
                                cap = androidx.compose.ui.graphics.StrokeCap.Round
                            )

                            // Active EV bar extending from 0.0 EV toward current value
                            if (evModified) {
                                drawLine(
                                    color = Color(0xFFF59E0B),
                                    start = Offset(midX, zeroY),
                                    end = Offset(midX, thumbY),
                                    strokeWidth = 3.dp.toPx(),
                                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                                )
                            }

                            // Thumb circle
                            drawCircle(
                                color = when {
                                    !evSupported -> Color.White.copy(alpha = 0.4f)
                                    evModified -> Color(0xFFF59E0B)
                                    else -> Color.White
                                },
                                radius = 7.dp.toPx(),
                                center = Offset(midX, thumbY)
                            )
                            drawCircle(
                                color = Color(0xFF0E1714),
                                radius = 3.dp.toPx(),
                                center = Offset(midX, thumbY)
                            )
                        }
                    }

                    // One-tap 0 EV reset button with full 48.dp touch target
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp))
                            .clickable(enabled = evSupported) {
                                onInteract()
                                onExposureChange(0)
                            }
                            .padding(horizontal = 4.dp)
                            .testTag("camera_focus_exposure_reset_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (evSupported) "0 EV" else "AUTO",
                            fontFamily = MonoFontFamily,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (!evModified) Color(0xFFFCD34D) else Color.White.copy(alpha = 0.68f)
                        )
                    }
                }
            }
        }
    }
}
