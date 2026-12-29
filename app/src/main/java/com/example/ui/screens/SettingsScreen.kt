package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AltRoute
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.RestorePage
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.BackupSummary
import com.example.core.HardwareSnapshot
import com.example.core.LocalAppLanguage
import com.example.core.LocalAppStrings
import com.example.core.MaxModeController
import com.example.core.MeasurementUnit
import com.example.core.NomadServerConfig
import com.example.core.NomadServerStatus
import com.example.core.OfflineLlmProfile
import com.example.core.QrCodeCanvas
import com.example.core.ServerQrPairingRow
import com.example.core.StorageLocationManager
import com.example.core.StorageVolumeOption
import com.example.core.WeatherCacheStatus
import com.example.core.WeatherCacheStore
import com.example.core.WeatherDataSource
import com.example.core.WeatherLayerClient
import com.example.core.WeatherUnit
import com.example.ui.components.OfflineMapEstimator
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    darkTheme: Boolean,
    appLanguageFollowSystem: Boolean = true,
    appLanguageCode: String = "en",
    onSetAppLanguageFollowSystem: (Boolean) -> Unit = {},
    onSelectAppLanguage: (String) -> Unit = {},
    measurementUnit: MeasurementUnit,
    weatherUnit: WeatherUnit = WeatherUnit.CELSIUS,
    weatherDataSource: WeatherDataSource = WeatherDataSource.OPEN_METEO,
    weatherCustomSourceUrl: String = "",
    weatherAutoCacheEnabled: Boolean = true,
    weatherCacheGpsLocation: Pair<Double, Double>? = null,
    autoRecordNavTrack: Boolean,
    voiceGuidanceEnabled: Boolean = true,
    autoRerouteEnabled: Boolean = true,
    pipAutoEnterEnabled: Boolean = true,
    wakeOnTurnEnabled: Boolean = true,
    offlineLlmProfile: OfflineLlmProfile,
    aiMaxMode: Boolean,
    hasDndAccess: Boolean,
    notificationsAllowed: Boolean = true,
    onRequestNotifications: () -> Unit = {},
    hardware: HardwareSnapshot,
    packBytesUsed: Long,
    volumes: List<StorageVolumeOption>,
    selectedVolumeId: String,
    customSafTreeUri: String?,
    installedPackCount: Int,
    onToggleTheme: () -> Unit,
    onSelectMeasurementUnit: (MeasurementUnit) -> Unit,
    onSelectWeatherUnit: (WeatherUnit) -> Unit = {},
    onSelectWeatherDataSource: (WeatherDataSource) -> Unit = {},
    onSaveWeatherCustomSourceUrl: (String) -> Unit = {},
    onSetWeatherAutoCacheEnabled: (Boolean) -> Unit = {},
    onSetAutoRecordNavTrack: (Boolean) -> Unit,
    onToggleVoiceGuidance: () -> Unit = {},
    onSetAutoRerouteEnabled: (Boolean) -> Unit = {},
    onSetPipAutoEnterEnabled: (Boolean) -> Unit = {},
    onSetWakeOnTurnEnabled: (Boolean) -> Unit = {},
    onSelectOfflineLlmProfile: (OfflineLlmProfile) -> Unit,
    onSetAiMaxMode: (Boolean) -> Unit,
    onSelectVolume: (String) -> Unit,
    onSetCustomSafFolder: (android.net.Uri?) -> Unit,
    onClearPartialDownloads: () -> Unit,
    onOpenGovernor: () -> Unit,
    onOpenWidgets: () -> Unit = {},
    onOpenAbout: () -> Unit,
    serverConfig: NomadServerConfig = NomadServerConfig(),
    serverStatus: NomadServerStatus = NomadServerStatus(),
    onSaveServerSettings: (String, Int, Boolean, String?, Boolean) -> Unit = { _, _, _, _, _ -> },
    onClearServerPassword: () -> Unit = {},
    onToggleServer: () -> Unit = {},
    onExportBackup: (android.net.Uri) -> Unit = {},
    onPickRestoreBackup: (android.net.Uri, (Result<BackupSummary>, String?) -> Unit) -> Unit = { _, _ -> },
    onConfirmRestoreBackup: (String) -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val s = LocalAppStrings.current
    val effectiveLanguage = LocalAppLanguage.current

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onSetCustomSafFolder(uri)
    }

    var pendingRestore by remember { mutableStateOf<Pair<BackupSummary, String>?>(null) }
    var restoreInspectError by remember { mutableStateOf<String?>(null) }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportBackup(uri)
    }

    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onPickRestoreBackup(uri) { result, raw ->
                result.onSuccess { summary ->
                    if (!raw.isNullOrBlank()) {
                        pendingRestore = summary to raw
                    }
                }.onFailure { err ->
                    restoreInspectError = err.message ?: "Selected file is not a valid Campo Libre backup."
                }
            }
        }
    }

    val usedMb = packBytesUsed / (1024f * 1024f)
    val usedGb = usedMb / 1024f
    val totalKnownGb = (hardware.storageFreeGb + usedGb).coerceAtLeast(1f)
    val usedFraction = (usedGb / totalKnownGb).coerceIn(0f, 1f)
    val activeVolume = remember(volumes, selectedVolumeId) {
        volumes.firstOrNull { it.id == selectedVolumeId }
            ?: volumes.firstOrNull { !it.isRemovableSd && it.id.startsWith("ext:") }
            ?: volumes.firstOrNull()
    }
    val customFolderLabel = remember(customSafTreeUri) {
        StorageLocationManager.formatTreeUriLabel(customSafTreeUri)
    }
    val totalRamGb = hardware.totalRamMb / 1024f
    val availRamGb = hardware.availRamMb / 1024f

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("settings_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = s.back,
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = s.settingsTitle,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 1. Display & Language
                item {
                    val selectedManualLang = remember(appLanguageCode) { AppLanguage.fromCode(appLanguageCode) }
                    val currentLang = if (appLanguageFollowSystem) effectiveLanguage else selectedManualLang
                    SettingsSectionCard(title = "DISPLAY & LANGUAGE") {
                        SettingsToggleRow(
                            icon = if (darkTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                            title = if (darkTheme) s.themeDarkTitle else s.themeLightTitle,
                            checked = darkTheme,
                            onCheckedChange = { onToggleTheme() },
                            testTag = "settings_theme"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsToggleRow(
                            icon = Icons.Rounded.Translate,
                            title = s.followSystemLanguageTitle,
                            checked = appLanguageFollowSystem,
                            onCheckedChange = onSetAppLanguageFollowSystem,
                            testTag = "settings_system_language"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsDropdownField(
                            icon = Icons.Rounded.Translate,
                            label = s.appLanguageTitle,
                            selectedText = if (appLanguageFollowSystem) {
                                "${currentLang.nativeName} · System"
                            } else {
                                currentLang.nativeName
                            },
                            options = AppLanguage.entries,
                            isSelected = { it == currentLang },
                            optionLabel = { "${it.nativeName} (${it.englishName})" },
                            optionTestTag = { "settings_language_${it.code}" },
                            fieldTestTag = "settings_language_dropdown",
                            onSelect = { onSelectAppLanguage(it.code) }
                        )
                    }
                }

                // 2. Maps & Navigation
                item {
                    SettingsSectionCard(title = "MAPS & NAVIGATION") {
                        SettingsDropdownField(
                            icon = Icons.Rounded.Straighten,
                            label = s.unitsTitle,
                            selectedText = "${measurementUnit.label} (${measurementUnit.shortDesc})",
                            options = MeasurementUnit.entries,
                            isSelected = { it == measurementUnit },
                            optionLabel = { "${it.label} (${it.shortDesc})" },
                            optionTestTag = { "settings_unit_${it.prefValue.lowercase()}" },
                            fieldTestTag = "settings_units_dropdown",
                            onSelect = onSelectMeasurementUnit
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsToggleRow(
                            icon = Icons.Rounded.FiberManualRecord,
                            iconTint = if (autoRecordNavTrack) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            title = s.autoRecordTitle,
                            checked = autoRecordNavTrack,
                            onCheckedChange = onSetAutoRecordNavTrack,
                            testTag = "settings_autorecord"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsToggleRow(
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            title = "Voice Guidance",
                            checked = voiceGuidanceEnabled,
                            onCheckedChange = { onToggleVoiceGuidance() },
                            testTag = "settings_nav_voice"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsToggleRow(
                            icon = Icons.Rounded.AltRoute,
                            title = "Auto-Reroute",
                            checked = autoRerouteEnabled,
                            onCheckedChange = onSetAutoRerouteEnabled,
                            testTag = "settings_nav_auto_reroute"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsToggleRow(
                            icon = Icons.Rounded.PictureInPictureAlt,
                            title = "Auto-PiP",
                            checked = pipAutoEnterEnabled,
                            onCheckedChange = onSetPipAutoEnterEnabled,
                            testTag = "settings_nav_auto_pip"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsToggleRow(
                            icon = Icons.Rounded.Bolt,
                            title = "Wake on Turn",
                            checked = wakeOnTurnEnabled,
                            onCheckedChange = onSetWakeOnTurnEnabled,
                            testTag = "settings_nav_wake_turn"
                        )
                    }
                }

                // 3. Weather & Forecast
                item {
                    val weatherScope = rememberCoroutineScope()
                    var cacheStatus by remember { mutableStateOf(WeatherCacheStatus()) }
                    var isCachingWeather by remember { mutableStateOf(false) }
                    var cacheMessage by remember { mutableStateOf<String?>(null) }
                    var lastLatLon by remember { mutableStateOf<Pair<Double, Double>?>(null) }
                    var customUrlDraft by remember(weatherCustomSourceUrl) {
                        mutableStateOf(weatherCustomSourceUrl)
                    }
                    val trimmedDraft = customUrlDraft.trim()
                    val isValidCustomUrl = trimmedDraft.isEmpty() ||
                        trimmedDraft.startsWith("https://", ignoreCase = true) ||
                        trimmedDraft.startsWith("http://", ignoreCase = true)

                    LaunchedEffect(Unit) {
                        val loaded = WeatherCacheStore.load(context)
                        if (loaded != null) {
                            lastLatLon = loaded.centerLat to loaded.centerLon
                        }
                        cacheStatus = WeatherCacheStore.getStatus(context, loaded)
                    }

                    SettingsSectionCard(title = "WEATHER") {
                        SettingsDropdownField(
                            icon = Icons.Rounded.Thermostat,
                            label = "Weather units",
                            selectedText = "${weatherUnit.label} (${weatherUnit.shortDesc})",
                            options = WeatherUnit.entries,
                            isSelected = { it == weatherUnit },
                            optionLabel = { "${it.label} (${it.shortDesc})" },
                            optionTestTag = { "settings_weather_unit_${it.prefValue.lowercase()}" },
                            fieldTestTag = "settings_weather_units_dropdown",
                            onSelect = onSelectWeatherUnit
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsDropdownField(
                            icon = Icons.Rounded.Cloud,
                            label = "Forecast source",
                            selectedText = weatherDataSource.label,
                            options = WeatherDataSource.entries,
                            isSelected = { it == weatherDataSource },
                            optionLabel = { it.label },
                            optionTestTag = { "settings_weather_source_${it.prefValue.lowercase()}" },
                            fieldTestTag = "settings_weather_source_dropdown",
                            onSelect = onSelectWeatherDataSource
                        )

                        if (weatherDataSource == WeatherDataSource.CUSTOM) {
                            OutlinedTextField(
                                value = customUrlDraft,
                                onValueChange = { customUrlDraft = it },
                                singleLine = true,
                                isError = !isValidCustomUrl,
                                label = { Text("Custom endpoint URL") },
                                placeholder = { Text("https://api.open-meteo.com/v1/forecast") },
                                supportingText = if (!isValidCustomUrl) {
                                    { Text("Enter a valid http:// or https:// URL") }
                                } else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_weather_custom_url_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = {
                                        val defaultUrl = WeatherDataSource.OPEN_METEO.baseUrl
                                        customUrlDraft = defaultUrl
                                        onSaveWeatherCustomSourceUrl(defaultUrl)
                                    }
                                ) {
                                    Text("Use Default")
                                }
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    enabled = isValidCustomUrl && trimmedDraft != weatherCustomSourceUrl,
                                    onClick = { onSaveWeatherCustomSourceUrl(trimmedDraft) },
                                    modifier = Modifier.testTag("settings_weather_custom_url_save")
                                ) {
                                    Text("Save URL")
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        SettingsToggleRow(
                            icon = if (cacheStatus.exists) Icons.Rounded.CloudDone else Icons.Rounded.CloudDownload,
                            iconTint = if (weatherAutoCacheEnabled) NomadTheme.colors.ok else MaterialTheme.colorScheme.onSurfaceVariant,
                            title = "Auto-cache predictions",
                            subtitle = if (cacheStatus.exists) {
                                buildString {
                                    append(cacheStatus.ageLabel())
                                    if (cacheStatus.sizeBytes > 0L) {
                                        append(" · ${OfflineMapEstimator.formatBytes(cacheStatus.sizeBytes)}")
                                    }
                                }
                            } else null,
                            checked = weatherAutoCacheEnabled,
                            onCheckedChange = onSetWeatherAutoCacheEnabled,
                            testTag = "settings_weather_autocache"
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CacheDatasetBadge("Forecast", cacheStatus.hasGrid)
                            CacheDatasetBadge("AQI", cacheStatus.hasAqi)
                            CacheDatasetBadge("Radar", cacheStatus.hasRadar)
                            CacheDatasetBadge("Fires (${cacheStatus.wildfiresCount})", cacheStatus.wildfiresCount > 0)
                            CacheDatasetBadge("Storms (${cacheStatus.cyclonesCount})", cacheStatus.cyclonesCount > 0)
                        }

                        cacheMessage?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    isCachingWeather = true
                                    cacheMessage = null
                                    val (lat, lon) = weatherCacheGpsLocation ?: lastLatLon ?: (0.0 to 0.0)
                                    weatherScope.launch {
                                        val fetched = WeatherLayerClient.fetchAll(
                                            centerLat = lat,
                                            centerLon = lon,
                                            zoom = 7.5,
                                            forecastBaseUrl = weatherDataSource.resolveForecastUrl(weatherCustomSourceUrl)
                                        )
                                        if (fetched.gridPoints.isNotEmpty() || fetched.hazards.isNotEmpty()) {
                                            WeatherCacheStore.save(context, fetched)
                                            cacheStatus = WeatherCacheStore.getStatus(context, fetched)
                                            lastLatLon = lat to lon
                                            cacheMessage = "Weather cached offline"
                                        } else {
                                            cacheMessage = "Offline — unable to cache"
                                        }
                                        isCachingWeather = false
                                    }
                                },
                                enabled = !isCachingWeather,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("weather_cache_now_button")
                            ) {
                                if (isCachingWeather) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(if (isCachingWeather) "Caching…" else "Cache Now", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    weatherScope.launch {
                                        WeatherCacheStore.clear(context)
                                        cacheStatus = WeatherCacheStatus()
                                        cacheMessage = "Cache cleared"
                                    }
                                },
                                enabled = cacheStatus.exists && !isCachingWeather,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("weather_clear_cache_button")
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Clear", maxLines = 1)
                            }
                        }
                    }
                }

                // 4. AI & Performance
                item {
                    SettingsSectionCard(title = s.sectionAiPerformance) {
                        SettingsDropdownField(
                            icon = Icons.Rounded.Speed,
                            label = s.offlineLlmProfileTitle,
                            selectedText = offlineLlmProfile.shortLabel,
                            options = OfflineLlmProfile.entries,
                            isSelected = { it == offlineLlmProfile },
                            optionLabel = { it.shortLabel },
                            optionTestTag = { "settings_llm_profile_${it.name.lowercase()}" },
                            fieldTestTag = "settings_llm_profile_dropdown",
                            onSelect = onSelectOfflineLlmProfile
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        SettingsToggleRow(
                            icon = Icons.Rounded.RocketLaunch,
                            iconTint = if (aiMaxMode) NomadTheme.colors.ok else MaterialTheme.colorScheme.primary,
                            title = s.maxModeTitle,
                            badgeText = if (aiMaxMode) "ON" else null,
                            checked = aiMaxMode,
                            onCheckedChange = onSetAiMaxMode,
                            testTag = "settings_max_mode"
                        )

                        if (aiMaxMode) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (!hasDndAccess) {
                                    OutlinedButton(
                                        onClick = { MaxModeController.openDndAccessSettings(context) },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("settings_grant_dnd_button")
                                    ) {
                                        Text("Grant DND Access")
                                    }
                                }
                                OutlinedButton(
                                    onClick = { MaxModeController.openThisAppDetailsSettings(context) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("settings_app_permissions_button")
                                ) {
                                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Permissions")
                                }
                                OutlinedButton(
                                    onClick = { MaxModeController.openBatteryOptimizationSettings(context) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("settings_battery_optimization_button")
                                ) {
                                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Battery")
                                }
                                OutlinedButton(
                                    onClick = { MaxModeController.openAppManagementSettings(context) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("settings_manage_apps_button")
                                ) {
                                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("All Apps")
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        SettingsActionRow(
                            icon = Icons.Rounded.Memory,
                            title = s.engineGovernorTitle,
                            subtitle = "${"%.1f".format(availRamGb)} / ${"%.1f".format(totalRamGb)} GB RAM · ${hardware.tier.label}",
                            onClick = onOpenGovernor,
                            showChevron = true,
                            testTag = "settings_governor_row"
                        )
                    }
                }

                // 5. Storage & Backup
                item {
                    SettingsSectionCard(title = "STORAGE & BACKUP") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$installedPackCount pack(s) · ${"%.1f".format(usedMb)} MB",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "${"%.1f".format(hardware.storageFreeGb)} GB free",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NomadTheme.colors.ok
                                )
                            }
                            LinearProgressIndicator(
                                progress = { usedFraction.coerceAtLeast(0.02f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        if (volumes.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SettingsDropdownField(
                                    icon = if (activeVolume?.isRemovableSd == true) Icons.Rounded.SdCard else Icons.Rounded.PhoneAndroid,
                                    label = "Storage location",
                                    selectedText = activeVolume?.let { "${it.label} (${it.freeLabel})" } ?: "Internal Storage",
                                    options = volumes,
                                    isSelected = { it.id == activeVolume?.id },
                                    optionLabel = { "${it.label} (${it.freeLabel})" },
                                    optionTestTag = { "settings_storage_volume_${it.id}" },
                                    fieldTestTag = "settings_storage_volume_dropdown",
                                    onSelect = { onSelectVolume(it.id) },
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = { folderPicker.launch(null) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                                    modifier = Modifier
                                        .padding(top = 6.dp)
                                        .testTag("settings_sd_folder_button")
                                ) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = s.sdFolder, modifier = Modifier.size(18.dp))
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Internal Storage",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                OutlinedButton(
                                    onClick = { folderPicker.launch(null) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("settings_sd_folder_button")
                                ) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(s.sdFolder)
                                }
                            }
                        }

                        if (customFolderLabel != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = s.externalMirrorFolder,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NomadTheme.colors.ok
                                    )
                                    Text(
                                        text = customFolderLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(
                                    onClick = { onSetCustomSafFolder(null) },
                                    modifier = Modifier.testTag("settings_clear_saf_button")
                                ) {
                                    Text(s.clear)
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        SettingsActionRow(
                            icon = Icons.Rounded.DeleteSweep,
                            title = s.clearPartialDownloads,
                            onClick = onClearPartialDownloads,
                            testTag = "settings_clear_partials_row"
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        SettingsActionRow(
                            icon = Icons.Rounded.Backup,
                            title = s.exportBackupTitle,
                            onClick = {
                                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                backupExportLauncher.launch("nomad_vault_$stamp.nomadbackup.json")
                            },
                            showChevron = true,
                            testTag = "settings_export_backup"
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        SettingsActionRow(
                            icon = Icons.Rounded.RestorePage,
                            title = s.restoreBackupTitle,
                            onClick = {
                                backupImportLauncher.launch(arrayOf("application/json", "*/*"))
                            },
                            showChevron = true,
                            testTag = "settings_restore_backup"
                        )
                    }
                }

                // 6. Field Server (LAN Wi-Fi Sharing)
                item {
                    FieldServerSettingsCard(
                        config = serverConfig,
                        status = serverStatus,
                        onSave = onSaveServerSettings,
                        onClearPassword = onClearServerPassword,
                        onToggleServer = onToggleServer
                    )
                }

                // 7. System & About
                item {
                    SettingsSectionCard(title = "SYSTEM") {
                        SettingsActionRow(
                            icon = Icons.Rounded.Widgets,
                            title = "Widgets Hub",
                            onClick = onOpenWidgets,
                            showChevron = true,
                            testTag = "settings_widgets_row"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsActionRow(
                            icon = if (notificationsAllowed) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                            title = if (notificationsAllowed) s.notificationsAllowedTitle else s.notificationsBlockedTitle,
                            onClick = onRequestNotifications,
                            showChevron = true,
                            testTag = "settings_notifications_row"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsActionRow(
                            icon = Icons.Rounded.Info,
                            title = s.aboutTitle,
                            onClick = onOpenAbout,
                            showChevron = true,
                            testTag = "settings_about_row"
                        )
                    }
                }
            }
        }
    }

    pendingRestore?.let { (summary, rawJson) ->
        val dateText = remember(summary.exportedAtMs) {
            if (summary.exportedAtMs > 0L) {
                SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault()).format(Date(summary.exportedAtMs))
            } else "Unknown date"
        }
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("Merge Backup into Vault?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Backup created: $dateText",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "• ${summary.docsCount} Library documents\n" +
                            "• ${summary.highlightsCount} Field clippings\n" +
                            "• ${summary.chatSessionsCount} AI chats (${summary.messagesCount} turns)\n" +
                            "• ${summary.pinsCount} map pins & ${summary.tracksCount} tracks",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Existing records are preserved; missing items will be added cleanly.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onConfirmRestoreBackup(rawJson)
                        pendingRestore = null
                    },
                    modifier = Modifier.testTag("settings_confirm_restore_button")
                ) {
                    Text("Merge & Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    restoreInspectError?.let { err ->
        AlertDialog(
            onDismissRequest = { restoreInspectError = null },
            title = { Text("Invalid Backup File") },
            text = { Text(err, style = MaterialTheme.typography.bodySmall) },
            confirmButton = {
                TextButton(onClick = { restoreInspectError = null }) {
                    Text("OK")
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp)
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                content()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> SettingsDropdownField(
    icon: ImageVector,
    label: String,
    selectedText: String,
    options: List<T>,
    isSelected: (T) -> Boolean,
    optionLabel: (T) -> String,
    optionTestTag: (T) -> String,
    fieldTestTag: String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = selectedText,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            label = { Text(label) },
            leadingIcon = {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
            },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth()
                .testTag(fieldTestTag)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                val selected = isSelected(option)
                DropdownMenuItem(
                    text = {
                        Text(
                            text = optionLabel(option),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    },
                    trailingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                    modifier = Modifier.testTag(optionTestTag(option))
                )
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
    showChevron: Boolean = false,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FieldServerSettingsCard(
    config: NomadServerConfig,
    status: NomadServerStatus,
    onSave: (String, Int, Boolean, String?, Boolean) -> Unit,
    onClearPassword: () -> Unit,
    onToggleServer: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var nameDraft by remember(config.serverName) { mutableStateOf(config.serverName) }
    var portDraft by remember(config.port) { mutableStateOf(config.port.toString()) }
    var lockDraft by remember(config.lockEnabled) { mutableStateOf(config.lockEnabled) }
    var passwordDraft by remember { mutableStateOf("") }
    var uploadsDraft by remember(config.allowUploads) { mutableStateOf(config.allowUploads) }

    val s = LocalAppStrings.current
    SettingsSectionCard(title = s.sectionFieldServer) {
        SettingsToggleRow(
            icon = Icons.Rounded.Wifi,
            iconTint = if (status.isRunning) NomadTheme.colors.ok else MaterialTheme.colorScheme.primary,
            title = if (status.isRunning) "Server Active · ${status.url}" else s.serverLocalTitle,
            subtitle = if (status.isRunning) "${status.requestCount} requests · ${status.receivedFilesCount} files" else null,
            checked = status.isRunning,
            onCheckedChange = { onToggleServer() },
            testTag = "settings_server"
        )

        if (status.isRunning) {
            var showQrDialog by remember { mutableStateOf(false) }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = NomadTheme.colors.okContainer,
                border = BorderStroke(1.dp, NomadTheme.colors.ok.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = status.url,
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = NomadTheme.colors.ok,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { clipboard.setText(AnnotatedString(status.url)) }) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy server URL",
                            tint = NomadTheme.colors.ok,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            ServerQrPairingRow(
                serverUrl = status.url,
                onExpandQr = { showQrDialog = true }
            )

            if (showQrDialog) {
                AlertDialog(
                    onDismissRequest = { showQrDialog = false },
                    title = { Text("Scan to Open Field Server") },
                    text = {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            QrCodeCanvas(
                                content = status.url,
                                size = 230.dp
                            )
                            Text(
                                text = status.url,
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = NomadTheme.colors.ok
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showQrDialog = false }) {
                            Text("Close")
                        }
                    }
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = nameDraft,
                onValueChange = { nameDraft = it },
                label = { Text("Server Name") },
                singleLine = true,
                modifier = Modifier
                    .weight(1.7f)
                    .testTag("settings_server_name_input")
            )
            OutlinedTextField(
                value = portDraft,
                onValueChange = { portDraft = it.filter(Char::isDigit).take(5) },
                label = { Text("Port") },
                singleLine = true,
                modifier = Modifier
                    .weight(0.9f)
                    .testTag("settings_server_port_input")
            )
        }

        SettingsToggleRow(
            icon = if (lockDraft) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
            iconTint = if (lockDraft) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            title = if (lockDraft) "Password Protected" else "Open on Wi-Fi",
            checked = lockDraft,
            onCheckedChange = { lockDraft = it },
            testTag = "settings_server_lock"
        )

        if (lockDraft) {
            OutlinedTextField(
                value = passwordDraft,
                onValueChange = { passwordDraft = it },
                label = { Text(if (config.hasPassword) "New Password (optional)" else "Server Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_server_password_input")
            )
        }

        SettingsToggleRow(
            icon = Icons.Rounded.Backup,
            iconTint = if (uploadsDraft) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            title = "Allow receiving files",
            checked = uploadsDraft,
            onCheckedChange = { uploadsDraft = it },
            testTag = "settings_server_uploads"
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    val p = portDraft.toIntOrNull() ?: 8765
                    onSave(nameDraft, p, lockDraft, passwordDraft.takeIf { it.isNotBlank() }, uploadsDraft)
                    passwordDraft = ""
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("settings_server_save_button")
            ) {
                Text(s.saveServerSettings)
            }
            if (config.hasPassword) {
                TextButton(onClick = onClearPassword) {
                    Text(s.clearPassword)
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    badgeText: String? = null,
    iconTint: Color? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp)
            .testTag("${testTag}_row"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint ?: if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        color = NomadTheme.colors.okContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = badgeText,
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = NomadTheme.colors.ok,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag("${testTag}_switch")
        )
    }
}

@Composable
private fun CacheDatasetBadge(
    label: String,
    ready: Boolean
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (ready) NomadTheme.colors.okContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = 1.dp,
            color = if (ready) NomadTheme.colors.ok.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Text(
            text = label,
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (ready) NomadTheme.colors.ok else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
