package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.rounded.Anchor
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.GeoMath
import com.example.core.MapStyleMode
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import org.maplibre.android.geometry.LatLngBounds
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.tan

enum class OfflineMapLayer(
    val id: String,
    val label: String,
    val shortLabel: String,
    val styleUrl: String,
    val avgKbPerTile: Double,
    val description: String,
    val defaultMaxZoom: Int,
    val targetStyleMode: MapStyleMode
) {
    STREETS_PLACES(
        id = "streets_places",
        label = "Streets & Places",
        shortLabel = "Streets & Places",
        styleUrl = "https://tiles.openfreemap.org/styles/liberty",
        avgKbPerTile = 28.0,
        description = "Roads, trails, towns, water & place labels",
        defaultMaxZoom = 14,
        targetStyleMode = MapStyleMode.STREET
    ),
    DARK_VECTOR(
        id = "dark_vector",
        label = "Night Map & Places",
        shortLabel = "Dark Map",
        styleUrl = "https://tiles.openfreemap.org/styles/dark",
        avgKbPerTile = 26.0,
        description = "Low-glare dark roads, paths & place labels",
        defaultMaxZoom = 14,
        targetStyleMode = MapStyleMode.DARK
    ),
    TOPO_CONTOURS(
        id = "topo_contours",
        label = "Topo & Elevation",
        shortLabel = "Topo Contours",
        styleUrl = "asset://opentopomap_style.json",
        avgKbPerTile = 22.0,
        description = "SRTM elevation contours, peaks & hillshading",
        defaultMaxZoom = 13,
        targetStyleMode = MapStyleMode.TOPO
    ),
    SATELLITE_IMAGERY(
        id = "satellite_imagery",
        label = "Satellite Imagery",
        shortLabel = "Satellite",
        styleUrl = "asset://esri_satellite_style.json",
        avgKbPerTile = 32.0,
        description = "High-res aerial imagery snapshot",
        defaultMaxZoom = 14,
        targetStyleMode = MapStyleMode.SATELLITE
    ),
    HYBRID_MAP(
        id = "hybrid_map",
        label = "Hybrid (Sat + Streets)",
        shortLabel = "Hybrid",
        styleUrl = "asset://esri_hybrid_style.json",
        avgKbPerTile = 42.0,
        description = "Satellite imagery with street roads & place labels",
        defaultMaxZoom = 14,
        targetStyleMode = MapStyleMode.HYBRID
    ),
    TERRAIN_3D(
        id = "terrain_3d",
        label = "3D Terrain",
        shortLabel = "3D Map",
        styleUrl = "asset://terrain_3d_style.json",
        avgKbPerTile = 44.0,
        description = "Satellite imagery + AWS DEM elevation shading",
        defaultMaxZoom = 13,
        targetStyleMode = MapStyleMode.TERRAIN_3D
    ),
    CYCLING_TRAILS(
        id = "cycling_trails",
        label = "Trails & Cycling",
        shortLabel = "Trails",
        styleUrl = "asset://cyclosm_style.json",
        avgKbPerTile = 26.0,
        description = "CyclOSM trails, shelters, contours & bike routes",
        defaultMaxZoom = 15,
        targetStyleMode = MapStyleMode.CYCLING
    ),
    NAUTICAL_MARINE(
        id = "nautical_marine",
        label = "Marine & Nautical",
        shortLabel = "Marine",
        styleUrl = "asset://nautical_style.json",
        avgKbPerTile = 28.0,
        description = "Ocean bathymetry + OpenSeaMap seamarks",
        defaultMaxZoom = 13,
        targetStyleMode = MapStyleMode.NAUTICAL
    ),
    NIGHT_LIGHTS(
        id = "night_lights",
        label = "Night Lights",
        shortLabel = "Night Lights",
        styleUrl = "asset://night_lights_style.json",
        avgKbPerTile = 20.0,
        description = "NASA Black Marble light pollution map",
        defaultMaxZoom = 10,
        targetStyleMode = MapStyleMode.NIGHT_LIGHTS
    );

    companion object {
        fun fromStyleUrl(url: String?): OfflineMapLayer = when {
            url?.contains("terrain_3d") == true -> TERRAIN_3D
            url?.contains("cyclosm") == true -> CYCLING_TRAILS
            url?.contains("nautical") == true -> NAUTICAL_MARINE
            url?.contains("night_lights") == true -> NIGHT_LIGHTS
            url?.contains("hybrid") == true -> HYBRID_MAP
            url?.contains("satellite") == true || url?.contains("World_Imagery") == true -> SATELLITE_IMAGERY
            url?.contains("opentopomap") == true -> TOPO_CONTOURS
            url?.contains("/dark") == true -> DARK_VECTOR
            else -> STREETS_PLACES
        }

        fun fromIdOrStyleUrl(id: String?, url: String?): OfflineMapLayer =
            entries.firstOrNull { it.id == id } ?: fromStyleUrl(url)
    }
}

/**
 * Compact square thumbnail matching each map kind, displayed on the left
 * side of each saved offline map row.
 */
@Composable
fun OfflineMapKindThumbnail(
    layer: OfflineMapLayer,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        when (layer) {
            OfflineMapLayer.STREETS_PLACES -> Image(
                painter = painterResource(R.drawable.img_map_preview_street_1797833047807),
                contentDescription = layer.shortLabel,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            OfflineMapLayer.DARK_VECTOR -> Image(
                painter = painterResource(R.drawable.img_map_preview_dark_1797833053394),
                contentDescription = layer.shortLabel,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            OfflineMapLayer.TOPO_CONTOURS -> Image(
                painter = painterResource(R.drawable.img_map_preview_topo_1797833428816),
                contentDescription = layer.shortLabel,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            OfflineMapLayer.SATELLITE_IMAGERY -> Image(
                painter = painterResource(R.drawable.img_map_preview_satellite_1798069339593),
                contentDescription = layer.shortLabel,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            OfflineMapLayer.HYBRID_MAP -> {
                Image(
                    painter = painterResource(R.drawable.img_map_preview_satellite_1798069339593),
                    contentDescription = layer.shortLabel,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Icon(Icons.Rounded.Layers, contentDescription = null, tint = Color(0xFFFEF08A), modifier = Modifier.size(20.dp))
            }
            OfflineMapLayer.TERRAIN_3D -> {
                Image(
                    painter = painterResource(R.drawable.img_map_preview_satellite_1798069339593),
                    contentDescription = layer.shortLabel,
                    contentScale = ContentScale.Crop,
                    alpha = 0.72f,
                    modifier = Modifier.fillMaxSize()
                )
                Icon(Icons.Rounded.ViewInAr, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            OfflineMapLayer.CYCLING_TRAILS -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(listOf(Color(0xFF14532D), Color(0xFF166534)))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.DirectionsBike, contentDescription = null, tint = Color(0xFFBBF7D0), modifier = Modifier.size(22.dp))
                }
            }
            OfflineMapLayer.NAUTICAL_MARINE -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(listOf(Color(0xFF0C4A6E), Color(0xFF0369A1)))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Anchor, contentDescription = null, tint = Color(0xFFE0F2FE), modifier = Modifier.size(22.dp))
                }
            }
            OfflineMapLayer.NIGHT_LIGHTS -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF030712)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.NightsStay, contentDescription = null, tint = Color(0xFFFDE68A), modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

object OfflineMapEstimator {
    // Raised tile count limit (~2 million tiles per region) to support huge multi-GB offline layers.
    const val MAPLIBRE_SAFE_TILE_LIMIT = 2_000_000L

    fun todayVersionDate(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun estimateTiles(bounds: LatLngBounds, minZoom: Int, maxZoom: Int): Long {
        if (maxZoom < minZoom) return 0L
        val north = bounds.latitudeNorth.coerceIn(-85.0511, 85.0511)
        val south = bounds.latitudeSouth.coerceIn(-85.0511, 85.0511)
        val west = bounds.longitudeWest.coerceIn(-180.0, 180.0)
        val east = bounds.longitudeEast.coerceIn(-180.0, 180.0)
        var total = 0L
        for (z in minZoom..maxZoom) {
            val n = (1 shl z).toDouble()
            val xMin = floor(((west + 180.0) / 360.0) * n).toLong().coerceIn(0L, (1L shl z) - 1)
            val xMax = floor(((east + 180.0) / 360.0) * n).toLong().coerceIn(0L, (1L shl z) - 1)
            val yMin = floor(
                ((1.0 - ln(tan(Math.toRadians(north)) + 1.0 / cos(Math.toRadians(north))) / Math.PI) / 2.0) * n
            ).toLong().coerceIn(0L, (1L shl z) - 1)
            val yMax = floor(
                ((1.0 - ln(tan(Math.toRadians(south)) + 1.0 / cos(Math.toRadians(south))) / Math.PI) / 2.0) * n
            ).toLong().coerceIn(0L, (1L shl z) - 1)
            val dx = (xMax - xMin + 1).coerceAtLeast(1L)
            val dy = (yMax - yMin + 1).coerceAtLeast(1L)
            total += dx * dy
            if (total > 5_000_000L) return total
        }
        return total
    }

    fun estimateSizeMb(tilesPerLayer: Long, layers: Set<OfflineMapLayer>): Double {
        val totalKb = layers.sumOf { tilesPerLayer * it.avgKbPerTile }
        return totalKb / 1024.0
    }

    fun formatSizeMb(mb: Double): String = when {
        mb >= 1024.0 -> String.format(Locale.US, "%.2f GB", mb / 1024.0)
        mb < 1.0 -> String.format(Locale.US, "%.2f MB", mb.coerceAtLeast(0.05))
        mb >= 100.0 -> String.format(Locale.US, "%.0f MB", mb)
        else -> String.format(Locale.US, "%.1f MB", mb)
    }

    fun formatBytes(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return if (bytes <= 0L) "Size pending" else formatSizeMb(mb)
    }
}

/**
 * Rotating top-left compass showing the live orientation of the MapLibre camera.
 * Circle compass with bold "N" in the center, surrounded by a circular ring line
 * and a moving North arrow orbiting the ring as the user rotates the map.
 * Tap to snap the map back to North-up.
 */
@Composable
fun MapCompassButton(
    bearingDegrees: Float,
    onResetNorth: () -> Unit,
    modifier: Modifier = Modifier,
    showContainer: Boolean = true
) {
    val normalized = ((bearingDegrees % 360f) + 360f) % 360f
    val isNorth = normalized < 2f || normalized > 358f
    val northColor = Color(0xFFEF4444)
    val ringColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val accentRingColor = if (isNorth) ringColor else northColor.copy(alpha = 0.65f)

    val innerContent: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .clickable(onClick = onResetNorth),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val ringRadius = (size.minDimension / 2f) - 4.dp.toPx()

                // Circular compass ring line around the center N
                drawCircle(
                    color = accentRingColor,
                    radius = ringRadius,
                    style = Stroke(width = 1.75.dp.toPx())
                )

                // Moving North pointer arrow riding along the circular ring
                rotate(degrees = -normalized, pivot = Offset(cx, cy)) {
                    val tipY = cy - ringRadius - 3.5.dp.toPx()
                    val baseY = cy - ringRadius + 3.2.dp.toPx()
                    val halfBase = 4.2.dp.toPx()
                    val arrowPath = Path().apply {
                        moveTo(cx, tipY)
                        lineTo(cx - halfBase, baseY)
                        lineTo(cx + halfBase, baseY)
                        close()
                    }
                    drawPath(arrowPath, color = northColor)
                }
            }
            Text(
                text = "N",
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = if (isNorth) MaterialTheme.colorScheme.onSurface else northColor,
                maxLines = 1
            )
        }
    }

    if (showContainer) {
        Surface(
            modifier = modifier
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .testTag("map_compass_button"),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 4.dp
        ) {
            innerContent()
        }
    } else {
        Box(
            modifier = modifier
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .testTag("map_compass_button")
        ) {
            innerContent()
        }
    }
}

/**
 * Interactive Google-Maps-style offline area selection frame + multi-layer downloader panel.
 * Users pan/zoom the live map inside the bright window to mark the exact download bounds.
 */
@Composable
fun OfflineAreaSelectorOverlay(
    areaName: String,
    onAreaNameChange: (String) -> Unit,
    selectedLayers: Set<OfflineMapLayer>,
    onToggleLayer: (OfflineMapLayer) -> Unit,
    maxZoom: Int,
    onMaxZoomChange: (Int) -> Unit,
    estimatedTilesPerLayer: Long,
    estimatedSizeMb: Double,
    versionDate: String,
    isDownloading: Boolean,
    onFrameRectMeasured: (Rect) -> Unit,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val overLimit = estimatedTilesPerLayer > OfflineMapEstimator.MAPLIBRE_SAFE_TILE_LIMIT
    val totalTiles = estimatedTilesPerLayer * selectedLayers.size
    val canDownload = selectedLayers.isNotEmpty() && !overLimit && !isDownloading
    val scrimColor = Color.Black.copy(alpha = 0.46f)
    var topBandHeightPx by remember { mutableFloatStateOf(0f) }
    var cutoutSizePx by remember { mutableStateOf(Size.Zero) }

    LaunchedEffect(topBandHeightPx, cutoutSizePx) {
        val w = cutoutSizePx.width
        val h = cutoutSizePx.height
        if (w > 0f && h > 0f) {
            val frameW = (w * 0.86f).coerceAtLeast(160f)
            val frameH = (h * 0.86f).coerceAtLeast(120f)
            val left = (w - frameW) / 2f
            val top = topBandHeightPx + (h - frameH) / 2f
            onFrameRectMeasured(Rect(left, top, left + frameW, top + frameH))
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Top instructional pill band (shares seamless scrim with the rest of the frame)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(scrimColor)
                .onGloballyPositioned { coords ->
                    topBandHeightPx = coords.size.height.toFloat()
                }
                .padding(top = 12.dp, bottom = 10.dp, start = 16.dp, end = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                shadowElevation = 4.dp
            ) {
                Text(
                    text = "Pan & zoom map inside the box to mark download area",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        // Unobstructed flexible cutout window — always sits cleanly between top pill and bottom card!
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val frameWidth = (size.width * 0.86f).coerceAtLeast(160f)
                val frameHeight = (size.height * 0.86f).coerceAtLeast(120f)
                val left = (size.width - frameWidth) / 2f
                val top = (size.height - frameHeight) / 2f
                val cutout = Rect(left, top, left + frameWidth, top + frameHeight)

                val outer = Path().apply { addRect(Rect(Offset.Zero, size)) }
                val inner = Path().apply {
                    addRoundRect(RoundRect(cutout, CornerRadius(24f, 24f)))
                }
                val scrim = Path.combine(PathOperation.Difference, outer, inner)
                drawPath(scrim, color = scrimColor)

                // Dashed border around marked area
                drawRoundRect(
                    color = primaryColor,
                    topLeft = Offset(left, top),
                    size = Size(frameWidth, frameHeight),
                    cornerRadius = CornerRadius(24f, 24f),
                    style = Stroke(
                        width = 3.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f))
                    )
                )

                // Crisp corner brackets on all 4 corners (fully visible, never cropped)
                val cLen = 36f.coerceAtMost(frameHeight * 0.3f)
                val sw = 7f
                // Top-left
                drawLine(primaryColor, Offset(left, top + cLen), Offset(left, top), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(primaryColor, Offset(left, top), Offset(left + cLen, top), strokeWidth = sw, cap = StrokeCap.Round)
                // Top-right
                drawLine(primaryColor, Offset(cutout.right - cLen, top), Offset(cutout.right, top), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(primaryColor, Offset(cutout.right, top), Offset(cutout.right, top + cLen), strokeWidth = sw, cap = StrokeCap.Round)
                // Bottom-left
                drawLine(primaryColor, Offset(left, cutout.bottom - cLen), Offset(left, cutout.bottom), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(primaryColor, Offset(left, cutout.bottom), Offset(left + cLen, cutout.bottom), strokeWidth = sw, cap = StrokeCap.Round)
                // Bottom-right
                drawLine(primaryColor, Offset(cutout.right - cLen, cutout.bottom), Offset(cutout.right, cutout.bottom), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(primaryColor, Offset(cutout.right, cutout.bottom), Offset(cutout.right, cutout.bottom - cLen), strokeWidth = sw, cap = StrokeCap.Round)
            }

            // Invisible layout probe mirroring the exact cutout bounds in MapView coordinates
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        val next = Size(coords.size.width.toFloat(), coords.size.height.toFloat())
                        if (next != cutoutSizePx) {
                            cutoutSizePx = next
                        }
                    }
            )
        }

        // Bottom control sheet with horizontal slidable layer chips, zoom detail, estimated size & version date
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(scrimColor)
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 10.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Select Offline Map Layers",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "Data version: $versionDate (online snapshot)",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        val isLargeDownload = estimatedSizeMb >= 1024.0
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = when {
                                overLimit -> MaterialTheme.colorScheme.errorContainer
                                isLargeDownload -> NomadTheme.colors.warn.copy(alpha = 0.22f)
                                else -> NomadTheme.colors.okContainer
                            },
                            border = BorderStroke(
                                0.75.dp,
                                when {
                                    overLimit -> MaterialTheme.colorScheme.error
                                    isLargeDownload -> NomadTheme.colors.warn
                                    else -> NomadTheme.colors.ok
                                }
                            )
                        ) {
                            Text(
                                text = if (overLimit) "Exceeds cap"
                                else "~${OfflineMapEstimator.formatSizeMb(estimatedSizeMb)}",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = when {
                                    overLimit -> MaterialTheme.colorScheme.onErrorContainer
                                    isLargeDownload -> NomadTheme.colors.warn
                                    else -> NomadTheme.colors.ok
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Single-row horizontally slidable map type toggle chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OfflineMapLayer.entries.forEach { layer ->
                            val selected = layer in selectedLayers
                            FilterChip(
                                selected = selected,
                                onClick = { onToggleLayer(layer) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = when {
                                            selected -> Icons.Rounded.Check
                                            layer == OfflineMapLayer.TOPO_CONTOURS -> Icons.Rounded.Terrain
                                            layer == OfflineMapLayer.DARK_VECTOR -> Icons.Rounded.Layers
                                            else -> Icons.Rounded.Map
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = layer.shortLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag("offline_layer_chip_${layer.id}")
                            )
                        }
                    }

                // Detail / Zoom slider (supports up to Z17 for multi-GB offline layers)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val detailLabel = when (maxZoom) {
                        10 -> "Wide (Z10)"
                        11 -> "Overview (Z11)"
                        12 -> "Regional (Z12)"
                        13 -> "Trail (Z13)"
                        14 -> "Detailed (Z14)"
                        15 -> "High (Z15)"
                        16 -> "Ultra (Z16)"
                        else -> "Max (Z17)"
                    }
                    Text(
                        text = detailLabel,
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(106.dp)
                    )
                    Slider(
                        value = maxZoom.toFloat(),
                        onValueChange = { onMaxZoomChange(it.roundToInt().coerceIn(10, 17)) },
                        valueRange = 10f..17f,
                        steps = 6,
                        modifier = Modifier.weight(1f)
                    )
                }

                val isLargeDownload = estimatedSizeMb >= 1024.0
                val helperLine = remember(overLimit, selectedLayers, totalTiles, isLargeDownload) {
                    when {
                        selectedLayers.isEmpty() -> "Pick at least one layer to download."
                        overLimit -> "Area exceeds 2M tiles/layer — zoom in or lower max detail."
                        isLargeDownload -> "Large download (${selectedLayers.size} layers · ~$totalTiles tiles) — ensure enough free storage & Wi-Fi."
                        else -> "${selectedLayers.size} layer${if (selectedLayers.size == 1) "" else "s"} · ~$totalTiles tiles total · stored separately by map type"
                    }
                }
                Text(
                    text = helperLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        overLimit || selectedLayers.isEmpty() -> MaterialTheme.colorScheme.error
                        isLargeDownload -> NomadTheme.colors.warn
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )

                OutlinedTextField(
                    value = areaName,
                    onValueChange = onAreaNameChange,
                    label = { Text("Area Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("offline_area_name_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("cancel_offline_area_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Cancel")
                    }
                    Button(
                        onClick = onDownload,
                        enabled = canDownload,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("confirm_download_offline_area_button")
                    ) {
                        Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (canDownload) "Download (${OfflineMapEstimator.formatSizeMb(estimatedSizeMb)})"
                            else "Download",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                }
            }
        }
    }
}
