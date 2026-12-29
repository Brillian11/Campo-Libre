package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.NomadQrEncoder
import com.example.ui.components.FieldToolId
import com.example.ui.theme.MonoFontFamily
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PinDrop
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.core.content.ContextCompat
import com.example.core.NomadServerService
import com.example.core.SharedFieldServerHost
import com.example.data.db.FieldPinEntity
import com.example.data.db.KnowledgeDocEntity
import com.example.data.db.PackEntryEntity
import com.example.widgets.CampoLibreWidgetUpdater
import com.example.widgets.MaterialYouPalette
import com.example.widgets.WidgetBitmapArtist
import com.example.widgets.WidgetCategory
import com.example.widgets.WidgetCoverLoader
import com.example.widgets.WidgetPreferences
import com.example.widgets.WidgetSnapshot
import com.example.widgets.WidgetSnapshotStore
import com.example.widgets.WidgetTheme
import com.example.widgets.WidgetType
import com.example.widgets.WidgetWeatherStyle
import kotlinx.coroutines.launch

@Composable
fun WidgetsHubScreen(
    snapshot: WidgetSnapshot,
    pins: List<FieldPinEntity> = emptyList(),
    docs: List<KnowledgeDocEntity> = emptyList(),
    packs: List<PackEntryEntity> = emptyList(),
    initialShowQrDialog: Boolean = false,
    onBack: () -> Unit,
    onOpenWidgetTarget: (WidgetType) -> Unit,
    onToggleServer: () -> Unit,
    onOpenFieldTool: (FieldToolId?) -> Unit,
    onRefreshSnapshot: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedCategory by remember { mutableStateOf(WidgetCategory.ALL) }
    var selectedTheme by remember { mutableStateOf(WidgetSnapshotStore.loadTheme(context)) }
    val materialPalette = remember(selectedTheme, context.resources.configuration.uiMode) {
        MaterialYouPalette.resolve(context)
    }
    var showQrModal by remember(initialShowQrDialog) { mutableStateOf(initialShowQrDialog) }
    var showPinsDialog by remember { mutableStateOf(false) }
    var showToolsDialog by remember { mutableStateOf(false) }
    var showLibraryDialog by remember { mutableStateOf(false) }
    var hotspotAlwaysOn by remember { mutableStateOf(WidgetSnapshotStore.loadHotspotAlwaysOn(context)) }
    var refreshNonce by remember { mutableIntStateOf(0) }

    val hotspotPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            SharedFieldServerHost.setHotspotAlwaysOnPreferred(context, true)
            hotspotAlwaysOn = true
            onRefreshSnapshot()
            onNotify("Always-on hotspot enabled while server runs")
        } else {
            onNotify("Wi-Fi lock will stay active; allow Nearby Wi-Fi Devices for local hotspot")
        }
    }

    val pinnedTotal = remember(refreshNonce, snapshot.updatedAtMs) {
        CampoLibreWidgetUpdater.countTotalPinned(context)
    }

    val visibleWidgets = remember(selectedCategory) {
        if (selectedCategory == WidgetCategory.ALL) WidgetType.entries
        else WidgetType.entries.filter { it.category == selectedCategory }
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("widgets_hub_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("widgets_hub_back")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Widgets",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (pinnedTotal > 0) "$pinnedTotal pinned on home screen · Live preview" else "Live banners · Pin any widget to home screen",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = {
                                onRefreshSnapshot()
                                CampoLibreWidgetUpdater.refreshAll(context)
                                refreshNonce++
                                onNotify("All widgets refreshed")
                            },
                            modifier = Modifier.testTag("widgets_hub_refresh")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh all widgets"
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            // Widget Theme Switcher (Vibrant Gradients vs Android 17 Material You)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    WidgetTheme.entries.forEachIndexed { index, themeOption ->
                        val isSelected = selectedTheme == themeOption
                        SegmentedButton(
                            selected = isSelected,
                            onClick = {
                                if (selectedTheme != themeOption) {
                                    selectedTheme = themeOption
                                    WidgetSnapshotStore.saveTheme(context, themeOption)
                                    CampoLibreWidgetUpdater.refreshAll(context)
                                    refreshNonce++
                                    onNotify("Switched widgets to ${themeOption.label} theme")
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = WidgetTheme.entries.size
                            ),
                            icon = {
                                Icon(
                                    imageVector = if (themeOption == WidgetTheme.MATERIAL_YOU) {
                                        Icons.Rounded.Palette
                                    } else {
                                        Icons.Rounded.AutoAwesome
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.testTag("widget_theme_${themeOption.name.lowercase()}")
                        ) {
                            Text(themeOption.label, maxLines = 1)
                        }
                    }
                }
                Text(
                    text = if (selectedTheme == WidgetTheme.MATERIAL_YOU) {
                        "Matches Android 17 default widgets, dynamic wallpaper colors & dark mode"
                    } else {
                        "Vibrant rounded gradient banners with glowing layered artwork"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Category filter chips
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(WidgetCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label) },
                        modifier = Modifier.testTag("widgets_filter_${cat.name.lowercase()}")
                    )
                }
            }

            // Live banner / card feed
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp, top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                items(visibleWidgets, key = { it.id }) { type ->
                    val pinnedCount = remember(type, refreshNonce, snapshot.updatedAtMs) {
                        CampoLibreWidgetUpdater.countPinnedForType(context, type)
                    }
                    WidgetShowcaseCard(
                        type = type,
                        snapshot = snapshot,
                        theme = selectedTheme,
                        materialPalette = materialPalette,
                        pinnedCount = pinnedCount,
                        hotspotAlwaysOn = hotspotAlwaysOn,
                        onOpen = {
                            if (type == WidgetType.LAN_SERVER_QR) showQrModal = true
                            else onOpenWidgetTarget(type)
                        },
                        onPinToHome = {
                            val ok = CampoLibreWidgetUpdater.requestPin(context, type)
                            if (ok) {
                                refreshNonce++
                                onNotify("Confirm placement on your home screen")
                            } else {
                                onNotify("Long-press your home screen → Widgets → Campo Libre to add ${type.title}")
                            }
                        },
                        onToggleServer = onToggleServer,
                        onToggleHotspotAlwaysOn = { enabled ->
                            hotspotAlwaysOn = enabled
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.NEARBY_WIFI_DEVICES) != PackageManager.PERMISSION_GRANTED
                            ) {
                                SharedFieldServerHost.setHotspotAlwaysOnPreferred(context, true)
                                hotspotPermLauncher.launch(Manifest.permission.NEARBY_WIFI_DEVICES)
                            } else {
                                SharedFieldServerHost.setHotspotAlwaysOnPreferred(context, enabled)
                                onRefreshSnapshot()
                                onNotify(
                                    if (enabled) "Hotspot & Wi-Fi lock will stay always on while server runs"
                                    else "Local hotspot always-on disabled"
                                )
                            }
                        },
                        onShowQr = { showQrModal = true },
                        onOpenFieldTool = onOpenFieldTool,
                        onManagePins = { showPinsDialog = true },
                        onManageTools = { showToolsDialog = true },
                        onManageLibraryPins = { showLibraryDialog = true },
                        onCycleLibrary = { delta ->
                            WidgetSnapshotStore.cycleLibraryCarousel(context, delta)
                            CampoLibreWidgetUpdater.refreshAll(context)
                            onRefreshSnapshot()
                            refreshNonce++
                        }
                    )
                }
            }
        }
    }

    AnimatedVisibility(visible = showQrModal, enter = fadeIn(), exit = fadeOut()) {
        val qrBmp = remember(snapshot.serverUrl) {
            WidgetBitmapArtist.encodeQrBitmap(snapshot.serverUrl, 520)?.asImageBitmap()
        }
        AlertDialog(
            onDismissRequest = { showQrModal = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(if (snapshot.serverRunning) "Scan to Connect" else "LAN Field Server")
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (qrBmp != null) {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shadowElevation = 2.dp
                        ) {
                            Image(
                                bitmap = qrBmp,
                                contentDescription = "Scannable QR code for ${snapshot.serverUrl}",
                                modifier = Modifier
                                    .padding(12.dp)
                                    .size(220.dp)
                            )
                        }
                    } else {
                        Text(
                            text = "QR preview unavailable for this URL length.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = snapshot.serverUrl,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (snapshot.serverRunning) {
                            "Server is live on local Wi-Fi. Any browser can scan to read offline docs & maps."
                        } else {
                            "Server is currently stopped. Start it below to begin sharing over Wi-Fi."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onToggleServer,
                    modifier = Modifier.testTag("widget_qr_dialog_toggle_server")
                ) {
                    Text(if (snapshot.serverRunning) "Stop Server" else "Start Server")
                }
            },
            dismissButton = {
                TextButton(onClick = { showQrModal = false }) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Close")
                }
            }
        )
    }
    if (showPinsDialog) {
        val currentPrefs = remember(showPinsDialog) { WidgetSnapshotStore.loadPreferences(context) }
        WidgetPinsConfigDialog(
            pins = pins,
            initialSelectedIds = currentPrefs.selectedPinIds,
            onDismiss = { showPinsDialog = false },
            onSave = { selectedIds ->
                WidgetSnapshotStore.saveSelectedPinIds(context, selectedIds)
                showPinsDialog = false
                onRefreshSnapshot()
                refreshNonce++
                onNotify(if (selectedIds.isEmpty()) "Showing latest pinned locations automatically" else "Saved ${selectedIds.size} pinned location(s) to widget")
            }
        )
    }

    if (showToolsDialog) {
        val currentPrefs = remember(showToolsDialog) { WidgetSnapshotStore.loadPreferences(context) }
        WidgetToolsConfigDialog(
            initialToolIds = currentPrefs.selectedToolIds,
            onDismiss = { showToolsDialog = false },
            onSave = { selectedTools ->
                WidgetSnapshotStore.saveSelectedToolIds(context, selectedTools)
                showToolsDialog = false
                onRefreshSnapshot()
                refreshNonce++
                onNotify("Field Tools widget shortcuts updated")
            }
        )
    }

    if (showLibraryDialog) {
        val currentPrefs = remember(showLibraryDialog) { WidgetSnapshotStore.loadPreferences(context) }
        WidgetLibraryPinDialog(
            docs = docs,
            packs = packs,
            initialPinnedKeys = currentPrefs.pinnedLibraryKeys,
            onDismiss = { showLibraryDialog = false },
            onSave = { pinnedKeys ->
                WidgetSnapshotStore.savePinnedLibraryKeys(context, pinnedKeys)
                showLibraryDialog = false
                onRefreshSnapshot()
                refreshNonce++
                // Pre-cache PDF/EPUB covers on IO so home-screen carousel renders crisp cover art immediately
                scope.launch {
                    val refreshed = WidgetSnapshotStore.load(context)
                    refreshed.pinnedLibraryItems.forEach { item ->
                        WidgetCoverLoader.ensureCoverCached(context, item)
                    }
                    CampoLibreWidgetUpdater.refreshAll(context)
                    refreshNonce++
                }
                onNotify(if (pinnedKeys.isEmpty()) "Library carousel cleared" else "Pinned ${pinnedKeys.size}/3 asset(s) with covers")
            }
        )
    }
}

@Composable
private fun WidgetShowcaseCard(
    type: WidgetType,
    snapshot: WidgetSnapshot,
    theme: WidgetTheme,
    materialPalette: MaterialYouPalette,
    pinnedCount: Int,
    hotspotAlwaysOn: Boolean,
    onOpen: () -> Unit,
    onPinToHome: () -> Unit,
    onToggleServer: () -> Unit,
    onToggleHotspotAlwaysOn: (Boolean) -> Unit,
    onShowQr: () -> Unit,
    onOpenFieldTool: (FieldToolId?) -> Unit,
    onManagePins: () -> Unit,
    onManageTools: () -> Unit,
    onManageLibraryPins: () -> Unit,
    onCycleLibrary: (Int) -> Unit
) {
    val context = LocalContext.current
    val previewW = 960
    val previewH = if (type == WidgetType.LAN_SERVER_QR) 480 else 270
    val bannerBmp = remember(type, snapshot, theme, materialPalette) {
        WidgetBitmapArtist.renderWidget(
            type = type,
            snapshot = snapshot,
            widthPx = previewW,
            heightPx = previewH,
            theme = theme,
            materialPalette = materialPalette,
            context = context
        ).asImageBitmap()
    }
    val cornerRadius = if (theme == WidgetTheme.MATERIAL_YOU) 26.dp else 22.dp
    val glowColor = remember(type, snapshot.weatherStyle, snapshot.serverRunning, theme) {
        if (theme == WidgetTheme.MATERIAL_YOU) {
            Color.Black
        } else {
            when (type) {
                WidgetType.WEATHER_ALERTS -> when (snapshot.weatherStyle) {
                    WidgetWeatherStyle.SUNNY -> Color(0xFF1890FF)
                    WidgetWeatherStyle.PARTLY_CLOUDY -> Color(0xFF2575FC)
                    WidgetWeatherStyle.CLOUDY -> Color(0xFF527196)
                    WidgetWeatherStyle.CLOUDY_NIGHT -> Color(0xFF6366F1)
                    WidgetWeatherStyle.RAIN_STORM -> Color(0xFF00B894)
                    WidgetWeatherStyle.HAZARD -> Color(0xFFE11D48)
                }
                WidgetType.NAVIGATION_MAP -> Color(0xFF0284C7)
                WidgetType.AI_RAM_STATUS -> Color(0xFF6D28D9)
                WidgetType.LAN_SERVER_QR -> if (snapshot.serverRunning) Color(0xFF0EA5E9) else Color(0xFF334155)
                WidgetType.FIELD_TOOLS_SOS -> Color(0xFFEA580C)
                WidgetType.LIBRARY_DOWNLOADS -> Color(0xFF059669)
            }
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1f,
        animationSpec = spring(stiffness = 500f),
        label = "widget_banner_scale"
    )

    Column(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .aspectRatio(previewW.toFloat() / previewH.toFloat())
                .shadow(
                    elevation = if (theme == WidgetTheme.MATERIAL_YOU) 3.dp else 14.dp,
                    shape = RoundedCornerShape(cornerRadius),
                    ambientColor = glowColor.copy(alpha = if (theme == WidgetTheme.MATERIAL_YOU) 0.14f else 0.45f),
                    spotColor = glowColor.copy(alpha = if (theme == WidgetTheme.MATERIAL_YOU) 0.18f else 0.55f)
                )
                .clip(RoundedCornerShape(cornerRadius))
                .clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(
                        color = if (theme == WidgetTheme.MATERIAL_YOU) MaterialTheme.colorScheme.primary else Color.White
                    ),
                    onClick = onOpen
                )
                .testTag("widget_banner_${type.id}")
        ) {
            Image(
                bitmap = bannerBmp,
                contentDescription = "${type.title} live widget preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Action strip beneath the banner (clean, generous spacing, 48.dp touch targets)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = type.title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (pinnedCount > 0) "$pinnedCount on home · ${type.subtitle}" else type.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FilledTonalButton(
                onClick = onPinToHome,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("widget_pin_${type.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddToHomeScreen,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Add to Home", maxLines = 1)
            }
        }

        // Real inline action controls per widget type
        if (type == WidgetType.NAVIGATION_MAP) {
            OutlinedButton(
                onClick = onManagePins,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("widget_manage_pins_btn")
            ) {
                Icon(Icons.Rounded.PinDrop, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (snapshot.pinnedLocations.isEmpty()) "Manage Pinned Locations"
                    else "Manage Pins (${snapshot.pinnedLocations.size} shown)"
                )
            }
        }

        if (type == WidgetType.LAN_SERVER_QR) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onToggleServer,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (snapshot.serverRunning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("widget_server_toggle_btn")
                ) {
                    Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (snapshot.serverRunning) "Stop Server" else "Start Server")
                }
                OutlinedButton(
                    onClick = onShowQr,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("widget_server_qr_btn")
                ) {
                    Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("View QR")
                }
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Rounded.WifiTethering,
                        contentDescription = null,
                        tint = if (hotspotAlwaysOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Keep Hotspot Always On",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = when {
                                snapshot.hotspotActive && snapshot.hotspotSsid.isNotBlank() ->
                                    "Active · ${snapshot.hotspotSsid} (stays awake)"
                                snapshot.serverRunning && hotspotAlwaysOn ->
                                    "Wi-Fi & wake lock active while server runs"
                                else -> "Auto-keep local hotspot & Wi-Fi awake on start"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Switch(
                        checked = hotspotAlwaysOn,
                        onCheckedChange = onToggleHotspotAlwaysOn,
                        modifier = Modifier.testTag("widget_hotspot_always_on_switch")
                    )
                }
            }
        }

        if (type == WidgetType.FIELD_TOOLS_SOS) {
            val activeTools = WidgetSnapshotStore.normalizeToolIds(snapshot.selectedToolIds)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(activeTools) { tid ->
                    val toolEnum = FieldToolId.entries.firstOrNull { it.name == tid }
                    val label = WidgetSnapshotStore.resolveToolShortLabel(tid)
                    OutlinedButton(
                        onClick = { onOpenFieldTool(toolEnum) },
                        modifier = Modifier.testTag("widget_quick_${tid.lowercase()}")
                    ) {
                        Icon(
                            imageVector = toolEnum?.icon ?: Icons.Rounded.Construction,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(label)
                    }
                }
                item {
                    FilledTonalButton(
                        onClick = onManageTools,
                        modifier = Modifier.testTag("widget_manage_tools_btn")
                    ) {
                        Icon(Icons.Rounded.Construction, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Manage")
                    }
                }
            }
        }

        if (type == WidgetType.LIBRARY_DOWNLOADS) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onManageLibraryPins,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("widget_manage_library_pins_btn")
                ) {
                    Icon(Icons.Rounded.AutoStories, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pin Assets (${snapshot.pinnedLibraryItems.size}/${WidgetPreferences.MAX_LIBRARY_PINS})")
                }
                if (snapshot.pinnedLibraryItems.size > 1) {
                    IconButton(
                        onClick = { onCycleLibrary(-1) },
                        modifier = Modifier.testTag("widget_lib_preview_prev")
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous pinned cover")
                    }
                    IconButton(
                        onClick = { onCycleLibrary(+1) },
                        modifier = Modifier.testTag("widget_lib_preview_next")
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next pinned cover")
                    }
                }
            }
        }
    }
}
