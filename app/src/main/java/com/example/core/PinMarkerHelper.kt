package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.ui.graphics.vector.ImageVector
import org.json.JSONArray
import java.io.File
import java.util.UUID

data class FlatPinIconOption(
    val key: String,
    val label: String,
    val vector: ImageVector
)

object PinMarkerHelper {
    const val DEFAULT_COLOR = "#E89D3C"

    val COLOR_SWATCHES = listOf(
        "#E89D3C", // Amber
        "#3B82F6", // Blue
        "#22C55E", // Green
        "#EF4444", // Red
        "#A855F7", // Purple
        "#06B6D4", // Cyan
        "#F59E0B", // Gold
        "#64748B"  // Slate
    )

    val EMOJI_OPTIONS = listOf(
        "⛺", "💧", "⛰️", "🏥", "🔥", "🚗",
        "📸", "🧭", "⚠️", "🌲", "🏠", "⭐",
        "🍽️", "⛽", "🚩", "🔦", "🎣", "🛟"
    )

    val FLAT_ICON_OPTIONS = listOf(
        FlatPinIconOption("icon:camp", "Camp", Icons.Rounded.Forest),
        FlatPinIconOption("icon:water", "Water", Icons.Rounded.WaterDrop),
        FlatPinIconOption("icon:peak", "Peak", Icons.Rounded.Terrain),
        FlatPinIconOption("icon:medical", "Medical", Icons.Rounded.LocalHospital),
        FlatPinIconOption("icon:shelter", "Shelter", Icons.Rounded.Home),
        FlatPinIconOption("icon:parking", "Parking", Icons.Rounded.DirectionsCar),
        FlatPinIconOption("icon:camera", "Photo", Icons.Rounded.CameraAlt),
        FlatPinIconOption("icon:warning", "Hazard", Icons.Rounded.Warning),
        FlatPinIconOption("icon:food", "Food", Icons.Rounded.Restaurant),
        FlatPinIconOption("icon:fuel", "Fuel", Icons.Rounded.LocalGasStation),
        FlatPinIconOption("icon:flag", "Flag", Icons.Rounded.Flag),
        FlatPinIconOption("icon:star", "Star", Icons.Rounded.Star)
    )

    fun isFlatIcon(glyph: String): Boolean = glyph.startsWith("icon:")

    fun flatIconVector(glyph: String): ImageVector? =
        FLAT_ICON_OPTIONS.firstOrNull { it.key == glyph }?.vector

    fun parseColorInt(hex: String): Int = runCatching {
        Color.parseColor(hex.ifBlank { DEFAULT_COLOR })
    }.getOrDefault(Color.parseColor(DEFAULT_COLOR))

    fun markerImageId(glyph: String, colorHex: String): String {
        val safeColor = colorHex.removePrefix("#").ifBlank { "E89D3C" }
        val hash = glyph.hashCode().toUInt().toString(16)
        return "nomad_pin_${safeColor}_$hash"
    }

    /**
     * Renders a crisp circular flat map pin marker with either a centered emoji or flat vector glyph.
     */
    fun renderPinBitmap(glyph: String, colorHex: String, density: Float): Bitmap {
        val sizePx = (34f * density).toInt().coerceIn(72, 136)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val outerR = sizePx * 0.44f

        // Subtle drop shadow
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(80, 0, 0, 0)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy + sizePx * 0.04f, outerR, shadowPaint)

        // Outer white ring
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, outerR, ringPaint)

        // Colored circular badge
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = parseColorInt(colorHex)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, outerR - sizePx * 0.055f, bgPaint)

        if (isFlatIcon(glyph)) {
            drawFlatGlyph(canvas, glyph, cx, cy, outerR * 0.56f)
        } else {
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.CENTER
                textSize = sizePx * 0.46f
                typeface = Typeface.DEFAULT
            }
            val fm = textPaint.fontMetrics
            val baseline = cy - (fm.ascent + fm.descent) / 2f
            canvas.drawText(glyph, cx, baseline, textPaint)
        }
        return bitmap
    }

    private fun drawFlatGlyph(canvas: Canvas, key: String, cx: Float, cy: Float, r: Float) {
        val fg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = (r * 0.22f).coerceAtLeast(2.5f)
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        when (key) {
            "icon:camp" -> {
                // Pine tree / camp triangle
                val p = Path().apply {
                    moveTo(cx, cy - r)
                    lineTo(cx + r * 0.85f, cy + r * 0.55f)
                    lineTo(cx - r * 0.85f, cy + r * 0.55f)
                    close()
                }
                canvas.drawPath(p, fg)
                canvas.drawRect(cx - r * 0.16f, cy + r * 0.5f, cx + r * 0.16f, cy + r * 0.9f, fg)
            }
            "icon:water" -> {
                val p = Path().apply {
                    moveTo(cx, cy - r)
                    cubicTo(cx + r * 0.9f, cy - r * 0.05f, cx + r * 0.85f, cy + r * 0.9f, cx, cy + r * 0.9f)
                    cubicTo(cx - r * 0.85f, cy + r * 0.9f, cx - r * 0.9f, cy - r * 0.05f, cx, cy - r)
                    close()
                }
                canvas.drawPath(p, fg)
            }
            "icon:peak" -> {
                val p = Path().apply {
                    moveTo(cx - r * 0.95f, cy + r * 0.65f)
                    lineTo(cx - r * 0.22f, cy - r * 0.72f)
                    lineTo(cx + r * 0.22f, cy + r * 0.05f)
                    lineTo(cx + r * 0.48f, cy - r * 0.38f)
                    lineTo(cx + r * 0.95f, cy + r * 0.65f)
                    close()
                }
                canvas.drawPath(p, fg)
            }
            "icon:medical" -> {
                val t = r * 0.3f
                canvas.drawRoundRect(RectF(cx - t, cy - r * 0.85f, cx + t, cy + r * 0.85f), t * 0.4f, t * 0.4f, fg)
                canvas.drawRoundRect(RectF(cx - r * 0.85f, cy - t, cx + r * 0.85f, cy + t), t * 0.4f, t * 0.4f, fg)
            }
            "icon:shelter" -> {
                val roof = Path().apply {
                    moveTo(cx, cy - r * 0.85f)
                    lineTo(cx + r * 0.9f, cy - r * 0.02f)
                    lineTo(cx - r * 0.9f, cy - r * 0.02f)
                    close()
                }
                canvas.drawPath(roof, fg)
                canvas.drawRect(cx - r * 0.62f, cy - r * 0.05f, cx + r * 0.62f, cy + r * 0.78f, fg)
            }
            "icon:parking" -> {
                canvas.drawRoundRect(RectF(cx - r * 0.78f, cy - r * 0.15f, cx + r * 0.78f, cy + r * 0.48f), r * 0.2f, r * 0.2f, fg)
                val cab = Path().apply {
                    moveTo(cx - r * 0.56f, cy - r * 0.1f)
                    lineTo(cx - r * 0.34f, cy - r * 0.62f)
                    lineTo(cx + r * 0.34f, cy - r * 0.62f)
                    lineTo(cx + r * 0.56f, cy - r * 0.1f)
                    close()
                }
                canvas.drawPath(cab, fg)
                canvas.drawCircle(cx - r * 0.45f, cy + r * 0.54f, r * 0.2f, fg)
                canvas.drawCircle(cx + r * 0.45f, cy + r * 0.54f, r * 0.2f, fg)
            }
            "icon:camera" -> {
                canvas.drawRoundRect(RectF(cx - r * 0.85f, cy - r * 0.48f, cx + r * 0.85f, cy + r * 0.62f), r * 0.22f, r * 0.22f, fg)
                canvas.drawRect(cx - r * 0.32f, cy - r * 0.72f, cx + r * 0.32f, cy - r * 0.42f, fg)
                val lensCut = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(180, 0, 0, 0)
                    style = Paint.Style.FILL
                }
                canvas.drawCircle(cx, cy + r * 0.08f, r * 0.34f, lensCut)
            }
            "icon:warning" -> {
                val p = Path().apply {
                    moveTo(cx, cy - r * 0.85f)
                    lineTo(cx + r * 0.9f, cy + r * 0.72f)
                    lineTo(cx - r * 0.9f, cy + r * 0.72f)
                    close()
                }
                canvas.drawPath(p, stroke)
                canvas.drawLine(cx, cy - r * 0.2f, cx, cy + r * 0.24f, stroke)
                canvas.drawCircle(cx, cy + r * 0.48f, r * 0.11f, fg)
            }
            "icon:food" -> {
                canvas.drawLine(cx - r * 0.4f, cy - r * 0.78f, cx - r * 0.4f, cy + r * 0.8f, stroke)
                canvas.drawLine(cx + r * 0.38f, cy - r * 0.78f, cx + r * 0.38f, cy + r * 0.8f, stroke)
                canvas.drawCircle(cx + r * 0.38f, cy - r * 0.45f, r * 0.26f, fg)
            }
            "icon:fuel" -> {
                canvas.drawRoundRect(RectF(cx - r * 0.58f, cy - r * 0.72f, cx + r * 0.28f, cy + r * 0.78f), r * 0.14f, r * 0.14f, fg)
                canvas.drawLine(cx + r * 0.28f, cy - r * 0.35f, cx + r * 0.65f, cy - r * 0.12f, stroke)
                canvas.drawLine(cx + r * 0.65f, cy - r * 0.12f, cx + r * 0.65f, cy + r * 0.52f, stroke)
            }
            "icon:flag" -> {
                canvas.drawLine(cx - r * 0.48f, cy - r * 0.85f, cx - r * 0.48f, cy + r * 0.88f, stroke)
                val p = Path().apply {
                    moveTo(cx - r * 0.45f, cy - r * 0.78f)
                    lineTo(cx + r * 0.78f, cy - r * 0.42f)
                    lineTo(cx - r * 0.45f, cy + r * 0.05f)
                    close()
                }
                canvas.drawPath(p, fg)
            }
            else -> {
                // Star
                val p = Path()
                for (i in 0 until 10) {
                    val rad = if (i % 2 == 0) r * 0.92f else r * 0.42f
                    val angle = Math.toRadians((i * 36.0) - 90.0)
                    val x = cx + (rad * kotlin.math.cos(angle)).toFloat()
                    val y = cy + (rad * kotlin.math.sin(angle)).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
                canvas.drawPath(p, fg)
            }
        }
    }

    fun deserializePhotos(rawJson: String): List<String> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val path = arr.optString(i, "")
                    if (path.isNotBlank() && File(path).exists()) {
                        add(path)
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun serializePhotos(paths: List<String>): String {
        val arr = JSONArray()
        paths.forEach { if (it.isNotBlank()) arr.put(it) }
        return arr.toString()
    }

    /**
     * Copies a photo picked via the zero-permission Android Photo Picker into internal storage
     * so the pin preview gallery stays permanently available offline across restarts.
     */
    fun copyUriToPinPhoto(context: Context, uri: Uri): String? = runCatching {
        val dir = File(context.filesDir, "pin_photos").apply { mkdirs() }
        val target = File(dir, "pin_${UUID.randomUUID()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: return@runCatching null
        if (target.length() > 0L) target.absolutePath else {
            target.delete()
            null
        }
    }.getOrNull()

    fun deletePinPhoto(path: String) {
        runCatching {
            val file = File(path)
            if (file.exists() && file.parentFile?.name == "pin_photos") {
                file.delete()
            }
        }
    }
}
