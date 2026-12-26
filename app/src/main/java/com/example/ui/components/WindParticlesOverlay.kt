package com.example.ui.components

import android.graphics.PointF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import com.example.core.WeatherCachePayload
import com.example.core.WeatherRasterEngine
import kotlinx.coroutines.delay
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private const val WIND_TRAIL_LEN = 6

private class WindParticle(
    var x: Float = 0f,
    var y: Float = 0f,
    var age: Float = 0f,
    var maxAge: Float = 1.5f,
    var trailAccum: Float = 0f,
    val trailX: FloatArray = FloatArray(WIND_TRAIL_LEN),
    val trailY: FloatArray = FloatArray(WIND_TRAIL_LEN),
    var trailCount: Int = 0
)

private class ScreenWindField(
    val cols: Int,
    val rows: Int,
    val widthPx: Float,
    val heightPx: Float,
    val anchorLatLng: LatLng,
    val anchorScreenX: Float,
    val anchorScreenY: Float,
    val vx: FloatArray,
    val vy: FloatArray,
    val valid: BooleanArray
) {
    fun sample(x: Float, y: Float, out: FloatArray): Boolean {
        if (widthPx <= 1f || heightPx <= 1f) return false
        val gx = (x / widthPx * (cols - 1)).coerceIn(0f, (cols - 1.001f))
        val gy = (y / heightPx * (rows - 1)).coerceIn(0f, (rows - 1.001f))
        val c0 = gx.toInt()
        val r0 = gy.toInt()
        val c1 = (c0 + 1).coerceAtMost(cols - 1)
        val r1 = (r0 + 1).coerceAtMost(rows - 1)
        val fx = gx - c0
        val fy = gy - r0

        val i00 = r0 * cols + c0
        val i10 = r0 * cols + c1
        val i01 = r1 * cols + c0
        val i11 = r1 * cols + c1
        if (!valid[i00] && !valid[i10] && !valid[i01] && !valid[i11]) return false

        val w00 = (1f - fx) * (1f - fy)
        val w10 = fx * (1f - fy)
        val w01 = (1f - fx) * fy
        val w11 = fx * fy
        out[0] = vx[i00] * w00 + vx[i10] * w10 + vx[i01] * w01 + vx[i11] * w11
        out[1] = vy[i00] * w00 + vy[i10] * w10 + vy[i01] * w01 + vy[i11] * w11
        return true
    }
}

/**
 * Non-touch-blocking dense animated flowing wind streamlines overlay modeled after Zoom Earth.
 * - Uses 640 particles with 6-point curved trail history so streamlines follow synoptic curvature.
 * - Keeps a persistent animation coroutine across camera drags (no frame reset or stutter).
 */
@Composable
fun WindParticlesOverlay(
    map: MapLibreMap?,
    payload: WeatherCachePayload?,
    hourOffset: Int,
    cameraNonce: Int,
    cameraBearingDeg: Float,
    modifier: Modifier = Modifier
) {
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current.density
    var windField by remember { mutableStateOf<ScreenWindField?>(null) }

    val particleCount = 640
    val particles = remember {
        val rng = Random(42)
        Array(particleCount) {
            WindParticle(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                age = rng.nextFloat() * 1.6f,
                maxAge = 0.95f + rng.nextFloat() * 1.15f
            )
        }
    }
    var initializedForSize by remember { mutableStateOf(IntSize.Zero) }
    var lastAnchorLatLng by remember { mutableStateOf<LatLng?>(null) }
    var lastAnchorScreen by remember { mutableStateOf<PointF?>(null) }

    // Translate particles & trails immediately using a single JNI projection call when map slides
    LaunchedEffect(cameraNonce, map, canvasSize) {
        val m = map ?: return@LaunchedEffect
        val prevAnchor = lastAnchorLatLng
        val prevScreen = lastAnchorScreen
        if (prevAnchor != null && prevScreen != null && canvasSize.width >= 40) {
            runCatching {
                val nowPt = m.projection.toScreenLocation(prevAnchor)
                val dx = nowPt.x - prevScreen.x
                val dy = nowPt.y - prevScreen.y
                if (dx.isFinite() && dy.isFinite() && (kotlin.math.abs(dx) > 0.25f || kotlin.math.abs(dy) > 0.25f)) {
                    val w = canvasSize.width.toFloat()
                    val h = canvasSize.height.toFloat()
                    for (p in particles) {
                        p.x += dx
                        p.y += dy
                        for (i in 0 until p.trailCount) {
                            p.trailX[i] += dx
                            p.trailY[i] += dy
                        }
                        var wrapped = false
                        if (p.x < -20f) {
                            p.x += w + 40f
                            wrapped = true
                        } else if (p.x > w + 20f) {
                            p.x -= w + 40f
                            wrapped = true
                        }
                        if (p.y < -20f) {
                            p.y += h + 40f
                            wrapped = true
                        } else if (p.y > h + 20f) {
                            p.y -= h + 40f
                            wrapped = true
                        }
                        if (wrapped) {
                            p.trailCount = 1
                            p.trailX[0] = p.x
                            p.trailY[0] = p.y
                        }
                    }
                    lastAnchorScreen = nowPt
                }
            }
        }
    }

    // Recompute screen wind field cleanly with light debounce on fast camera slides
    LaunchedEffect(map, payload, hourOffset, cameraNonce, canvasSize, cameraBearingDeg) {
        if (map == null || payload == null || (payload.gridPoints.isEmpty() && payload.globalGridPoints.isEmpty()) ||
            canvasSize.width < 40 || canvasSize.height < 40
        ) {
            windField = null
            return@LaunchedEffect
        }
        // Small debounce during rapid drag avoids 60Hz JNI pressure; 0 delay when hour or payload changes
        delay(45L)
        val built = runCatching {
            buildScreenWindField(
                map = map,
                payload = payload,
                hourOffset = hourOffset,
                widthPx = canvasSize.width.toFloat(),
                heightPx = canvasSize.height.toFloat(),
                bearingDeg = cameraBearingDeg
            )
        }.getOrNull()
        if (built != null) {
            windField = built
            lastAnchorLatLng = built.anchorLatLng
            lastAnchorScreen = PointF(built.anchorScreenX, built.anchorScreenY)
        }
    }

    val latestWindField by rememberUpdatedState(windField)
    val hasActiveData = map != null && payload != null &&
        (payload.gridPoints.isNotEmpty() || payload.globalGridPoints.isNotEmpty()) &&
        canvasSize.width >= 40 && canvasSize.height >= 40
    var frameTick by remember { mutableIntStateOf(0) }

    // Continuous frame loop decoupled from windField identity so panning never freezes particles
    LaunchedEffect(hasActiveData, canvasSize) {
        if (!hasActiveData) return@LaunchedEffect
        val w = canvasSize.width.toFloat()
        val h = canvasSize.height.toFloat()
        if (w <= 1f || h <= 1f) return@LaunchedEffect

        val rng = Random(System.nanoTime())
        fun respawn(p: WindParticle) {
            p.x = rng.nextFloat() * w
            p.y = rng.nextFloat() * h
            p.age = 0f
            p.maxAge = 0.85f + rng.nextFloat() * 1.15f
            p.trailAccum = 0f
            p.trailX[0] = p.x
            p.trailY[0] = p.y
            p.trailCount = 1
        }

        if (initializedForSize != canvasSize) {
            particles.forEach {
                respawn(it)
                it.age = rng.nextFloat() * it.maxAge
            }
            initializedForSize = canvasSize
        }

        val sampleVec = FloatArray(2)
        val speedScale = 2.85f * density
        var lastNanos = 0L

        while (true) {
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0.016f
                else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                lastNanos = nanos

                val field = latestWindField
                if (field != null) {
                    for (p in particles) {
                        p.age += dt
                        if (p.age >= p.maxAge || p.x < -24f || p.x > w + 24f || p.y < -24f || p.y > h + 24f) {
                            respawn(p)
                            continue
                        }
                        val ok = field.sample(p.x, p.y, sampleVec)
                        if (!ok) {
                            respawn(p)
                            continue
                        }
                        val u = sampleVec[0]
                        val v = sampleVec[1]
                        val spd = sqrt(u * u + v * v)
                        if (spd < 0.2f) {
                            p.age += dt * 2f
                            continue
                        }

                        p.trailAccum += dt
                        if (p.trailAccum >= 0.024f) {
                            p.trailAccum = 0f
                            val shiftMax = p.trailCount.coerceAtMost(WIND_TRAIL_LEN - 1)
                            for (i in shiftMax downTo 1) {
                                p.trailX[i] = p.trailX[i - 1]
                                p.trailY[i] = p.trailY[i - 1]
                            }
                            p.trailX[0] = p.x
                            p.trailY[0] = p.y
                            if (p.trailCount < WIND_TRAIL_LEN) p.trailCount++
                        }

                        val visualSpd = (14f + spd.coerceAtMost(95f) * 1.05f) * speedScale / max(spd, 0.001f)
                        p.x += u * visualSpd * dt
                        p.y += v * visualSpd * dt
                    }
                    frameTick++
                }
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { canvasSize = it }
    ) {
        val tick = frameTick
        val field = latestWindField
        if (tick < 0 || field == null) return@Canvas

        val tailStroke = 1.05f * density
        val headStroke = 1.55f * density
        val sampleVec = FloatArray(2)
        val strongColor = Color(0xFFE0F2FE)

        for (p in particles) {
            if (p.age < 0.04f || p.trailCount < 1) continue
            val lifeFrac = (p.age / p.maxAge).coerceIn(0f, 1f)
            val fade = when {
                lifeFrac < 0.16f -> lifeFrac / 0.16f
                lifeFrac > 0.72f -> (1f - lifeFrac) / 0.28f
                else -> 1f
            }.coerceIn(0f, 1f)
            if (fade <= 0.02f) continue

            if (!field.sample(p.x, p.y, sampleVec)) continue
            val spd = sqrt(sampleVec[0] * sampleVec[0] + sampleVec[1] * sampleVec[1])
            if (spd < 0.22f) continue

            val boostAlpha = (0.30f + (spd / 48f).coerceIn(0f, 0.56f)) * fade
            val lineColor = if (spd >= 42f) strongColor else Color.White
            val segCount = p.trailCount // segments: trail[k-1]->trail[k-2], ..., trail[0]->(x,y)

            // Draw oldest tail segments to newest with smooth quadratic taper
            for (idx in p.trailCount - 1 downTo 1) {
                val frac = 1f - idx.toFloat() / segCount.coerceAtLeast(1)
                val segAlpha = boostAlpha * (0.10f + 0.75f * frac * frac)
                val wStroke = tailStroke + (headStroke - tailStroke) * frac
                drawLine(
                    color = lineColor.copy(alpha = segAlpha),
                    start = Offset(p.trailX[idx], p.trailY[idx]),
                    end = Offset(p.trailX[idx - 1], p.trailY[idx - 1]),
                    strokeWidth = wStroke,
                    cap = StrokeCap.Round
                )
            }
            // Final glowing tip segment to current particle position
            drawLine(
                color = lineColor.copy(alpha = boostAlpha),
                start = Offset(p.trailX[0], p.trailY[0]),
                end = Offset(p.x, p.y),
                strokeWidth = headStroke,
                cap = StrokeCap.Round
            )
        }
    }
}

private fun buildScreenWindField(
    map: MapLibreMap,
    payload: WeatherCachePayload,
    hourOffset: Int,
    widthPx: Float,
    heightPx: Float,
    bearingDeg: Float
): ScreenWindField {
    val cols = 14
    val rows = 11
    val total = cols * rows
    val vx = FloatArray(total)
    val vy = FloatArray(total)
    val valid = BooleanArray(total)

    val rad = -bearingDeg * PI / 180.0
    val cosB = cos(rad).toFloat()
    val sinB = sin(rad).toFloat()

    val cxPx = widthPx * 0.5f
    val cyPx = heightPx * 0.5f
    val anchorLatLng = map.projection.fromScreenLocation(PointF(cxPx, cyPx))

    for (r in 0 until rows) {
        val sy = if (rows > 1) r.toFloat() / (rows - 1) * heightPx else cyPx
        for (c in 0 until cols) {
            val sx = if (cols > 1) c.toFloat() / (cols - 1) * widthPx else cxPx
            val idx = r * cols + c
            val ll: LatLng = map.projection.fromScreenLocation(PointF(sx, sy))
            if (!WeatherRasterEngine.isInsideGrid(payload, ll.latitude, ll.longitude, padFraction = 0.08)) {
                valid[idx] = false
                continue
            }
            val vec = WeatherRasterEngine.sampleWindVector(payload, hourOffset, ll.latitude, ll.longitude)
            if (vec == null) {
                valid[idx] = false
                continue
            }
            val u = vec.first.toFloat()
            val vDown = -vec.second.toFloat()
            vx[idx] = u * cosB - vDown * sinB
            vy[idx] = u * sinB + vDown * cosB
            valid[idx] = true
        }
    }

    return ScreenWindField(
        cols = cols,
        rows = rows,
        widthPx = widthPx,
        heightPx = heightPx,
        anchorLatLng = anchorLatLng,
        anchorScreenX = cxPx,
        anchorScreenY = cyPx,
        vx = vx,
        vy = vy,
        valid = valid
    )
}
