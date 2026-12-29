package com.example.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.core.BookDocumentProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.abs

/**
 * Loads and caches compact raster cover thumbnails for pinned Offline Library
 * carousel items (PDF page 1, EPUB embedded cover, or crisp deterministic
 * typographic cover artwork when no raster image exists on disk).
 */
object WidgetCoverLoader {
    private const val CACHE_DIR = "widget_covers"
    private const val TARGET_W = 180
    private const val TARGET_H = 240

    suspend fun ensureCoverCached(context: Context, item: WidgetLibraryItem): File? =
        withContext(Dispatchers.IO) {
            val pathOrUri = item.coverPathOrUri.trim()
            if (pathOrUri.isBlank() || pathOrUri.startsWith("content://")) return@withContext null
            val src = File(pathOrUri)
            if (!src.exists() || !src.canRead()) return@withContext null

            val out = cacheFileFor(context, item.key)
            if (out.exists() && out.lastModified() >= src.lastModified()) return@withContext out

            val ext = item.fileExt.ifBlank { src.extension }.lowercase(Locale.US)
            val bmp: Bitmap = when (ext) {
                "pdf" -> BookDocumentProcessor.renderPdfCoverBitmap(src, targetWidthPx = 220)
                "epub" -> {
                    val bytes = BookDocumentProcessor.extractEpubCoverBytes(src)
                    bytes?.let { decodeSampledBytes(it, TARGET_W, TARGET_H) }
                }
                "jpg", "jpeg", "png", "webp" -> decodeSampledFile(src, TARGET_W, TARGET_H)
                else -> null
            } ?: return@withContext null

            runCatching {
                out.parentFile?.mkdirs()
                FileOutputStream(out).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 90, fos)
                }
            }
            bmp.recycle()
            if (out.exists()) out else null
        }

    fun loadCoverBitmap(context: Context?, item: WidgetLibraryItem): Bitmap {
        if (context != null) {
            val cached = cacheFileFor(context, item.key)
            if (cached.exists()) {
                decodeSampledFile(cached, TARGET_W, TARGET_H)?.let { return it }
            }
            val rawPath = item.coverPathOrUri.trim()
            if (rawPath.isNotBlank() && !rawPath.startsWith("content://")) {
                val src = File(rawPath)
                if (src.exists() && src.canRead()) {
                    val ext = item.fileExt.ifBlank { src.extension }.lowercase(Locale.US)
                    val rendered = runCatching {
                        when (ext) {
                            "pdf" -> runBlocking(Dispatchers.IO) {
                                BookDocumentProcessor.renderPdfCoverBitmap(src, targetWidthPx = 200)
                            }
                            "epub" -> runBlocking(Dispatchers.IO) {
                                BookDocumentProcessor.extractEpubCoverBytes(src)?.let {
                                    decodeSampledBytes(it, TARGET_W, TARGET_H)
                                }
                            }
                            "jpg", "jpeg", "png", "webp" -> decodeSampledFile(src, TARGET_W, TARGET_H)
                            else -> null
                        }
                    }.getOrNull()
                    if (rendered != null) {
                        runCatching {
                            cached.parentFile?.mkdirs()
                            FileOutputStream(cached).use { rendered.compress(Bitmap.CompressFormat.PNG, 90, it) }
                        }
                        return rendered
                    }
                }
            }
        }
        return generateTypographicCover(item)
    }

    fun generateTypographicCover(item: WidgetLibraryItem, w: Int = TARGET_W, h: Int = TARGET_H): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val wf = w.toFloat()
        val hf = h.toFloat()
        val (topHex, botHex) = paletteForItem(item)

        c.drawRect(
            0f, 0f, wf, hf,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 0f, wf, hf, Color.parseColor(topHex), Color.parseColor(botHex), Shader.TileMode.CLAMP)
            }
        )

        // Subtle book spine accent
        c.drawRect(0f, 0f, wf * 0.11f, hf, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(62, 0, 0, 0) })
        c.drawRect(wf * 0.11f, 0f, wf * 0.128f, hf, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(72, 255, 255, 255) })

        // Decorative translucent arc
        c.drawCircle(
            wf * 0.92f, hf * 0.16f, wf * 0.56f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(40, 255, 255, 255) }
        )

        // Badge pill
        val badgeText = item.badge.ifBlank { if (item.kind == "PACK") "ZIM" else "DOC" }.take(5).uppercase(Locale.US)
        val badgeRect = RectF(wf * 0.20f, hf * 0.10f, wf * 0.64f, hf * 0.22f)
        c.drawRoundRect(badgeRect, badgeRect.height() * 0.5f, badgeRect.height() * 0.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(70, 255, 255, 255)
        })
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (hf * 0.068f).coerceIn(11f, 20f)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        val bfm = badgePaint.fontMetrics
        c.drawText(badgeText, badgeRect.centerX(), badgeRect.centerY() - (bfm.ascent + bfm.descent) * 0.5f, badgePaint)

        // Bold monogram in center
        val letters = item.title
            .split(Regex("\\s+"))
            .filter { it.any(Char::isLetterOrDigit) }
            .take(2)
            .joinToString("") { it.first { ch -> ch.isLetterOrDigit() }.uppercaseChar().toString() }
            .ifBlank { "CL" }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = wf * 0.34f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        val mfm = monoPaint.fontMetrics
        c.drawText(letters, wf * 0.56f, hf * 0.55f - (mfm.ascent + mfm.descent) * 0.5f, monoPaint)

        // Faux clean lines representing book typography along bottom
        val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 255, 255, 255)
            strokeWidth = (hf * 0.025f).coerceAtLeast(3f)
            strokeCap = Paint.Cap.ROUND
        }
        c.drawLine(wf * 0.22f, hf * 0.78f, wf * 0.84f, hf * 0.78f, lineP)
        c.drawLine(wf * 0.22f, hf * 0.855f, wf * 0.66f, hf * 0.855f, lineP)

        return bmp
    }

    private fun paletteForItem(item: WidgetLibraryItem): Pair<String, String> {
        val cat = "${item.category} ${item.badge}".uppercase(Locale.US)
        return when {
            cat.contains("MED") || cat.contains("FIRST AID") || cat.contains("HEALTH") -> "#DC2626" to "#991B1B"
            cat.contains("WATER") || cat.contains("MAP") || cat.contains("PMTILES") -> "#0284C7" to "#075985"
            cat.contains("ZIM") || cat.contains("WIKI") -> "#059669" to "#065F46"
            cat.contains("SURVIV") || cat.contains("FIRE") || cat.contains("SHELTER") -> "#D97706" to "#92400E"
            cat.contains("PDF") || cat.contains("BOOK") || cat.contains("EPUB") -> "#4F46E5" to "#312E81"
            cat.contains("LLM") || cat.contains("EMBED") -> "#7C3AED" to "#4C1D95"
            else -> {
                val palettes = listOf(
                    "#0F766E" to "#115E59",
                    "#2563EB" to "#1E3A8A",
                    "#059669" to "#047857",
                    "#B45309" to "#78350F",
                    "#6D28D9" to "#4C1D95"
                )
                palettes[abs(item.key.hashCode()) % palettes.size]
            }
        }
    }

    private fun cacheFileFor(context: Context, key: String): File {
        val safe = Integer.toHexString(key.hashCode())
        return File(File(context.filesDir, CACHE_DIR), "cover_$safe.png")
    }

    private fun decodeSampledFile(file: File, reqW: Int, reqH: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds, reqW, reqH)
        }
        BitmapFactory.decodeFile(file.absolutePath, opts)
    }.getOrNull()

    private fun decodeSampledBytes(bytes: ByteArray, reqW: Int, reqH: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds, reqW, reqH)
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }.getOrNull()

    private fun calculateInSampleSize(opts: BitmapFactory.Options, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        val h = opts.outHeight
        val w = opts.outWidth
        if (h > reqH || w > reqW) {
            val halfH = h / 2
            val halfW = w / 2
            while (halfH / inSampleSize >= reqH && halfW / inSampleSize >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}
