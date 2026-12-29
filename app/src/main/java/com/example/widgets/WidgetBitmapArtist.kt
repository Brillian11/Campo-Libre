package com.example.widgets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.core.NomadQrEncoder
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure-Android high-DPI Canvas renderer producing vibrant rounded gradient
 * bitmaps for all 6 Campo Libre home-screen widgets. Automatically adapts
 * between sleek landscape banners (4x1 / 5x1) and proportional full-frame
 * cards (3x2 / 4x2 / 2x2) so widgets never float inside empty launcher space.
 */
object WidgetBitmapArtist {

    /**
     * Aspect ratio (`height / width`) above which a widget switches from a
     * wide single-row banner to a proportional multi-row card layout.
     */
    const val TALL_ASPECT_THRESHOLD = 0.44f

    fun encodeQrBitmap(text: String, sizePx: Int): Bitmap? {
        val matrix = NomadQrEncoder.encode(text) ?: return null
        val dim = sizePx.coerceAtLeast(64)
        val bmp = Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        val quiet = 2
        val cell = dim.toFloat() / (matrix.size + quiet * 2)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
        for (r in 0 until matrix.size) {
            for (c in 0 until matrix.size) {
                if (matrix[r, c]) {
                    val left = (c + quiet) * cell
                    val top = (r + quiet) * cell
                    canvas.drawRect(left, top, left + cell + 0.5f, top + cell + 0.5f, paint)
                }
            }
        }
        return bmp
    }

    fun renderWidget(
        type: WidgetType,
        snapshot: WidgetSnapshot,
        widthPx: Int = 960,
        heightPx: Int = 270,
        theme: WidgetTheme = WidgetTheme.GRADIENT,
        materialPalette: MaterialYouPalette? = null,
        context: android.content.Context? = null
    ): Bitmap {
        val w = widthPx.coerceAtLeast(280)
        val h = heightPx.coerceAtLeast(120)
        val wf = w.toFloat()
        val hf = h.toFloat()
        val isTall = (hf / wf) > TALL_ASPECT_THRESHOLD
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val radius = when {
            theme == WidgetTheme.MATERIAL_YOU && isTall -> (min(wf, hf) * 0.175f).coerceIn(28f, 76f)
            theme == WidgetTheme.MATERIAL_YOU -> (hf * 0.25f).coerceIn(28f, 72f)
            isTall -> (min(wf, hf) * 0.145f).coerceIn(24f, 64f)
            else -> (hf * 0.19f).coerceIn(22f, 56f)
        }
        val rect = RectF(0f, 0f, wf, hf)

        val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)

        val activeLibItem = if (type == WidgetType.LIBRARY_DOWNLOADS && snapshot.pinnedLibraryItems.isNotEmpty()) {
            snapshot.pinnedLibraryItems[snapshot.libraryCarouselIndex.coerceIn(0, snapshot.pinnedLibraryItems.lastIndex)]
        } else null
        val libCoverBmp = activeLibItem?.let { WidgetCoverLoader.loadCoverBitmap(context, it) }

        try {
            if (theme == WidgetTheme.MATERIAL_YOU) {
                val palette = materialPalette ?: MaterialYouPalette.fallback(isDark = false)
                WidgetMaterialYouRenderer.draw(canvas, type, snapshot, wf, hf, palette, isTall, libCoverBmp)
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (min(wf, hf) * 0.008f).coerceAtLeast(2f)
                    color = palette.outlineVariant
                }
                canvas.drawRoundRect(RectF(1f, 1f, wf - 1f, hf - 1f), radius, radius, borderPaint)
                canvas.restore()
                return bmp
            }

            when (type) {
                WidgetType.WEATHER_ALERTS ->
                    if (isTall) drawWeatherCard(canvas, wf, hf, snapshot) else drawWeatherBanner(canvas, wf, hf, snapshot)
                WidgetType.NAVIGATION_MAP ->
                    if (isTall) drawNavigationCard(canvas, wf, hf, snapshot) else drawNavigationBanner(canvas, wf, hf, snapshot)
                WidgetType.AI_RAM_STATUS ->
                    if (isTall) drawDeviceStatsCard(canvas, wf, hf, snapshot) else drawDeviceStatsBanner(canvas, wf, hf, snapshot)
                WidgetType.LAN_SERVER_QR ->
                    if (isTall) drawServerQrCard(canvas, wf, hf, snapshot) else drawServerQrBanner(canvas, wf, hf, snapshot)
                WidgetType.FIELD_TOOLS_SOS ->
                    if (isTall) drawToolsCard(canvas, wf, hf, snapshot) else drawToolsBanner(canvas, wf, hf, snapshot)
                WidgetType.LIBRARY_DOWNLOADS ->
                    if (activeLibItem != null && libCoverBmp != null) {
                        if (isTall) drawLibraryCarouselCard(canvas, wf, hf, snapshot, activeLibItem, libCoverBmp)
                        else drawLibraryCarouselBanner(canvas, wf, hf, snapshot, activeLibItem, libCoverBmp)
                    } else {
                        if (isTall) drawLibraryCard(canvas, wf, hf, snapshot) else drawLibraryBanner(canvas, wf, hf, snapshot)
                    }
            }
        } finally {
            libCoverBmp?.recycle()
        }

        // Luminous inner hairline border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (min(wf, hf) * 0.009f).coerceAtLeast(2f)
            color = Color.argb(70, 255, 255, 255)
        }
        canvas.drawRoundRect(RectF(1f, 1f, wf - 1f, hf - 1f), radius, radius, borderPaint)
        canvas.restore()
        return bmp
    }

    private fun drawGradientBg(canvas: Canvas, w: Float, h: Float, startColor: Int, endColor: Int) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w, h * 0.55f, startColor, endColor, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w, h, bgPaint)
    }

    private fun ellipsize(text: String, paint: Paint, maxW: Float): String {
        if (maxW <= 12f) return ""
        if (paint.measureText(text) <= maxW) return text
        var t = text
        while (t.length > 2 && paint.measureText("$t…") > maxW) {
            t = t.dropLast(1)
        }
        return "$t…"
    }

    private fun drawGlassBadge(
        canvas: Canvas,
        x: Float,
        centerY: Float,
        text: String,
        textSize: Float,
        bgColor: Int = Color.argb(76, 255, 255, 255),
        fgColor: Int = Color.WHITE
    ): Float {
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgColor
            this.textSize = textSize
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        val tw = tp.measureText(text)
        val padH = textSize * 0.65f
        val bh = textSize * 1.65f
        val rect = RectF(x, centerY - bh * 0.5f, x + tw + padH * 2f, centerY + bh * 0.5f)
        canvas.drawRoundRect(rect, bh * 0.5f, bh * 0.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor })
        val fm = tp.fontMetrics
        val baseline = centerY - (fm.ascent + fm.descent) * 0.5f
        canvas.drawText(text, x + padH, baseline, tp)
        return rect.width()
    }

    private fun drawCenteredLabel(
        canvas: Canvas,
        rect: RectF,
        text: String,
        textSize: Float,
        color: Int,
        bold: Boolean = false
    ) {
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.textSize = textSize
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(if (bold) "sans-serif-medium" else "sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        val fm = tp.fontMetrics
        val baseline = rect.centerY() - (fm.ascent + fm.descent) * 0.5f
        canvas.drawText(ellipsize(text, tp, rect.width() * 0.88f), rect.centerX(), baseline, tp)
    }

    private fun drawHeroAndMeta(
        canvas: Canvas,
        w: Float,
        h: Float,
        topLabel: String,
        heroValue: String,
        metaLine1: String,
        metaLine2: String,
        badgeText: String? = null,
        maxRightFrac: Float = 0.68f,
        heroBottomFrac: Float = 0.78f
    ) {
        val padX = (h * 0.22f).coerceAtMost(w * 0.06f)
        val topPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(235, 255, 255, 255)
            textSize = (h * 0.108f).coerceAtMost(w * 0.045f)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        val cleanTop = ellipsize(topLabel, topPaint, w * maxRightFrac - padX - h * 0.34f)
        canvas.drawText(cleanTop, padX, h * 0.27f, topPaint)

        if (!badgeText.isNullOrBlank()) {
            val bx = padX + topPaint.measureText(cleanTop) + h * 0.06f
            val badgeSize = (h * 0.066f).coerceAtMost(w * 0.028f)
            if (bx + badgeSize * 4.2f < w * maxRightFrac) {
                drawGlassBadge(canvas, bx, h * 0.235f, badgeText, badgeSize)
            }
        }

        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = when {
                heroValue.length <= 3 -> h * 0.42f
                heroValue.length <= 5 -> h * 0.34f
                else -> h * 0.26f
            }.coerceAtMost(w * 0.145f)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        }
        canvas.drawText(heroValue, padX, h * heroBottomFrac, heroPaint)
        val heroW = heroPaint.measureText(heroValue)

        val divX = (padX + heroW + h * 0.09f).coerceAtMost(w * 0.44f)
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(105, 255, 255, 255)
            strokeWidth = (h * 0.008f).coerceAtLeast(1.8f)
        }
        canvas.drawLine(divX, h * 0.44f, divX, h * heroBottomFrac, divPaint)

        val metaX = divX + h * 0.09f
        val availMeta = (w * maxRightFrac - metaX).coerceAtLeast(h * 0.35f)
        val m1Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(244, 255, 255, 255)
            textSize = (h * 0.095f).coerceAtMost(w * 0.036f)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        val m2Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(222, 255, 255, 255)
            textSize = (h * 0.086f).coerceAtMost(w * 0.033f)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        canvas.drawText(ellipsize(metaLine1, m1Paint, availMeta), metaX, h * (heroBottomFrac - 0.205f), m1Paint)
        canvas.drawText(ellipsize(metaLine2, m2Paint, availMeta), metaX, h * (heroBottomFrac - 0.045f), m2Paint)
    }

    private fun drawCardHeader(
        canvas: Canvas,
        w: Float,
        u: Float,
        padX: Float,
        topY: Float,
        title: String,
        badgeText: String,
        maxRightFrac: Float = 0.68f
    ) {
        val titleSize = (u * 0.082f).coerceIn(22f, 38f)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(238, 255, 255, 255)
            textSize = titleSize
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        val maxTitleW = (w * maxRightFrac - padX).coerceAtLeast(u * 0.3f)
        val shown = ellipsize(title, titlePaint, maxTitleW)
        canvas.drawText(shown, padX, topY, titlePaint)
        val badgeY = topY + titleSize * 0.88f
        drawGlassBadge(canvas, padX, badgeY, badgeText, (u * 0.050f).coerceIn(14f, 24f))
    }

    private fun drawProgressBar(
        canvas: Canvas,
        rect: RectF,
        progress: Float,
        trackColor: Int = Color.argb(72, 255, 255, 255),
        fillColor: Int = Color.WHITE
    ) {
        val r = rect.height() * 0.5f
        canvas.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = trackColor })
        val fillW = rect.width() * progress.coerceIn(0f, 1f)
        if (fillW > 2f) {
            canvas.drawRoundRect(
                RectF(rect.left, rect.top, rect.left + fillW.coerceAtLeast(rect.height()), rect.bottom),
                r, r,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor }
            )
        }
    }

    // -------------------------------------------------------------------------
    // 1. WEATHER & HAZARDS
    // -------------------------------------------------------------------------

    private fun drawWeatherBackdrop(
        canvas: Canvas,
        w: Float,
        h: Float,
        style: WidgetWeatherStyle,
        artCx: Float,
        artCy: Float,
        artScale: Float
    ) {
        when (style) {
            WidgetWeatherStyle.SUNNY -> {
                drawGradientBg(canvas, w, h, Color.parseColor("#1890FF"), Color.parseColor("#67C8FF"))
                val glow1 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(38, 255, 255, 255) }
                canvas.drawCircle(artCx, artCy, artScale * 0.98f, glow1)
                canvas.drawCircle(artCx, artCy, artScale * 0.72f, glow1)
                val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        artCx - artScale * 0.14f, artCy - artScale * 0.12f, artScale * 0.58f,
                        Color.parseColor("#FFF8B0"), Color.parseColor("#FFC82C"),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(artCx, artCy, artScale * 0.46f, sunPaint)
            }
            WidgetWeatherStyle.PARTLY_CLOUDY -> {
                drawGradientBg(canvas, w, h, Color.parseColor("#2575FC"), Color.parseColor("#62B8FF"))
                val sunX = artCx + artScale * 0.14f
                val sunY = artCy - artScale * 0.16f
                val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(36, 255, 245, 180) }
                canvas.drawCircle(sunX, sunY, artScale * 0.56f, glow)
                val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        sunX - artScale * 0.08f, sunY - artScale * 0.08f, artScale * 0.38f,
                        Color.parseColor("#FFF8B0"), Color.parseColor("#FFC82C"),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(sunX, sunY, artScale * 0.28f, sunPaint)
                drawSoftCloud(canvas, artCx - artScale * 0.04f, artCy + artScale * 0.12f, artScale * 0.36f, Color.parseColor("#FFFFFF"), Color.parseColor("#DCEBFF"))
            }
            WidgetWeatherStyle.CLOUDY -> {
                drawGradientBg(canvas, w, h, Color.parseColor("#3B5578"), Color.parseColor("#6D89AC"))
                drawSoftCloud(canvas, artCx + artScale * 0.12f, artCy - artScale * 0.12f, artScale * 0.28f, Color.parseColor("#DCE6F2"), Color.parseColor("#B6C6DB"))
                drawSoftCloud(canvas, artCx - artScale * 0.05f, artCy + artScale * 0.10f, artScale * 0.38f, Color.parseColor("#F8FAFD"), Color.parseColor("#D5E0EE"))
            }
            WidgetWeatherStyle.CLOUDY_NIGHT -> {
                drawGradientBg(canvas, w, h, Color.parseColor("#2A62FF"), Color.parseColor("#A776E6"))
                val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(80, 255, 255, 255) }
                val stars = listOf(0.56f to 0.22f, 0.64f to 0.50f, 0.72f to 0.16f, 0.52f to 0.66f, 0.79f to 0.30f, 0.86f to 0.14f)
                stars.forEachIndexed { idx, (fx, fy) ->
                    canvas.drawCircle(w * fx, h * fy, artScale * (0.022f + (idx % 2) * 0.012f), starPaint)
                }
                val moonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        artCx - artScale * 0.1f, artCy - artScale * 0.45f, artCx + artScale * 0.3f, artCy,
                        Color.parseColor("#FFF2A6"), Color.parseColor("#FFB81C"),
                        Shader.TileMode.CLAMP
                    )
                }
                val moonPath = Path().apply {
                    addCircle(artCx + artScale * 0.12f, artCy - artScale * 0.24f, artScale * 0.24f, Path.Direction.CW)
                }
                val cutPath = Path().apply {
                    addCircle(artCx + artScale * 0.01f, artCy - artScale * 0.31f, artScale * 0.20f, Path.Direction.CW)
                }
                moonPath.op(cutPath, Path.Op.DIFFERENCE)
                canvas.drawPath(moonPath, moonPaint)
                drawSoftCloud(canvas, artCx - artScale * 0.02f, artCy + artScale * 0.14f, artScale * 0.33f, Color.parseColor("#F4EEFC"), Color.parseColor("#DDD0F6"))
            }
            WidgetWeatherStyle.RAIN_STORM -> {
                drawGradientBg(canvas, w, h, Color.parseColor("#00B894"), Color.parseColor("#5BEAA8"))
                val streakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(122, 255, 255, 255)
                    strokeWidth = (artScale * 0.028f).coerceAtLeast(3f)
                    strokeCap = Paint.Cap.ROUND
                }
                for (i in 0..5) {
                    val sx = artCx - artScale * 0.46f + i * artScale * 0.16f
                    val sy = artCy + artScale * (0.02f + (i % 2) * 0.12f)
                    canvas.drawLine(sx, sy, sx - artScale * 0.08f, sy + artScale * 0.24f, streakPaint)
                }
                drawSoftCloud(canvas, artCx, artCy - artScale * 0.14f, artScale * 0.34f, Color.parseColor("#E8FFF6"), Color.parseColor("#BCEFD9"))
                val bolt = Path().apply {
                    moveTo(artCx, artCy + artScale * 0.06f)
                    lineTo(artCx - artScale * 0.07f, artCy + artScale * 0.26f)
                    lineTo(artCx, artCy + artScale * 0.26f)
                    lineTo(artCx - artScale * 0.05f, artCy + artScale * 0.45f)
                    lineTo(artCx + artScale * 0.08f, artCy + artScale * 0.20f)
                    lineTo(artCx + artScale * 0.01f, artCy + artScale * 0.20f)
                    close()
                }
                canvas.drawPath(bolt, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFD12A") })
            }
            WidgetWeatherStyle.HAZARD -> {
                drawGradientBg(canvas, w, h, Color.parseColor("#E11D48"), Color.parseColor("#FB923C"))
                val pulsePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(46, 255, 255, 255) }
                canvas.drawCircle(artCx, artCy, artScale * 0.72f, pulsePaint)
                canvas.drawCircle(artCx, artCy, artScale * 0.48f, pulsePaint)
                val tri = Path().apply {
                    moveTo(artCx, artCy - artScale * 0.31f)
                    lineTo(artCx - artScale * 0.29f, artCy + artScale * 0.26f)
                    lineTo(artCx + artScale * 0.29f, artCy + artScale * 0.26f)
                    close()
                }
                canvas.drawPath(tri, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFF8E1") })
                val exclPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#E11D48")
                    strokeWidth = (artScale * 0.058f).coerceAtLeast(4f)
                    strokeCap = Paint.Cap.ROUND
                }
                canvas.drawLine(artCx, artCy - artScale * 0.12f, artCx, artCy + artScale * 0.08f, exclPaint)
                canvas.drawCircle(artCx, artCy + artScale * 0.18f, (artScale * 0.036f).coerceAtLeast(3f), exclPaint)
            }
        }
    }

    private fun formatWeatherDateWithTz(s: WidgetSnapshot): String {
        val datePart = s.weatherDateLabel.ifBlank { "Live forecast" }
        return if (s.weatherTimeLabel.isNotBlank() && s.weatherTimezoneShort.isNotBlank()) {
            "$datePart · ${s.weatherTimeLabel} ${s.weatherTimezoneShort}"
        } else if (s.weatherTimezoneShort.isNotBlank()) {
            "$datePart · ${s.weatherTimezoneShort}"
        } else {
            datePart
        }
    }

    private fun drawWeatherBanner(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot) {
        drawWeatherBackdrop(canvas, w, h, s.weatherStyle, artCx = w * 0.89f, artCy = h * 0.50f, artScale = h)
        drawHeroAndMeta(
            canvas = canvas, w = w, h = h,
            topLabel = s.weatherCondition,
            heroValue = s.weatherTempText,
            metaLine1 = formatWeatherDateWithTz(s),
            metaLine2 = "● ${s.weatherLocationLabel}",
            badgeText = if (s.hazardCount > 0) "ALERT" else s.weatherTimezoneShort.ifBlank { "LIVE" }
        )
    }

    private fun drawWeatherCard(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot) {
        val u = min(w, h)
        val padX = u * 0.105f
        val artScale = u * 0.68f
        drawWeatherBackdrop(canvas, w, h, s.weatherStyle, artCx = w * 0.80f, artCy = h * 0.30f, artScale = artScale)

        drawCardHeader(
            canvas, w, u, padX, topY = h * 0.16f,
            title = s.weatherCondition,
            badgeText = if (s.hazardCount > 0) "${s.hazardCount} ALERT" else s.weatherTimezoneShort.ifBlank { "LIVE" },
            maxRightFrac = 0.62f
        )

        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (u * 0.34f).coerceAtMost(w * 0.28f)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        }
        canvas.drawText(s.weatherTempText, padX, h * 0.585f, heroPaint)

        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(242, 255, 255, 255)
            textSize = (u * 0.064f).coerceIn(17f, 28f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val locPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(222, 255, 255, 255)
            textSize = (u * 0.058f).coerceIn(15f, 25f)
        }
        canvas.drawText(ellipsize(formatWeatherDateWithTz(s), datePaint, w - padX * 2f), padX, h * 0.695f, datePaint)
        canvas.drawText(ellipsize("● ${s.weatherLocationLabel}", locPaint, w - padX * 2f), padX, h * 0.775f, locPaint)

        // Frosted bottom info strip
        val stripRect = RectF(padX * 0.78f, h * 0.825f, w - padX * 0.78f, h * 0.94f)
        canvas.drawRoundRect(
            stripRect, stripRect.height() * 0.45f, stripRect.height() * 0.45f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(56, 255, 255, 255) }
        )
        val stripMsg = when {
            s.hazardCount > 0 && s.topHazardTitle.isNotBlank() -> "⚠ ${s.topHazardTitle}"
            s.hazardCount > 0 -> "⚠ ${s.hazardCount} active hazard alerts nearby"
            else -> "Live radar & hourly forecast"
        }
        drawCenteredLabel(canvas, stripRect, stripMsg, (u * 0.052f).coerceIn(14f, 23f), Color.WHITE, bold = s.hazardCount > 0)
    }

    private fun drawSoftCloud(canvas: Canvas, cx: Float, cy: Float, r: Float, topColor: Int, bottomColor: Int) {
        val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx, cy - r, cx, cy + r * 0.8f, topColor, bottomColor, Shader.TileMode.CLAMP)
        }
        val path = Path().apply {
            addCircle(cx - r * 0.72f, cy + r * 0.12f, r * 0.52f, Path.Direction.CW)
            addCircle(cx - r * 0.15f, cy - r * 0.16f, r * 0.70f, Path.Direction.CW)
            addCircle(cx + r * 0.55f, cy + r * 0.05f, r * 0.58f, Path.Direction.CW)
            addRoundRect(
                RectF(cx - r * 1.24f, cy - r * 0.05f, cx + r * 1.12f, cy + r * 0.64f),
                r * 0.34f, r * 0.34f, Path.Direction.CW
            )
        }
        canvas.drawPath(path, cloudPaint)
    }

    // -------------------------------------------------------------------------
    // 2. NAVIGATION & MAP
    // -------------------------------------------------------------------------

    private fun drawNavigationArt(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (r * 0.036f).coerceAtLeast(2.5f)
            color = Color.argb(68, 255, 255, 255)
        }
        canvas.drawCircle(cx, cy, r * 1.15f, ringPaint)
        canvas.drawCircle(cx, cy, r * 0.76f, ringPaint)
        canvas.drawCircle(cx, cy, r * 0.38f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(62, 255, 255, 255) })
        val arrow = Path().apply {
            moveTo(cx, cy - r * 0.44f)
            lineTo(cx + r * 0.32f, cy + r * 0.34f)
            lineTo(cx, cy + r * 0.16f)
            lineTo(cx - r * 0.32f, cy + r * 0.34f)
            close()
        }
        canvas.drawPath(arrow, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
    }

    private fun formatPinSummary(p: WidgetPinnedLocation): String =
        if (p.distanceLabel.isNotBlank()) "⌖ ${p.name} · ${p.distanceLabel}" else "⌖ ${p.name}"

    private fun drawNavigationBanner(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot) {
        drawGradientBg(canvas, w, h, Color.parseColor("#0284C7"), Color.parseColor("#22D3EE"))
        drawNavigationArt(canvas, w * 0.89f, h * 0.50f, h * 0.58f)
        val firstPin = s.pinnedLocations.firstOrNull()
        val line1 = when {
            s.activeRouteName.isNotBlank() -> s.activeRouteName
            firstPin != null -> formatPinSummary(firstPin)
            else -> s.coordsLabel
        }
        val line2 = if (s.pinnedLocations.size >= 2) {
            formatPinSummary(s.pinnedLocations[1])
        } else {
            "${s.pinsCount} pins · ${s.tracksCount} tracks"
        }
        drawHeroAndMeta(
            canvas, w, h,
            topLabel = if (s.trackRecordingActive) "Recording Track" else "Navigation & Map",
            heroValue = if (s.trackRecordingActive) s.trackDistanceLabel else "${s.pinsCount}p",
            metaLine1 = line1,
            metaLine2 = line2,
            badgeText = if (s.trackRecordingActive) "REC" else if (s.gpsActive) "GPS" else "MAP"
        )
    }

    private fun drawNavigationCard(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot) {
        val u = min(w, h)
        val padX = u * 0.105f
        drawGradientBg(canvas, w, h, Color.parseColor("#0284C7"), Color.parseColor("#22D3EE"))
        drawNavigationArt(canvas, w * 0.80f, h * 0.28f, u * 0.30f)

        drawCardHeader(
            canvas, w, u, padX, topY = h * 0.15f,
            title = if (s.trackRecordingActive) "Recording Track" else "Navigation & Map",
            badgeText = if (s.trackRecordingActive) "REC" else if (s.gpsActive) "GPS LIVE" else "MAP",
            maxRightFrac = 0.62f
        )

        val heroText = if (s.trackRecordingActive) s.trackDistanceLabel else "${s.pinsCount}"
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (if (heroText.length <= 4) u * 0.28f else u * 0.22f).coerceAtMost(w * 0.25f)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        }
        canvas.drawText(heroText, padX, h * 0.49f, heroPaint)
        if (!s.trackRecordingActive) {
            val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(225, 255, 255, 255)
                textSize = (u * 0.082f).coerceIn(19f, 32f)
            }
            canvas.drawText("pins", padX + heroPaint.measureText(heroText) + u * 0.025f, h * 0.49f, unitPaint)
        }

        val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (u * 0.056f).coerceIn(15f, 25f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val coordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(224, 255, 255, 255)
            textSize = (u * 0.050f).coerceIn(14f, 22f)
        }
        if (s.pinnedLocations.isNotEmpty()) {
            val visiblePins = s.pinnedLocations.take(2)
            visiblePins.forEachIndexed { idx, pin ->
                val pillTop = h * (0.555f + idx * 0.125f)
                val pillRect = RectF(padX * 0.85f, pillTop, w - padX * 0.85f, pillTop + h * 0.105f)
                canvas.drawRoundRect(
                    pillRect, pillRect.height() * 0.35f, pillRect.height() * 0.35f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(52, 255, 255, 255) }
                )
                val leftText = ellipsize("⌖ ${pin.name}", pinPaint, pillRect.width() * 0.68f)
                val fm = pinPaint.fontMetrics
                val baseline = pillRect.centerY() - (fm.ascent + fm.descent) * 0.5f
                canvas.drawText(leftText, pillRect.left + 14f, baseline, pinPaint)
                if (pin.distanceLabel.isNotBlank()) {
                    val distP = Paint(coordPaint).apply { textAlign = Paint.Align.RIGHT; color = Color.WHITE }
                    canvas.drawText(pin.distanceLabel, pillRect.right - 14f, baseline, distP)
                }
            }
        } else {
            canvas.drawText(
                ellipsize(if (s.activeRouteName.isNotBlank()) s.activeRouteName else "Offline vector map ready", pinPaint, w - padX * 2f),
                padX, h * 0.64f, pinPaint
            )
            canvas.drawText(ellipsize(s.coordsLabel, coordPaint, w - padX * 2f), padX, h * 0.73f, coordPaint)
        }

        // Two clean stat chips along bottom
        val gap = padX * 0.5f
        val chipY1 = h * 0.825f
        val chipY2 = h * 0.94f
        val midX = w * 0.5f
        val c1 = RectF(padX * 0.78f, chipY1, midX - gap * 0.5f, chipY2)
        val c2 = RectF(midX + gap * 0.5f, chipY1, w - padX * 0.78f, chipY2)
        val chipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(58, 255, 255, 255) }
        canvas.drawRoundRect(c1, c1.height() * 0.45f, c1.height() * 0.45f, chipPaint)
        canvas.drawRoundRect(c2, c2.height() * 0.45f, c2.height() * 0.45f, chipPaint)
        drawCenteredLabel(canvas, c1, "${s.pinsCount} Pins", (u * 0.052f).coerceIn(14f, 23f), Color.WHITE, bold = true)
        drawCenteredLabel(canvas, c2, "${s.tracksCount} Tracks", (u * 0.052f).coerceIn(14f, 23f), Color.WHITE, bold = true)
    }

    // -------------------------------------------------------------------------
    // 3. DEVICE STATUS (CPU, RAM & Disk telemetry)
    // -------------------------------------------------------------------------

    private fun drawSmallGauge(canvas: Canvas, cx: Float, cy: Float, r: Float, ratio: Float, label: String) {
        val stroke = (r * 0.21f).coerceAtLeast(6f)
        canvas.drawCircle(
            cx, cy, r,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                color = Color.argb(70, 255, 255, 255)
            }
        )
        canvas.drawArc(
            RectF(cx - r, cy - r, cx + r, cy + r),
            -90f,
            (ratio * 360f).coerceIn(8f, 360f),
            false,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
                color = Color.WHITE
            }
        )
        val pct = (ratio * 100f).roundToInt().coerceIn(0, 100)
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = r * 0.46f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        val fm = tp.fontMetrics
        canvas.drawText("$pct%", cx, cy - (fm.ascent + fm.descent) * 0.42f, tp)

        val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(232, 255, 255, 255)
            textSize = (r * 0.30f).coerceIn(13f, 22f)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        canvas.drawText(label, cx, cy + r + lp.textSize * 1.15f, lp)
    }

    private fun drawStatBarRow(
        canvas: Canvas,
        left: Float,
        right: Float,
        cy: Float,
        barH: Float,
        label: String,
        valueText: String,
        ratio: Float,
        textSize: Float
    ) {
        val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            this.textSize = textSize
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        val vp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(235, 255, 255, 255)
            this.textSize = textSize * 0.90f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(label, left, cy - barH * 0.85f, lp)
        canvas.drawText(valueText, right, cy - barH * 0.85f, vp)
        drawProgressBar(canvas, RectF(left, cy, right, cy + barH), ratio)
    }

    private fun drawDeviceStatsBanner(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot) {
        drawGradientBg(canvas, w, h, Color.parseColor("#5B21B6"), Color.parseColor("#8B5CF6"))
        val padX = h * 0.14f
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = h * 0.118f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        canvas.drawText("Device Status", padX, h * 0.24f, titleP)
        val badgeText = if (s.cpuCores > 0) "${s.cpuCores} CORES" else "SYS"
        drawGlassBadge(canvas, padX + titleP.measureText("Device Status") + 16f, h * 0.20f, badgeText, h * 0.068f)

        val ramText = if (s.ramTotalMb > 0L) "${"%.1f".format(s.ramUsedMb / 1024f)}/${"%.1f".format(s.ramTotalMb / 1024f)}G" else "—"
        val diskText = if (s.diskTotalGb > 0f) "${"%.0f".format(s.diskUsedGb)}/${"%.0f".format(s.diskTotalGb)}G" else "—"
        val metaP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(228, 255, 255, 255)
            textSize = h * 0.088f
        }
        canvas.drawText("RAM $ramText · Disk $diskText", padX, h * 0.43f, metaP)
        if (s.cpuDetail.isNotBlank()) {
            canvas.drawText(ellipsize(s.cpuDetail, metaP, w * 0.42f), padX, h * 0.62f, metaP)
        }
        drawProgressBar(canvas, RectF(padX, h * 0.77f, w * 0.44f, h * 0.84f), s.ramRatio)

        // Right 3 live rings: CPU, RAM, DISK
        val r = (h * 0.24f).coerceAtMost(w * 0.068f)
        val cy = h * 0.43f
        val g1 = w * 0.56f
        val g2 = w * 0.73f
        val g3 = w * 0.90f
        drawSmallGauge(canvas, g1, cy, r, s.cpuRatio, "CPU")
        drawSmallGauge(canvas, g2, cy, r, s.ramRatio, "RAM")
        drawSmallGauge(canvas, g3, cy, r, s.diskRatio, "DISK")
    }

    private fun drawDeviceStatsCard(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot) {
        val u = min(w, h)
        val padX = u * 0.105f
        drawGradientBg(canvas, w, h, Color.parseColor("#5B21B6"), Color.parseColor("#8B5CF6"))
        drawCardHeader(
            canvas, w, u, padX, topY = h * 0.16f,
            title = "Device Status",
            badgeText = if (s.cpuCores > 0) "${s.cpuCores} CORES" else "LIVE",
            maxRightFrac = 0.66f
        )

        val ramPct = (s.ramRatio * 100f).roundToInt()
        val ramStr = if (s.ramTotalMb > 0L) "$ramPct% · ${"%.1f".format(s.ramUsedMb / 1024f)}/${"%.1f".format(s.ramTotalMb / 1024f)} GB" else "$ramPct%"
        val diskPct = (s.diskRatio * 100f).roundToInt()
        val diskStr = if (s.diskTotalGb > 0f) "$diskPct% · ${"%.0f".format(s.diskUsedGb)}/${"%.0f".format(s.diskTotalGb)} GB" else "$diskPct%"
        val cpuStr = if (s.cpuDetail.isNotBlank()) "${s.cpuPercent}% · ${s.cpuDetail}" else "${s.cpuPercent}%"

        val ts = (u * 0.058f).coerceIn(15f, 26f)
        val barH = (h * 0.044f).coerceIn(10f, 22f)
        drawStatBarRow(canvas, padX, w - padX, h * 0.40f, barH, "CPU", cpuStr, s.cpuRatio, ts)
        drawStatBarRow(canvas, padX, w - padX, h * 0.60f, barH, "RAM", ramStr, s.ramRatio, ts)
        drawStatBarRow(canvas, padX, w - padX, h * 0.80f, barH, "DISK", diskStr, s.diskRatio, ts)
    }

    // -------------------------------------------------------------------------
    // 4. LAN SERVER & QR (with unmistakable direct START / STOP button!)
    // -------------------------------------------------------------------------

    private fun drawServerQrBanner(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot) {
        val start = if (s.serverRunning) Color.parseColor("#0369A1") else Color.parseColor("#1E3A8A")
        val end = if (s.serverRunning) Color.parseColor("#06B6D4") else Color.parseColor("#475569")
        drawGradientBg(canvas, w, h, start, end)

        // Subtle Wi-Fi wave arcs behind the QR card
        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = h * 0.02f
            color = Color.argb(46, 255, 255, 255)
        }
        canvas.drawCircle(w * 0.86f, h * 0.50f, h * 0.65f, arcPaint)
        canvas.drawCircle(w * 0.86f, h * 0.50f, h * 0.90f, arcPaint)

        // Crisp QR card on right (`x: 72..98%` matches `widget_btn_open_qr`)
        val qrCardSize = h * 0.80f
        val qrLeft = w - qrCardSize - h * 0.12f
        val qrTop = (h - qrCardSize) * 0.5f
        canvas.drawRoundRect(
            RectF(qrLeft, qrTop, qrLeft + qrCardSize, qrTop + qrCardSize),
            h * 0.09f, h * 0.09f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        )
        WidgetBitmapArtist.encodeQrBitmap(s.serverUrl, qrCardSize.toInt())?.let { qrBmp ->
            val inset = qrCardSize * 0.07f
            canvas.drawBitmap(
                qrBmp,
                null,
                RectF(qrLeft + inset, qrTop + inset, qrLeft + qrCardSize - inset, qrTop + qrCardSize - inset),
                Paint(Paint.FILTER_BITMAP_FLAG)
            )
            qrBmp.recycle()
        }

        // Left `0..34%` tap zone (`widget_btn_toggle_server`): explicit START / STOP pill button!
        val padX = h * 0.15f
        val statusDotColor = if (s.serverRunning) Color.parseColor("#4ADE80") else Color.parseColor("#CBD5E1")
        canvas.drawCircle(padX + h * 0.045f, h * 0.24f, h * 0.042f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = statusDotColor })
        val topPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = h * 0.105f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        canvas.drawText(if (s.serverRunning) "LIVE" else "OFFLINE", padX + h * 0.115f, h * 0.278f, topPaint)

        val btnRect = RectF(padX, h * 0.39f, w * 0.315f, h * 0.83f)
        val btnBg = if (s.serverRunning) Color.argb(66, 15, 23, 42) else Color.WHITE
        val btnFg = if (s.serverRunning) Color.WHITE else Color.parseColor("#1E3A8A")
        canvas.drawRoundRect(btnRect, btnRect.height() * 0.32f, btnRect.height() * 0.32f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = btnBg })
        if (s.serverRunning) {
            canvas.drawRoundRect(
                btnRect, btnRect.height() * 0.32f, btnRect.height() * 0.32f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2.5f
                    color = Color.argb(145, 255, 255, 255)
                }
            )
        }
        drawCenteredLabel(
            canvas, btnRect,
            text = if (s.serverRunning) "■ STOP" else "▶ START",
            textSize = (h * 0.125f).coerceAtMost(w * 0.042f),
            color = btnFg,
            bold = true
        )

        // Middle `34..72%` tap zone (`widget_btn_open_hub`): URL & status info
        val metaX = w * 0.355f
        val availMeta = (qrLeft - metaX - h * 0.08f).coerceAtLeast(h * 0.4f)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(245, 255, 255, 255)
            textSize = h * 0.12f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        val m1Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = h * 0.105f
        }
        val m2Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 255, 255, 255)
            textSize = h * 0.088f
        }
        canvas.drawText(ellipsize(s.serverName, titlePaint, availMeta), metaX, h * 0.33f, titlePaint)
        canvas.drawText(ellipsize(s.serverUrl.removePrefix("http://"), m1Paint, availMeta), metaX, h * 0.56f, m1Paint)
        val hint = when {
            s.serverRunning && s.hotspotActive -> "Hotspot always on · Scan QR"
            s.serverRunning && s.hotspotAlwaysOn -> "Wi-Fi lock active · Scan QR"
            s.serverRunning && s.serverLocked -> "Locked · Scan QR to join"
            s.serverRunning -> "Sharing offline on Wi-Fi"
            else -> "Tap START to host without app"
        }
        canvas.drawText(ellipsize(hint, m2Paint, availMeta), metaX, h * 0.74f, m2Paint)
    }

    private fun drawServerQrCard(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot) {
        val start = if (s.serverRunning) Color.parseColor("#0369A1") else Color.parseColor("#1E3A8A")
        val end = if (s.serverRunning) Color.parseColor("#0EA5E9") else Color.parseColor("#475569")
        drawGradientBg(canvas, w, h, start, end)

        val u = min(w, h)
        val padX = u * 0.085f
        val leftZoneRight = w * 0.57f

        // Subtle Wi-Fi arcs behind right QR column
        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (u * 0.012f).coerceAtLeast(2.5f)
            color = Color.argb(40, 255, 255, 255)
        }
        canvas.drawCircle(w * 0.80f, h * 0.46f, u * 0.42f, arcPaint)
        canvas.drawCircle(w * 0.80f, h * 0.46f, u * 0.62f, arcPaint)

        // Left-top zone (`x: 0..58%, y: 0..64%` -> `widget_btn_open_hub`)
        drawCardHeader(
            canvas, w, u, padX, topY = h * 0.16f,
            title = "LAN Server",
            badgeText = when {
                s.serverRunning && s.hotspotActive -> "HOTSPOT ON"
                s.serverLocked && s.serverRunning -> "LOCKED · ON"
                s.serverRunning && s.hotspotAlwaysOn -> "● ALWAYS ON"
                s.serverRunning -> "● LIVE"
                s.serverLocked -> "LOCKED · OFF"
                else -> "OFFLINE"
            },
            maxRightFrac = 0.55f
        )

        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (u * 0.25f).coerceAtMost(w * 0.20f)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        }
        canvas.drawText(if (s.serverRunning) "ON" else "OFF", padX, h * 0.50f, heroPaint)

        val urlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (u * 0.056f).coerceIn(15f, 26f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        canvas.drawText(
            ellipsize(s.serverUrl.removePrefix("http://"), urlPaint, leftZoneRight - padX * 1.4f),
            padX, h * 0.595f, urlPaint
        )

        // Left-bottom zone (`x: 0..58%, y: 64..100%` -> `widget_btn_toggle_server`)
        val btnRect = RectF(padX, h * 0.665f, leftZoneRight - padX * 0.45f, h * 0.915f)
        val btnBg = if (s.serverRunning) Color.argb(72, 15, 23, 42) else Color.WHITE
        val btnFg = if (s.serverRunning) Color.WHITE else Color.parseColor("#1E3A8A")
        canvas.drawRoundRect(
            btnRect, btnRect.height() * 0.36f, btnRect.height() * 0.36f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = btnBg }
        )
        if (s.serverRunning) {
            canvas.drawRoundRect(
                btnRect, btnRect.height() * 0.36f, btnRect.height() * 0.36f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                    color = Color.argb(155, 255, 255, 255)
                }
            )
        }
        drawCenteredLabel(
            canvas, btnRect,
            text = if (s.serverRunning) "■  STOP SERVER" else "▶  START SERVER",
            textSize = (u * 0.064f).coerceIn(16f, 28f),
            color = btnFg,
            bold = true
        )

        // Right column (`x: 58..100%` -> `widget_btn_open_qr`): Big scannable QR card!
        val rightAvailW = w * 0.42f - padX * 1.2f
        val rightAvailH = h * 0.72f
        val qrSize = min(rightAvailW, rightAvailH).coerceAtLeast(100f)
        val qrLeft = w * 0.58f + (w * 0.42f - padX * 0.6f - qrSize) * 0.5f
        val qrTop = (h * 0.80f - qrSize) * 0.5f + h * 0.04f
        canvas.drawRoundRect(
            RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize),
            qrSize * 0.10f, qrSize * 0.10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        )
        encodeQrBitmap(s.serverUrl, qrSize.toInt())?.let { qrBmp ->
            val inset = qrSize * 0.07f
            canvas.drawBitmap(
                qrBmp,
                null,
                RectF(qrLeft + inset, qrTop + inset, qrLeft + qrSize - inset, qrTop + qrSize - inset),
                Paint(Paint.FILTER_BITMAP_FLAG)
            )
            qrBmp.recycle()
        }

        val qrLabelRect = RectF(qrLeft - 8f, qrTop + qrSize + h * 0.02f, qrLeft + qrSize + 8f, h * 0.94f)
        drawCenteredLabel(
            canvas, qrLabelRect,
            text = if (s.serverRunning) "Scan QR to join" else "Tap QR to enlarge",
            textSize = (u * 0.048f).coerceIn(13f, 21f),
            color = Color.argb(232, 255, 255, 255),
            bold = true
        )
    }

    // -------------------------------------------------------------------------
    // 5. FIELD TOOLS & SOS
    // -------------------------------------------------------------------------

    private fun drawCompassRose(canvas: Canvas, cx: Float, cy: Float, r: Float, headingDeg: Int) {
        canvas.drawCircle(cx, cy, r * 1.42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(46, 255, 255, 255) })
        canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (r * 0.065f).coerceAtLeast(3f)
            color = Color.argb(200, 255, 255, 255)
        })
        canvas.save()
        canvas.rotate(-headingDeg.toFloat(), cx, cy)
        val north = Path().apply {
            moveTo(cx, cy - r * 0.78f)
            lineTo(cx + r * 0.21f, cy)
            lineTo(cx - r * 0.21f, cy)
            close()
        }
        val south = Path().apply {
            moveTo(cx, cy + r * 0.78f)
            lineTo(cx + r * 0.21f, cy)
            lineTo(cx - r * 0.21f, cy)
            close()
        }
        canvas.drawPath(north, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawPath(south, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(145, 255, 255, 255) })
        canvas.restore()
    }

    private fun drawToolsPillRow(canvas: Canvas, w: Float, top: Float, bottom: Float, textSize: Float, toolIds: List<String>) {
        val ids = WidgetSnapshotStore.normalizeToolIds(toolIds)
        val colW = w / ids.size
        val hGap = (colW * 0.09f).coerceIn(6f, 18f)
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(66, 255, 255, 255) }
        val alertPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(230, 255, 255, 255) }
        ids.forEachIndexed { idx, id ->
            val rect = RectF(idx * colW + hGap, top, (idx + 1) * colW - hGap, bottom)
            val isAlert = WidgetSnapshotStore.isEmergencyTool(id)
            val label = WidgetSnapshotStore.resolveToolShortLabel(id)
            canvas.drawRoundRect(rect, rect.height() * 0.42f, rect.height() * 0.42f, if (isAlert) alertPaint else pillPaint)
            drawCenteredLabel(
                canvas, rect, label, textSize,
                color = if (isAlert) Color.parseColor("#C2410C") else Color.WHITE,
                bold = true
            )
        }
    }

    private fun drawToolsBanner(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot) {
        drawGradientBg(canvas, w, h, Color.parseColor("#EA580C"), Color.parseColor("#FB923C"))
        drawCompassRose(canvas, w * 0.89f, h * 0.40f, h * 0.30f, s.headingDeg)
        drawHeroAndMeta(
            canvas, w, h,
            topLabel = "Field Tools & SOS",
            heroValue = "${s.headingDeg}°",
            metaLine1 = "Heading ${s.headingCardinal} · Quick Tools",
            metaLine2 = "Tap any slot below",
            badgeText = "SOS",
            heroBottomFrac = 0.66f
        )
        drawToolsPillRow(canvas, w, top = h * 0.72f, bottom = h * 0.93f, textSize = (h * 0.088f).coerceIn(14f, 24f), toolIds = s.selectedToolIds)
    }

    private fun drawToolsCard(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot) {
        val u = min(w, h)
        val padX = u * 0.105f
        drawGradientBg(canvas, w, h, Color.parseColor("#EA580C"), Color.parseColor("#FB923C"))
        drawCompassRose(canvas, w * 0.80f, h * 0.31f, u * 0.21f, s.headingDeg)

        drawCardHeader(
            canvas, w, u, padX, topY = h * 0.16f,
            title = "Field Tools & SOS",
            badgeText = "SOS READY",
            maxRightFrac = 0.60f
        )

        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (u * 0.32f).coerceAtMost(w * 0.26f)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        }
        canvas.drawText("${s.headingDeg}°", padX, h * 0.56f, heroPaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (u * 0.068f).coerceIn(18f, 30f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(226, 255, 255, 255)
            textSize = (u * 0.056f).coerceIn(15f, 24f)
        }
        canvas.drawText(ellipsize("Heading ${s.headingCardinal} · Custom shortcuts", subPaint, w - padX * 2f), padX, h * 0.65f, subPaint)
        canvas.drawText(ellipsize("Tap a quick tool below", hintPaint, w - padX * 2f), padX, h * 0.72f, hintPaint)

        drawToolsPillRow(canvas, w, top = h * 0.77f, bottom = h * 0.93f, textSize = (u * 0.052f).coerceIn(14f, 24f), toolIds = s.selectedToolIds)
    }

    // -------------------------------------------------------------------------
    // 6. LIBRARY & DOWNLOADS
    // -------------------------------------------------------------------------

    private fun drawStackedBooks(canvas: Canvas, bx: Float, top: Float, size: Float) {
        val bw = size * 0.68f
        val bh = size * 0.86f
        val r = size * 0.09f
        canvas.drawRoundRect(RectF(bx, top + size * 0.14f, bx + bw, top + size * 0.14f + bh), r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(95, 255, 255, 255) })
        canvas.drawRoundRect(RectF(bx + size * 0.16f, top + size * 0.07f, bx + size * 0.16f + bw, top + size * 0.07f + bh), r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(175, 255, 255, 255) })
        val fLeft = bx + size * 0.32f
        canvas.drawRoundRect(RectF(fLeft, top, fLeft + bw, top + bh), r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#10B981")
            strokeWidth = (size * 0.036f).coerceAtLeast(3f)
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(fLeft + bw * 0.18f, top + bh * 0.28f, fLeft + bw * 0.80f, top + bh * 0.28f, linePaint)
        canvas.drawLine(fLeft + bw * 0.18f, top + bh * 0.45f, fLeft + bw * 0.68f, top + bh * 0.45f, linePaint)
    }

    private fun drawLibraryBanner(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot) {
        drawGradientBg(canvas, w, h, Color.parseColor("#059669"), Color.parseColor("#34D399"))
        drawStackedBooks(canvas, w * 0.77f, h * 0.12f, h * 0.76f)
        val isDownloading = s.activeDownloadProgress > 0f && s.activeDownloadProgress < 1f && s.activeDownloadLabel.isNotBlank()
        val pct = (s.activeDownloadProgress * 100f).roundToInt()
        drawHeroAndMeta(
            canvas, w, h,
            topLabel = if (isDownloading) "Downloading Pack" else "Offline Library",
            heroValue = if (isDownloading) "$pct%" else "${s.docsCount}",
            metaLine1 = if (isDownloading) s.activeDownloadLabel else "${s.docsCount} guides & books",
            metaLine2 = "${s.packsCount} offline packs installed",
            badgeText = if (isDownloading) "DL" else "ZIM"
        )
        if (isDownloading) {
            drawProgressBar(canvas, RectF(h * 0.22f, h * 0.875f, w * 0.70f, h * 0.915f), s.activeDownloadProgress)
        }
    }

    private fun drawLibraryCard(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot) {
        val u = min(w, h)
        val padX = u * 0.105f
        drawGradientBg(canvas, w, h, Color.parseColor("#059669"), Color.parseColor("#34D399"))
        drawStackedBooks(canvas, w * 0.64f, h * 0.12f, u * 0.42f)

        val isDownloading = s.activeDownloadProgress > 0f && s.activeDownloadProgress < 1f && s.activeDownloadLabel.isNotBlank()
        val pct = (s.activeDownloadProgress * 100f).roundToInt()
        drawCardHeader(
            canvas, w, u, padX, topY = h * 0.16f,
            title = if (isDownloading) "Downloading Pack" else "Offline Library",
            badgeText = if (isDownloading) "DL $pct%" else "ZIM READY",
            maxRightFrac = 0.60f
        )

        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (u * 0.34f).coerceAtMost(w * 0.28f)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        }
        val heroText = if (isDownloading) "$pct%" else "${s.docsCount}"
        canvas.drawText(heroText, padX, h * 0.56f, heroPaint)
        if (!isDownloading) {
            val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(228, 255, 255, 255)
                textSize = (u * 0.088f).coerceIn(20f, 34f)
            }
            canvas.drawText("docs", padX + heroPaint.measureText(heroText) + u * 0.03f, h * 0.56f, unitPaint)
        }

        val m1Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (u * 0.068f).coerceIn(18f, 30f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val m2Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(226, 255, 255, 255)
            textSize = (u * 0.056f).coerceIn(15f, 24f)
        }
        canvas.drawText(
            ellipsize(if (isDownloading) s.activeDownloadLabel else "${s.docsCount} guides & books offline", m1Paint, w - padX * 2f),
            padX, h * 0.695f, m1Paint
        )
        canvas.drawText(ellipsize("${s.packsCount} offline packs installed", m2Paint, w - padX * 2f), padX, h * 0.775f, m2Paint)

        if (isDownloading) {
            drawProgressBar(canvas, RectF(padX, h * 0.855f, w - padX, h * 0.905f), s.activeDownloadProgress)
        } else {
            val stripRect = RectF(padX * 0.78f, h * 0.825f, w - padX * 0.78f, h * 0.94f)
            canvas.drawRoundRect(
                stripRect, stripRect.height() * 0.45f, stripRect.height() * 0.45f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(58, 255, 255, 255) }
            )
            drawCenteredLabel(canvas, stripRect, "${s.packsCount} Packs · Pin up to 3 covers", (u * 0.048f).coerceIn(13f, 22f), Color.WHITE, bold = true)
        }
    }

    private fun drawCarouselDots(canvas: Canvas, cx: Float, cy: Float, total: Int, active: Int, dotH: Float) {
        if (total <= 1) return
        val gap = dotH * 1.15f
        val activeW = dotH * 2.8f
        val totalW = activeW + (total - 1) * dotH + (total - 1) * gap
        var x = cx - totalW * 0.5f
        for (i in 0 until total) {
            val wSeg = if (i == active) activeW else dotH
            val rect = RectF(x, cy - dotH * 0.5f, x + wSeg, cy + dotH * 0.5f)
            canvas.drawRoundRect(
                rect, dotH * 0.5f, dotH * 0.5f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (i == active) Color.WHITE else Color.argb(120, 255, 255, 255)
                }
            )
            x += wSeg + gap
        }
    }

    private fun drawRoundedCover(canvas: Canvas, rect: RectF, cover: Bitmap, radius: Float) {
        canvas.save()
        val p = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.clipPath(p)
        canvas.drawBitmap(cover, null, rect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        canvas.restore()
        canvas.drawRoundRect(rect, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = Color.argb(135, 255, 255, 255)
        })
    }

    private fun drawLibraryCarouselBanner(
        canvas: Canvas,
        w: Float,
        h: Float,
        s: WidgetSnapshot,
        item: WidgetLibraryItem,
        cover: Bitmap
    ) {
        drawGradientBg(canvas, w, h, Color.parseColor("#047857"), Color.parseColor("#10B981"))
        val count = s.pinnedLibraryItems.size
        val activeIdx = s.libraryCarouselIndex.coerceIn(0, (count - 1).coerceAtLeast(0))

        // Prev / Next arrow pills on outer edges (matching 2:6:2 tap zones)
        val arrowR = (h * 0.14f).coerceIn(22f, 38f)
        val prevCx = w * 0.085f
        val nextCx = w * 0.915f
        val midY = h * 0.50f
        if (count > 1) {
            val circleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(66, 255, 255, 255) }
            canvas.drawCircle(prevCx, midY, arrowR, circleP)
            canvas.drawCircle(nextCx, midY, arrowR, circleP)
            val ap = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = arrowR * 1.15f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            }
            val fm = ap.fontMetrics
            val by = midY - (fm.ascent + fm.descent) * 0.5f
            canvas.drawText("‹", prevCx, by, ap)
            canvas.drawText("›", nextCx, by, ap)
        }

        // Cover art thumbnail
        val coverH = h * 0.78f
        val coverW = coverH * 0.74f
        val coverLeft = if (count > 1) w * 0.165f else h * 0.14f
        val coverTop = (h - coverH) * 0.5f
        drawRoundedCover(canvas, RectF(coverLeft, coverTop, coverLeft + coverW, coverTop + coverH), cover, h * 0.07f)

        // Text column beside cover
        val textLeft = coverLeft + coverW + h * 0.13f
        val textRight = if (count > 1) w * 0.835f else w - h * 0.14f
        val maxTextW = (textRight - textLeft).coerceAtLeast(80f)

        drawGlassBadge(canvas, textLeft, h * 0.21f, item.badge.ifBlank { "OFFLINE" }, h * 0.072f)
        val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(228, 255, 255, 255)
            textSize = h * 0.088f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("${activeIdx + 1}/$count", textRight, h * 0.24f, countPaint)

        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (h * 0.14f).coerceIn(22f, 40f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(228, 255, 255, 255)
            textSize = (h * 0.095f).coerceIn(15f, 26f)
        }
        canvas.drawText(ellipsize(item.title, titleP, maxTextW), textLeft, h * 0.50f, titleP)
        val isDownloading = s.activeDownloadProgress > 0f && s.activeDownloadProgress < 1f && s.activeDownloadLabel.isNotBlank()
        val subText = if (isDownloading) "DL ${(s.activeDownloadProgress * 100f).roundToInt()}% · ${s.activeDownloadLabel}" else item.subtitle
        canvas.drawText(ellipsize(subText, subP, maxTextW), textLeft, h * 0.67f, subP)

        if (isDownloading) {
            drawProgressBar(canvas, RectF(textLeft, h * 0.78f, textRight, h * 0.84f), s.activeDownloadProgress)
        } else {
            drawCarouselDots(canvas, (textLeft + textRight) * 0.5f, h * 0.84f, count, activeIdx, (h * 0.045f).coerceIn(8f, 14f))
        }
    }

    private fun drawLibraryCarouselCard(
        canvas: Canvas,
        w: Float,
        h: Float,
        s: WidgetSnapshot,
        item: WidgetLibraryItem,
        cover: Bitmap
    ) {
        val u = min(w, h)
        val padX = u * 0.085f
        val count = s.pinnedLibraryItems.size
        val activeIdx = s.libraryCarouselIndex.coerceIn(0, (count - 1).coerceAtLeast(0))
        drawGradientBg(canvas, w, h, Color.parseColor("#047857"), Color.parseColor("#10B981"))

        drawCardHeader(
            canvas, w, u, padX, topY = h * 0.14f,
            title = "Library Carousel",
            badgeText = "${activeIdx + 1}/$count",
            maxRightFrac = 0.72f
        )

        val coverH = h * 0.46f
        val coverW = coverH * 0.74f
        val coverCx = w * 0.5f
        val coverTop = h * 0.22f
        drawRoundedCover(canvas, RectF(coverCx - coverW * 0.5f, coverTop, coverCx + coverW * 0.5f, coverTop + coverH), cover, u * 0.05f)

        if (count > 1) {
            val arrowR = (u * 0.085f).coerceIn(22f, 40f)
            val midY = coverTop + coverH * 0.5f
            val circleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(66, 255, 255, 255) }
            canvas.drawCircle(w * 0.11f, midY, arrowR, circleP)
            canvas.drawCircle(w * 0.89f, midY, arrowR, circleP)
            val ap = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = arrowR * 1.15f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            }
            val fm = ap.fontMetrics
            val by = midY - (fm.ascent + fm.descent) * 0.5f
            canvas.drawText("‹", w * 0.11f, by, ap)
            canvas.drawText("›", w * 0.89f, by, ap)
        }

        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (u * 0.072f).coerceIn(18f, 32f)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(228, 255, 255, 255)
            textSize = (u * 0.054f).coerceIn(14f, 24f)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(ellipsize(item.title, titleP, w - padX * 2f), w * 0.5f, h * 0.77f, titleP)
        canvas.drawText(ellipsize("${item.badge} · ${item.subtitle}", subP, w - padX * 2f), w * 0.5f, h * 0.845f, subP)

        val isDownloading = s.activeDownloadProgress > 0f && s.activeDownloadProgress < 1f && s.activeDownloadLabel.isNotBlank()
        if (isDownloading) {
            drawProgressBar(canvas, RectF(padX, h * 0.89f, w - padX, h * 0.94f), s.activeDownloadProgress)
        } else {
            drawCarouselDots(canvas, w * 0.5f, h * 0.92f, count, activeIdx, (u * 0.028f).coerceIn(8f, 14f))
        }
    }

    @Suppress("unused")
    private fun polarPoint(cx: Float, cy: Float, r: Float, deg: Double): Pair<Float, Float> {
        val rad = Math.toRadians(deg)
        return (cx + r * cos(rad)).toFloat() to (cy + r * sin(rad)).toFloat()
    }
}
