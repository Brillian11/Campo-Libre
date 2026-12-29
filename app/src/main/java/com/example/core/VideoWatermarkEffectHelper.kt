package com.example.core

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.os.Handler
import android.os.Looper
import androidx.camera.core.CameraEffect
import androidx.camera.effects.OverlayEffect
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Manages a CameraX [OverlayEffect] targeting [CameraEffect.VIDEO_CAPTURE] so recorded
 * field videos receive the exact same proportional expedition watermark card as photos.
 *
 * Caches the rendered transparent overlay [Bitmap] and only redraws when the watermark
 * data, field config, buffer dimensions, or rotation change (keeping recording smooth).
 */
class VideoWatermarkEffectController(
    private val onError: (Throwable) -> Unit = {}
) {
    private val enabledRef = AtomicBoolean(true)
    private val dataRef = AtomicReference(GeoWatermarkData())
    private val configRef = AtomicReference(GeoWatermarkConfig())
    private val displayRotationDegRef = AtomicInteger(0)

    private var cachedBitmap: Bitmap? = null
    private var cachedKey: String = ""
    private val drawPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val drawMatrix = Matrix()

    @Volatile
    private var effect: OverlayEffect? = null

    fun updateState(
        enabled: Boolean,
        data: GeoWatermarkData,
        config: GeoWatermarkConfig,
        displayRotationDegrees: Int
    ) {
        enabledRef.set(enabled)
        dataRef.set(data)
        configRef.set(config)
        displayRotationDegRef.set(displayRotationDegrees)
    }

    fun createEffect(): OverlayEffect {
        release()
        val newEffect = OverlayEffect(
            CameraEffect.VIDEO_CAPTURE,
            0,
            Handler(Looper.getMainLooper())
        ) { throwable ->
            onError(throwable)
        }
        newEffect.setOnDrawListener { frame ->
            val canvas = frame.overlayCanvas
            canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            if (!enabledRef.get()) return@setOnDrawListener true

            val cfg = configRef.get()
            if (cfg.visibleCount == 0) return@setOnDrawListener true

            val bufW = frame.size.width
            val bufH = frame.size.height
            if (bufW <= 0 || bufH <= 0) return@setOnDrawListener true

            val rotDeg = normalizeRotation(frame.rotationDegrees)
            val isSwapped = rotDeg == 90 || rotDeg == 270
            val uprightW = if (isSwapped) bufH else bufW
            val uprightH = if (isSwapped) bufW else bufH

            val data = dataRef.get()
            val minuteBucket = data.timestampMs / 60_000L
            val key = "${uprightW}x${uprightH}_${rotDeg}_${minuteBucket}_${cfg.hashCode()}_${data.copy(timestampMs = 0L).hashCode()}"
            val bmp = if (cachedBitmap != null && !cachedBitmap!!.isRecycled && cachedKey == key) {
                cachedBitmap!!
            } else {
                val fresh = GeoWatermarkRenderer.renderOverlayBitmap(
                    widthPx = uprightW,
                    heightPx = uprightH,
                    data = data,
                    config = cfg
                )
                cachedBitmap?.takeIf { !it.isRecycled }?.recycle()
                cachedBitmap = fresh
                cachedKey = key
                fresh
            }

            drawMatrix.reset()
            if (rotDeg == 0) {
                canvas.drawBitmap(bmp, 0f, 0f, drawPaint)
            } else {
                // Transform upright (uprightW x uprightH) overlay back into buffer coordinates so
                // when video players rotate by +rotDeg, the watermark sits right-side-up at bottom.
                drawMatrix.postTranslate(-uprightW * 0.5f, -uprightH * 0.5f)
                drawMatrix.postRotate(-rotDeg.toFloat())
                drawMatrix.postTranslate(bufW * 0.5f, bufH * 0.5f)
                canvas.drawBitmap(bmp, drawMatrix, drawPaint)
            }
            true
        }
        effect = newEffect
        return newEffect
    }

    fun release() {
        runCatching { effect?.close() }
        effect = null
        cachedBitmap?.takeIf { !it.isRecycled }?.recycle()
        cachedBitmap = null
        cachedKey = ""
    }

    private fun normalizeRotation(deg: Int): Int {
        val m = ((deg % 360) + 360) % 360
        return when {
            m in 45..134 -> 90
            m in 135..224 -> 180
            m in 225..314 -> 270
            else -> 0
        }
    }
}
