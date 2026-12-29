package com.example.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.core.NomadServerService
import kotlin.math.roundToInt

object CampoLibreWidgetUpdater {
    const val ACTION_WIDGET_TOGGLE_SERVER = "com.example.widgets.ACTION_TOGGLE_SERVER"
    const val ACTION_LIBRARY_PREV = "com.example.widgets.ACTION_LIBRARY_PREV"
    const val ACTION_LIBRARY_NEXT = "com.example.widgets.ACTION_LIBRARY_NEXT"
    const val EXTRA_WIDGET_TARGET = "widget_target_tab"
    const val EXTRA_WIDGET_OPEN_WEATHER = "widget_open_weather"
    const val EXTRA_WIDGET_TOOL_ID = "widget_tool_id"
    const val EXTRA_WIDGET_OPEN_QR = "widget_open_qr"
    const val EXTRA_WIDGET_DOC_ID = "widget_doc_id"

    private const val MAX_BMP_WIDTH_PX = 1080
    private const val MAX_BMP_HEIGHT_PX = 720
    private const val RENDER_SCALE = 2.6f

    private val PROVIDER_MAP: List<Pair<WidgetType, Class<out AppWidgetProvider>>> = listOf(
        WidgetType.WEATHER_ALERTS to WeatherAlertsWidgetProvider::class.java,
        WidgetType.NAVIGATION_MAP to NavigationMapWidgetProvider::class.java,
        WidgetType.AI_RAM_STATUS to AiRamWidgetProvider::class.java,
        WidgetType.LAN_SERVER_QR to LanServerQrWidgetProvider::class.java,
        WidgetType.FIELD_TOOLS_SOS to FieldToolsSosWidgetProvider::class.java,
        WidgetType.LIBRARY_DOWNLOADS to LibraryDownloadsWidgetProvider::class.java
    )

    fun providerClassFor(type: WidgetType): Class<out AppWidgetProvider> =
        PROVIDER_MAP.first { it.first == type }.second

    fun countPinnedForType(context: Context, type: WidgetType): Int {
        val mgr = AppWidgetManager.getInstance(context) ?: return 0
        val cn = ComponentName(context, providerClassFor(type))
        return runCatching { mgr.getAppWidgetIds(cn)?.size ?: 0 }.getOrDefault(0)
    }

    fun countTotalPinned(context: Context): Int =
        WidgetType.entries.sumOf { countPinnedForType(context, it) }

    fun refreshAll(context: Context) {
        val mgr = AppWidgetManager.getInstance(context) ?: return
        val snapshot = WidgetSnapshotStore.load(context)
        for ((type, clazz) in PROVIDER_MAP) {
            val ids = runCatching { mgr.getAppWidgetIds(ComponentName(context, clazz)) }.getOrNull() ?: continue
            if (ids.isEmpty()) continue
            ids.forEach { id ->
                val (wPx, hPx) = resolveWidgetPixelSize(context, mgr, id, type)
                val rv = buildRemoteViews(context, type, snapshot, widthPx = wPx, heightPx = hPx)
                runCatching { mgr.updateAppWidget(id, rv) }
            }
        }
    }

    fun updateIds(context: Context, mgr: AppWidgetManager, type: WidgetType, ids: IntArray) {
        val snapshot = WidgetSnapshotStore.load(context)
        ids.forEach { id ->
            val (wPx, hPx) = resolveWidgetPixelSize(context, mgr, id, type)
            val rv = buildRemoteViews(context, type, snapshot, widthPx = wPx, heightPx = hPx)
            runCatching { mgr.updateAppWidget(id, rv) }
        }
    }

    fun resolveWidgetPixelSize(
        context: Context,
        mgr: AppWidgetManager,
        appWidgetId: Int,
        type: WidgetType
    ): Pair<Int, Int> {
        val fallbackW = 340f
        val fallbackH = if (type == WidgetType.LAN_SERVER_QR) 172f else 92f
        val opts = runCatching { mgr.getAppWidgetOptions(appWidgetId) }.getOrNull()
        val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        var widthDp = 0f
        var heightDp = 0f

        if (opts != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                @Suppress("DEPRECATION")
                val sizes = opts.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
                if (!sizes.isNullOrEmpty()) {
                    val chosen = if (sizes.size == 1) {
                        sizes.first()
                    } else if (isLandscape) {
                        sizes.maxByOrNull { it.width } ?: sizes.first()
                    } else {
                        sizes.minByOrNull { it.width } ?: sizes.first()
                    }
                    widthDp = chosen.width
                    heightDp = chosen.height
                }
            }
            if (widthDp <= 0f || heightDp <= 0f) {
                val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).toFloat()
                val maxW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0).toFloat()
                val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0).toFloat()
                val maxH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).toFloat()
                if (isLandscape && maxW > 0f && minH > 0f) {
                    widthDp = maxW
                    heightDp = minH
                } else if (minW > 0f && maxH > 0f) {
                    widthDp = minW
                    heightDp = maxH
                } else if (minW > 0f && minH > 0f) {
                    widthDp = minW
                    heightDp = minH
                }
            }
        }

        val finalWDp = if (widthDp > 40f) widthDp else fallbackW
        val finalHDp = if (heightDp > 40f) heightDp else fallbackH
        return computeScaledPixelBounds(finalWDp, finalHDp)
    }

    /**
     * Converts launcher dp dimensions into crisp bitmap pixels while preserving
     * exact aspect ratio and staying safely inside RemoteViews binder limits.
     */
    fun computeScaledPixelBounds(widthDp: Float, heightDp: Float): Pair<Int, Int> {
        var w = widthDp.coerceAtLeast(110f) * RENDER_SCALE
        var h = heightDp.coerceAtLeast(52f) * RENDER_SCALE
        val scaleDown = minOf(1f, MAX_BMP_WIDTH_PX / w, MAX_BMP_HEIGHT_PX / h)
        w *= scaleDown
        h *= scaleDown
        return w.roundToInt().coerceAtLeast(280) to h.roundToInt().coerceAtLeast(120)
    }

    fun requestPin(context: Context, type: WidgetType): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val mgr = AppWidgetManager.getInstance(context) ?: return false
        if (!mgr.isRequestPinAppWidgetSupported) return false
        val cn = ComponentName(context, providerClassFor(type))
        val snapshot = WidgetSnapshotStore.load(context)
        val previewW = 960
        val previewH = if (type == WidgetType.LAN_SERVER_QR) 480 else 270
        val previewBundle = Bundle().apply {
            putParcelable(
                AppWidgetManager.EXTRA_APPWIDGET_PREVIEW,
                buildRemoteViews(context, type, snapshot, widthPx = previewW, heightPx = previewH)
            )
        }
        return runCatching {
            mgr.requestPinAppWidget(cn, previewBundle, null)
        }.getOrDefault(false)
    }

    private fun launchPendingIntent(
        context: Context,
        requestCode: Int,
        targetTab: String,
        openWeather: Boolean = false,
        toolId: String? = null,
        openQr: Boolean = false,
        docId: Long = 0L
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_WIDGET_TARGET, targetTab)
            putExtra(EXTRA_WIDGET_OPEN_WEATHER, openWeather)
            if (toolId != null) putExtra(EXTRA_WIDGET_TOOL_ID, toolId)
            if (openQr) putExtra(EXTRA_WIDGET_OPEN_QR, true)
            if (docId > 0L) putExtra(EXTRA_WIDGET_DOC_ID, docId)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun buildRemoteViews(
        context: Context,
        type: WidgetType,
        snapshot: WidgetSnapshot,
        widthPx: Int = 960,
        heightPx: Int = if (type == WidgetType.LAN_SERVER_QR) 480 else 270
    ): RemoteViews {
        val liveSnapshot = WidgetSnapshotStore.withLiveClock(snapshot)
        val theme = WidgetSnapshotStore.loadTheme(context)
        val palette = if (theme == WidgetTheme.MATERIAL_YOU) MaterialYouPalette.resolve(context) else null
        val bmp = WidgetBitmapArtist.renderWidget(
            type = type,
            snapshot = liveSnapshot,
            widthPx = widthPx,
            heightPx = heightPx,
            theme = theme,
            materialPalette = palette,
            context = context
        )
        val isTall = (heightPx.toFloat() / widthPx.toFloat()) > WidgetBitmapArtist.TALL_ASPECT_THRESHOLD
        return when (type) {
            WidgetType.LAN_SERVER_QR -> {
                val layoutRes = if (isTall) R.layout.widget_server_qr_tall_layout else R.layout.widget_server_qr_layout
                RemoteViews(context.packageName, layoutRes).apply {
                    setImageViewBitmap(R.id.widget_banner_image, bmp)
                    val toggleIntent = Intent(context, LanServerQrWidgetProvider::class.java).apply {
                        action = ACTION_WIDGET_TOGGLE_SERVER
                    }
                    val togglePi = PendingIntent.getBroadcast(
                        context,
                        9101,
                        toggleIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    setOnClickPendingIntent(R.id.widget_btn_toggle_server, togglePi)
                    setOnClickPendingIntent(
                        R.id.widget_btn_open_hub,
                        launchPendingIntent(context, 9102, targetTab = "WIDGETS")
                    )
                    setOnClickPendingIntent(
                        R.id.widget_btn_open_qr,
                        launchPendingIntent(context, 9103, targetTab = "WIDGETS", openQr = true)
                    )
                }
            }
            WidgetType.FIELD_TOOLS_SOS -> {
                val slotIds = WidgetSnapshotStore.normalizeToolIds(snapshot.selectedToolIds)
                val slotViewIds = listOf(
                    R.id.widget_tool_compass,
                    R.id.widget_tool_sos,
                    R.id.widget_tool_barometer,
                    R.id.widget_tool_all
                )
                RemoteViews(context.packageName, R.layout.widget_tools_layout).apply {
                    setImageViewBitmap(R.id.widget_banner_image, bmp)
                    slotViewIds.forEachIndexed { idx, viewId ->
                        val tid = slotIds.getOrElse(idx) { WidgetPreferences.TOOL_ID_ALL }
                        val resolvedTool = tid.takeIf { it != WidgetPreferences.TOOL_ID_ALL }
                        setOnClickPendingIntent(
                            viewId,
                            launchPendingIntent(context, 9201 + idx, targetTab = "TOOLKIT", toolId = resolvedTool)
                        )
                    }
                }
            }
            WidgetType.LIBRARY_DOWNLOADS -> {
                if (snapshot.pinnedLibraryItems.isNotEmpty()) {
                    val activeItem = snapshot.pinnedLibraryItems[
                        snapshot.libraryCarouselIndex.coerceIn(0, snapshot.pinnedLibraryItems.lastIndex)
                    ]
                    RemoteViews(context.packageName, R.layout.widget_library_layout).apply {
                        setImageViewBitmap(R.id.widget_banner_image, bmp)
                        val prevPi = PendingIntent.getBroadcast(
                            context,
                            9301,
                            Intent(context, LibraryDownloadsWidgetProvider::class.java).apply { action = ACTION_LIBRARY_PREV },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        val nextPi = PendingIntent.getBroadcast(
                            context,
                            9302,
                            Intent(context, LibraryDownloadsWidgetProvider::class.java).apply { action = ACTION_LIBRARY_NEXT },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        setOnClickPendingIntent(R.id.widget_lib_prev, prevPi)
                        setOnClickPendingIntent(R.id.widget_lib_next, nextPi)
                        setOnClickPendingIntent(
                            R.id.widget_lib_open,
                            launchPendingIntent(
                                context,
                                9303,
                                targetTab = if (activeItem.kind == "PACK") "PACKS" else "LIBRARY",
                                docId = activeItem.docId
                            )
                        )
                    }
                } else {
                    RemoteViews(context.packageName, R.layout.widget_banner_layout).apply {
                        setImageViewBitmap(R.id.widget_banner_image, bmp)
                        setOnClickPendingIntent(
                            R.id.widget_root,
                            launchPendingIntent(context, 9000 + type.ordinal, targetTab = type.targetTab)
                        )
                    }
                }
            }
            else -> {
                RemoteViews(context.packageName, R.layout.widget_banner_layout).apply {
                    setImageViewBitmap(R.id.widget_banner_image, bmp)
                    setOnClickPendingIntent(
                        R.id.widget_root,
                        launchPendingIntent(
                            context = context,
                            requestCode = 9000 + type.ordinal,
                            targetTab = type.targetTab,
                            openWeather = type.defaultOpenWeather
                        )
                    )
                }
            }
        }
    }
}

open class BaseCampoLibreWidgetProvider(private val type: WidgetType) : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        CampoLibreWidgetUpdater.updateIds(context, appWidgetManager, type, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        CampoLibreWidgetUpdater.updateIds(context, appWidgetManager, type, intArrayOf(appWidgetId))
    }
}

class WeatherAlertsWidgetProvider : BaseCampoLibreWidgetProvider(WidgetType.WEATHER_ALERTS)
class NavigationMapWidgetProvider : BaseCampoLibreWidgetProvider(WidgetType.NAVIGATION_MAP)
class AiRamWidgetProvider : BaseCampoLibreWidgetProvider(WidgetType.AI_RAM_STATUS)
class FieldToolsSosWidgetProvider : BaseCampoLibreWidgetProvider(WidgetType.FIELD_TOOLS_SOS)
class LibraryDownloadsWidgetProvider : BaseCampoLibreWidgetProvider(WidgetType.LIBRARY_DOWNLOADS) {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            CampoLibreWidgetUpdater.ACTION_LIBRARY_PREV -> {
                WidgetSnapshotStore.cycleLibraryCarousel(context.applicationContext, -1)
                CampoLibreWidgetUpdater.refreshAll(context.applicationContext)
                return
            }
            CampoLibreWidgetUpdater.ACTION_LIBRARY_NEXT -> {
                WidgetSnapshotStore.cycleLibraryCarousel(context.applicationContext, +1)
                CampoLibreWidgetUpdater.refreshAll(context.applicationContext)
                return
            }
        }
        super.onReceive(context, intent)
    }
}

class LanServerQrWidgetProvider : BaseCampoLibreWidgetProvider(WidgetType.LAN_SERVER_QR) {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == CampoLibreWidgetUpdater.ACTION_WIDGET_TOGGLE_SERVER) {
            // Headless background start/stop via NomadServerService — never opens MainActivity
            NomadServerService.toggleFromWidget(context.applicationContext)
            return
        }
        super.onReceive(context, intent)
    }
}
