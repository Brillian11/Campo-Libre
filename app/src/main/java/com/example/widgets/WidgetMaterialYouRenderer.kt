package com.example.widgets

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import androidx.core.content.ContextCompat
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Dynamic Material You color tokens matching Android 17 Expressive default
 * home-screen widgets. Reads live wallpaper colors on Android 12+ (API 31+)
 * and respects system light/dark mode automatically.
 */
data class MaterialYouPalette(
    val isDark: Boolean,
    val surface: Int,
    val surfaceHigh: Int,
    val surfaceHighest: Int,
    val onSurface: Int,
    val onSurfaceVariant: Int,
    val outlineVariant: Int,
    val primary: Int,
    val onPrimary: Int,
    val primaryContainer: Int,
    val onPrimaryContainer: Int,
    val secondary: Int,
    val secondaryContainer: Int,
    val onSecondaryContainer: Int,
    val tertiaryContainer: Int,
    val onTertiaryContainer: Int,
    val errorContainer: Int,
    val onErrorContainer: Int,
    val activeDot: Int
) {
    companion object {
        fun fallback(isDark: Boolean): MaterialYouPalette = if (isDark) {
            MaterialYouPalette(
                isDark = true,
                surface = Color.parseColor("#1D211E"),
                surfaceHigh = Color.parseColor("#252B26"),
                surfaceHighest = Color.parseColor("#353E36"),
                onSurface = Color.parseColor("#E3E8E2"),
                onSurfaceVariant = Color.parseColor("#B8C2B7"),
                outlineVariant = Color.parseColor("#404941"),
                primary = Color.parseColor("#A5D3AE"),
                onPrimary = Color.parseColor("#0E381B"),
                primaryContainer = Color.parseColor("#284F30"),
                onPrimaryContainer = Color.parseColor("#C1EFC9"),
                secondary = Color.parseColor("#B7CCB8"),
                secondaryContainer = Color.parseColor("#384B3B"),
                onSecondaryContainer = Color.parseColor("#D3E8D3"),
                tertiaryContainer = Color.parseColor("#1E4C56"),
                onTertiaryContainer = Color.parseColor("#BCEBF6"),
                errorContainer = Color.parseColor("#8C1D18"),
                onErrorContainer = Color.parseColor("#F9DEDC"),
                activeDot = Color.parseColor("#7DD87D")
            )
        } else {
            MaterialYouPalette(
                isDark = false,
                surface = Color.parseColor("#EEF3EE"),
                surfaceHigh = Color.parseColor("#E4ECE4"),
                surfaceHighest = Color.parseColor("#D1DBD1"),
                onSurface = Color.parseColor("#181D18"),
                onSurfaceVariant = Color.parseColor("#465047"),
                outlineVariant = Color.parseColor("#C2CEC2"),
                primary = Color.parseColor("#2F6A3D"),
                onPrimary = Color.parseColor("#FFFFFF"),
                primaryContainer = Color.parseColor("#CBEED0"),
                onPrimaryContainer = Color.parseColor("#0C2B13"),
                secondary = Color.parseColor("#4F6452"),
                secondaryContainer = Color.parseColor("#D5E7D7"),
                onSecondaryContainer = Color.parseColor("#122316"),
                tertiaryContainer = Color.parseColor("#CBEAF1"),
                onTertiaryContainer = Color.parseColor("#082730"),
                errorContainer = Color.parseColor("#F9DEDC"),
                onErrorContainer = Color.parseColor("#410E0B"),
                activeDot = Color.parseColor("#1E8E3E")
            )
        }

        fun resolve(context: Context): MaterialYouPalette {
            val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return fallback(isDark)
            return runCatching {
                fun sys(resId: Int): Int = ContextCompat.getColor(context, resId)
                if (isDark) {
                    MaterialYouPalette(
                        isDark = true,
                        surface = sys(android.R.color.system_neutral1_900),
                        surfaceHigh = sys(android.R.color.system_neutral1_800),
                        surfaceHighest = sys(android.R.color.system_neutral2_700),
                        onSurface = sys(android.R.color.system_neutral1_50),
                        onSurfaceVariant = sys(android.R.color.system_neutral2_200),
                        outlineVariant = sys(android.R.color.system_neutral2_600),
                        primary = sys(android.R.color.system_accent1_200),
                        onPrimary = sys(android.R.color.system_accent1_900),
                        primaryContainer = sys(android.R.color.system_accent1_700),
                        onPrimaryContainer = sys(android.R.color.system_accent1_100),
                        secondary = sys(android.R.color.system_accent2_200),
                        secondaryContainer = sys(android.R.color.system_accent2_700),
                        onSecondaryContainer = sys(android.R.color.system_accent2_100),
                        tertiaryContainer = sys(android.R.color.system_accent3_700),
                        onTertiaryContainer = sys(android.R.color.system_accent3_100),
                        errorContainer = Color.parseColor("#8C1D18"),
                        onErrorContainer = Color.parseColor("#F9DEDC"),
                        activeDot = Color.parseColor("#81C995")
                    )
                } else {
                    MaterialYouPalette(
                        isDark = false,
                        surface = sys(android.R.color.system_neutral1_50),
                        surfaceHigh = sys(android.R.color.system_neutral1_100),
                        surfaceHighest = sys(android.R.color.system_neutral2_200),
                        onSurface = sys(android.R.color.system_neutral1_900),
                        onSurfaceVariant = sys(android.R.color.system_neutral2_700),
                        outlineVariant = sys(android.R.color.system_neutral2_300),
                        primary = sys(android.R.color.system_accent1_600),
                        onPrimary = Color.WHITE,
                        primaryContainer = sys(android.R.color.system_accent1_100),
                        onPrimaryContainer = sys(android.R.color.system_accent1_900),
                        secondary = sys(android.R.color.system_accent2_600),
                        secondaryContainer = sys(android.R.color.system_accent2_100),
                        onSecondaryContainer = sys(android.R.color.system_accent2_900),
                        tertiaryContainer = sys(android.R.color.system_accent3_100),
                        onTertiaryContainer = sys(android.R.color.system_accent3_900),
                        errorContainer = Color.parseColor("#F9DEDC"),
                        onErrorContainer = Color.parseColor("#410E0B"),
                        activeDot = Color.parseColor("#1E8E3E")
                    )
                }
            }.getOrElse { fallback(isDark) }
        }
    }
}

/**
 * Android 17 Material You Expressive widget renderer: soft tonal surface
 * containers, scalloped expressive medallions, dynamic wallpaper accents,
 * and Pixel-style quick-toggle pills across both 4x1 banners and 3x2/4x2/2x2 cards.
 */
object WidgetMaterialYouRenderer {

    fun draw(
        canvas: Canvas,
        type: WidgetType,
        snapshot: WidgetSnapshot,
        w: Float,
        h: Float,
        palette: MaterialYouPalette,
        isTall: Boolean,
        libraryCoverBitmap: Bitmap? = null
    ) {
        // Solid tonal A17 surface container background
        canvas.drawColor(palette.surfaceHigh)

        when (type) {
            WidgetType.WEATHER_ALERTS ->
                if (isTall) drawWeatherCard(canvas, w, h, snapshot, palette)
                else drawWeatherBanner(canvas, w, h, snapshot, palette)
            WidgetType.NAVIGATION_MAP ->
                if (isTall) drawNavigationCard(canvas, w, h, snapshot, palette)
                else drawNavigationBanner(canvas, w, h, snapshot, palette)
            WidgetType.AI_RAM_STATUS ->
                if (isTall) drawDeviceStatsCard(canvas, w, h, snapshot, palette)
                else drawDeviceStatsBanner(canvas, w, h, snapshot, palette)
            WidgetType.LAN_SERVER_QR ->
                if (isTall) drawServerQrCard(canvas, w, h, snapshot, palette)
                else drawServerQrBanner(canvas, w, h, snapshot, palette)
            WidgetType.FIELD_TOOLS_SOS ->
                if (isTall) drawToolsCard(canvas, w, h, snapshot, palette)
                else drawToolsBanner(canvas, w, h, snapshot, palette)
            WidgetType.LIBRARY_DOWNLOADS -> {
                val activeItem = if (snapshot.pinnedLibraryItems.isNotEmpty()) {
                    snapshot.pinnedLibraryItems[snapshot.libraryCarouselIndex.coerceIn(0, snapshot.pinnedLibraryItems.lastIndex)]
                } else null
                if (activeItem != null && libraryCoverBitmap != null) {
                    if (isTall) drawLibraryCarouselCard(canvas, w, h, snapshot, activeItem, libraryCoverBitmap, palette)
                    else drawLibraryCarouselBanner(canvas, w, h, snapshot, activeItem, libraryCoverBitmap, palette)
                } else {
                    if (isTall) drawLibraryCard(canvas, w, h, snapshot, palette)
                    else drawLibraryBanner(canvas, w, h, snapshot, palette)
                }
            }
        }
    }

    private fun ellipsize(text: String, paint: Paint, maxW: Float): String {
        if (maxW <= 12f) return ""
        if (paint.measureText(text) <= maxW) return text
        var t = text
        while (t.length > 2 && paint.measureText("$t…") > maxW) t = t.dropLast(1)
        return "$t…"
    }

    /** Expressive Android 17 scalloped cookie/flower medallion */
    private fun drawScallopedMedallion(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        outerR: Float,
        color: Int,
        lobes: Int = 8,
        amplitude: Float = 0.085f
    ) {
        val path = Path()
        val steps = 96
        for (i in 0..steps) {
            val angle = (2.0 * PI * i) / steps
            val r = outerR * (1f - amplitude + amplitude * cos(lobes * angle).toFloat())
            val x = cx + r * cos(angle).toFloat()
            val y = cy + r * sin(angle).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }

    private fun drawPillBadge(
        canvas: Canvas,
        x: Float,
        centerY: Float,
        text: String,
        textSize: Float,
        bgColor: Int,
        fgColor: Int
    ): Float {
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgColor
            this.textSize = textSize
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        val tw = tp.measureText(text)
        val padH = textSize * 0.72f
        val bh = textSize * 1.72f
        val rect = RectF(x, centerY - bh * 0.5f, x + tw + padH * 2f, centerY + bh * 0.5f)
        canvas.drawRoundRect(rect, bh * 0.5f, bh * 0.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor })
        val fm = tp.fontMetrics
        canvas.drawText(text, x + padH, centerY - (fm.ascent + fm.descent) * 0.5f, tp)
        return rect.width()
    }

    private fun drawCenteredText(
        canvas: Canvas,
        rect: RectF,
        text: String,
        textSize: Float,
        color: Int,
        bold: Boolean = true
    ) {
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.textSize = textSize
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(if (bold) "sans-serif-medium" else "sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        val fm = tp.fontMetrics
        canvas.drawText(
            ellipsize(text, tp, rect.width() * 0.88f),
            rect.centerX(),
            rect.centerY() - (fm.ascent + fm.descent) * 0.5f,
            tp
        )
    }

    private fun drawLinearBar(
        canvas: Canvas,
        rect: RectF,
        progress: Float,
        trackColor: Int,
        fillColor: Int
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

    private fun drawBannerTextBlock(
        canvas: Canvas,
        w: Float,
        h: Float,
        p: MaterialYouPalette,
        topLabel: String,
        heroValue: String,
        metaLine1: String,
        metaLine2: String,
        badgeText: String,
        badgeBg: Int,
        badgeFg: Int,
        maxRightFrac: Float = 0.72f,
        heroBottomFrac: Float = 0.79f
    ) {
        val padX = (h * 0.22f).coerceAtMost(w * 0.06f)
        val topPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurfaceVariant
            textSize = (h * 0.105f).coerceAtMost(w * 0.044f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        val cleanTop = ellipsize(topLabel, topPaint, w * maxRightFrac - padX - h * 0.38f)
        canvas.drawText(cleanTop, padX, h * 0.27f, topPaint)

        val bx = padX + topPaint.measureText(cleanTop) + h * 0.06f
        val badgeSize = (h * 0.064f).coerceAtMost(w * 0.027f)
        if (bx + badgeSize * 4.4f < w * maxRightFrac) {
            drawPillBadge(canvas, bx, h * 0.235f, badgeText, badgeSize, badgeBg, badgeFg)
        }

        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurface
            textSize = when {
                heroValue.length <= 3 -> h * 0.43f
                heroValue.length <= 5 -> h * 0.34f
                else -> h * 0.26f
            }.coerceAtMost(w * 0.145f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        canvas.drawText(heroValue, padX, h * heroBottomFrac, heroPaint)
        val heroW = heroPaint.measureText(heroValue)

        val divX = (padX + heroW + h * 0.09f).coerceAtMost(w * 0.44f)
        canvas.drawLine(
            divX, h * 0.45f, divX, h * heroBottomFrac,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = p.outlineVariant
                strokeWidth = (h * 0.01f).coerceAtLeast(2f)
            }
        )

        val metaX = divX + h * 0.09f
        val availMeta = (w * maxRightFrac - metaX).coerceAtLeast(h * 0.35f)
        val m1Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurface
            textSize = (h * 0.096f).coerceAtMost(w * 0.036f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val m2Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurfaceVariant
            textSize = (h * 0.086f).coerceAtMost(w * 0.033f)
        }
        canvas.drawText(ellipsize(metaLine1, m1Paint, availMeta), metaX, h * (heroBottomFrac - 0.205f), m1Paint)
        canvas.drawText(ellipsize(metaLine2, m2Paint, availMeta), metaX, h * (heroBottomFrac - 0.045f), m2Paint)
    }

    private fun drawCardTopHeader(
        canvas: Canvas,
        w: Float,
        u: Float,
        padX: Float,
        topY: Float,
        p: MaterialYouPalette,
        title: String,
        badgeText: String,
        badgeBg: Int,
        badgeFg: Int,
        maxRightFrac: Float = 0.62f
    ) {
        val titleSize = (u * 0.078f).coerceIn(21f, 36f)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurface
            textSize = titleSize
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        canvas.drawText(ellipsize(title, titlePaint, (w * maxRightFrac - padX).coerceAtLeast(u * 0.3f)), padX, topY, titlePaint)
        drawPillBadge(canvas, padX, topY + titleSize * 0.96f, badgeText, (u * 0.048f).coerceIn(13f, 22f), badgeBg, badgeFg)
    }

    // -------------------------------------------------------------------------
    // 1. WEATHER & ALERTS (A17 scalloped expressive weather glyph)
    // -------------------------------------------------------------------------

    private fun drawWeatherGlyph(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        style: WidgetWeatherStyle,
        p: MaterialYouPalette
    ) {
        val bg = when (style) {
            WidgetWeatherStyle.HAZARD -> p.errorContainer
            WidgetWeatherStyle.RAIN_STORM -> p.tertiaryContainer
            WidgetWeatherStyle.CLOUDY -> p.secondaryContainer
            else -> p.primaryContainer
        }
        val fg = when (style) {
            WidgetWeatherStyle.HAZARD -> p.onErrorContainer
            WidgetWeatherStyle.RAIN_STORM -> p.onTertiaryContainer
            WidgetWeatherStyle.CLOUDY -> p.onSecondaryContainer
            else -> p.onPrimaryContainer
        }

        drawScallopedMedallion(canvas, cx, cy, r, bg, lobes = 8, amplitude = 0.085f)
        when (style) {
            WidgetWeatherStyle.SUNNY -> {
                canvas.drawCircle(cx, cy, r * 0.42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fg })
            }
            WidgetWeatherStyle.PARTLY_CLOUDY -> {
                canvas.drawCircle(cx + r * 0.14f, cy - r * 0.14f, r * 0.29f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fg })
                val cloud = Path().apply {
                    addCircle(cx - r * 0.20f, cy + r * 0.16f, r * 0.22f, Path.Direction.CW)
                    addCircle(cx + r * 0.06f, cy + r * 0.09f, r * 0.27f, Path.Direction.CW)
                    addRoundRect(RectF(cx - r * 0.43f, cy + r * 0.10f, cx + r * 0.34f, cy + r * 0.39f), r * 0.14f, r * 0.14f, Path.Direction.CW)
                }
                canvas.drawPath(cloud, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.surfaceHigh })
                canvas.drawPath(cloud, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    strokeWidth = (r * 0.065f).coerceAtLeast(3f)
                    color = fg
                })
            }
            WidgetWeatherStyle.CLOUDY -> {
                val backCloud = Path().apply {
                    addCircle(cx + r * 0.02f, cy - r * 0.14f, r * 0.22f, Path.Direction.CW)
                    addCircle(cx + r * 0.22f, cy - r * 0.06f, r * 0.18f, Path.Direction.CW)
                    addRoundRect(RectF(cx - r * 0.20f, cy - r * 0.12f, cx + r * 0.40f, cy + r * 0.12f), r * 0.11f, r * 0.11f, Path.Direction.CW)
                }
                canvas.drawPath(backCloud, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = fg
                    alpha = 140
                })
                val frontCloud = Path().apply {
                    addCircle(cx - r * 0.22f, cy + r * 0.10f, r * 0.22f, Path.Direction.CW)
                    addCircle(cx + r * 0.04f, cy + r * 0.02f, r * 0.28f, Path.Direction.CW)
                    addRoundRect(RectF(cx - r * 0.44f, cy + r * 0.04f, cx + r * 0.34f, cy + r * 0.34f), r * 0.15f, r * 0.15f, Path.Direction.CW)
                }
                canvas.drawPath(frontCloud, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fg })
            }
            WidgetWeatherStyle.CLOUDY_NIGHT -> {
                val moon = Path().apply {
                    addCircle(cx + r * 0.14f, cy - r * 0.14f, r * 0.30f, Path.Direction.CW)
                }
                val cut = Path().apply {
                    addCircle(cx + r * 0.01f, cy - r * 0.24f, r * 0.24f, Path.Direction.CW)
                }
                moon.op(cut, Path.Op.DIFFERENCE)
                canvas.drawPath(moon, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fg })
                val cloud = Path().apply {
                    addCircle(cx - r * 0.20f, cy + r * 0.18f, r * 0.22f, Path.Direction.CW)
                    addCircle(cx + r * 0.06f, cy + r * 0.12f, r * 0.26f, Path.Direction.CW)
                    addRoundRect(RectF(cx - r * 0.42f, cy + r * 0.12f, cx + r * 0.32f, cy + r * 0.40f), r * 0.14f, r * 0.14f, Path.Direction.CW)
                }
                canvas.drawPath(cloud, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.surfaceHigh })
                canvas.drawPath(cloud, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    strokeWidth = (r * 0.06f).coerceAtLeast(3f)
                    color = fg
                })
            }
            WidgetWeatherStyle.RAIN_STORM -> {
                val cloud = Path().apply {
                    addCircle(cx - r * 0.18f, cy - r * 0.05f, r * 0.22f, Path.Direction.CW)
                    addCircle(cx + r * 0.08f, cy - r * 0.12f, r * 0.28f, Path.Direction.CW)
                    addRoundRect(RectF(cx - r * 0.40f, cy - r * 0.10f, cx + r * 0.36f, cy + r * 0.18f), r * 0.14f, r * 0.14f, Path.Direction.CW)
                }
                canvas.drawPath(cloud, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fg })
                val dropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = fg
                    strokeWidth = (r * 0.09f).coerceAtLeast(4f)
                    strokeCap = Paint.Cap.ROUND
                }
                listOf(-0.20f, 0.02f, 0.24f).forEach { ox ->
                    canvas.drawLine(cx + r * ox, cy + r * 0.28f, cx + r * (ox - 0.07f), cy + r * 0.46f, dropPaint)
                }
            }
            WidgetWeatherStyle.HAZARD -> {
                val tri = Path().apply {
                    moveTo(cx, cy - r * 0.40f)
                    lineTo(cx - r * 0.40f, cy + r * 0.34f)
                    lineTo(cx + r * 0.40f, cy + r * 0.34f)
                    close()
                }
                canvas.drawPath(tri, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fg })
                val excl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = bg
                    strokeWidth = (r * 0.095f).coerceAtLeast(4f)
                    strokeCap = Paint.Cap.ROUND
                }
                canvas.drawLine(cx, cy - r * 0.15f, cx, cy + r * 0.10f, excl)
                canvas.drawCircle(cx, cy + r * 0.23f, (r * 0.055f).coerceAtLeast(3f), excl)
            }
        }
    }

    private fun weatherDateWithTz(s: WidgetSnapshot): String {
        val datePart = s.weatherDateLabel.ifBlank { "Live forecast" }
        return if (s.weatherTimeLabel.isNotBlank() && s.weatherTimezoneShort.isNotBlank()) {
            "$datePart · ${s.weatherTimeLabel} ${s.weatherTimezoneShort}"
        } else if (s.weatherTimezoneShort.isNotBlank()) {
            "$datePart · ${s.weatherTimezoneShort}"
        } else datePart
    }

    private fun drawWeatherBanner(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot, p: MaterialYouPalette) {
        drawWeatherGlyph(canvas, w * 0.875f, h * 0.50f, h * 0.36f, s.weatherStyle, p)
        val isHazard = s.hazardCount > 0
        drawBannerTextBlock(
            canvas, w, h, p,
            topLabel = s.weatherCondition,
            heroValue = s.weatherTempText,
            metaLine1 = weatherDateWithTz(s),
            metaLine2 = s.weatherLocationLabel,
            badgeText = if (isHazard) "ALERT" else s.weatherTimezoneShort.ifBlank { "LIVE" },
            badgeBg = if (isHazard) p.errorContainer else p.secondaryContainer,
            badgeFg = if (isHazard) p.onErrorContainer else p.onSecondaryContainer
        )
    }

    private fun drawWeatherCard(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot, p: MaterialYouPalette) {
        val u = min(w, h)
        val padX = u * 0.10f
        val isHazard = s.hazardCount > 0
        drawWeatherGlyph(canvas, w * 0.78f, h * 0.30f, u * 0.24f, s.weatherStyle, p)
        drawCardTopHeader(
            canvas, w, u, padX, h * 0.16f, p,
            title = s.weatherCondition,
            badgeText = if (isHazard) "${s.hazardCount} ALERT" else s.weatherTimezoneShort.ifBlank { "LIVE" },
            badgeBg = if (isHazard) p.errorContainer else p.secondaryContainer,
            badgeFg = if (isHazard) p.onErrorContainer else p.onSecondaryContainer
        )
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurface
            textSize = (u * 0.35f).coerceAtMost(w * 0.28f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        canvas.drawText(s.weatherTempText, padX, h * 0.58f, heroPaint)
        val m1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurface
            textSize = (u * 0.062f).coerceIn(16f, 28f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val m2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurfaceVariant
            textSize = (u * 0.056f).coerceIn(15f, 24f)
        }
        canvas.drawText(ellipsize(weatherDateWithTz(s), m1, w - padX * 2f), padX, h * 0.69f, m1)
        canvas.drawText(ellipsize(s.weatherLocationLabel, m2, w - padX * 2f), padX, h * 0.77f, m2)

        val strip = RectF(padX * 0.8f, h * 0.825f, w - padX * 0.8f, h * 0.94f)
        canvas.drawRoundRect(
            strip, strip.height() * 0.5f, strip.height() * 0.5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (isHazard) p.errorContainer else p.secondaryContainer }
        )
        val stripText = if (isHazard && s.topHazardTitle.isNotBlank()) "⚠ ${s.topHazardTitle}"
        else if (isHazard) "⚠ ${s.hazardCount} active hazard alerts"
        else "Live radar & hourly forecast"
        drawCenteredText(canvas, strip, stripText, (u * 0.052f).coerceIn(14f, 23f), if (isHazard) p.onErrorContainer else p.onSecondaryContainer)
    }

    // -------------------------------------------------------------------------
    // 2. NAVIGATION & MAP
    // -------------------------------------------------------------------------

    private fun drawNavBadge(canvas: Canvas, cx: Float, cy: Float, r: Float, p: MaterialYouPalette) {
        drawScallopedMedallion(canvas, cx, cy, r, p.primaryContainer, lobes = 10, amplitude = 0.06f)
        val arrow = Path().apply {
            moveTo(cx, cy - r * 0.48f)
            lineTo(cx + r * 0.36f, cy + r * 0.34f)
            lineTo(cx, cy + r * 0.14f)
            lineTo(cx - r * 0.36f, cy + r * 0.34f)
            close()
        }
        canvas.drawPath(arrow, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.onPrimaryContainer })
    }

    private fun pinSummaryLine(pin: WidgetPinnedLocation): String =
        if (pin.distanceLabel.isNotBlank()) "⌖ ${pin.name} · ${pin.distanceLabel}" else "⌖ ${pin.name}"

    private fun drawNavigationBanner(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot, p: MaterialYouPalette) {
        drawNavBadge(canvas, w * 0.875f, h * 0.50f, h * 0.35f, p)
        val firstPin = s.pinnedLocations.firstOrNull()
        val line1 = when {
            s.activeRouteName.isNotBlank() -> s.activeRouteName
            firstPin != null -> pinSummaryLine(firstPin)
            else -> s.coordsLabel
        }
        val line2 = if (s.pinnedLocations.size >= 2) {
            pinSummaryLine(s.pinnedLocations[1])
        } else {
            "${s.pinsCount} pins · ${s.tracksCount} tracks"
        }
        drawBannerTextBlock(
            canvas, w, h, p,
            topLabel = if (s.trackRecordingActive) "Recording Track" else "Navigation & Map",
            heroValue = if (s.trackRecordingActive) s.trackDistanceLabel else "${s.pinsCount}p",
            metaLine1 = line1,
            metaLine2 = line2,
            badgeText = if (s.trackRecordingActive) "REC" else if (s.gpsActive) "GPS" else "MAP",
            badgeBg = if (s.trackRecordingActive) p.errorContainer else p.tertiaryContainer,
            badgeFg = if (s.trackRecordingActive) p.onErrorContainer else p.onTertiaryContainer
        )
    }

    private fun drawNavigationCard(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot, p: MaterialYouPalette) {
        val u = min(w, h)
        val padX = u * 0.10f
        drawNavBadge(canvas, w * 0.78f, h * 0.28f, u * 0.21f, p)
        drawCardTopHeader(
            canvas, w, u, padX, h * 0.15f, p,
            title = if (s.trackRecordingActive) "Recording Track" else "Navigation",
            badgeText = if (s.trackRecordingActive) "REC" else if (s.gpsActive) "GPS LIVE" else "MAP",
            badgeBg = if (s.trackRecordingActive) p.errorContainer else p.tertiaryContainer,
            badgeFg = if (s.trackRecordingActive) p.onErrorContainer else p.onTertiaryContainer
        )
        val heroText = if (s.trackRecordingActive) s.trackDistanceLabel else "${s.pinsCount}"
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurface
            textSize = (if (heroText.length <= 4) u * 0.29f else u * 0.22f).coerceAtMost(w * 0.25f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        canvas.drawText(heroText, padX, h * 0.49f, heroPaint)
        if (!s.trackRecordingActive) {
            val unit = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = p.onSurfaceVariant
                textSize = (u * 0.082f).coerceIn(19f, 32f)
            }
            canvas.drawText("pins", padX + heroPaint.measureText(heroText) + u * 0.025f, h * 0.49f, unit)
        }
        val m1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurface
            textSize = (u * 0.056f).coerceIn(15f, 25f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val m2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurfaceVariant
            textSize = (u * 0.050f).coerceIn(14f, 22f)
        }
        if (s.pinnedLocations.isNotEmpty()) {
            s.pinnedLocations.take(2).forEachIndexed { idx, pin ->
                val pillTop = h * (0.555f + idx * 0.125f)
                val pillRect = RectF(padX * 0.85f, pillTop, w - padX * 0.85f, pillTop + h * 0.105f)
                canvas.drawRoundRect(
                    pillRect, pillRect.height() * 0.42f, pillRect.height() * 0.42f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.surfaceHighest }
                )
                val fm = m1.fontMetrics
                val by = pillRect.centerY() - (fm.ascent + fm.descent) * 0.5f
                canvas.drawText(ellipsize("⌖ ${pin.name}", m1, pillRect.width() * 0.68f), pillRect.left + 14f, by, m1)
                if (pin.distanceLabel.isNotBlank()) {
                    val dp = Paint(m2).apply { textAlign = Paint.Align.RIGHT }
                    canvas.drawText(pin.distanceLabel, pillRect.right - 14f, by, dp)
                }
            }
        } else {
            canvas.drawText(ellipsize(if (s.activeRouteName.isNotBlank()) s.activeRouteName else "Offline vector map ready", m1, w - padX * 2f), padX, h * 0.64f, m1)
            canvas.drawText(ellipsize(s.coordsLabel, m2, w - padX * 2f), padX, h * 0.73f, m2)
        }

        val gap = padX * 0.45f
        val c1 = RectF(padX * 0.8f, h * 0.825f, w * 0.5f - gap * 0.5f, h * 0.94f)
        val c2 = RectF(w * 0.5f + gap * 0.5f, h * 0.825f, w - padX * 0.8f, h * 0.94f)
        val chipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.secondaryContainer }
        canvas.drawRoundRect(c1, c1.height() * 0.5f, c1.height() * 0.5f, chipPaint)
        canvas.drawRoundRect(c2, c2.height() * 0.5f, c2.height() * 0.5f, chipPaint)
        drawCenteredText(canvas, c1, "${s.pinsCount} Pins", (u * 0.052f).coerceIn(14f, 23f), p.onSecondaryContainer)
        drawCenteredText(canvas, c2, "${s.tracksCount} Tracks", (u * 0.052f).coerceIn(14f, 23f), p.onSecondaryContainer)
    }

    // -------------------------------------------------------------------------
    // 3. DEVICE STATUS (CPU, RAM & Disk telemetry)
    // -------------------------------------------------------------------------

    private fun drawSmallExpressiveRing(canvas: Canvas, cx: Float, cy: Float, r: Float, ratio: Float, label: String, p: MaterialYouPalette) {
        val stroke = (r * 0.23f).coerceAtLeast(7f)
        canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            color = p.surfaceHighest
        })
        canvas.drawArc(
            RectF(cx - r, cy - r, cx + r, cy + r),
            -90f,
            (ratio * 360f).coerceIn(8f, 360f),
            false,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
                color = p.primary
            }
        )
        val pct = (ratio * 100f).roundToInt().coerceIn(0, 100)
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurface
            textSize = r * 0.46f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        val fm = tp.fontMetrics
        canvas.drawText("$pct%", cx, cy - (fm.ascent + fm.descent) * 0.42f, tp)

        val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurfaceVariant
            textSize = (r * 0.30f).coerceIn(13f, 22f)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        canvas.drawText(label, cx, cy + r + lp.textSize * 1.15f, lp)
    }

    private fun drawDeviceStatsBanner(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot, p: MaterialYouPalette) {
        val padX = h * 0.14f
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurface
            textSize = h * 0.118f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        canvas.drawText("Device Status", padX, h * 0.26f, titleP)
        val ramText = if (s.ramTotalMb > 0L) "${"%.1f".format(s.ramUsedMb / 1024f)}/${"%.1f".format(s.ramTotalMb / 1024f)}G" else "—"
        val diskText = if (s.diskTotalGb > 0f) "${"%.0f".format(s.diskUsedGb)}/${"%.0f".format(s.diskTotalGb)}G" else "—"
        val metaP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurfaceVariant
            textSize = h * 0.088f
        }
        canvas.drawText("RAM $ramText · Disk $diskText", padX, h * 0.46f, metaP)
        if (s.cpuDetail.isNotBlank()) {
            canvas.drawText(ellipsize(s.cpuDetail, metaP, w * 0.42f), padX, h * 0.64f, metaP)
        }
        drawLinearBar(canvas, RectF(padX, h * 0.77f, w * 0.44f, h * 0.85f), s.ramRatio, p.surfaceHighest, p.primary)

        val r = (h * 0.24f).coerceAtMost(w * 0.068f)
        val cy = h * 0.43f
        drawSmallExpressiveRing(canvas, w * 0.56f, cy, r, s.cpuRatio, "CPU", p)
        drawSmallExpressiveRing(canvas, w * 0.73f, cy, r, s.ramRatio, "RAM", p)
        drawSmallExpressiveRing(canvas, w * 0.90f, cy, r, s.diskRatio, "DISK", p)
    }

    private fun drawDeviceStatsCard(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot, p: MaterialYouPalette) {
        val u = min(w, h)
        val padX = u * 0.10f
        drawCardTopHeader(
            canvas, w, u, padX, h * 0.16f, p,
            title = "Device Status",
            badgeText = if (s.cpuCores > 0) "${s.cpuCores} CORES" else "LIVE",
            badgeBg = p.primaryContainer,
            badgeFg = p.onPrimaryContainer
        )
        val ts = (u * 0.058f).coerceIn(15f, 26f)
        val barH = (h * 0.048f).coerceIn(12f, 24f)
        val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurface
            textSize = ts
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        val vp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurfaceVariant
            textSize = ts * 0.90f
            textAlign = Paint.Align.RIGHT
        }
        val rows = listOf(
            Triple("CPU", if (s.cpuDetail.isNotBlank()) "${s.cpuPercent}% · ${s.cpuDetail}" else "${s.cpuPercent}%", s.cpuRatio),
            Triple("RAM", if (s.ramTotalMb > 0L) "${(s.ramRatio * 100f).roundToInt()}% · ${"%.1f".format(s.ramUsedMb / 1024f)}/${"%.1f".format(s.ramTotalMb / 1024f)} GB" else "${(s.ramRatio * 100f).roundToInt()}%", s.ramRatio),
            Triple("DISK", if (s.diskTotalGb > 0f) "${(s.diskRatio * 100f).roundToInt()}% · ${"%.0f".format(s.diskUsedGb)}/${"%.0f".format(s.diskTotalGb)} GB" else "${(s.diskRatio * 100f).roundToInt()}%", s.diskRatio)
        )
        rows.forEachIndexed { idx, (label, value, ratio) ->
            val cy = h * (0.40f + idx * 0.20f)
            canvas.drawText(label, padX, cy - barH * 0.85f, lp)
            canvas.drawText(value, w - padX, cy - barH * 0.85f, vp)
            drawLinearBar(canvas, RectF(padX, cy, w - padX, cy + barH), ratio, p.surfaceHighest, p.primary)
        }
    }

    // -------------------------------------------------------------------------
    // 4. LAN SERVER & QR (A17 Device Controls quick-toggle look!)
    // -------------------------------------------------------------------------

    private fun drawServerQrBanner(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot, p: MaterialYouPalette) {
        val qrCardSize = h * 0.80f
        val qrLeft = w - qrCardSize - h * 0.12f
        val qrTop = (h - qrCardSize) * 0.5f
        canvas.drawRoundRect(
            RectF(qrLeft, qrTop, qrLeft + qrCardSize, qrTop + qrCardSize),
            h * 0.12f, h * 0.12f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        )
        canvas.drawRoundRect(
            RectF(qrLeft, qrTop, qrLeft + qrCardSize, qrTop + qrCardSize),
            h * 0.12f, h * 0.12f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = p.outlineVariant
            }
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

        // Left toggle zone (`x: 0..34%`): A17 pill switch button!
        val padX = h * 0.15f
        canvas.drawCircle(
            padX + h * 0.042f, h * 0.24f, h * 0.042f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (s.serverRunning) p.activeDot else p.onSurfaceVariant }
        )
        val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (s.serverRunning) p.primary else p.onSurfaceVariant
            textSize = h * 0.10f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        canvas.drawText(if (s.serverRunning) "LIVE" else "OFFLINE", padX + h * 0.11f, h * 0.276f, statusPaint)

        val btnRect = RectF(padX, h * 0.39f, w * 0.315f, h * 0.83f)
        val btnBg = if (s.serverRunning) p.primary else p.surfaceHighest
        val btnFg = if (s.serverRunning) p.onPrimary else p.onSurface
        canvas.drawRoundRect(btnRect, btnRect.height() * 0.5f, btnRect.height() * 0.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = btnBg })
        drawCenteredText(canvas, btnRect, if (s.serverRunning) "■ STOP" else "▶ START", (h * 0.12f).coerceAtMost(w * 0.041f), btnFg)

        // Middle info zone (`x: 34..72%`)
        val metaX = w * 0.355f
        val availMeta = (qrLeft - metaX - h * 0.08f).coerceAtLeast(h * 0.4f)
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurface
            textSize = h * 0.12f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        val m1P = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurface
            textSize = h * 0.102f
        }
        val m2P = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurfaceVariant
            textSize = h * 0.086f
        }
        canvas.drawText(ellipsize(s.serverName, titleP, availMeta), metaX, h * 0.34f, titleP)
        canvas.drawText(ellipsize(s.serverUrl.removePrefix("http://"), m1P, availMeta), metaX, h * 0.56f, m1P)
        val hint = when {
            s.serverRunning && s.hotspotActive -> "Hotspot always on · Scan QR"
            s.serverRunning && s.hotspotAlwaysOn -> "Wi-Fi lock active · Scan QR"
            s.serverRunning -> "Sharing offline on Wi-Fi"
            else -> "Tap START to host directly"
        }
        canvas.drawText(ellipsize(hint, m2P, availMeta), metaX, h * 0.74f, m2P)
    }

    private fun drawServerQrCard(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot, p: MaterialYouPalette) {
        val u = min(w, h)
        val padX = u * 0.085f
        val leftZoneRight = w * 0.57f

        drawCardTopHeader(
            canvas, w, u, padX, h * 0.16f, p,
            title = "LAN Server",
            badgeText = when {
                s.serverRunning && s.hotspotActive -> "HOTSPOT ON"
                s.serverLocked && s.serverRunning -> "LOCKED · ON"
                s.serverRunning && s.hotspotAlwaysOn -> "● ALWAYS ON"
                s.serverRunning -> "● LIVE"
                s.serverLocked -> "LOCKED · OFF"
                else -> "OFFLINE"
            },
            badgeBg = if (s.serverRunning) p.primaryContainer else p.surfaceHighest,
            badgeFg = if (s.serverRunning) p.onPrimaryContainer else p.onSurfaceVariant,
            maxRightFrac = 0.55f
        )

        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (s.serverRunning) p.primary else p.onSurface
            textSize = (u * 0.26f).coerceAtMost(w * 0.20f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        canvas.drawText(if (s.serverRunning) "ON" else "OFF", padX, h * 0.50f, heroPaint)

        val urlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurfaceVariant
            textSize = (u * 0.056f).coerceIn(15f, 25f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        canvas.drawText(
            ellipsize(s.serverUrl.removePrefix("http://"), urlPaint, leftZoneRight - padX * 1.4f),
            padX, h * 0.595f, urlPaint
        )

        // Bottom-left Pixel Device Controls pill toggle button
        val btnRect = RectF(padX, h * 0.665f, leftZoneRight - padX * 0.45f, h * 0.915f)
        val btnBg = if (s.serverRunning) p.primary else p.surfaceHighest
        val btnFg = if (s.serverRunning) p.onPrimary else p.onSurface
        canvas.drawRoundRect(btnRect, btnRect.height() * 0.5f, btnRect.height() * 0.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = btnBg })
        drawCenteredText(
            canvas, btnRect,
            text = if (s.serverRunning) "■  STOP SERVER" else "▶  START SERVER",
            textSize = (u * 0.062f).coerceIn(15f, 27f),
            color = btnFg
        )

        // Right column QR code container
        val rightAvailW = w * 0.42f - padX * 1.2f
        val rightAvailH = h * 0.72f
        val qrSize = min(rightAvailW, rightAvailH).coerceAtLeast(100f)
        val qrLeft = w * 0.58f + (w * 0.42f - padX * 0.6f - qrSize) * 0.5f
        val qrTop = (h * 0.80f - qrSize) * 0.5f + h * 0.04f
        canvas.drawRoundRect(
            RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize),
            qrSize * 0.14f, qrSize * 0.14f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        )
        canvas.drawRoundRect(
            RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize),
            qrSize * 0.14f, qrSize * 0.14f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
                color = p.outlineVariant
            }
        )
        WidgetBitmapArtist.encodeQrBitmap(s.serverUrl, qrSize.toInt())?.let { qrBmp ->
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
        drawCenteredText(
            canvas, qrLabelRect,
            text = if (s.serverRunning) "Scan QR to join" else "Tap QR to enlarge",
            textSize = (u * 0.046f).coerceIn(13f, 21f),
            color = p.onSurfaceVariant
        )
    }

    // -------------------------------------------------------------------------
    // 5. FIELD TOOLS & SOS (4 Material You Quick-Action tile pills)
    // -------------------------------------------------------------------------

    private fun drawToolsMedallion(canvas: Canvas, cx: Float, cy: Float, r: Float, headingDeg: Int, p: MaterialYouPalette) {
        drawScallopedMedallion(canvas, cx, cy, r, p.secondaryContainer, lobes = 12, amplitude = 0.05f)
        canvas.save()
        canvas.rotate(-headingDeg.toFloat(), cx, cy)
        val north = Path().apply {
            moveTo(cx, cy - r * 0.56f)
            lineTo(cx + r * 0.19f, cy)
            lineTo(cx - r * 0.19f, cy)
            close()
        }
        val south = Path().apply {
            moveTo(cx, cy + r * 0.56f)
            lineTo(cx + r * 0.19f, cy)
            lineTo(cx - r * 0.19f, cy)
            close()
        }
        canvas.drawPath(north, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.primary })
        canvas.drawPath(south, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.onSecondaryContainer })
        canvas.restore()
    }

    private fun drawToolsPillRow(canvas: Canvas, w: Float, top: Float, bottom: Float, textSize: Float, toolIds: List<String>, p: MaterialYouPalette) {
        val ids = WidgetSnapshotStore.normalizeToolIds(toolIds)
        val colW = w / ids.size
        val hGap = (colW * 0.085f).coerceIn(6f, 16f)
        ids.forEachIndexed { idx, id ->
            val rect = RectF(idx * colW + hGap, top, (idx + 1) * colW - hGap, bottom)
            val isAlert = WidgetSnapshotStore.isEmergencyTool(id)
            val label = WidgetSnapshotStore.resolveToolShortLabel(id)
            canvas.drawRoundRect(
                rect, rect.height() * 0.5f, rect.height() * 0.5f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (isAlert) p.errorContainer else p.secondaryContainer }
            )
            drawCenteredText(
                canvas, rect, label, textSize,
                color = if (isAlert) p.onErrorContainer else p.onSecondaryContainer
            )
        }
    }

    private fun drawToolsBanner(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot, p: MaterialYouPalette) {
        drawToolsMedallion(canvas, w * 0.875f, h * 0.39f, h * 0.29f, s.headingDeg, p)
        drawBannerTextBlock(
            canvas, w, h, p,
            topLabel = "Field Tools & SOS",
            heroValue = "${s.headingDeg}°",
            metaLine1 = "Heading ${s.headingCardinal} · Quick Tools",
            metaLine2 = "Tap any slot below",
            badgeText = "SOS",
            badgeBg = p.errorContainer,
            badgeFg = p.onErrorContainer,
            heroBottomFrac = 0.66f
        )
        drawToolsPillRow(canvas, w, h * 0.72f, h * 0.93f, (h * 0.086f).coerceIn(14f, 23f), s.selectedToolIds, p)
    }

    private fun drawToolsCard(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot, p: MaterialYouPalette) {
        val u = min(w, h)
        val padX = u * 0.10f
        drawToolsMedallion(canvas, w * 0.78f, h * 0.30f, u * 0.22f, s.headingDeg, p)
        drawCardTopHeader(
            canvas, w, u, padX, h * 0.16f, p,
            title = "Field Tools",
            badgeText = "SOS READY",
            badgeBg = p.errorContainer,
            badgeFg = p.onErrorContainer
        )
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurface
            textSize = (u * 0.33f).coerceAtMost(w * 0.26f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        canvas.drawText("${s.headingDeg}°", padX, h * 0.56f, heroPaint)
        val m1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurface
            textSize = (u * 0.068f).coerceIn(18f, 30f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val m2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurfaceVariant
            textSize = (u * 0.056f).coerceIn(15f, 24f)
        }
        canvas.drawText(ellipsize("Heading ${s.headingCardinal} · Custom shortcuts", m1, w - padX * 2f), padX, h * 0.65f, m1)
        canvas.drawText(ellipsize("Tap a quick tool below", m2, w - padX * 2f), padX, h * 0.72f, m2)
        drawToolsPillRow(canvas, w, h * 0.77f, h * 0.93f, (u * 0.052f).coerceIn(14f, 23f), s.selectedToolIds, p)
    }

    // -------------------------------------------------------------------------
    // 6. LIBRARY & DOWNLOADS
    // -------------------------------------------------------------------------

    private fun drawLibraryMedallion(canvas: Canvas, cx: Float, cy: Float, r: Float, p: MaterialYouPalette) {
        drawScallopedMedallion(canvas, cx, cy, r, p.tertiaryContainer, lobes = 8, amplitude = 0.075f)
        val bw = r * 0.72f
        val bh = r * 0.90f
        val left = cx - bw * 0.5f
        val top = cy - bh * 0.5f
        canvas.drawRoundRect(RectF(left - r * 0.14f, top + r * 0.08f, left - r * 0.14f + bw, top + r * 0.08f + bh), r * 0.10f, r * 0.10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.surfaceHighest })
        canvas.drawRoundRect(RectF(left + r * 0.08f, top - r * 0.04f, left + r * 0.08f + bw, top - r * 0.04f + bh), r * 0.10f, r * 0.10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.onTertiaryContainer })
        val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.tertiaryContainer
            strokeWidth = (r * 0.085f).coerceAtLeast(3f)
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(left + bw * 0.30f, top + bh * 0.28f, left + bw * 0.92f, top + bh * 0.28f, lineP)
        canvas.drawLine(left + bw * 0.30f, top + bh * 0.48f, left + bw * 0.78f, top + bh * 0.48f, lineP)
    }

    private fun drawLibraryBanner(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot, p: MaterialYouPalette) {
        drawLibraryMedallion(canvas, w * 0.875f, h * 0.50f, h * 0.35f, p)
        val isDownloading = s.activeDownloadProgress > 0f && s.activeDownloadProgress < 1f && s.activeDownloadLabel.isNotBlank()
        val pct = (s.activeDownloadProgress * 100f).roundToInt()
        drawBannerTextBlock(
            canvas, w, h, p,
            topLabel = if (isDownloading) "Downloading Pack" else "Offline Library",
            heroValue = if (isDownloading) "$pct%" else "${s.docsCount}",
            metaLine1 = if (isDownloading) s.activeDownloadLabel else "${s.docsCount} guides & books",
            metaLine2 = "${s.packsCount} offline packs installed",
            badgeText = if (isDownloading) "DL" else "ZIM",
            badgeBg = p.primaryContainer,
            badgeFg = p.onPrimaryContainer
        )
        if (isDownloading) {
            drawLinearBar(canvas, RectF(h * 0.22f, h * 0.87f, w * 0.70f, h * 0.92f), s.activeDownloadProgress, p.surfaceHighest, p.primary)
        }
    }

    private fun drawLibraryCard(canvas: Canvas, w: Float, h: Float, s: WidgetSnapshot, p: MaterialYouPalette) {
        val u = min(w, h)
        val padX = u * 0.10f
        drawLibraryMedallion(canvas, w * 0.78f, h * 0.30f, u * 0.23f, p)
        val isDownloading = s.activeDownloadProgress > 0f && s.activeDownloadProgress < 1f && s.activeDownloadLabel.isNotBlank()
        val pct = (s.activeDownloadProgress * 100f).roundToInt()
        drawCardTopHeader(
            canvas, w, u, padX, h * 0.16f, p,
            title = if (isDownloading) "Downloading" else "Offline Library",
            badgeText = if (isDownloading) "DL $pct%" else "ZIM READY",
            badgeBg = p.primaryContainer,
            badgeFg = p.onPrimaryContainer
        )
        val heroText = if (isDownloading) "$pct%" else "${s.docsCount}"
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurface
            textSize = (u * 0.34f).coerceAtMost(w * 0.28f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        canvas.drawText(heroText, padX, h * 0.56f, heroPaint)
        if (!isDownloading) {
            val unit = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = p.onSurfaceVariant
                textSize = (u * 0.088f).coerceIn(20f, 34f)
            }
            canvas.drawText("docs", padX + heroPaint.measureText(heroText) + u * 0.03f, h * 0.56f, unit)
        }
        val m1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurface
            textSize = (u * 0.068f).coerceIn(18f, 30f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val m2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurfaceVariant
            textSize = (u * 0.056f).coerceIn(15f, 24f)
        }
        canvas.drawText(ellipsize(if (isDownloading) s.activeDownloadLabel else "${s.docsCount} guides & books offline", m1, w - padX * 2f), padX, h * 0.695f, m1)
        canvas.drawText(ellipsize("${s.packsCount} offline packs installed", m2, w - padX * 2f), padX, h * 0.775f, m2)

        if (isDownloading) {
            drawLinearBar(canvas, RectF(padX, h * 0.855f, w - padX, h * 0.915f), s.activeDownloadProgress, p.surfaceHighest, p.primary)
        } else {
            val strip = RectF(padX * 0.8f, h * 0.825f, w - padX * 0.8f, h * 0.94f)
            canvas.drawRoundRect(strip, strip.height() * 0.5f, strip.height() * 0.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.secondaryContainer })
            drawCenteredText(canvas, strip, "${s.packsCount} Packs · Pin up to 3 covers", (u * 0.048f).coerceIn(13f, 22f), p.onSecondaryContainer)
        }
    }

    private fun drawCarouselDotsM3(canvas: Canvas, cx: Float, cy: Float, total: Int, active: Int, dotH: Float, p: MaterialYouPalette) {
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
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (i == active) p.primary else p.surfaceHighest }
            )
            x += wSeg + gap
        }
    }

    private fun drawRoundedCoverM3(canvas: Canvas, rect: RectF, cover: Bitmap, radius: Float, p: MaterialYouPalette) {
        canvas.save()
        val path = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.clipPath(path)
        canvas.drawBitmap(cover, null, rect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        canvas.restore()
        canvas.drawRoundRect(rect, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = p.outlineVariant
        })
    }

    private fun drawLibraryCarouselBanner(
        canvas: Canvas,
        w: Float,
        h: Float,
        s: WidgetSnapshot,
        item: WidgetLibraryItem,
        cover: Bitmap,
        p: MaterialYouPalette
    ) {
        val count = s.pinnedLibraryItems.size
        val activeIdx = s.libraryCarouselIndex.coerceIn(0, (count - 1).coerceAtLeast(0))

        val arrowR = (h * 0.14f).coerceIn(22f, 38f)
        val midY = h * 0.50f
        if (count > 1) {
            val cp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.secondaryContainer }
            canvas.drawCircle(w * 0.085f, midY, arrowR, cp)
            canvas.drawCircle(w * 0.915f, midY, arrowR, cp)
            val ap = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = p.onSecondaryContainer
                textSize = arrowR * 1.15f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            }
            val fm = ap.fontMetrics
            val by = midY - (fm.ascent + fm.descent) * 0.5f
            canvas.drawText("‹", w * 0.085f, by, ap)
            canvas.drawText("›", w * 0.915f, by, ap)
        }

        val coverH = h * 0.78f
        val coverW = coverH * 0.74f
        val coverLeft = if (count > 1) w * 0.165f else h * 0.14f
        val coverTop = (h - coverH) * 0.5f
        drawRoundedCoverM3(canvas, RectF(coverLeft, coverTop, coverLeft + coverW, coverTop + coverH), cover, h * 0.08f, p)

        val textLeft = coverLeft + coverW + h * 0.13f
        val textRight = if (count > 1) w * 0.835f else w - h * 0.14f
        val maxTextW = (textRight - textLeft).coerceAtLeast(80f)

        val badgeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onPrimaryContainer
            textSize = (h * 0.072f).coerceIn(12f, 20f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        val bTxt = item.badge.ifBlank { "OFFLINE" }
        val bRect = RectF(textLeft, h * 0.15f, textLeft + badgeP.measureText(bTxt) + 26f, h * 0.29f)
        canvas.drawRoundRect(bRect, bRect.height() * 0.5f, bRect.height() * 0.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.primaryContainer })
        drawCenteredText(canvas, bRect, bTxt, badgeP.textSize, p.onPrimaryContainer)

        val cpRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurfaceVariant
            textSize = h * 0.086f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("${activeIdx + 1}/$count", textRight, h * 0.25f, cpRight)

        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurface
            textSize = (h * 0.14f).coerceIn(22f, 40f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurfaceVariant
            textSize = (h * 0.092f).coerceIn(15f, 26f)
        }
        canvas.drawText(ellipsize(item.title, titleP, maxTextW), textLeft, h * 0.51f, titleP)
        val isDownloading = s.activeDownloadProgress > 0f && s.activeDownloadProgress < 1f && s.activeDownloadLabel.isNotBlank()
        val subText = if (isDownloading) "DL ${(s.activeDownloadProgress * 100f).roundToInt()}% · ${s.activeDownloadLabel}" else item.subtitle
        canvas.drawText(ellipsize(subText, subP, maxTextW), textLeft, h * 0.68f, subP)

        if (isDownloading) {
            drawLinearBar(canvas, RectF(textLeft, h * 0.78f, textRight, h * 0.85f), s.activeDownloadProgress, p.surfaceHighest, p.primary)
        } else {
            drawCarouselDotsM3(canvas, (textLeft + textRight) * 0.5f, h * 0.84f, count, activeIdx, (h * 0.045f).coerceIn(8f, 14f), p)
        }
    }

    private fun drawLibraryCarouselCard(
        canvas: Canvas,
        w: Float,
        h: Float,
        s: WidgetSnapshot,
        item: WidgetLibraryItem,
        cover: Bitmap,
        p: MaterialYouPalette
    ) {
        val u = min(w, h)
        val padX = u * 0.085f
        val count = s.pinnedLibraryItems.size
        val activeIdx = s.libraryCarouselIndex.coerceIn(0, (count - 1).coerceAtLeast(0))

        drawCardTopHeader(
            canvas, w, u, padX, h * 0.14f, p,
            title = "Library",
            badgeText = "${activeIdx + 1}/$count",
            badgeBg = p.primaryContainer,
            badgeFg = p.onPrimaryContainer,
            maxRightFrac = 0.72f
        )

        val coverH = h * 0.46f
        val coverW = coverH * 0.74f
        val coverCx = w * 0.5f
        val coverTop = h * 0.22f
        drawRoundedCoverM3(canvas, RectF(coverCx - coverW * 0.5f, coverTop, coverCx + coverW * 0.5f, coverTop + coverH), cover, u * 0.06f, p)

        if (count > 1) {
            val arrowR = (u * 0.085f).coerceIn(22f, 40f)
            val midY = coverTop + coverH * 0.5f
            val cp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.secondaryContainer }
            canvas.drawCircle(w * 0.11f, midY, arrowR, cp)
            canvas.drawCircle(w * 0.89f, midY, arrowR, cp)
            val ap = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = p.onSecondaryContainer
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
            color = p.onSurface
            textSize = (u * 0.072f).coerceIn(18f, 32f)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.onSurfaceVariant
            textSize = (u * 0.054f).coerceIn(14f, 24f)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(ellipsize(item.title, titleP, w - padX * 2f), w * 0.5f, h * 0.77f, titleP)
        canvas.drawText(ellipsize("${item.badge} · ${item.subtitle}", subP, w - padX * 2f), w * 0.5f, h * 0.845f, subP)

        val isDownloading = s.activeDownloadProgress > 0f && s.activeDownloadProgress < 1f && s.activeDownloadLabel.isNotBlank()
        if (isDownloading) {
            drawLinearBar(canvas, RectF(padX, h * 0.89f, w - padX, h * 0.945f), s.activeDownloadProgress, p.surfaceHighest, p.primary)
        } else {
            drawCarouselDotsM3(canvas, w * 0.5f, h * 0.92f, count, activeIdx, (u * 0.028f).coerceIn(8f, 14f), p)
        }
    }
}
