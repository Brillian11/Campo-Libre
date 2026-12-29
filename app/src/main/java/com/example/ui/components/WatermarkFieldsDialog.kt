package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Grid3x3
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.GeoWatermarkConfig
import com.example.ui.theme.MonoFontFamily

@Composable
fun WatermarkFieldsDialog(
    watermarkEnabled: Boolean,
    onWatermarkEnabledChange: (Boolean) -> Unit,
    config: GeoWatermarkConfig,
    onConfigChange: (GeoWatermarkConfig) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF0E1714),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .heightIn(max = 620.dp)
                .testTag("watermark_fields_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Watermark",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = if (watermarkEnabled) {
                                "${config.visibleCount} / ${config.totalCount} items shown on photos & videos"
                            } else {
                                "Watermark is currently off"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("watermark_fields_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close watermark settings",
                            tint = Color.White
                        )
                    }
                }

                // Master Watermark Enable / Disable switch (applies to Photo & Video)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (watermarkEnabled) Color(0x28F59E0B) else Color.White.copy(alpha = 0.06f),
                    border = BorderStroke(
                        width = 0.8.dp,
                        color = if (watermarkEnabled) Color(0xFFF59E0B).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clickable { onWatermarkEnabledChange(!watermarkEnabled) }
                        .testTag("watermark_master_toggle_row")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Show Watermark (Photo & Video)",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                            Text(
                                text = "Stamp live HUD details onto captured photos and videos",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = watermarkEnabled,
                            onCheckedChange = onWatermarkEnabledChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF1F1300),
                                checkedTrackColor = Color(0xFFF59E0B),
                                uncheckedThumbColor = Color(0xFF94A3B8),
                                uncheckedTrackColor = Color(0xFF1E293B)
                            ),
                            modifier = Modifier.testTag("watermark_master_switch")
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Quick presets row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PresetPill(
                        label = "Show All",
                        selected = watermarkEnabled && config == GeoWatermarkConfig.ALL,
                        onClick = {
                            onWatermarkEnabledChange(true)
                            onConfigChange(GeoWatermarkConfig.ALL)
                        },
                        modifier = Modifier.testTag("watermark_preset_all")
                    )
                    PresetPill(
                        label = "Minimal",
                        selected = watermarkEnabled && config == GeoWatermarkConfig.MINIMAL,
                        onClick = {
                            onWatermarkEnabledChange(true)
                            onConfigChange(GeoWatermarkConfig.MINIMAL)
                        },
                        modifier = Modifier.testTag("watermark_preset_minimal")
                    )
                }

                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

                // Scrollable field toggles
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    WatermarkSectionHeader("Location & Header")
                    WatermarkToggleRow(
                        icon = Icons.Rounded.Badge,
                        tint = Color(0xFFFCD34D),
                        label = "Brand & Place Title",
                        checked = config.showBrandTitle,
                        testTag = "watermark_toggle_brand",
                        onToggle = { onConfigChange(config.copy(showBrandTitle = it)) }
                    )
                    WatermarkToggleRow(
                        icon = Icons.Rounded.Schedule,
                        tint = Color(0xFFCBD5E1),
                        label = "Date & Time",
                        checked = config.showTimestamp,
                        testTag = "watermark_toggle_timestamp",
                        onToggle = { onConfigChange(config.copy(showTimestamp = it)) }
                    )
                    WatermarkToggleRow(
                        icon = Icons.Rounded.GpsFixed,
                        tint = Color(0xFF94A3B8),
                        label = "GPS Accuracy (±m)",
                        checked = config.showAccuracy,
                        testTag = "watermark_toggle_accuracy",
                        onToggle = { onConfigChange(config.copy(showAccuracy = it)) }
                    )
                    WatermarkToggleRow(
                        icon = Icons.Rounded.Place,
                        tint = Color(0xFFF59E0B),
                        label = "Address Line",
                        checked = config.showAddress,
                        testTag = "watermark_toggle_address",
                        onToggle = { onConfigChange(config.copy(showAddress = it)) }
                    )

                    WatermarkSectionHeader("Weather, Air & Elevation")
                    WatermarkToggleRow(
                        icon = Icons.Rounded.Terrain,
                        tint = Color(0xFF4ADE80),
                        label = "Elevation",
                        checked = config.showElevation,
                        testTag = "watermark_toggle_elevation",
                        onToggle = { onConfigChange(config.copy(showElevation = it)) }
                    )
                    WatermarkToggleRow(
                        icon = Icons.Rounded.WbSunny,
                        tint = Color(0xFFFBBF24),
                        label = "Temperature & Weather",
                        checked = config.showWeather,
                        testTag = "watermark_toggle_weather",
                        onToggle = { onConfigChange(config.copy(showWeather = it)) }
                    )
                    WatermarkToggleRow(
                        icon = Icons.Rounded.Air,
                        tint = Color(0xFF4ADE80),
                        label = "Air Quality (AQI)",
                        checked = config.showAqi,
                        testTag = "watermark_toggle_aqi",
                        onToggle = { onConfigChange(config.copy(showAqi = it)) }
                    )
                    WatermarkToggleRow(
                        icon = Icons.Rounded.Thermostat,
                        tint = Color(0xFFFDBA74),
                        label = "Feels Like",
                        checked = config.showFeelsLike,
                        testTag = "watermark_toggle_feels_like",
                        onToggle = { onConfigChange(config.copy(showFeelsLike = it)) }
                    )
                    WatermarkToggleRow(
                        icon = Icons.Rounded.WaterDrop,
                        tint = Color(0xFF38BDF8),
                        label = "Humidity",
                        checked = config.showHumidity,
                        testTag = "watermark_toggle_humidity",
                        onToggle = { onConfigChange(config.copy(showHumidity = it)) }
                    )
                    WatermarkToggleRow(
                        icon = Icons.Rounded.Air,
                        tint = Color(0xFFCBD5E1),
                        label = "Wind Speed & Direction",
                        checked = config.showWind,
                        testTag = "watermark_toggle_wind",
                        onToggle = { onConfigChange(config.copy(showWind = it)) }
                    )
                    WatermarkToggleRow(
                        icon = Icons.Rounded.Cloud,
                        tint = Color(0xFFA7F3D0),
                        label = "PM2.5 / PM10",
                        checked = config.showPm,
                        testTag = "watermark_toggle_pm",
                        onToggle = { onConfigChange(config.copy(showPm = it)) }
                    )
                    WatermarkToggleRow(
                        icon = Icons.Rounded.WbTwilight,
                        tint = Color(0xFFFCD34D),
                        label = "Sunrise & Sunset",
                        checked = config.showSunTimes,
                        testTag = "watermark_toggle_sun",
                        onToggle = { onConfigChange(config.copy(showSunTimes = it)) }
                    )

                    WatermarkSectionHeader("Coordinates & Notes")
                    WatermarkToggleRow(
                        icon = Icons.Rounded.MyLocation,
                        tint = Color(0xFF4ADE80),
                        label = "Decimal Coordinates (DD)",
                        checked = config.showDecimalCoords,
                        testTag = "watermark_toggle_dd",
                        onToggle = { onConfigChange(config.copy(showDecimalCoords = it)) }
                    )
                    WatermarkToggleRow(
                        icon = Icons.Rounded.NightsStay,
                        tint = Color(0xFFCBD5E1),
                        label = "DMS Coordinates",
                        checked = config.showDmsCoords,
                        testTag = "watermark_toggle_dms",
                        onToggle = { onConfigChange(config.copy(showDmsCoords = it)) }
                    )
                    WatermarkToggleRow(
                        icon = Icons.Rounded.Grid3x3,
                        tint = Color(0xFF7DD3FC),
                        label = "MGRS Grid Reference",
                        checked = config.showMgrs,
                        testTag = "watermark_toggle_mgrs",
                        onToggle = { onConfigChange(config.copy(showMgrs = it)) }
                    )
                    WatermarkToggleRow(
                        icon = Icons.Rounded.Explore,
                        tint = Color(0xFFFCD34D),
                        label = "Compass Bearing & Speed",
                        checked = config.showBearingSpeed,
                        testTag = "watermark_toggle_bearing",
                        onToggle = { onConfigChange(config.copy(showBearingSpeed = it)) }
                    )
                    WatermarkToggleRow(
                        icon = Icons.Rounded.Edit,
                        tint = Color(0xFFFEF3C7),
                        label = "Caption Note",
                        checked = config.showNote,
                        testTag = "watermark_toggle_note",
                        onToggle = { onConfigChange(config.copy(showNote = it)) }
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun PresetPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Color(0xFFF59E0B) else Color.White.copy(alpha = 0.08f),
        border = BorderStroke(
            width = 0.8.dp,
            color = if (selected) Color(0xFFFCD34D) else Color.White.copy(alpha = 0.16f)
        ),
        modifier = modifier
    ) {
        Text(
            text = label,
            fontFamily = MonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) Color(0xFF1F1300) else Color.White,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun WatermarkSectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        fontFamily = MonoFontFamily,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = Color(0xFFFCD34D),
        modifier = Modifier.padding(start = 6.dp, top = 10.dp, bottom = 2.dp)
    )
}

@Composable
private fun WatermarkToggleRow(
    icon: ImageVector,
    tint: Color,
    label: String,
    checked: Boolean,
    testTag: String,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onToggle(!checked) }
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) tint else Color.White.copy(alpha = 0.35f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (checked) Color.White else Color.White.copy(alpha = 0.48f),
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF1F1300),
                checkedTrackColor = Color(0xFFF59E0B),
                uncheckedThumbColor = Color(0xFF94A3B8),
                uncheckedTrackColor = Color(0xFF1E293B)
            )
        )
    }
}
