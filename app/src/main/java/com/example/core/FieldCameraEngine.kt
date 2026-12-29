package com.example.core

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Live field & environmental telemetry stamped onto geotagged photos captured by Geo Camera.
 */
data class GeoWatermarkData(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val dmsCoords: String = "",
    val mgrs: String = "",
    val placeTitle: String = "",
    val addressLine: String = "",
    val elevationM: Int? = null,
    val elevationText: String = "",
    val elevationSource: String = "",
    val headingDeg: Int? = null,
    val headingCardinal: String = "",
    val accuracyM: Float? = null,
    val speedText: String = "",
    val tempText: String = "",
    val weatherCondition: String = "",
    val weatherCode: Int? = null,
    val isDay: Boolean? = null,
    val feelsLikeText: String = "",
    val humidityPct: Int? = null,
    val windText: String = "",
    val aqi: Int? = null,
    val aqiLabel: String = "",
    val pmText: String = "",
    val sunrise: String = "",
    val sunset: String = "",
    val timestampMs: Long = System.currentTimeMillis(),
    val noteLabel: String = "",
    val locationSourceLabel: String = ""
) {
    val hasLocation: Boolean get() = latitude != null && longitude != null
    val hasWeatherTile: Boolean get() = tempText.isNotBlank() || weatherCondition.isNotBlank()
    val hasAqiTile: Boolean get() = aqi != null
    val hasEnvDetails: Boolean
        get() = feelsLikeText.isNotBlank() || humidityPct != null || windText.isNotBlank() || pmText.isNotBlank()
    val hasSunTimes: Boolean get() = sunrise.isNotBlank() || sunset.isNotBlank()

    fun formattedCoords(): String = if (latitude != null && longitude != null) {
        FieldToolkitMath.formatDecimalDegrees(latitude, longitude)
    } else "No GPS Fix"

    fun resolvedDmsCoords(): String = dmsCoords.ifBlank {
        if (latitude != null && longitude != null) {
            LocationInfoClient.formatDms(latitude, longitude)
        } else ""
    }

    fun resolvedElevationText(): String = elevationText.ifBlank {
        elevationM?.let { "$it m" }.orEmpty()
    }
}

/**
 * Per-field visibility preferences for both the live camera HUD and burned-in photo watermark.
 */
data class GeoWatermarkConfig(
    val showBrandTitle: Boolean = true,
    val showTimestamp: Boolean = true,
    val showAccuracy: Boolean = true,
    val showAddress: Boolean = true,
    val showElevation: Boolean = true,
    val showWeather: Boolean = true,
    val showAqi: Boolean = true,
    val showFeelsLike: Boolean = true,
    val showHumidity: Boolean = true,
    val showWind: Boolean = true,
    val showPm: Boolean = true,
    val showSunTimes: Boolean = true,
    val showDecimalCoords: Boolean = true,
    val showDmsCoords: Boolean = true,
    val showMgrs: Boolean = true,
    val showBearingSpeed: Boolean = true,
    val showNote: Boolean = true
) {
    val visibleCount: Int
        get() = listOf(
            showBrandTitle, showTimestamp, showAccuracy, showAddress,
            showElevation, showWeather, showAqi, showFeelsLike,
            showHumidity, showWind, showPm, showSunTimes,
            showDecimalCoords, showDmsCoords, showMgrs, showBearingSpeed, showNote
        ).count { it }

    val totalCount: Int get() = TOTAL_FIELDS

    val hasAnyHeaderField: Boolean
        get() = showBrandTitle || showTimestamp || showAccuracy

    val hasAnyEnvField: Boolean
        get() = showFeelsLike || showHumidity || showWind || showPm || showSunTimes

    companion object {
        const val TOTAL_FIELDS = 17
        val ALL = GeoWatermarkConfig()
        val MINIMAL = GeoWatermarkConfig(
            showBrandTitle = false,
            showTimestamp = true,
            showAccuracy = false,
            showAddress = true,
            showElevation = false,
            showWeather = false,
            showAqi = false,
            showFeelsLike = false,
            showHumidity = false,
            showWind = false,
            showPm = false,
            showSunTimes = false,
            showDecimalCoords = true,
            showDmsCoords = false,
            showMgrs = false,
            showBearingSpeed = false,
            showNote = true
        )
    }
}

object GeoWatermarkConfigStore {
    private const val PREFS_NAME = "field_camera_watermark_prefs"

    fun load(context: Context): GeoWatermarkConfig {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return GeoWatermarkConfig(
            showBrandTitle = p.getBoolean("show_brand_title", true),
            showTimestamp = p.getBoolean("show_timestamp", true),
            showAccuracy = p.getBoolean("show_accuracy", true),
            showAddress = p.getBoolean("show_address", true),
            showElevation = p.getBoolean("show_elevation", true),
            showWeather = p.getBoolean("show_weather", true),
            showAqi = p.getBoolean("show_aqi", true),
            showFeelsLike = p.getBoolean("show_feels_like", true),
            showHumidity = p.getBoolean("show_humidity", true),
            showWind = p.getBoolean("show_wind", true),
            showPm = p.getBoolean("show_pm", true),
            showSunTimes = p.getBoolean("show_sun_times", true),
            showDecimalCoords = p.getBoolean("show_decimal_coords", true),
            showDmsCoords = p.getBoolean("show_dms_coords", true),
            showMgrs = p.getBoolean("show_mgrs", true),
            showBearingSpeed = p.getBoolean("show_bearing_speed", true),
            showNote = p.getBoolean("show_note", true)
        )
    }

    fun save(context: Context, config: GeoWatermarkConfig) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("show_brand_title", config.showBrandTitle)
            .putBoolean("show_timestamp", config.showTimestamp)
            .putBoolean("show_accuracy", config.showAccuracy)
            .putBoolean("show_address", config.showAddress)
            .putBoolean("show_elevation", config.showElevation)
            .putBoolean("show_weather", config.showWeather)
            .putBoolean("show_aqi", config.showAqi)
            .putBoolean("show_feels_like", config.showFeelsLike)
            .putBoolean("show_humidity", config.showHumidity)
            .putBoolean("show_wind", config.showWind)
            .putBoolean("show_pm", config.showPm)
            .putBoolean("show_sun_times", config.showSunTimes)
            .putBoolean("show_decimal_coords", config.showDecimalCoords)
            .putBoolean("show_dms_coords", config.showDmsCoords)
            .putBoolean("show_mgrs", config.showMgrs)
            .putBoolean("show_bearing_speed", config.showBearingSpeed)
            .putBoolean("show_note", config.showNote)
            .apply()
    }
}

/**
 * Pure-Android compact, dense, vector-icon-rich expedition watermark renderer.
 * Draws crisp resolution-independent mini vector icons (no emoji font dependencies)
 * beside place/address, timestamp, elevation, dynamic weather, AQI, feels like,
 * humidity, wind, PM2.5/PM10, sunrise/sunset, DD/DMS/MGRS coordinates, and bearing.
 */
object GeoWatermarkRenderer {

    private enum class IconKind {
        PIN, CLOCK, MOUNTAIN, WEATHER, AIR, THERMO, DROPLET, WIND, CLOUD, SUNRISE, SUNSET, TARGET, GRID, NOTE
    }

    private data class KpiChip(
        val icon: IconKind,
        val primary: String,
        val secondary: String,
        val accentColor: Int
    )

    private data class EnvToken(
        val icon: IconKind,
        val text: String,
        val tint: Int
    )

    fun rotateBitmapIfNeeded(source: Bitmap, rotationDegrees: Int): Bitmap {
        val norm = ((rotationDegrees % 360) + 360) % 360
        if (norm == 0) return source
        val matrix = Matrix().apply { postRotate(norm.toFloat()) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    fun stampBitmap(
        source: Bitmap,
        data: GeoWatermarkData,
        config: GeoWatermarkConfig = GeoWatermarkConfig()
    ): Bitmap {
        val out = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        drawOverlay(
            canvas = canvas,
            w = out.width.toFloat(),
            h = out.height.toFloat(),
            data = data,
            config = config
        )
        return out
    }

    /**
     * Renders a transparent overlay bitmap sized to match a video or preview buffer so
     * CameraX OverlayEffect can blit it directly with minimal per-frame allocation.
     */
    fun renderOverlayBitmap(
        widthPx: Int,
        heightPx: Int,
        data: GeoWatermarkData,
        config: GeoWatermarkConfig = GeoWatermarkConfig(),
        bottomInsetPx: Float = 0f
    ): Bitmap {
        val w = widthPx.coerceAtLeast(160)
        val h = heightPx.coerceAtLeast(120)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        drawOverlay(
            canvas = Canvas(out),
            w = w.toFloat(),
            h = h.toFloat(),
            data = data,
            config = config,
            bottomInsetPx = bottomInsetPx
        )
        return out
    }

    /**
     * Draws the expedition watermark card directly onto [canvas] scaled strictly
     * proportionally to `u = min(w, h)` (no upper pixel caps!) so 12MP/48MP photos
     * and 720p/1080p videos match the exact visual proportions of the viewfinder HUD.
     */
    fun drawOverlay(
        canvas: Canvas,
        w: Float,
        h: Float,
        data: GeoWatermarkData,
        config: GeoWatermarkConfig = GeoWatermarkConfig(),
        bottomInsetPx: Float = 0f
    ) {
        val u = min(w, h).coerceAtLeast(160f)

        val padOuter = u * 0.030f
        val cardW = (w - padOuter * 2f).coerceAtLeast(u * 0.5f)

        val kpiChips = buildList {
            val ele = data.resolvedElevationText()
            if (config.showElevation && (ele.isNotBlank() || (config.showWeather && data.hasWeatherTile) || (config.showAqi && data.hasAqiTile))) {
                val src = data.elevationSource.takeIf { it.isNotBlank() && it != "Unavailable" }.orEmpty()
                add(KpiChip(IconKind.MOUNTAIN, ele.ifBlank { "—" }, src, Color.parseColor("#4ADE80")))
            }
            if (config.showWeather && data.hasWeatherTile) {
                add(KpiChip(IconKind.WEATHER, data.tempText.ifBlank { "—" }, data.weatherCondition, Color.parseColor("#FBBF24")))
            }
            if (config.showAqi && data.hasAqiTile) {
                val aqiVal = data.aqi ?: 0
                add(
                    KpiChip(
                        IconKind.AIR,
                        "AQI $aqiVal",
                        data.aqiLabel.ifBlank { LocationInfoClient.aqiCategoryLabel(aqiVal) },
                        aqiColorInt(aqiVal)
                    )
                )
            }
        }

        val envTokens = buildList {
            if (config.showFeelsLike && data.feelsLikeText.isNotBlank()) add(EnvToken(IconKind.THERMO, data.feelsLikeText, Color.parseColor("#FDBA74")))
            if (config.showHumidity) data.humidityPct?.let { add(EnvToken(IconKind.DROPLET, "$it%", Color.parseColor("#38BDF8"))) }
            if (config.showWind && data.windText.isNotBlank()) add(EnvToken(IconKind.WIND, data.windText, Color.parseColor("#CBD5E1")))
            if (config.showPm && data.pmText.isNotBlank()) add(EnvToken(IconKind.CLOUD, data.pmText, Color.parseColor("#A7F3D0")))
            if (config.showSunTimes && data.sunrise.isNotBlank()) add(EnvToken(IconKind.SUNRISE, data.sunrise, Color.parseColor("#FCD34D")))
            if (config.showSunTimes && data.sunset.isNotBlank()) add(EnvToken(IconKind.SUNSET, data.sunset, Color.parseColor("#C4B5FD")))
        }

        val showBrand = config.showBrandTitle
        val dateStr = if (config.showTimestamp) {
            SimpleDateFormat("yyyy-MM-dd HH:mm z", Locale.getDefault()).format(Date(data.timestampMs))
        } else ""
        val accStr = if (config.showAccuracy && data.accuracyM != null) "±${data.accuracyM.roundToInt()}m" else ""
        val timeText = listOf(dateStr, accStr).filter { it.isNotBlank() }.joinToString(" · ")
        val hasTimeText = timeText.isNotBlank()
        val hasHeading = config.showBearingSpeed && data.headingDeg != null
        val hasSpeed = config.showBearingSpeed && data.speedText.isNotBlank()
        val hasHeader = showBrand || hasTimeText || hasHeading

        val hasAddress = config.showAddress && data.addressLine.isNotBlank()
        val dmsText = if (config.showDmsCoords) data.resolvedDmsCoords() else ""
        val hasDms = dmsText.isNotBlank()
        val hasDd = config.showDecimalCoords
        val hasCoordRow = hasDd || hasDms
        val hasMgrs = config.showMgrs && data.mgrs.isNotBlank()
        val hasMetaRow = hasMgrs || hasHeading || hasSpeed
        val hasNote = config.showNote && data.noteLabel.isNotBlank()

        if (!hasHeader && !hasAddress && kpiChips.isEmpty() && envTokens.isEmpty() && !hasCoordRow && !hasMetaRow && !hasNote) {
            return
        }

        var scale = 1.0f
        lateinit var layout: CompactLayout
        for (attempt in 0..4) {
            layout = measureCompactLayout(
                u = u,
                cardW = cardW,
                scale = scale,
                hasHeader = hasHeader,
                hasAddress = hasAddress,
                kpiCount = kpiChips.size,
                envTokens = envTokens,
                hasCoordRow = hasCoordRow,
                hasDms = hasDms,
                hasMgrs = hasMgrs,
                hasHeading = hasHeading,
                hasNote = hasNote,
                speedText = if (hasSpeed) data.speedText else ""
            )
            if (layout.totalHeight <= h * 0.40f || scale <= 0.62f) break
            scale *= (h * 0.36f / layout.totalHeight).coerceIn(0.70f, 0.92f)
        }

        val cardTop = (h - padOuter - bottomInsetPx - layout.totalHeight).coerceAtLeast(padOuter)
        val cardRect = RectF(padOuter, cardTop, w - padOuter, cardTop + layout.totalHeight)
        val cardRadius = (u * 0.030f * scale).coerceAtLeast(6f)
        val padX = layout.padX
        val padY = layout.padY
        val gap = layout.rowGap
        val contentLeft = cardRect.left + padX
        val contentRight = cardRect.right - padX

        // Subtle dark gradient scrim behind card for readability on bright scenes
        val scrimTop = (cardTop - u * 0.12f).coerceAtLeast(0f)
        canvas.drawRect(
            0f, scrimTop, w, h,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, scrimTop, 0f, h,
                    Color.TRANSPARENT, Color.argb(145, 0, 0, 0),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Frosted dark tactical card (matching viewfinder 0xDC0A110F)
        canvas.drawRoundRect(
            cardRect, cardRadius, cardRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(220, 10, 17, 15) }
        )
        canvas.drawRoundRect(
            cardRect, cardRadius, cardRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(1.0f, u * 0.0022f)
                color = Color.argb(60, 255, 255, 255)
            }
        )

        // Amber left accent rail matching viewfinder (3dp / 390dp ≈ 0.0077)
        val barW = (u * 0.0077f * scale).coerceAtLeast(2.2f)
        canvas.drawRoundRect(
            RectF(cardRect.left + padX * 0.42f, cardRect.top + padY, cardRect.left + padX * 0.42f + barW, cardRect.bottom - padY),
            barW * 0.5f, barW * 0.5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F59E0B") }
        )

        val innerLeft = contentLeft + barW * 0.7f
        val innerW = (contentRight - innerLeft).coerceAtLeast(u * 0.25f)
        val compassR = if (hasHeading) (layout.headerHeight.coerceAtLeast(layout.headerSize * 1.38f) * 0.74f).coerceAtLeast(6f) else 0f
        val headerRight = if (compassR > 0f) contentRight - compassR * 2f - gap * 1.1f else contentRight

        var y = cardRect.top + padY
        var drewAnyRow = false

        // 1) SINGLE COMPACT HEADER ROW: [Brand · Place]  <--spacer-->  [Clock Time · ±Acc]  [Compass]
        if (hasHeader) {
            val placeTag = data.placeTitle.trim().ifBlank { "FIELD LOG" }
            val headerMidY = y + layout.headerHeight * 0.5f
            val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                textSize = layout.smallSize
                typeface = Typeface.create("monospace", Typeface.NORMAL)
            }
            val timeIconSz = layout.smallSize * 0.95f
            val timeBlockW = if (hasTimeText) timeIconSz + gap * 0.65f + timePaint.measureText(timeText) else 0f
            val headerW = (headerRight - innerLeft).coerceAtLeast(60f)
            val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FCD34D")
                textSize = layout.headerSize
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            }
            val brandText = "CAMPO LIBRE · $placeTag"

            when {
                showBrand && hasTimeText && timeBlockW < headerW * 0.58f -> {
                    val brandMaxW = (headerW - timeBlockW - gap * 1.2f).coerceAtLeast(40f)
                    canvas.drawText(ellipsize(brandText, brandPaint, brandMaxW), innerLeft, baselineForCenter(headerMidY, brandPaint), brandPaint)
                    val tx = headerRight - timeBlockW
                    drawVectorIcon(canvas, IconKind.CLOCK, tx + timeIconSz * 0.5f, headerMidY, timeIconSz, Color.parseColor("#94A3B8"), data)
                    canvas.drawText(timeText, tx + timeIconSz + gap * 0.65f, baselineForCenter(headerMidY, timePaint), timePaint)
                }
                showBrand && hasTimeText -> {
                    canvas.drawText(ellipsize("$brandText  ·  $timeText", brandPaint, headerW), innerLeft, baselineForCenter(headerMidY, brandPaint), brandPaint)
                }
                showBrand -> {
                    canvas.drawText(ellipsize(brandText, brandPaint, headerW), innerLeft, baselineForCenter(headerMidY, brandPaint), brandPaint)
                }
                hasTimeText -> {
                    drawVectorIcon(canvas, IconKind.CLOCK, innerLeft + timeIconSz * 0.5f, headerMidY, timeIconSz, Color.parseColor("#94A3B8"), data)
                    canvas.drawText(ellipsize(timeText, timePaint, (headerW - timeIconSz - gap * 0.65f).coerceAtLeast(40f)), innerLeft + timeIconSz + gap * 0.65f, baselineForCenter(headerMidY, timePaint), timePaint)
                }
            }

            if (hasHeading && data.headingDeg != null && compassR > 0f) {
                drawCompassMedallion(
                    canvas = canvas,
                    cx = contentRight - compassR,
                    cy = cardRect.top + padY + compassR,
                    r = compassR,
                    headingDeg = data.headingDeg
                )
            }
            y += layout.headerHeight
            drewAnyRow = true
        }

        // 2) COMPACT ADDRESS ROW WITH PIN ICON
        if (hasAddress) {
            if (drewAnyRow) y += gap * 0.9f
            val midY = y + layout.addrHeight * 0.5f
            val iconSz = layout.addrSize * 1.05f
            val addrRight = if (hasHeading && compassR > 0f && y < cardRect.top + padY + compassR * 2f) {
                contentRight - compassR * 2f - gap * 1.1f
            } else contentRight
            drawVectorIcon(canvas, IconKind.PIN, innerLeft + iconSz * 0.5f, midY, iconSz, Color.parseColor("#F59E0B"), data)
            val addrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F8FAFC")
                textSize = layout.addrSize
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            }
            val textX = innerLeft + iconSz + gap * 0.7f
            canvas.drawText(
                ellipsize(data.addressLine.trim(), addrPaint, (addrRight - textX).coerceAtLeast(40f)),
                textX,
                baselineForCenter(midY, addrPaint),
                addrPaint
            )
            y += layout.addrHeight
            drewAnyRow = true
        }

        // 3) DENSE INLINE KPI CHIPS ROW ([▲ 0m GPS] [🌧 11°C Rain] [🍃 AQI 30 Good])
        if (kpiChips.isNotEmpty()) {
            if (drewAnyRow) y += gap
            val chipGap = (padX * 0.42f).coerceAtLeast(4f)
            val chipW = (innerW - chipGap * (kpiChips.size - 1)) / kpiChips.size
            val chipRadius = (u * 0.018f * scale).coerceAtLeast(3f)
            val chipBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(186, 20, 32, 28) }
            val chipBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(0.8f, u * 0.0014f)
                color = Color.argb(44, 255, 255, 255)
            }
            val primaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = layout.kpiPrimarySize
                typeface = Typeface.create("monospace", Typeface.BOLD)
            }
            val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                textSize = layout.kpiSecondarySize
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            }
            val iconSz = layout.kpiPrimarySize * 1.12f
            val chipPadH = (padX * 0.48f).coerceAtLeast(5f)

            kpiChips.forEachIndexed { idx, chip ->
                val left = innerLeft + idx * (chipW + chipGap)
                val rect = RectF(left, y, left + chipW, y + layout.kpiHeight)
                canvas.drawRoundRect(rect, chipRadius, chipRadius, chipBg)
                canvas.drawRoundRect(rect, chipRadius, chipRadius, chipBorder)

                val cy = rect.centerY()
                drawVectorIcon(canvas, chip.icon, left + chipPadH + iconSz * 0.5f, cy, iconSz, chip.accentColor, data)
                val tx = left + chipPadH + iconSz + chipPadH * 0.65f
                val availW = (rect.right - chipPadH - tx).coerceAtLeast(20f)
                primaryPaint.color = chip.accentColor
                val pText = ellipsize(chip.primary, primaryPaint, availW)
                canvas.drawText(pText, tx, baselineForCenter(cy, primaryPaint), primaryPaint)
                if (chip.secondary.isNotBlank()) {
                    val pW = primaryPaint.measureText(pText)
                    val sLeft = tx + pW + chipPadH * 0.5f
                    val sAvail = rect.right - chipPadH - sLeft
                    if (sAvail > layout.kpiSecondarySize * 2.2f) {
                        canvas.drawText(ellipsize(chip.secondary, secPaint, sAvail), sLeft, baselineForCenter(cy, secPaint), secPaint)
                    }
                }
            }
            y += layout.kpiHeight
            drewAnyRow = true
        }

        // 4) DENSE WRAPPING ICON TELEMETRY STRIP (Feels, Humidity, Wind, PM, Sunrise, Sunset)
        if (layout.envLines.isNotEmpty()) {
            if (drewAnyRow) y += gap
            val stripRect = RectF(innerLeft, y, contentRight, y + layout.envHeight)
            val stripRadius = (u * 0.018f * scale).coerceAtLeast(3f)
            canvas.drawRoundRect(stripRect, stripRadius, stripRadius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(153, 14, 24, 21) })
            canvas.drawRoundRect(stripRect, stripRadius, stripRadius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(0.8f, u * 0.0013f)
                color = Color.argb(38, 255, 255, 255)
            })

            val envPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E2E8F0")
                textSize = layout.smallSize
                typeface = Typeface.create("monospace", Typeface.NORMAL)
            }
            val iconSz = layout.smallSize * 0.98f
            val tokenGap = padX * 0.82f
            val innerPadH = (padX * 0.52f).coerceAtLeast(6f)
            val innerPadV = (padY * 0.42f).coerceAtLeast(4f)
            val lineStep = layout.smallSize * 1.42f

            layout.envLines.forEachIndexed { lineIdx, lineTokens ->
                val ly = stripRect.top + innerPadV + lineIdx * lineStep + lineStep * 0.5f
                var lx = stripRect.left + innerPadH
                lineTokens.forEachIndexed { tIdx, tok ->
                    if (tIdx > 0) {
                        val dotX = lx - tokenGap * 0.5f
                        canvas.drawCircle(dotX, ly, max(1.0f, layout.smallSize * 0.09f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(95, 148, 163, 184) })
                    }
                    drawVectorIcon(canvas, tok.icon, lx + iconSz * 0.5f, ly, iconSz, tok.tint, data)
                    lx += iconSz + gap * 0.55f
                    val txt = ellipsize(tok.text, envPaint, (stripRect.right - innerPadH - lx).coerceAtLeast(24f))
                    canvas.drawText(txt, lx, baselineForCenter(ly, envPaint), envPaint)
                    lx += envPaint.measureText(txt) + tokenGap
                }
            }
            y += layout.envHeight
            drewAnyRow = true
        }

        // 5) COMPACT COORDINATES FOOTER (DD + DMS + MGRS/Bearing with mini icons)
        var showDmsInline = false
        if (hasCoordRow) {
            if (drewAnyRow) y += gap
            val coordLineY = y + layout.coordHeight * 0.5f
            val targetSz = layout.coordSize * 0.96f
            drawVectorIcon(canvas, IconKind.TARGET, innerLeft + targetSz * 0.5f, coordLineY, targetSz, Color.parseColor("#4ADE80"), data)
            val ddX = innerLeft + targetSz + gap * 0.65f
            val ddPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = layout.coordSize
                typeface = Typeface.create("monospace", Typeface.BOLD)
            }
            val dmsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                textSize = layout.smallSize
                typeface = Typeface.create("monospace", Typeface.NORMAL)
            }
            if (hasDd) {
                val ddStr = data.formattedCoords()
                val ddW = ddPaint.measureText(ddStr)
                val dmsW = if (hasDms) dmsPaint.measureText(dmsText) else 0f
                showDmsInline = hasDms && (ddX + ddW + padX * 0.9f + dmsW <= contentRight)
                canvas.drawText(ellipsize(ddStr, ddPaint, (contentRight - ddX).coerceAtLeast(40f)), ddX, baselineForCenter(coordLineY, ddPaint), ddPaint)
                if (showDmsInline) {
                    canvas.drawText(dmsText, contentRight - dmsW, baselineForCenter(coordLineY, dmsPaint), dmsPaint)
                }
            } else if (hasDms) {
                showDmsInline = true
                canvas.drawText(ellipsize(dmsText, ddPaint, (contentRight - ddX).coerceAtLeast(40f)), ddX, baselineForCenter(coordLineY, ddPaint), ddPaint)
            }
            y += layout.coordHeight
            drewAnyRow = true
        }

        val telParts = buildList {
            if (hasDms && !showDmsInline) add(dmsText)
            if (hasMgrs) add("MGRS ${data.mgrs}")
            if (hasSpeed) add(data.speedText)
            if (hasHeading) {
                data.headingDeg?.let {
                    val card = data.headingCardinal.ifBlank { GeoMath.cardinal(it.toDouble()) }
                    add("${it}° $card")
                }
            }
        }
        if (telParts.isNotEmpty()) {
            if (drewAnyRow) y += gap * 0.6f
            val telY = y + layout.metaHeight * 0.5f
            val gridSz = layout.smallSize * 0.96f
            drawVectorIcon(canvas, IconKind.GRID, innerLeft + gridSz * 0.5f, telY, gridSz, Color.parseColor("#7DD3FC"), data)
            val tx = innerLeft + gridSz + gap * 0.65f
            val telPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#7DD3FC")
                textSize = layout.smallSize
                typeface = Typeface.create("monospace", Typeface.NORMAL)
            }
            canvas.drawText(
                ellipsize(telParts.joinToString(" · "), telPaint, (contentRight - tx).coerceAtLeast(40f)),
                tx,
                baselineForCenter(telY, telPaint),
                telPaint
            )
            y += layout.metaHeight
            drewAnyRow = true
        }

        // 6) OPTIONAL NOTE LINE WITH ICON
        if (hasNote) {
            if (drewAnyRow) y += gap * 0.65f
            val ny = y + layout.noteHeight * 0.5f
            val noteSz = layout.smallSize * 0.96f
            drawVectorIcon(canvas, IconKind.NOTE, innerLeft + noteSz * 0.5f, ny, noteSz, Color.parseColor("#FCD34D"), data)
            val nx = innerLeft + noteSz + gap * 0.65f
            val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FEF3C7")
                textSize = layout.smallSize
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            canvas.drawText(
                ellipsize("“${data.noteLabel.trim()}”", notePaint, (contentRight - nx).coerceAtLeast(40f)),
                nx,
                baselineForCenter(ny, notePaint),
                notePaint
            )
        }
    }

    private data class CompactLayout(
        val padX: Float,
        val padY: Float,
        val rowGap: Float,
        val headerSize: Float,
        val headerHeight: Float,
        val addrSize: Float,
        val addrHeight: Float,
        val kpiPrimarySize: Float,
        val kpiSecondarySize: Float,
        val kpiHeight: Float,
        val envLines: List<List<EnvToken>>,
        val envHeight: Float,
        val coordSize: Float,
        val smallSize: Float,
        val coordHeight: Float,
        val metaHeight: Float,
        val noteHeight: Float,
        val totalHeight: Float
    )

    private fun measureCompactLayout(
        u: Float,
        cardW: Float,
        scale: Float,
        hasHeader: Boolean,
        hasAddress: Boolean,
        kpiCount: Int,
        envTokens: List<EnvToken>,
        hasCoordRow: Boolean,
        hasDms: Boolean,
        hasMgrs: Boolean,
        hasHeading: Boolean,
        hasNote: Boolean,
        speedText: String
    ): CompactLayout {
        // Viewfinder-matched proportions relative to u = min(w, h) (reference ~390dp phone width).
        // Zero upper pixel caps so 12MP/48MP photos match the viewfinder HUD exactly!
        val padX = (u * 0.023f * scale).coerceAtLeast(5f)
        val padY = (u * 0.018f * scale).coerceAtLeast(4f)
        val rowGap = (u * 0.0105f * scale).coerceAtLeast(2.5f)

        val headerSize = (u * 0.0256f * scale).coerceAtLeast(6.5f)
        val smallSize = (u * 0.0244f * scale).coerceAtLeast(6f)
        val addrSize = (u * 0.0256f * scale).coerceAtLeast(6.5f)
        val coordSize = (u * 0.0270f * scale).coerceAtLeast(7f)
        val kpiPrimarySize = (u * 0.0256f * scale).coerceAtLeast(6.5f)
        val kpiSecondarySize = (u * 0.0228f * scale).coerceAtLeast(5.5f)

        val headerHeight = if (hasHeader) headerSize * 1.38f else 0f
        val addrHeight = if (hasAddress) addrSize * 1.30f else 0f
        val kpiHeight = if (kpiCount > 0) (kpiPrimarySize * 1.78f).coerceAtLeast(10f) else 0f

        val envPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = smallSize
            typeface = Typeface.create("monospace", Typeface.NORMAL)
        }
        val barW = (u * 0.0077f * scale).coerceAtLeast(2.2f)
        val innerW = (cardW - padX * 2f - barW * 0.7f).coerceAtLeast(u * 0.25f)
        val iconSz = smallSize * 1.02f
        val tokenGap = padX * 0.85f
        val innerPadH = (padX * 0.56f).coerceAtLeast(4f)
        val maxEnvLineW = (innerW - innerPadH * 2f).coerceAtLeast(u * 0.2f)

        val envLines = mutableListOf<List<EnvToken>>()
        if (envTokens.isNotEmpty()) {
            var current = mutableListOf<EnvToken>()
            var lineW = 0f
            for (tok in envTokens) {
                val tw = iconSz + rowGap * 0.55f + envPaint.measureText(tok.text)
                val needed = if (current.isEmpty()) tw else tokenGap + tw
                if (current.isNotEmpty() && lineW + needed > maxEnvLineW && envLines.size < 1) {
                    envLines.add(current)
                    current = mutableListOf(tok)
                    lineW = tw
                } else {
                    current.add(tok)
                    lineW += needed
                }
            }
            if (current.isNotEmpty()) envLines.add(current)
        }
        val innerPadV = (padY * 0.42f).coerceAtLeast(4f)
        val envHeight = if (envLines.isNotEmpty()) innerPadV * 2f + envLines.size * (smallSize * 1.42f) else 0f

        val coordHeight = if (hasCoordRow) coordSize * 1.28f else 0f
        val hasMetaRow = (hasDms && !hasCoordRow) || hasMgrs || hasHeading || speedText.isNotBlank()
        val metaHeight = if (hasMetaRow) smallSize * 1.28f else 0f
        val noteHeight = if (hasNote) smallSize * 1.32f else 0f

        val rowHeights = listOf(
            headerHeight to 0.0f,
            addrHeight to rowGap * 0.9f,
            kpiHeight to rowGap,
            envHeight to rowGap,
            coordHeight to rowGap,
            metaHeight to rowGap * 0.6f,
            noteHeight to rowGap * 0.65f
        ).filter { it.first > 0f }

        val contentHeight = rowHeights.mapIndexed { idx, (rh, rg) ->
            if (idx == 0) rh else rg + rh
        }.sum()

        val totalHeight = padY * 2f + contentHeight

        return CompactLayout(
            padX = padX,
            padY = padY,
            rowGap = rowGap,
            headerSize = headerSize,
            headerHeight = headerHeight,
            addrSize = addrSize,
            addrHeight = addrHeight,
            kpiPrimarySize = kpiPrimarySize,
            kpiSecondarySize = kpiSecondarySize,
            kpiHeight = kpiHeight,
            envLines = envLines,
            envHeight = envHeight,
            coordSize = coordSize,
            smallSize = smallSize,
            coordHeight = coordHeight,
            metaHeight = metaHeight,
            noteHeight = noteHeight,
            totalHeight = totalHeight
        )
    }

    private fun baselineForCenter(centerY: Float, paint: Paint): Float {
        val fm = paint.fontMetrics
        return centerY - (fm.ascent + fm.descent) * 0.5f
    }

    /** Crisp resolution-independent mini vector icons drawn directly onto Canvas. */
    private fun drawVectorIcon(
        canvas: Canvas,
        kind: IconKind,
        cx: Float,
        cy: Float,
        size: Float,
        color: Int,
        data: GeoWatermarkData
    ) {
        val r = size * 0.44f
        val stroke = max(1.1f, size * 0.11f)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        when (kind) {
            IconKind.PIN -> {
                val p = Path().apply {
                    addCircle(cx, cy - r * 0.22f, r * 0.55f, Path.Direction.CW)
                }
                canvas.drawPath(p, fillPaint)
                val tip = Path().apply {
                    moveTo(cx - r * 0.45f, cy - r * 0.02f)
                    lineTo(cx, cy + r * 0.92f)
                    lineTo(cx + r * 0.45f, cy - r * 0.02f)
                    close()
                }
                canvas.drawPath(tip, fillPaint)
                canvas.drawCircle(cx, cy - r * 0.22f, r * 0.22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(220, 10, 17, 15) })
            }
            IconKind.CLOCK -> {
                canvas.drawCircle(cx, cy, r * 0.86f, strokePaint)
                canvas.drawLine(cx, cy, cx, cy - r * 0.48f, strokePaint)
                canvas.drawLine(cx, cy, cx + r * 0.36f, cy + r * 0.18f, strokePaint)
            }
            IconKind.MOUNTAIN -> {
                val p = Path().apply {
                    moveTo(cx - r * 0.98f, cy + r * 0.65f)
                    lineTo(cx - r * 0.22f, cy - r * 0.72f)
                    lineTo(cx + r * 0.20f, cy + r * 0.08f)
                    lineTo(cx + r * 0.48f, cy - r * 0.38f)
                    lineTo(cx + r * 0.98f, cy + r * 0.65f)
                    close()
                }
                canvas.drawPath(p, fillPaint)
            }
            IconKind.WEATHER -> {
                val code = data.weatherCode
                when {
                    code == 0 -> {
                        if (data.isDay == false) {
                            canvas.drawCircle(cx, cy, r * 0.72f, fillPaint)
                            canvas.drawCircle(cx + r * 0.32f, cy - r * 0.24f, r * 0.56f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(220, 20, 32, 28) })
                        } else {
                            canvas.drawCircle(cx, cy, r * 0.44f, fillPaint)
                            for (a in 0 until 8) {
                                val rad = Math.toRadians(a * 45.0)
                                canvas.drawLine(
                                    (cx + Math.cos(rad) * r * 0.65f).toFloat(),
                                    (cy + Math.sin(rad) * r * 0.65f).toFloat(),
                                    (cx + Math.cos(rad) * r * 0.95f).toFloat(),
                                    (cy + Math.sin(rad) * r * 0.95f).toFloat(),
                                    strokePaint
                                )
                            }
                        }
                    }
                    code == 1 || code == 2 -> {
                        if (data.isDay == false) {
                            canvas.drawCircle(cx + r * 0.22f, cy - r * 0.25f, r * 0.46f, fillPaint)
                            canvas.drawCircle(cx + r * 0.44f, cy - r * 0.42f, r * 0.36f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(220, 20, 32, 28) })
                            drawMiniCloud(canvas, cx - r * 0.08f, cy + r * 0.24f, r * 0.72f, fillPaint)
                        } else {
                            val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.parseColor("#FBBF24") }
                            canvas.drawCircle(cx + r * 0.24f, cy - r * 0.26f, r * 0.34f, sunPaint)
                            drawMiniCloud(canvas, cx - r * 0.08f, cy + r * 0.22f, r * 0.78f, fillPaint)
                        }
                    }
                    code in listOf(95, 96, 99) -> {
                        drawMiniCloud(canvas, cx, cy - r * 0.22f, r * 0.85f, fillPaint)
                        val bolt = Path().apply {
                            moveTo(cx + r * 0.05f, cy + r * 0.12f)
                            lineTo(cx - r * 0.22f, cy + r * 0.55f)
                            lineTo(cx + r * 0.04f, cy + r * 0.55f)
                            lineTo(cx - r * 0.12f, cy + r * 0.96f)
                            lineTo(cx + r * 0.28f, cy + r * 0.40f)
                            lineTo(cx + r * 0.02f, cy + r * 0.40f)
                            close()
                        }
                        canvas.drawPath(bolt, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.parseColor("#FDE047") })
                    }
                    code in listOf(71, 73, 75, 77, 85, 86) -> {
                        drawMiniCloud(canvas, cx, cy - r * 0.22f, r * 0.85f, fillPaint)
                        canvas.drawCircle(cx - r * 0.32f, cy + r * 0.55f, r * 0.13f, fillPaint)
                        canvas.drawCircle(cx + r * 0.05f, cy + r * 0.72f, r * 0.13f, fillPaint)
                        canvas.drawCircle(cx + r * 0.36f, cy + r * 0.52f, r * 0.13f, fillPaint)
                    }
                    code in listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82) -> {
                        drawMiniCloud(canvas, cx, cy - r * 0.24f, r * 0.85f, fillPaint)
                        val dropP = strokePaint.apply { this.color = Color.parseColor("#38BDF8") }
                        canvas.drawLine(cx - r * 0.30f, cy + r * 0.30f, cx - r * 0.44f, cy + r * 0.78f, dropP)
                        canvas.drawLine(cx + r * 0.08f, cy + r * 0.30f, cx - r * 0.06f, cy + r * 0.78f, dropP)
                        canvas.drawLine(cx + r * 0.42f, cy + r * 0.30f, cx + r * 0.28f, cy + r * 0.78f, dropP)
                    }
                    else -> drawMiniCloud(canvas, cx, cy, r * 0.92f, fillPaint)
                }
            }
            IconKind.AIR, IconKind.WIND -> {
                canvas.drawLine(cx - r * 0.9f, cy - r * 0.32f, cx + r * 0.45f, cy - r * 0.32f, strokePaint)
                canvas.drawArc(RectF(cx + r * 0.22f, cy - r * 0.78f, cx + r * 0.82f, cy - r * 0.32f), -160f, 250f, false, strokePaint)
                canvas.drawLine(cx - r * 0.9f, cy + r * 0.12f, cx + r * 0.72f, cy + r * 0.12f, strokePaint)
                canvas.drawLine(cx - r * 0.55f, cy + r * 0.54f, cx + r * 0.35f, cy + r * 0.54f, strokePaint)
            }
            IconKind.THERMO -> {
                canvas.drawRoundRect(RectF(cx - r * 0.20f, cy - r * 0.85f, cx + r * 0.20f, cy + r * 0.32f), r * 0.2f, r * 0.2f, strokePaint)
                canvas.drawCircle(cx, cy + r * 0.52f, r * 0.38f, fillPaint)
                canvas.drawLine(cx, cy - r * 0.22f, cx, cy + r * 0.42f, strokePaint)
            }
            IconKind.DROPLET -> {
                val p = Path().apply {
                    moveTo(cx, cy - r * 0.92f)
                    cubicTo(cx + r * 0.72f, cy - r * 0.05f, cx + r * 0.78f, cy + r * 0.82f, cx, cy + r * 0.86f)
                    cubicTo(cx - r * 0.78f, cy + r * 0.82f, cx - r * 0.72f, cy - r * 0.05f, cx, cy - r * 0.92f)
                    close()
                }
                canvas.drawPath(p, fillPaint)
            }
            IconKind.CLOUD -> drawMiniCloud(canvas, cx, cy + r * 0.05f, r * 0.92f, fillPaint)
            IconKind.SUNRISE -> {
                canvas.drawLine(cx - r * 0.92f, cy + r * 0.45f, cx + r * 0.92f, cy + r * 0.45f, strokePaint)
                canvas.drawArc(RectF(cx - r * 0.55f, cy - r * 0.12f, cx + r * 0.55f, cy + r * 0.98f), 180f, 180f, true, fillPaint)
                canvas.drawLine(cx, cy - r * 0.82f, cx, cy - r * 0.35f, strokePaint)
                canvas.drawLine(cx - r * 0.28f, cy - r * 0.55f, cx, cy - r * 0.82f, strokePaint)
                canvas.drawLine(cx + r * 0.28f, cy - r * 0.55f, cx, cy - r * 0.82f, strokePaint)
            }
            IconKind.SUNSET -> {
                canvas.drawLine(cx - r * 0.92f, cy + r * 0.45f, cx + r * 0.92f, cy + r * 0.45f, strokePaint)
                canvas.drawArc(RectF(cx - r * 0.55f, cy - r * 0.12f, cx + r * 0.55f, cy + r * 0.98f), 180f, 180f, true, fillPaint)
                canvas.drawLine(cx, cy - r * 0.82f, cx, cy - r * 0.32f, strokePaint)
                canvas.drawLine(cx - r * 0.28f, cy - r * 0.56f, cx, cy - r * 0.30f, strokePaint)
                canvas.drawLine(cx + r * 0.28f, cy - r * 0.56f, cx, cy - r * 0.30f, strokePaint)
            }
            IconKind.TARGET -> {
                canvas.drawCircle(cx, cy, r * 0.58f, strokePaint)
                canvas.drawCircle(cx, cy, r * 0.20f, fillPaint)
                canvas.drawLine(cx, cy - r * 0.95f, cx, cy - r * 0.58f, strokePaint)
                canvas.drawLine(cx, cy + r * 0.58f, cx, cy + r * 0.95f, strokePaint)
                canvas.drawLine(cx - r * 0.95f, cy, cx - r * 0.58f, cy, strokePaint)
                canvas.drawLine(cx + r * 0.58f, cy, cx + r * 0.95f, cy, strokePaint)
            }
            IconKind.GRID -> {
                canvas.drawLine(cx - r * 0.32f, cy - r * 0.85f, cx - r * 0.32f, cy + r * 0.85f, strokePaint)
                canvas.drawLine(cx + r * 0.32f, cy - r * 0.85f, cx + r * 0.32f, cy + r * 0.85f, strokePaint)
                canvas.drawLine(cx - r * 0.85f, cy - r * 0.32f, cx + r * 0.85f, cy - r * 0.32f, strokePaint)
                canvas.drawLine(cx - r * 0.85f, cy + r * 0.32f, cx + r * 0.85f, cy + r * 0.32f, strokePaint)
            }
            IconKind.NOTE -> {
                canvas.drawRoundRect(RectF(cx - r * 0.72f, cy - r * 0.82f, cx + r * 0.72f, cy + r * 0.82f), r * 0.2f, r * 0.2f, strokePaint)
                canvas.drawLine(cx - r * 0.42f, cy - r * 0.25f, cx + r * 0.42f, cy - r * 0.25f, strokePaint)
                canvas.drawLine(cx - r * 0.42f, cy + r * 0.22f, cx + r * 0.22f, cy + r * 0.22f, strokePaint)
            }
        }
    }

    private fun drawMiniCloud(canvas: Canvas, cx: Float, cy: Float, r: Float, paint: Paint) {
        canvas.drawRoundRect(RectF(cx - r * 0.88f, cy - r * 0.08f, cx + r * 0.88f, cy + r * 0.48f), r * 0.28f, r * 0.28f, paint)
        canvas.drawCircle(cx - r * 0.26f, cy - r * 0.08f, r * 0.44f, paint)
        canvas.drawCircle(cx + r * 0.28f, cy + r * 0.02f, r * 0.34f, paint)
    }

    private fun drawCompassMedallion(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        headingDeg: Int
    ) {
        canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(46, 255, 255, 255) })
        canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1.4f, r * 0.08f)
            color = Color.argb(175, 255, 255, 255)
        })
        val np = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F59E0B")
            textSize = r * 0.42f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        canvas.drawText("N", cx, cy - r * 0.56f, np)
        canvas.save()
        canvas.rotate(-headingDeg.toFloat(), cx, cy)
        val north = Path().apply {
            moveTo(cx, cy - r * 0.56f)
            lineTo(cx + r * 0.16f, cy)
            lineTo(cx - r * 0.16f, cy)
            close()
        }
        val south = Path().apply {
            moveTo(cx, cy + r * 0.52f)
            lineTo(cx + r * 0.16f, cy)
            lineTo(cx - r * 0.16f, cy)
            close()
        }
        canvas.drawPath(north, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F59E0B") })
        canvas.drawPath(south, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(165, 255, 255, 255) })
        canvas.restore()
    }

    private fun aqiColorInt(aqi: Int): Int = when {
        aqi <= 50 -> Color.parseColor("#4ADE80")
        aqi <= 100 -> Color.parseColor("#FACC15")
        aqi <= 150 -> Color.parseColor("#FB923C")
        aqi <= 200 -> Color.parseColor("#F87171")
        else -> Color.parseColor("#C084FC")
    }

    private fun ellipsize(text: String, paint: Paint, maxW: Float): String {
        if (paint.measureText(text) <= maxW) return text
        var t = text
        while (t.length > 2 && paint.measureText("$t…") > maxW) t = t.dropLast(1)
        return "$t…"
    }
}

enum class FieldMediaType { PHOTO, VIDEO }

data class CapturedMediaItem(
    val file: File,
    val uri: String,
    val type: FieldMediaType,
    val timestampMs: Long,
    val sizeBytes: Long
)

data class SavedFieldPhoto(
    val internalFile: File,
    val internalUri: String,
    val galleryUri: Uri?
)

/**
 * Zero-permission photo & video storage: persists captured media inside app storage
 * (for preview gallery, map pins & SITREPs) and exports copies into Pictures/Campo Libre
 * and Movies/Campo Libre via MediaStore.
 */
object FieldPhotoStorage {
    fun mediaDir(context: Context): File = File(context.filesDir, "field_photos").apply { mkdirs() }

    fun savePhoto(context: Context, bitmap: Bitmap): SavedFieldPhoto {
        val dir = mediaDir(context)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val filename = "CL_$stamp.jpg"
        val file = File(dir, filename)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
        val galleryUri = runCatching { saveToMediaStore(context, bitmap, filename) }.getOrNull()
        return SavedFieldPhoto(
            internalFile = file,
            internalUri = Uri.fromFile(file).toString(),
            galleryUri = galleryUri
        )
    }

    fun createVideoFile(context: Context): File {
        val dir = mediaDir(context)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return File(dir, "CL_VID_$stamp.mp4")
    }

    fun exportVideoToMediaStore(context: Context, videoFile: File): Uri? {
        if (!videoFile.exists() || videoFile.length() == 0L) return null
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, videoFile.name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Campo Libre")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        val ok = runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                videoFile.inputStream().use { input -> input.copyTo(out) }
            } != null
        }.getOrDefault(false)
        if (!ok) {
            runCatching { resolver.delete(uri, null, null) }
            return null
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val done = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
            runCatching { resolver.update(uri, done, null, null) }
        }
        return uri
    }

    fun listMedia(context: Context): List<CapturedMediaItem> = listMediaInDir(mediaDir(context))

    fun listMediaInDir(dir: File): List<CapturedMediaItem> {
        if (!dir.exists()) return emptyList()
        return dir.listFiles()
            ?.filter { f ->
                f.isFile && f.length() > 0L && when (f.extension.lowercase(Locale.US)) {
                    "jpg", "jpeg", "mp4" -> true
                    else -> false
                }
            }
            ?.map { f ->
                val type = if (f.extension.equals("mp4", ignoreCase = true)) {
                    FieldMediaType.VIDEO
                } else FieldMediaType.PHOTO
                CapturedMediaItem(
                    file = f,
                    uri = Uri.fromFile(f).toString(),
                    type = type,
                    timestampMs = f.lastModified(),
                    sizeBytes = f.length()
                )
            }
            ?.sortedByDescending { it.timestampMs }
            .orEmpty()
    }

    fun deleteMedia(item: CapturedMediaItem): Boolean = runCatching {
        item.file.delete()
    }.getOrDefault(false)

    fun loadThumbnail(item: CapturedMediaItem, maxSidePx: Int = 240): Bitmap? = runCatching {
        if (item.type == FieldMediaType.VIDEO) {
            val retriever = android.media.MediaMetadataRetriever()
            try {
                retriever.setDataSource(item.file.absolutePath)
                retriever.getFrameAtTime(0L, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } finally {
                runCatching { retriever.release() }
            }
        } else {
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(item.file.absolutePath, bounds)
            var sample = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            while (longest / sample > maxSidePx * 2) sample *= 2
            val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
            android.graphics.BitmapFactory.decodeFile(item.file.absolutePath, opts)
        }
    }.getOrNull()

    private fun saveToMediaStore(context: Context, bitmap: Bitmap, filename: String): Uri? {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Campo Libre")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        val ok = runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            } ?: false
        }.getOrDefault(false)
        if (!ok) {
            runCatching { resolver.delete(uri, null, null) }
            return null
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            runCatching { resolver.update(uri, done, null, null) }
        }
        return uri
    }
}

sealed interface ParsedQrResult {
    data class LanServer(val url: String) : ParsedQrResult
    data class GeoLocation(val lat: Double, val lon: Double, val label: String) : ParsedQrResult
    data class PlainText(val raw: String) : ParsedQrResult
}

/**
 * 100% offline ZXing QR decoder (zero Google Play Services dependency) supporting
 * both live CameraX Y-plane luminance buffers and still images from the Photo Picker.
 */
object FieldQrDecoder {
    private val hints = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.TRY_HARDER to true
    )

    fun decodeYuvPlane(
        yData: ByteArray,
        rowStride: Int,
        width: Int,
        height: Int
    ): String? {
        if (width <= 0 || height <= 0 || yData.isEmpty()) return null
        return runCatching {
            val tight = if (rowStride == width) {
                yData
            } else {
                val copy = ByteArray(width * height)
                for (row in 0 until height) {
                    val srcOffset = row * rowStride
                    val dstOffset = row * width
                    if (srcOffset + width <= yData.size) {
                        System.arraycopy(yData, srcOffset, copy, dstOffset, width)
                    }
                }
                copy
            }
            val source = PlanarYUVLuminanceSource(tight, width, height, 0, 0, width, height, false)
            val reader = QRCodeReader()
            runCatching { reader.decode(BinaryBitmap(HybridBinarizer(source)), hints).text }
                .getOrNull()
        }.getOrNull()
    }

    fun decodeBitmap(bitmap: Bitmap): String? {
        return runCatching {
            val w = bitmap.width
            val h = bitmap.height
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            val source = RGBLuminanceSource(w, h, pixels)
            QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source)), hints).text
        }.getOrNull()
    }

    fun parseQrTarget(raw: String): ParsedQrResult {
        val clean = raw.trim()
        val lower = clean.lowercase(Locale.US)
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return ParsedQrResult.LanServer(clean)
        }
        if (lower.startsWith("geo:")) {
            val body = clean.substringAfter("geo:").substringBefore("?")
            val parts = body.split(",")
            if (parts.size >= 2) {
                val lat = parts[0].trim().toDoubleOrNull()
                val lon = parts[1].trim().toDoubleOrNull()
                if (lat != null && lon != null && lat in -90.0..90.0 && lon in -180.0..180.0) {
                    val query = clean.substringAfter("?", "")
                    val qLabel = query.substringAfter("q=", "").substringBefore("&")
                        .substringAfter("(", "").substringBefore(")")
                        .replace('+', ' ')
                        .ifBlank { "QR Waypoint" }
                    return ParsedQrResult.GeoLocation(lat, lon, qLabel)
                }
            }
        }
        return ParsedQrResult.PlainText(clean)
    }
}
