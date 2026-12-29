package com.example.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PinDrop
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.EmergencyCommsHelper
import com.example.core.FieldToolkitMath
import com.example.core.FxRatesState
import com.example.core.GnssSnapshot
import com.example.core.GpsFix
import com.example.core.IceMedicalProfile
import com.example.core.LocalAppStrings
import com.example.core.TravelCurrencyCatalog
import com.example.core.WorldClockCatalog
import com.example.data.db.ChecklistGroupEntity
import com.example.data.db.ChecklistItemEntity
import com.example.data.db.FieldSitrepEntity
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class FieldToolkitDeps(
    val iceProfile: IceMedicalProfile = IceMedicalProfile(),
    val safetyTimerTargetMs: Long = 0L,
    val safetyTimerLabel: String = "",
    val nightVisionEnabled: Boolean = false,
    val expeditionPowerModeEnabled: Boolean = false,
    val gnssSnapshot: GnssSnapshot = GnssSnapshot(),
    val sitreps: List<FieldSitrepEntity> = emptyList(),
    val checklistGroups: List<ChecklistGroupEntity> = emptyList(),
    val checklistItems: List<ChecklistItemEntity> = emptyList(),
    val fxRatesState: FxRatesState = FxRatesState(TravelCurrencyCatalog.BASELINE_RATES_USD, 0L, false),
    val isRefreshingFx: Boolean = false,
    val worldClockZones: List<String> = WorldClockCatalog.DEFAULT_ZONES,
    val forecastBaseUrl: String = com.example.core.WeatherDataSource.OPEN_METEO.baseUrl,
    val onSaveIce: (IceMedicalProfile) -> Unit = {},
    val onStartTimer: (Int, String, String) -> Unit = { _, _, _ -> },
    val onClearTimer: () -> Unit = {},
    val onSetNightVision: (Boolean) -> Unit = {},
    val onSetExpeditionPowerMode: (Boolean) -> Unit = {},
    val onStartGnss: () -> Boolean = { false },
    val onStopGnss: () -> Unit = {},
    val onSaveSitrep: (String, String, String, Int, Double, Double, String, Boolean) -> Unit = { _, _, _, _, _, _, _, _ -> },
    val onUpdateSitrepStatus: (Long, String) -> Unit = { _, _ -> },
    val onDeleteSitrep: (FieldSitrepEntity) -> Unit = {},
    val onToggleChecklistItem: (ChecklistItemEntity) -> Unit = {},
    val onAddChecklistItem: (Long, String, Boolean) -> Unit = { _, _, _ -> },
    val onAddChecklistGroup: (String, String) -> Unit = { _, _ -> },
    val onDeleteChecklistItem: (Long) -> Unit = {},
    val onDeleteChecklistGroup: (Long) -> Unit = {},
    val onResetChecklistGroup: (Long) -> Unit = {},
    val onRefreshFx: () -> Unit = {},
    val onUpdateWorldClocks: (List<String>) -> Unit = {},
    val onSavePhotoPin: (name: String, lat: Double, lon: Double, elevationM: Int, notes: String, photoUri: String) -> Unit = { _, _, _, _, _, _ -> },
    val onConnectPeerFromQr: (String) -> Unit = {},
    val onNotify: (String) -> Unit = {}
)

private enum class BeaconMode { OFF, TORCH, SOS, STROBE }

enum class FieldToolId(
    val title: String,
    val subtitle: String,
    val category: String,
    val icon: ImageVector,
    val accentColor: Color,
    val secondaryColor: Color,
    val badge: String? = null
) {
    GEO_CAMERA(
        title = "Field Camera",
        subtitle = "Photo, Video & smart QR with geotag watermark",
        category = "Field Ops",
        icon = Icons.Rounded.CameraAlt,
        accentColor = Color(0xFFD97706),
        secondaryColor = Color(0xFF92400E),
        badge = "CAM"
    ),
    COMPASS(
        title = "Compass",
        subtitle = "True & Magnetic North, declination & bearing lock",
        category = "Navigation",
        icon = Icons.Rounded.Explore,
        accentColor = Color(0xFF0D9488),
        secondaryColor = Color(0xFF0F766E),
        badge = "LIVE"
    ),
    BEACON(
        title = "SOS & Torch",
        subtitle = "Morse beacon, emergency strobe & screen flash",
        category = "Signal & Units",
        icon = Icons.Rounded.FlashlightOn,
        accentColor = Color(0xFFEA580C),
        secondaryColor = Color(0xFFC2410C)
    ),
    ALTIMETER(
        title = "Barometer",
        subtitle = "Altimeter, 3h pressure storm watch & QNH calibration",
        category = "Sensors",
        icon = Icons.Rounded.Speed,
        accentColor = Color(0xFF2563EB),
        secondaryColor = Color(0xFF1D4ED8)
    ),
    CLINOMETER(
        title = "Clinometer",
        subtitle = "Slope angle, grade% & avalanche risk bands",
        category = "Sensors",
        icon = Icons.Rounded.Landscape,
        accentColor = Color(0xFFE11D48),
        secondaryColor = Color(0xFFBE123C)
    ),
    COORDS(
        title = "Grid & Coords",
        subtitle = "Bidirectional MGRS, UTM, DMS & DD converter",
        category = "Navigation",
        icon = Icons.Rounded.PinDrop,
        accentColor = Color(0xFF7C3AED),
        secondaryColor = Color(0xFF5B21B6)
    ),
    UNITS(
        title = "Water & Units",
        subtitle = "Bleach disinfection, distance & temperature tools",
        category = "Signal & Units",
        icon = Icons.Rounded.WaterDrop,
        accentColor = Color(0xFF0284C7),
        secondaryColor = Color(0xFF0369A1)
    ),
    TRANSLATOR(
        title = "Translator",
        subtitle = "Offline translator & dictionary",
        category = "Language",
        icon = Icons.Rounded.Translate,
        accentColor = Color(0xFF059669),
        secondaryColor = Color(0xFF047857)
    ),
    EMERGENCY_ICE(
        title = "Emergency Hub",
        subtitle = "ICE medical ID, SMS check-in, SOS whistle & timer",
        category = "Emergency",
        icon = Icons.Rounded.MedicalServices,
        accentColor = Color(0xFFDC2626),
        secondaryColor = Color(0xFF991B1B),
        badge = "SOS"
    ),
    SITREP(
        title = "Field SITREP",
        subtitle = "Incident log with MGRS & CSV/GeoJSON export",
        category = "Field Ops",
        icon = Icons.Rounded.ReportProblem,
        accentColor = Color(0xFFD97706),
        secondaryColor = Color(0xFFB45309),
        badge = "OPS"
    ),
    SKY_GNSS(
        title = "GNSS & Sky",
        subtitle = "Satellite skyplot, NOAA sun/moon & golden hour",
        category = "Navigation",
        icon = Icons.Rounded.SatelliteAlt,
        accentColor = Color(0xFF0891B2),
        secondaryColor = Color(0xFF0E7490),
        badge = "LIVE"
    ),
    CHECKLISTS_SOS(
        title = "Kits & Dialer",
        subtitle = "72h Go-Bag, SAR checklists & 65-country numbers",
        category = "Emergency",
        icon = Icons.Rounded.Checklist,
        accentColor = Color(0xFF16A34A),
        secondaryColor = Color(0xFF15803D)
    ),
    TRAVEL_REF(
        title = "Travel Desk",
        subtitle = "Offline 36-currency FX, plugs & world clocks",
        category = "Travel",
        icon = Icons.Rounded.Public,
        accentColor = Color(0xFF4F46E5),
        secondaryColor = Color(0xFF4338CA)
    ),
    QR_SCANNER(
        title = "QR Scanner",
        subtitle = "Scan LAN server hubs & geo: coordinates offline",
        category = "Field Ops",
        icon = Icons.Rounded.QrCodeScanner,
        accentColor = Color(0xFF0284C7),
        secondaryColor = Color(0xFF075985),
        badge = "SCAN"
    )
}

/**
 * Full offline Emergency Field Toolkit launcher & tool suite.
 */
@Composable
fun FieldToolkitDialog(
    initialTool: FieldToolId? = null,
    gpsLocation: Pair<Double, Double>?,
    gpsFix: GpsFix?,
    onDropPin: (name: String, lat: Double, lon: Double, notes: String) -> Unit,
    deps: FieldToolkitDeps = FieldToolkitDeps(),
    onDismiss: () -> Unit
) {
    var isCameraFullscreen by remember(initialTool) {
        mutableStateOf(initialTool == FieldToolId.GEO_CAMERA)
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (isCameraFullscreen) Modifier
                        else Modifier.statusBarsPadding().navigationBarsPadding()
                    ),
                color = if (isCameraFullscreen) Color(0xFF050706) else MaterialTheme.colorScheme.background
            ) {
                FieldToolkitPanel(
                    initialTool = initialTool,
                    searchQuery = "",
                    gpsLocation = gpsLocation,
                    gpsFix = gpsFix,
                    onDropPin = onDropPin,
                    deps = deps,
                    showHeaderChrome = true,
                    onCameraFullscreenChange = { isCameraFullscreen = it },
                    onDismiss = onDismiss
                )
            }
            if (deps.nightVisionEnabled) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x4D5C0000))
                )
            }
        }
    }
}

/**
 * Reusable Field Toolkit content suite used both in the bottom-navigation Toolkit tab
 * and inside the modal [FieldToolkitDialog].
 */
@Composable
fun FieldToolkitPanel(
    initialTool: FieldToolId? = null,
    searchQuery: String = "",
    gpsLocation: Pair<Double, Double>?,
    gpsFix: GpsFix?,
    onDropPin: (name: String, lat: Double, lon: Double, notes: String) -> Unit,
    deps: FieldToolkitDeps = FieldToolkitDeps(),
    showHeaderChrome: Boolean = false,
    onCameraFullscreenChange: (Boolean) -> Unit = {},
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var activeTool by rememberSaveable(initialTool) { mutableStateOf(initialTool) }
    var selectedCategory by rememberSaveable { mutableStateOf("All") }

    val isCameraFullscreen = activeTool == FieldToolId.GEO_CAMERA
    LaunchedEffect(isCameraFullscreen) {
        onCameraFullscreenChange(isCameraFullscreen)
    }
    DisposableEffect(Unit) {
        onDispose { onCameraFullscreenChange(false) }
    }

    val categories = remember {
        listOf("All") + FieldToolId.entries.map { it.category }.distinct()
    }
    val filteredTools = remember(selectedCategory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        FieldToolId.entries.filter { tool ->
            val matchesCat = selectedCategory == "All" || tool.category == selectedCategory
            val matchesQ = q.isEmpty() ||
                tool.title.lowercase().contains(q) ||
                tool.subtitle.lowercase().contains(q) ||
                tool.category.lowercase().contains(q)
            matchesCat && matchesQ
        }
    }

    BackHandler(enabled = activeTool != null) {
        activeTool = null
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val s = LocalAppStrings.current
        if ((showHeaderChrome || activeTool != null) && activeTool != FieldToolId.GEO_CAMERA) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (activeTool != null) activeTool = null else onDismiss?.invoke()
                    },
                    modifier = Modifier.testTag("toolkit_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = if (activeTool != null) "Back to Field Toolkit menu" else "Close Field Toolkit"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeTool?.title ?: s.fieldToolkitTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeTool?.subtitle ?: s.fieldToolkitSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (activeTool != null && onDismiss != null) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("toolkit_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Field Toolkit"
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }

        val currentTool = activeTool
        if (currentTool == null) {
            // App-drawer menu
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(categories, key = { it }) { cat ->
                            val active = selectedCategory == cat
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { selectedCategory = cat }
                                    .testTag("toolkit_chip_${cat.lowercase().replace(" ", "_").replace("&", "and")}"),
                                shape = RoundedCornerShape(999.dp),
                                color = if (active) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(
                                    1.dp,
                                    if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Text(
                                    text = cat,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 90.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("toolkit_drawer_grid"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            val ctx = LocalContext.current
                            val batteryPct = remember { EmergencyCommsHelper.readBatteryPct(ctx) }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = deps.nightVisionEnabled,
                                        onClick = { deps.onSetNightVision(!deps.nightVisionEnabled) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.NightsStay,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = { Text("Night Red") },
                                        modifier = Modifier.weight(1f).testTag("toolkit_night_vision_toggle")
                                    )
                                    FilterChip(
                                        selected = deps.expeditionPowerModeEnabled,
                                        onClick = { deps.onSetExpeditionPowerMode(!deps.expeditionPowerModeEnabled) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.BatterySaver,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                if (batteryPct != null) "Expedition ($batteryPct%)"
                                                else "Expedition"
                                            )
                                        },
                                        modifier = Modifier.weight(1f).testTag("toolkit_expedition_power_toggle")
                                    )
                                }
                            }
                        }

                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Construction,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "${filteredTools.size} built-in tools",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.WifiOff,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "Ready offline",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        items(filteredTools, key = { it.name }) { tool ->
                            ToolkitDrawerTile(
                                tool = tool,
                                onLaunch = { activeTool = tool }
                            )
                        }

                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }
                } else {
                    when (currentTool) {
                        FieldToolId.COMPASS -> CompassToolPane(
                            gpsLocation = gpsLocation,
                            gpsFix = gpsFix
                        )
                        FieldToolId.BEACON -> BeaconToolPane()
                        FieldToolId.ALTIMETER -> AltimeterBaroPane(gpsFix = gpsFix)
                        FieldToolId.CLINOMETER -> ClinometerToolPane()
                        FieldToolId.COORDS -> CoordinatesToolPane(
                            gpsLocation = gpsLocation,
                            onDropPin = onDropPin
                        )
                        FieldToolId.UNITS -> FieldUnitsToolPane()
                        FieldToolId.TRANSLATOR -> OfflineTranslatorPane()
                        FieldToolId.EMERGENCY_ICE -> EmergencyHubPane(
                            iceProfile = deps.iceProfile,
                            safetyTimerTargetMs = deps.safetyTimerTargetMs,
                            safetyTimerLabel = deps.safetyTimerLabel,
                            gpsFix = gpsFix,
                            gpsLocation = gpsLocation,
                            onSaveIce = deps.onSaveIce,
                            onStartTimer = deps.onStartTimer,
                            onClearTimer = deps.onClearTimer,
                            onNotify = deps.onNotify
                        )
                        FieldToolId.SITREP -> SitrepLogPane(
                            sitreps = deps.sitreps,
                            gpsFix = gpsFix,
                            gpsLocation = gpsLocation,
                            onSaveSitrep = deps.onSaveSitrep,
                            onUpdateStatus = deps.onUpdateSitrepStatus,
                            onDeleteSitrep = deps.onDeleteSitrep,
                            onNotify = deps.onNotify
                        )
                        FieldToolId.SKY_GNSS -> SkyGnssPane(
                            gpsLocation = gpsLocation,
                            gpsFix = gpsFix,
                            gnssSnapshot = deps.gnssSnapshot,
                            onStartGnss = deps.onStartGnss,
                            onStopGnss = deps.onStopGnss
                        )
                        FieldToolId.CHECKLISTS_SOS -> ChecklistsDirectoryPane(
                            groups = deps.checklistGroups,
                            items = deps.checklistItems,
                            onToggleItem = deps.onToggleChecklistItem,
                            onAddItem = deps.onAddChecklistItem,
                            onAddGroup = deps.onAddChecklistGroup,
                            onDeleteItem = deps.onDeleteChecklistItem,
                            onDeleteGroup = deps.onDeleteChecklistGroup,
                            onResetGroup = deps.onResetChecklistGroup
                        )
                        FieldToolId.TRAVEL_REF -> TravelRefPane(
                            fxRatesState = deps.fxRatesState,
                            isRefreshingFx = deps.isRefreshingFx,
                            worldClockZones = deps.worldClockZones,
                            onRefreshFx = deps.onRefreshFx,
                            onUpdateWorldClocks = deps.onUpdateWorldClocks
                        )
                        FieldToolId.GEO_CAMERA -> GeoCameraToolPane(
                            gpsLocation = gpsLocation,
                            gpsFix = gpsFix,
                            forecastBaseUrl = deps.forecastBaseUrl,
                            onSavePhotoPin = deps.onSavePhotoPin,
                            onSaveSitrep = deps.onSaveSitrep,
                            onNotify = deps.onNotify,
                            onConnectLanUrl = deps.onConnectPeerFromQr,
                            onDropPin = onDropPin,
                            onBack = {
                                if (initialTool == FieldToolId.GEO_CAMERA && onDismiss != null) {
                                    onDismiss()
                                } else {
                                    activeTool = null
                                }
                            }
                        )
                        FieldToolId.QR_SCANNER -> QrScannerToolPane(
                            onConnectLanUrl = deps.onConnectPeerFromQr,
                            onDropPin = onDropPin,
                            onNotify = deps.onNotify
                        )
                    }
                }
            }
        }

@Composable
private fun ToolkitDrawerTile(
    tool: FieldToolId,
    onLaunch: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onLaunch)
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag("toolkit_tile_${tool.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .aspectRatio(1f),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = tool.icon,
                    contentDescription = tool.title,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(44.dp)
                )
                if (!tool.badge.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = tool.badge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = tool.title,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Medium,
                lineHeight = 14.sp
            ),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun BeaconToolPane() {
    val context = LocalContext.current
    val cameraManager = remember {
        context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    }
    val torchCameraId = remember {
        runCatching {
            cameraManager?.cameraIdList?.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }

    var mode by remember { mutableStateOf(BeaconMode.OFF) }
    var strobeHz by remember { mutableFloatStateOf(4f) }
    var screenFlash by remember { mutableStateOf(torchCameraId == null) }
    var screenPulseOn by remember { mutableStateOf(false) }

    fun setHardwareTorch(on: Boolean) {
        val id = torchCameraId ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                cameraManager?.setTorchMode(id, on)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            setHardwareTorch(false)
        }
    }

    LaunchedEffect(mode, strobeHz, screenFlash, torchCameraId) {
        if (mode == BeaconMode.OFF) {
            setHardwareTorch(false)
            screenPulseOn = false
            return@LaunchedEffect
        }
        if (mode == BeaconMode.TORCH) {
            setHardwareTorch(true)
            screenPulseOn = screenFlash
            return@LaunchedEffect
        }
        if (mode == BeaconMode.STROBE) {
            val halfPeriodMs = (500f / strobeHz.coerceIn(1f, 10f)).toLong().coerceAtLeast(45L)
            while (true) {
                setHardwareTorch(true)
                screenPulseOn = screenFlash
                delay(halfPeriodMs)
                setHardwareTorch(false)
                screenPulseOn = false
                delay(halfPeriodMs)
            }
        }
        if (mode == BeaconMode.SOS) {
            // International Morse SOS: ··· --- ···
            val unit = 180L
            val pattern = listOf(
                1, 1, 1, 1, 1, 3,
                3, 1, 3, 1, 3, 3,
                1, 1, 1, 7
            )
            while (true) {
                for (i in pattern.indices) {
                    val on = (i % 2 == 0)
                    setHardwareTorch(on)
                    screenPulseOn = on && screenFlash
                    delay(pattern[i] * unit)
                }
            }
        }
    }

    val stageBg = if (screenPulseOn && screenFlash) Color.White else MaterialTheme.colorScheme.surfaceContainerLow

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = stageBg,
                border = BorderStroke(
                    1.5.dp,
                    if (mode != BeaconMode.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (mode == BeaconMode.OFF) Icons.Rounded.FlashlightOff else Icons.Rounded.FlashlightOn,
                        contentDescription = null,
                        tint = if (screenPulseOn && screenFlash) Color.Black else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = when (mode) {
                            BeaconMode.OFF -> "Beacon Standby"
                            BeaconMode.TORCH -> "Steady Flashlight Active"
                            BeaconMode.SOS -> "SOS Morse Signal Active (··· --- ···)"
                            BeaconMode.STROBE -> "Emergency Strobe (${strobeHz.roundToInt()} Hz)"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (screenPulseOn && screenFlash) Color.Black else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (torchCameraId != null) {
                            "Zero-permission hardware LED torch ready"
                        } else {
                            "No rear flash detected — screen beacon active"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (screenPulseOn && screenFlash) Color.DarkGray else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = mode == BeaconMode.TORCH,
                    onClick = { mode = if (mode == BeaconMode.TORCH) BeaconMode.OFF else BeaconMode.TORCH },
                    label = { Text("Torch") },
                    modifier = Modifier.weight(1f).testTag("beacon_torch_chip")
                )
                FilterChip(
                    selected = mode == BeaconMode.SOS,
                    onClick = { mode = if (mode == BeaconMode.SOS) BeaconMode.OFF else BeaconMode.SOS },
                    label = { Text("SOS Morse") },
                    modifier = Modifier.weight(1f).testTag("beacon_sos_chip")
                )
                FilterChip(
                    selected = mode == BeaconMode.STROBE,
                    onClick = { mode = if (mode == BeaconMode.STROBE) BeaconMode.OFF else BeaconMode.STROBE },
                    label = { Text("Strobe") },
                    modifier = Modifier.weight(1f).testTag("beacon_strobe_chip")
                )
            }
        }

        if (mode == BeaconMode.STROBE) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Strobe Frequency", style = MaterialTheme.typography.titleSmall)
                            Text("${strobeHz.roundToInt()} Hz", fontFamily = MonoFontFamily, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = strobeHz,
                            onValueChange = { strobeHz = it },
                            valueRange = 1f..10f
                        )
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Screen Flash Backup", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Pulse display bright white alongside LED (useful for front signaling or devices without flash)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = screenFlash, onCheckedChange = { screenFlash = it })
                }
            }
        }

        if (mode != BeaconMode.OFF) {
            item {
                Button(
                    onClick = { mode = BeaconMode.OFF },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Turn Off Beacon")
                }
            }
        }
    }
}

@Composable
private fun AltimeterBaroPane(gpsFix: GpsFix?) {
    val context = LocalContext.current
    val sensorManager = remember {
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    }
    val pressureSensor = remember {
        sensorManager?.getDefaultSensor(Sensor.TYPE_PRESSURE)
    }
    val prefs = remember {
        context.getSharedPreferences("nomad_baro_prefs", Context.MODE_PRIVATE)
    }

    var pressureHpa by remember { mutableStateOf<Double?>(null) }
    var qnhHpa by remember {
        mutableStateOf(prefs.getFloat("qnh_hpa", 1013.25f).toDouble())
    }
    var knownElevationInput by remember { mutableStateOf("") }
    var trendText by remember { mutableStateOf("Gathering baseline…") }
    var delta3Hr by remember { mutableStateOf<Double?>(null) }

    DisposableEffect(pressureSensor) {
        if (pressureSensor == null || sensorManager == null) {
            onDispose {}
        } else {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val p = event.values.firstOrNull()?.toDouble() ?: return
                    if (p !in 250.0..1150.0) return
                    pressureHpa = p

                    val now = System.currentTimeMillis()
                    val arr = runCatching {
                        JSONArray(prefs.getString("history_json", "[]") ?: "[]")
                    }.getOrDefault(JSONArray())
                    val lastTs = if (arr.length() > 0) arr.optJSONObject(arr.length() - 1)?.optLong("t") ?: 0L else 0L
                    if (arr.length() == 0 || (now - lastTs) >= 10 * 60 * 1000L) {
                        val trimmed = JSONArray()
                        val cutoff = now - 6 * 3600 * 1000L
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            if (obj.optLong("t") >= cutoff) trimmed.put(obj)
                        }
                        trimmed.put(JSONObject().put("t", now).put("p", p))
                        prefs.edit().putString("history_json", trimmed.toString()).apply()
                    }
                    var refP: Double? = null
                    val targetCutoff = now - 3 * 3600 * 1000L
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val ts = obj.optLong("t")
                        if (ts >= targetCutoff) {
                            refP = obj.optDouble("p", p)
                            break
                        }
                    }
                    val d = refP?.let { p - it }
                    delta3Hr = d
                    trendText = when {
                        d == null || abs(d) < 0.8 -> "Steady · Stable weather"
                        d >= 1.5 -> "Rising fast · Clearing / High pressure"
                        d >= 0.8 -> "Rising slowly · Improving"
                        d <= -2.0 -> "Dropping rapidly · Storm Watch"
                        else -> "Falling · Low pressure approaching"
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sensorManager.registerListener(listener, pressureSensor, SensorManager.SENSOR_DELAY_UI)
            onDispose { sensorManager.unregisterListener(listener) }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = if (pressureSensor != null) "Live Barometer & Altimeter" else "GPS Elevation Fallback",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    if (pressureHpa != null) {
                        val p = pressureHpa!!
                        val altM = FieldToolkitMath.barometricAltitudeMeters(p, qnhHpa)
                        val altFt = altM * 3.28084
                        Text(
                            text = "${altM.roundToInt()} m (${altFt.roundToInt()} ft)",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "%.2f hPa (%.2f inHg) · QNH %.1f hPa",
                                p,
                                p * 0.02952998,
                                qnhHpa
                            ),
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(trendText, style = MaterialTheme.typography.labelLarge)
                                delta3Hr?.let { d ->
                                    Text(
                                        text = String.format(Locale.US, "%+.1f hPa / 3h", d),
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (d <= -1.5) MaterialTheme.colorScheme.error else NomadTheme.colors.ok
                                    )
                                }
                            }
                        }
                    } else {
                        val gpsAltM = gpsFix?.altitudeM
                        Text(
                            text = if (gpsAltM != null) {
                                "${gpsAltM.roundToInt()} m (${(gpsAltM * 3.28084).roundToInt()} ft) GPS"
                            } else {
                                "No barometer sensor on this device"
                            },
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "This device lacks a TYPE_PRESSURE sensor. Showing GPS elevation when an active fix is available.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (pressureSensor != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Known Elevation / QNH Calibration", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = knownElevationInput,
                                onValueChange = { knownElevationInput = it },
                                label = { Text("Known elevation (m)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    val elev = knownElevationInput.toDoubleOrNull() ?: return@Button
                                    val p = pressureHpa ?: return@Button
                                    val solved = FieldToolkitMath.seaLevelPressureFromKnownElevation(p, elev).coerceIn(850.0, 1085.0)
                                    qnhHpa = solved
                                    prefs.edit().putFloat("qnh_hpa", solved.toFloat()).apply()
                                },
                                enabled = pressureHpa != null && knownElevationInput.toDoubleOrNull() != null
                            ) {
                                Text("Calibrate")
                            }
                        }
                        if (gpsFix?.altitudeM != null && pressureHpa != null) {
                            OutlinedButton(
                                onClick = {
                                    val solved = FieldToolkitMath.seaLevelPressureFromKnownElevation(pressureHpa!!, gpsFix.altitudeM)
                                        .coerceIn(850.0, 1085.0)
                                    qnhHpa = solved
                                    prefs.edit().putFloat("qnh_hpa", solved.toFloat()).apply()
                                }
                            ) {
                                Icon(Icons.Rounded.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Calibrate from GPS (${gpsFix.altitudeM.roundToInt()} m)")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClinometerToolPane() {
    val context = LocalContext.current
    val sensorManager = remember {
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    }
    val gravitySensor = remember {
        sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }

    var pitchDeg by remember { mutableFloatStateOf(0f) }
    var rollDeg by remember { mutableFloatStateOf(0f) }
    var tarePitch by remember { mutableFloatStateOf(0f) }
    var tareRoll by remember { mutableFloatStateOf(0f) }

    DisposableEffect(gravitySensor) {
        if (gravitySensor == null || sensorManager == null) {
            onDispose {}
        } else {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val x = event.values.getOrNull(0) ?: return
                    val y = event.values.getOrNull(1) ?: return
                    val z = event.values.getOrNull(2) ?: return
                    val norm = sqrt((x * x + y * y + z * z).toDouble()).coerceAtLeast(0.01)
                    val gx = x / norm
                    val gy = y / norm
                    val gz = z / norm
                    val rawPitch = (atan2(gy, sqrt(gx * gx + gz * gz)) * 180.0 / PI).toFloat()
                    val rawRoll = (atan2(gx, sqrt(gy * gy + gz * gz)) * 180.0 / PI).toFloat()
                    pitchDeg = rawPitch * 0.25f + pitchDeg * 0.75f
                    rollDeg = rawRoll * 0.25f + rollDeg * 0.75f
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sensorManager.registerListener(listener, gravitySensor, SensorManager.SENSOR_DELAY_UI)
            onDispose { sensorManager.unregisterListener(listener) }
        }
    }

    val relPitch = pitchDeg - tarePitch
    val relRoll = rollDeg - tareRoll
    val slopeAngle = maxOf(abs(relPitch), abs(relRoll))
    val gradePct = kotlin.math.tan(slopeAngle * PI / 180.0) * 100.0
    val (bandLabel, bandColor) = when {
        slopeAngle < 25f -> "Low Angle (<25° · Low slide risk)" to NomadTheme.colors.ok
        slopeAngle < 30f -> "Moderate Steep (25°–30° · Watch terrain)" to MaterialTheme.colorScheme.primary
        slopeAngle <= 45f -> "Prime Avalanche Band (30°–45°)" to MaterialTheme.colorScheme.error
        else -> "Extreme Steep (>45° · Technical ropework)" to MaterialTheme.colorScheme.error
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val ringColor = MaterialTheme.colorScheme.outlineVariant
    val okColor = NomadTheme.colors.ok
    val errColor = MaterialTheme.colorScheme.error

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, bandColor.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier.size(190.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val r = size.minDimension / 2f - 12f
                            val center = Offset(size.width / 2f, size.height / 2f)
                            drawCircle(color = ringColor, radius = r, style = Stroke(width = 6f))
                            drawCircle(color = ringColor.copy(alpha = 0.5f), radius = r * 0.5f, style = Stroke(width = 2f))
                            drawLine(
                                color = ringColor,
                                start = Offset(center.x - r, center.y),
                                end = Offset(center.x + r, center.y),
                                strokeWidth = 2f
                            )
                            drawLine(
                                color = ringColor,
                                start = Offset(center.x, center.y - r),
                                end = Offset(center.x, center.y + r),
                                strokeWidth = 2f
                            )
                            val clampedX = (relRoll / 45f).coerceIn(-1f, 1f) * (r * 0.78f)
                            val clampedY = (relPitch / 45f).coerceIn(-1f, 1f) * (r * 0.78f)
                            val bubbleColor = when {
                                slopeAngle < 25f -> okColor
                                slopeAngle < 30f -> primaryColor
                                else -> errColor
                            }
                            drawCircle(
                                color = bubbleColor,
                                radius = 16f,
                                center = Offset(center.x - clampedX, center.y + clampedY)
                            )
                            drawLine(
                                color = primaryColor,
                                start = Offset(center.x - r * 0.65f, center.y),
                                end = Offset(center.x + r * 0.65f, center.y),
                                strokeWidth = 5f,
                                cap = StrokeCap.Round
                            )
                        }
                        Text(
                            text = String.format(Locale.US, "%.1f°", slopeAngle),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = bandColor
                        )
                    }

                    Text(
                        text = bandLabel,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = bandColor
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "Pitch %.1f° · Roll %.1f° · Grade %.0f%%",
                            relPitch,
                            relRoll,
                            gradePct.coerceAtMost(999.0)
                        ),
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            tarePitch = pitchDeg
                            tareRoll = rollDeg
                        }) {
                            Text("Zero / Tare")
                        }
                        OutlinedButton(onClick = {
                            tarePitch = 0f
                            tareRoll = 0f
                        }) {
                            Text("Reset Zero")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CoordinatesToolPane(
    gpsLocation: Pair<Double, Double>?,
    onDropPin: (name: String, lat: Double, lon: Double, notes: String) -> Unit
) {
    var lat by remember { mutableDoubleStateOf(gpsLocation?.first ?: 45.3735) }
    var lon by remember { mutableDoubleStateOf(gpsLocation?.second ?: -121.6959) }

    var ddInput by remember { mutableStateOf(FieldToolkitMath.formatDecimalDegrees(lat, lon)) }
    var dmsInput by remember { mutableStateOf(FieldToolkitMath.formatDms(lat, lon)) }
    var utmInput by remember { mutableStateOf(FieldToolkitMath.toUtm(lat, lon).format()) }
    var mgrsInput by remember { mutableStateOf(FieldToolkitMath.toMgrs(lat, lon)) }
    var parseErr by remember { mutableStateOf<String?>(null) }

    fun syncFromLatLon(newLat: Double, newLon: Double) {
        lat = newLat
        lon = newLon
        ddInput = FieldToolkitMath.formatDecimalDegrees(newLat, newLon)
        dmsInput = FieldToolkitMath.formatDms(newLat, newLon)
        utmInput = FieldToolkitMath.toUtm(newLat, newLon).format()
        mgrsInput = FieldToolkitMath.toMgrs(newLat, newLon)
        parseErr = null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                gpsLocation?.let { (gLat, gLon) -> syncFromLatLon(gLat, gLon) }
                            },
                            enabled = gpsLocation != null,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Use GPS")
                        }
                        Button(
                            onClick = {
                                onDropPin(
                                    "Grid ${mgrsInput.take(14)}",
                                    lat,
                                    lon,
                                    "MGRS: $mgrsInput\nUTM: $utmInput"
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("converter_drop_pin_button")
                        ) {
                            Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Drop Pin")
                        }
                    }

                    if (!parseErr.isNullOrBlank()) {
                        Text(parseErr!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }

                    CoordFieldRow("Decimal Degrees (DD)", ddInput, onValueChange = { ddInput = it }) {
                        val parsed = FieldToolkitMath.parseDecimalDegrees(ddInput)
                        if (parsed != null) syncFromLatLon(parsed.first, parsed.second)
                        else parseErr = "Invalid DD format (use: 45.3735, -121.6959)"
                    }
                    CoordFieldRow("Degrees Min Sec (DMS)", dmsInput, onValueChange = { dmsInput = it }) {
                        val parsed = FieldToolkitMath.parseDms(dmsInput)
                        if (parsed != null) syncFromLatLon(parsed.first, parsed.second)
                        else parseErr = "Invalid DMS (use e.g. 45°22'24.6\"N 121°41'45.2\"W)"
                    }
                    CoordFieldRow("UTM (WGS84)", utmInput, onValueChange = { utmInput = it }) {
                        val parsed = FieldToolkitMath.parseUtm(utmInput)
                        if (parsed != null) syncFromLatLon(parsed.first, parsed.second)
                        else parseErr = "Invalid UTM (use e.g. 10T 602124m E 5025210m N)"
                    }
                    CoordFieldRow("MGRS Grid", mgrsInput, onValueChange = { mgrsInput = it }) {
                        val parsed = FieldToolkitMath.parseMgrs(mgrsInput)
                        if (parsed != null) syncFromLatLon(parsed.first, parsed.second)
                        else parseErr = "Invalid MGRS (use e.g. 10T FR 02124 25210)"
                    }
                }
            }
        }
    }
}

@Composable
private fun FieldUnitsToolPane() {
    var litersText by remember { mutableStateOf("1.0") }
    var cloudyWater by remember { mutableStateOf(false) }
    var strongBleach by remember { mutableStateOf(false) }
    var kmText by remember { mutableStateOf("1.0") }
    var celsiusText by remember { mutableStateOf("20.0") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            val liters = litersText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val drops = FieldToolkitMath.waterBleachDrops(
                liters = liters,
                concentrationPct = if (strongBleach) 8 else 6,
                cloudy = cloudyWater
            )
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = NomadTheme.colors.info)
                        Text("Emergency Water Disinfection", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    }
                    OutlinedTextField(
                        value = litersText,
                        onValueChange = { litersText = it },
                        label = { Text("Water volume (Liters)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = cloudyWater, onClick = { cloudyWater = !cloudyWater }, label = { Text("Cloudy (2x)") })
                        FilterChip(selected = strongBleach, onClick = { strongBleach = !strongBleach }, label = { Text("8.25% Bleach") })
                    }
                    Text(
                        text = if (liters > 0.0) {
                            "$drops drops unscented bleach (${if (cloudyWater) "wait 60 min" else "wait 30 min"})"
                        } else "Enter positive volume",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            val km = kmText.toDoubleOrNull() ?: 0.0
            val miles = km * 0.621371
            val nmi = km * 0.539957
            val feet = km * 3280.84
            val c = celsiusText.toDoubleOrNull() ?: 0.0
            val f = c * 9.0 / 5.0 + 32.0
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Distance, Speed & Temperature", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    OutlinedTextField(
                        value = kmText,
                        onValueChange = { kmText = it },
                        label = { Text("Kilometers (or km/h)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = String.format(Locale.US, "%.2f mi · %.2f nmi · %.0f ft", miles, nmi, feet),
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = celsiusText,
                        onValueChange = { celsiusText = it },
                        label = { Text("Celsius (°C)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f °F · %.1f K", f, c + 273.15),
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun CoordFieldRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onConvert: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        OutlinedButton(onClick = onConvert) {
            Text("Convert")
        }
    }
}
