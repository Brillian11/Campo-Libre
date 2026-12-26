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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Anchor
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.BorderAll
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.DirectionsBoat
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Museum
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TempleBuddhist
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.CustomTileLayer
import com.example.core.MapPoiCategory
import com.example.core.MapStyleFactory
import com.example.core.MapStyleMode
import com.example.ui.theme.MonoFontFamily

private data class MapLayerPreviewOption(
    val mode: MapStyleMode,
    val title: String,
    val previewResId: Int? = null,
    val badgeText: String? = null
)

private val MapLayerPreviewOptions = listOf(
    MapLayerPreviewOption(
        mode = MapStyleMode.STREET,
        title = "Street",
        previewResId = R.drawable.img_map_preview_street_1797833047807
    ),
    MapLayerPreviewOption(
        mode = MapStyleMode.SATELLITE,
        title = "Satellite",
        previewResId = R.drawable.img_map_preview_satellite_1798069339593
    ),
    MapLayerPreviewOption(
        mode = MapStyleMode.HYBRID,
        title = "Hybrid",
        previewResId = null,
        badgeText = "HYB"
    ),
    MapLayerPreviewOption(
        mode = MapStyleMode.LIVE_SAT,
        title = "Live Sat",
        previewResId = null,
        badgeText = "LIVE"
    ),
    MapLayerPreviewOption(
        mode = MapStyleMode.TERRAIN_3D,
        title = "3D Map",
        previewResId = null,
        badgeText = "3D"
    ),
    MapLayerPreviewOption(
        mode = MapStyleMode.TOPO,
        title = "Topo",
        previewResId = R.drawable.img_map_preview_topo_1797833428816
    ),
    MapLayerPreviewOption(
        mode = MapStyleMode.CYCLING,
        title = "Trails",
        previewResId = null
    ),
    MapLayerPreviewOption(
        mode = MapStyleMode.NAUTICAL,
        title = "Marine",
        previewResId = null
    ),
    MapLayerPreviewOption(
        mode = MapStyleMode.NIGHT_LIGHTS,
        title = "Night Lights",
        previewResId = null
    ),
    MapLayerPreviewOption(
        mode = MapStyleMode.DARK,
        title = "Dark",
        previewResId = R.drawable.img_map_preview_dark_1797833053394
    )
)

/**
 * Compact Map type bottom sheet with:
 * - Horizontally scrollable base map previews (Street, Satellite, NASA Live Sat,
 *   3D Terrain, Topo, Trails, Marine, Night Lights, Dark) + inline custom XYZ tiles + "+ Add XYZ"
 * - Previous-day preview strip when Live Sat is selected
 * - Map details toggles (Waypoints, Tracks, 3D Tilt, Borders)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapLayersSheet(
    currentStyle: MapStyleMode,
    liveSatDaysAgo: Int = 1,
    onSelectLiveSatDaysAgo: (Int) -> Unit = {},
    showPinsLayer: Boolean,
    showSavedTracksLayer: Boolean,
    isTilted3D: Boolean,
    showOfflineBorders: Boolean = true,
    showTrafficLayer: Boolean = false,
    onToggleTrafficLayer: () -> Unit = {},
    enabledPoiCategories: Set<MapPoiCategory> = emptySet(),
    onTogglePoiCategory: (MapPoiCategory) -> Unit = {},
    onSetAllPoiCategories: (Set<MapPoiCategory>) -> Unit = {},
    savedRegionsCount: Int,
    recommendDarkMap: Boolean = false,
    customLayers: List<CustomTileLayer> = emptyList(),
    activeCustomLayerId: String? = null,
    voiceEnabled: Boolean = true,
    autoRerouteEnabled: Boolean = true,
    pipAutoEnterEnabled: Boolean = true,
    wakeOnTurnEnabled: Boolean = true,
    onSelectStyle: (MapStyleMode) -> Unit,
    onSelectCustomLayer: (CustomTileLayer) -> Unit = {},
    onAddCustomLayer: () -> Unit = {},
    onEditCustomLayer: (CustomTileLayer) -> Unit = {},
    onDeleteCustomLayer: (CustomTileLayer) -> Unit = {},
    onTogglePinsLayer: () -> Unit,
    onToggleSavedTracksLayer: () -> Unit,
    onToggleTilted3D: () -> Unit,
    onToggleOfflineBorders: () -> Unit = {},
    onToggleVoice: () -> Unit = {},
    onToggleAutoReroute: () -> Unit = {},
    onTogglePipAutoEnter: () -> Unit = {},
    onToggleWakeOnTurn: () -> Unit = {},
    onOpenOfflineSelector: () -> Unit,
    onOpenSavedOfflineAreas: () -> Unit,
    weatherSummaryLabel: String = "",
    onOpenWeatherLayers: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    @Suppress("UNUSED_EXPRESSION") savedRegionsCount
    @Suppress("UNUSED_EXPRESSION") voiceEnabled
    @Suppress("UNUSED_EXPRESSION") autoRerouteEnabled
    @Suppress("UNUSED_EXPRESSION") pipAutoEnterEnabled
    @Suppress("UNUSED_EXPRESSION") wakeOnTurnEnabled
    @Suppress("UNUSED_EXPRESSION") onToggleVoice
    @Suppress("UNUSED_EXPRESSION") onToggleAutoReroute
    @Suppress("UNUSED_EXPRESSION") onTogglePipAutoEnter
    @Suppress("UNUSED_EXPRESSION") onToggleWakeOnTurn
    @Suppress("UNUSED_EXPRESSION") onOpenOfflineSelector
    @Suppress("UNUSED_EXPRESSION") onOpenSavedOfflineAreas
    @Suppress("UNUSED_EXPRESSION") weatherSummaryLabel
    @Suppress("UNUSED_EXPRESSION") onOpenWeatherLayers

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tileWidth = 86.dp
    val livePreviewUrl = remember(liveSatDaysAgo) {
        MapStyleFactory.liveSatPreviewTileUrl(liveSatDaysAgo)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Clean header without description
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Map type",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_map_layers_sheet")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close map type"
                    )
                }
            }

            // Horizontally scrollable Map type strip: built-in layers + saved custom XYZ + Add XYZ tile
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                MapLayerPreviewOptions.forEach { option ->
                    val selected = option.mode == currentStyle
                    Column(
                        modifier = Modifier
                            .width(tileWidth)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectStyle(option.mode) }
                            .padding(vertical = 2.dp)
                            .testTag("layer_preview_${option.mode.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(14.dp)
                                )
                        ) {
                            when {
                                option.previewResId != null -> {
                                    Image(
                                        painter = painterResource(id = option.previewResId),
                                        contentDescription = "${option.title} map preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                option.mode == MapStyleMode.HYBRID -> {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        Image(
                                            painter = painterResource(id = R.drawable.img_map_preview_satellite_1798069339593),
                                            contentDescription = "Hybrid satellite and street map preview",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val road = Color(0xE6FEF08A)
                                            val street = Color(0xCCFFFFFF)
                                            drawLine(
                                                color = road,
                                                start = Offset(0f, size.height * 0.34f),
                                                end = Offset(size.width, size.height * 0.62f),
                                                strokeWidth = 5f
                                            )
                                            drawLine(
                                                color = street,
                                                start = Offset(size.width * 0.28f, 0f),
                                                end = Offset(size.width * 0.56f, size.height),
                                                strokeWidth = 3f
                                            )
                                            drawLine(
                                                color = street,
                                                start = Offset(size.width * 0.72f, 0f),
                                                end = Offset(size.width * 0.44f, size.height),
                                                strokeWidth = 2.5f
                                            )
                                            drawLine(
                                                color = street,
                                                start = Offset(0f, size.height * 0.72f),
                                                end = Offset(size.width, size.height * 0.24f),
                                                strokeWidth = 2.5f
                                            )
                                        }
                                    }
                                }
                                option.mode == MapStyleMode.LIVE_SAT -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(Color(0xFF0A192F), Color(0xFF102A43), Color(0xFF081426))
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AsyncImage(
                                            model = livePreviewUrl,
                                            contentDescription = "Live satellite feed preview",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color(0x66061121)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.SatelliteAlt,
                                                contentDescription = "Live satellite",
                                                tint = Color(0xFFE0F2FE),
                                                modifier = Modifier.size(30.dp)
                                            )
                                        }
                                    }
                                }
                                option.mode == MapStyleMode.TERRAIN_3D -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(Color(0xFF1E3A5F), Color(0xFF2D5A3D), Color(0xFF1E293B))
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.img_map_preview_satellite_1798069339593),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            alpha = 0.65f,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.ViewInAr,
                                            contentDescription = "3D terrain map",
                                            tint = Color.White,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                }
                                option.mode == MapStyleMode.CYCLING -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(Color(0xFF14532D), Color(0xFF166534), Color(0xFF365314))
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DirectionsBike,
                                            contentDescription = "Trails & cycling map",
                                            tint = Color(0xFFBBF7D0),
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                }
                                option.mode == MapStyleMode.NAUTICAL -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(Color(0xFF0C4A6E), Color(0xFF0369A1), Color(0xFF083344))
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Anchor,
                                            contentDescription = "Marine & nautical map",
                                            tint = Color(0xFFE0F2FE),
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                }
                                option.mode == MapStyleMode.NIGHT_LIGHTS -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color(0xFF030712)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val glow = Color(0xFFFBBF24)
                                            val pts = listOf(
                                                Offset(size.width * 0.28f, size.height * 0.36f) to 14f,
                                                Offset(size.width * 0.62f, size.height * 0.32f) to 18f,
                                                Offset(size.width * 0.48f, size.height * 0.62f) to 12f,
                                                Offset(size.width * 0.74f, size.height * 0.68f) to 15f,
                                                Offset(size.width * 0.22f, size.height * 0.72f) to 9f
                                            )
                                            pts.forEach { (center, r) ->
                                                drawCircle(color = glow.copy(alpha = 0.22f), radius = r * 1.9f, center = center)
                                                drawCircle(color = glow.copy(alpha = 0.75f), radius = r * 0.6f, center = center)
                                            }
                                        }
                                        Icon(
                                            imageVector = Icons.Rounded.NightsStay,
                                            contentDescription = "Earth at night lights map",
                                            tint = Color(0xFFFEF3C7),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }

                            if (option.badgeText != null && !selected) {
                                Surface(
                                    color = if (option.mode == MapStyleMode.LIVE_SAT) Color(0xE6DC2626)
                                    else Color(0xCC0F172A),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(5.dp)
                                ) {
                                    Text(
                                        text = option.badgeText,
                                        fontFamily = MonoFontFamily,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }

                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(5.dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected layer",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            } else if (recommendDarkMap && option.mode == MapStyleMode.DARK) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(4.dp)
                                ) {
                                    Text(
                                        text = "Night",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = option.title,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Inline saved custom XYZ layer tiles
                customLayers.forEach { layer ->
                    val active = currentStyle == MapStyleMode.CUSTOM && activeCustomLayerId == layer.id
                    Column(
                        modifier = Modifier
                            .width(tileWidth)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectCustomLayer(layer) }
                            .padding(vertical = 2.dp)
                            .testTag("custom_layer_row_${layer.id}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.surfaceContainerHighest,
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        )
                                    )
                                )
                                .border(
                                    width = if (active) 2.5.dp else 1.dp,
                                    color = if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(14.dp)
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = layer.name,
                                tint = if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(28.dp)
                                    .align(Alignment.Center)
                            )
                            if (active) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(5.dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected layer",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .background(Color.Black.copy(alpha = 0.42f)),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onEditCustomLayer(layer) }
                                        .padding(vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit ${layer.name}",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onDeleteCustomLayer(layer) }
                                        .padding(vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete ${layer.name}",
                                        tint = Color(0xFFFF8A80),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = layer.name,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Inline "+ Add XYZ" tile card at end of horizontal carousel
                Column(
                    modifier = Modifier
                        .width(tileWidth)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onAddCustomLayer() }
                        .padding(vertical = 2.dp)
                        .testTag("add_custom_tile_layer_button"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .border(
                                width = 1.5.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(14.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add custom XYZ layer",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    Text(
                        text = "Add XYZ",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (currentStyle == MapStyleMode.LIVE_SAT) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Satellite feed preview",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = MapStyleFactory.liveSatDateIso(liveSatDaysAgo),
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        (0..6).forEach { daysAgo ->
                            val isSelected = daysAgo == liveSatDaysAgo
                            val dayNum = remember(daysAgo) { MapStyleFactory.liveSatDayNumber(daysAgo) }
                            val monthShort = remember(daysAgo) { MapStyleFactory.liveSatMonthShort(daysAgo) }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .width(74.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectLiveSatDaysAgo(daysAgo) }
                                    .testTag("live_sat_day_$daysAgo")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                Brush.linearGradient(
                                                    if (isSelected) listOf(Color(0xFF1E3A5F), Color(0xFF0F172A))
                                                    else listOf(Color(0xFF0A192F), Color(0xFF061121))
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SatelliteAlt,
                                            contentDescription = null,
                                            tint = Color(0xFF38BDF8).copy(alpha = 0.25f),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(3.dp)
                                                .size(12.dp)
                                        )
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = monthShort,
                                                fontFamily = MonoFontFamily,
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                                else Color(0xFF93C5FD).copy(alpha = 0.85f),
                                                maxLines = 1
                                            )
                                            Text(
                                                text = dayNum,
                                                fontFamily = MonoFontFamily,
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    Text(
                                        text = MapStyleFactory.liveSatShortLabel(daysAgo),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Map details (kept, without description)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Map details",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MapDetailToggleTile(
                        label = "Waypoints",
                        icon = Icons.Rounded.Place,
                        active = showPinsLayer,
                        onClick = onTogglePinsLayer,
                        testTag = "toggle_layer_waypoints",
                        modifier = Modifier.width(82.dp)
                    )
                    MapDetailToggleTile(
                        label = "Tracks",
                        icon = Icons.Rounded.Route,
                        active = showSavedTracksLayer,
                        onClick = onToggleSavedTracksLayer,
                        testTag = "toggle_layer_tracks",
                        modifier = Modifier.width(82.dp)
                    )
                    MapDetailToggleTile(
                        label = "3D Tilt",
                        icon = Icons.Rounded.Terrain,
                        active = isTilted3D,
                        onClick = onToggleTilted3D,
                        testTag = "toggle_layer_3d_tilt",
                        modifier = Modifier.width(82.dp)
                    )
                    MapDetailToggleTile(
                        label = "Borders",
                        icon = Icons.Rounded.BorderAll,
                        active = showOfflineBorders,
                        onClick = onToggleOfflineBorders,
                        testTag = "toggle_layer_offline_borders",
                        modifier = Modifier.width(82.dp)
                    )
                    MapDetailToggleTile(
                        label = "Traffic",
                        icon = Icons.Rounded.Traffic,
                        active = showTrafficLayer,
                        onClick = onToggleTrafficLayer,
                        testTag = "toggle_layer_traffic",
                        modifier = Modifier.width(82.dp)
                    )
                }
            }

            // Places & Landmarks (OpenStreetMap Overpass live POI categories)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (enabledPoiCategories.isEmpty()) "Places & Landmarks"
                        else "Places & Landmarks (${enabledPoiCategories.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val allSelected = enabledPoiCategories.size == MapPoiCategory.entries.size
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    onSetAllPoiCategories(
                                        if (allSelected) emptySet() else MapPoiCategory.entries.toSet()
                                    )
                                }
                                .testTag("poi_toggle_all_button")
                        ) {
                            Text(
                                text = if (allSelected) "Clear" else "Show All",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        if (enabledPoiCategories.isNotEmpty() && !allSelected) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onSetAllPoiCategories(emptySet()) }
                                    .testTag("poi_clear_all_button")
                            ) {
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MapPoiCategory.entries.forEach { cat ->
                        val active = cat in enabledPoiCategories
                        val accentColor = remember(cat.badgeHex) {
                            Color(android.graphics.Color.parseColor(cat.badgeHex))
                        }
                        MapPoiToggleTile(
                            label = cat.label,
                            icon = poiCategoryIcon(cat),
                            accentColor = accentColor,
                            active = active,
                            onClick = { onTogglePoiCategory(cat) },
                            testTag = "toggle_poi_${cat.name.lowercase()}",
                            modifier = Modifier.width(80.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MapPoiToggleTile(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = if (active) accentColor.copy(alpha = 0.22f)
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = if (active) 1.5.dp else 1.dp,
            color = if (active) accentColor else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 10.sp
                ),
                color = if (active) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun MapDetailToggleTile(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = if (active) 1.5.dp else 1.dp,
            color = if (active) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
