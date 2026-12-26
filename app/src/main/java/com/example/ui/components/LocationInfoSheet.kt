package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Accessible
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.TripOrigin
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.core.DailyForecastDay
import com.example.core.GeoMath
import com.example.core.LocationInfoClient
import com.example.core.LocationInfoData
import com.example.core.MeasurementUnit
import com.example.core.PlacePhotoItem
import com.example.core.PlaceRichDetails
import com.example.core.WeatherUnit
import com.example.ui.theme.LocalMeasurementUnit
import com.example.ui.theme.LocalWeatherUnit
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationInfoSheet(
    info: LocationInfoData?,
    isLoading: Boolean,
    showWeather: Boolean = true,
    onRefresh: () -> Unit,
    onCopyCoords: (String) -> Unit,
    onDropOrSavePin: () -> Unit,
    onNavigateHere: (() -> Unit)? = null,
    onSetAsStart: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val unit = LocalMeasurementUnit.current
    val weatherUnit = LocalWeatherUnit.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var fullscreenPhoto by remember { mutableStateOf<PlacePhotoItem?>(null) }
    var failedPhotoUrls by remember(info?.richDetails?.photos) { mutableStateOf<Set<String>>(emptySet()) }

    fullscreenPhoto?.let { photo ->
        Dialog(
            onDismissRequest = { fullscreenPhoto = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            var fullLoading by remember(photo.url) { mutableStateOf(true) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f))
                    .clickable { fullscreenPhoto = null }
            ) {
                if (fullLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier
                            .size(28.dp)
                            .align(Alignment.Center)
                    )
                }
                AsyncImage(
                    model = photo.url,
                    contentDescription = photo.title.ifBlank { "Place photo" },
                    contentScale = ContentScale.Fit,
                    onLoading = { fullLoading = true },
                    onSuccess = { fullLoading = false },
                    onError = {
                        fullLoading = false
                        failedPhotoUrls = failedPhotoUrls + photo.url
                        fullscreenPhoto = null
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                )
                IconButton(
                    onClick = { fullscreenPhoto = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close photo preview",
                        tint = Color.White
                    )
                }
                if (photo.title.isNotBlank() || photo.attribution.isNotBlank()) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(20.dp)
                    ) {
                        Text(
                            text = listOf(photo.title, photo.attribution).filter { it.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (info?.isFromGps == true) {
                                    Icons.Rounded.GpsFixed
                                } else {
                                    inferPlaceIcon(
                                        category = info?.richDetails?.category,
                                        name = info?.placeName ?: info?.sourceTitle,
                                        subtitle = info?.addressLine,
                                        fallback = Icons.Rounded.Place
                                    )
                                },
                                contentDescription = info?.richDetails?.category ?: "Location",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        val displayTitle = info?.placeName?.takeIf { it.isNotBlank() }
                            ?: info?.sourceTitle
                            ?: "Location Info"
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                info == null -> "Reading coordinates…"
                                info.isFromGps -> "Live GPS position" + (info.gpsAccuracyM?.let { " · ±${it.toInt()}m" } ?: "")
                                !info.sourceTitle.equals(displayTitle, ignoreCase = true) -> info.sourceTitle
                                !info.richDetails.category.isNullOrBlank() -> info.richDetails.category
                                !info.addressLine.isNullOrBlank() -> info.addressLine
                                else -> GeoMath.formatCoord(info.latitude, info.longitude)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (info?.isFromGps == true) NomadTheme.colors.ok
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = !isLoading,
                    modifier = Modifier.testTag("location_info_refresh_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh location info")
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("location_info_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close location info")
                }
            }

            if (info != null) {
                // Address line if available
                if (!info.addressLine.isNullOrBlank()) {
                    Text(
                        text = info.addressLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Real place photo gallery (Wikipedia / Wikimedia Commons / OSM image tag)
                val visiblePhotos = remember(info.richDetails.photos, failedPhotoUrls) {
                    info.richDetails.photos.filterNot { it.url in failedPhotoUrls }
                }
                if (visiblePhotos.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .testTag("location_info_photo_gallery"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        visiblePhotos.forEach { photo ->
                            var photoLoading by remember(photo.url) { mutableStateOf(true) }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .width(if (visiblePhotos.size == 1) 280.dp else 188.dp)
                                    .height(132.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { fullscreenPhoto = photo }
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    if (photoLoading) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .align(Alignment.Center)
                                        )
                                    }
                                    AsyncImage(
                                        model = photo.url,
                                        contentDescription = photo.title.ifBlank { info.placeName ?: info.sourceTitle },
                                        contentScale = ContentScale.Crop,
                                        onLoading = { photoLoading = true },
                                        onSuccess = { photoLoading = false },
                                        onError = {
                                            photoLoading = false
                                            failedPhotoUrls = failedPhotoUrls + photo.url
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.58f),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            text = photo.attribution,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Short place description & rich OSM metadata card
                if (info.richDetails.hasAnyExtraInfo) {
                    PlaceRichDetailsCard(
                        details = info.richDetails,
                        placeName = info.placeName ?: info.sourceTitle,
                        onOpenUrl = { url ->
                            val safeUrl = if (url.startsWith("http", ignoreCase = true)) url else "https://$url"
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)))
                            }
                        },
                        onDialPhone = { phone ->
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                            }
                        }
                    )
                }

                // Offline hint
                if (info.isOfflineFallback && !isLoading) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, NomadTheme.colors.warn.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudOff,
                                contentDescription = null,
                                tint = NomadTheme.colors.warn,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (showWeather) {
                                    "Offline — showing local GPS data. Connect to load address, weather & AQI."
                                } else {
                                    "Offline — showing local GPS data. Connect to load address & elevation."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = NomadTheme.colors.warn
                            )
                        }
                    }
                }

                // Hero strip: Elevation always; Weather & AQI only when showWeather is true
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Elevation
                    HeroMetricCard(
                        icon = Icons.Rounded.Terrain,
                        iconTint = NomadTheme.colors.ok,
                        label = "ELEVATION",
                        value = info.elevationM?.let { GeoMath.formatElevation(it.toInt(), unit) } ?: "—",
                        sub = if (info.elevationSource != "Unavailable") "${info.elevationSource} alt." else "No data",
                        modifier = Modifier.weight(1f)
                    )
                    if (showWeather) {
                        // Temperature & Weather
                        val tempStr = info.temperatureC?.let { weatherUnit.formatTemp(it) } ?: "—"
                        HeroMetricCard(
                            icon = weatherIcon(info.weatherCode, info.isDay),
                            iconTint = MaterialTheme.colorScheme.primary,
                            label = "WEATHER",
                            value = tempStr,
                            sub = info.weatherLabel ?: if (isLoading) "Loading…" else "Offline",
                            modifier = Modifier.weight(1f)
                        )
                        // AQI
                        val aqiColor = aqiColor(info.usAqi)
                        HeroMetricCard(
                            icon = Icons.Rounded.Air,
                            iconTint = aqiColor,
                            label = "AIR (AQI)",
                            value = info.usAqi?.toString() ?: "—",
                            sub = info.aqiCategory ?: if (isLoading) "Loading…" else "Offline",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Secondary environment details
                val hasWeatherDetails = showWeather && (
                    info.apparentTempC != null || info.humidityPct != null ||
                        info.windSpeedKmh != null || info.pm25 != null || info.sunrise != null
                    )
                if (hasWeatherDetails) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MiniDetailCell(
                                    icon = Icons.Rounded.Thermostat,
                                    label = "Feels like",
                                    value = info.apparentTempC?.let { weatherUnit.formatTemp(it) } ?: "—",
                                    modifier = Modifier.weight(1f)
                                )
                                MiniDetailCell(
                                    icon = Icons.Rounded.WaterDrop,
                                    label = "Humidity",
                                    value = info.humidityPct?.let { "$it%" } ?: "—",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val windText = info.windSpeedKmh?.let { kmh ->
                                    val speedStr = weatherUnit.formatWind(kmh, decimals = 1)
                                    val dir = info.windDirDeg?.let { " ${GeoMath.cardinal(it.toDouble())}" }.orEmpty()
                                    "$speedStr$dir"
                                } ?: "—"
                                MiniDetailCell(
                                    icon = Icons.Rounded.Air,
                                    label = "Wind",
                                    value = windText,
                                    modifier = Modifier.weight(1f)
                                )
                                val pmText = when {
                                    info.pm25 != null && info.pm10 != null ->
                                        "${"%.0f".format(info.pm25)} / ${"%.0f".format(info.pm10)} µg/m³"
                                    info.pm25 != null -> "${"%.1f".format(info.pm25)} µg/m³"
                                    else -> "—"
                                }
                                MiniDetailCell(
                                    icon = Icons.Rounded.Cloud,
                                    label = "PM2.5 / PM10",
                                    value = pmText,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (info.sunrise != null || info.sunset != null) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    MiniDetailCell(
                                        icon = Icons.Rounded.WbTwilight,
                                        label = "Sunrise",
                                        value = info.sunrise ?: "—",
                                        modifier = Modifier.weight(1f)
                                    )
                                    MiniDetailCell(
                                        icon = Icons.Rounded.NightsStay,
                                        label = "Sunset",
                                        value = info.sunset ?: "—",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Next 7 Days Weather Forecast
                if (showWeather && info.dailyForecast.isNotEmpty()) {
                    SevenDayForecastCard(
                        days = info.dailyForecast,
                        weatherUnit = weatherUnit
                    )
                }

                // Coordinates & GPS Telemetry card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "COORDINATES",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = GeoMath.formatCoord(info.latitude, info.longitude),
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = LocationInfoClient.formatDms(info.latitude, info.longitude),
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (info.gpsSpeedMps != null || info.gpsBearingDeg != null) {
                                val speedKmh = (info.gpsSpeedMps ?: 0f) * 3.6f
                                val speedText = if (unit == MeasurementUnit.IMPERIAL) {
                                    "${"%.1f".format(Locale.US, speedKmh * 0.621371)} mph"
                                } else {
                                    "${"%.1f".format(Locale.US, speedKmh)} km/h"
                                }
                                val headingText = info.gpsBearingDeg?.let {
                                    " · ${"%.0f".format(it)}° ${GeoMath.cardinal(it.toDouble())}"
                                }.orEmpty()
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(top = 2.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Speed,
                                        contentDescription = null,
                                        tint = NomadTheme.colors.info,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "$speedText$headingText",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NomadTheme.colors.info
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = {
                                val text = "${"%.6f".format(Locale.US, info.latitude)}, ${"%.6f".format(Locale.US, info.longitude)}"
                                clipboard.setText(AnnotatedString(text))
                                onCopyCoords(text)
                            },
                            modifier = Modifier.testTag("location_info_copy_coords")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy coordinates",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Actions row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onDismiss()
                            onDropOrSavePin()
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("location_info_save_pin")
                    ) {
                        Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Pin", maxLines = 1)
                    }
                    if (onSetAsStart != null) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onSetAsStart()
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("location_info_set_start")
                        ) {
                            Icon(Icons.Rounded.TripOrigin, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Start Pt", maxLines = 1)
                        }
                    }
                    if (onNavigateHere != null) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onNavigateHere()
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("location_info_navigate")
                        ) {
                            Icon(Icons.Rounded.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Go", maxLines = 1)
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(strokeWidth = 2.5.dp)
                }
            }
        }
    }
}

@Composable
private fun HeroMetricCard(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = label,
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = iconTint,
                maxLines = 1
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MiniDetailCell(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp)
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatTemp(tempC: Double, unit: MeasurementUnit): String =
    if (unit == MeasurementUnit.IMPERIAL) {
        "${"%.0f".format(Locale.US, tempC * 9.0 / 5.0 + 32.0)}°F"
    } else {
        "${"%.0f".format(Locale.US, tempC)}°C"
    }

@Composable
private fun SevenDayForecastCard(
    days: List<DailyForecastDay>,
    weatherUnit: WeatherUnit
) {
    val weekMin = days.mapNotNull { it.tempMinC }.minOrNull() ?: 0.0
    val weekMax = days.mapNotNull { it.tempMaxC }.maxOrNull() ?: 1.0
    val weekSpan = (weekMax - weekMin).coerceAtLeast(1.0)
    val barBrush = Brush.horizontalGradient(
        listOf(
            Color(0xFF38BDF8),
            Color(0xFF34D399),
            Color(0xFFFBBF24),
            Color(0xFFF97316)
        )
    )

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("location_info_7day_forecast")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(bottom = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "7-DAY FORECAST",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            days.forEachIndexed { idx, day ->
                if (idx > 0) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (idx == 0) "Today" else formatForecastDayLabel(day.dateIso),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier.width(46.dp)
                    )

                    Row(
                        modifier = Modifier.width(56.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = weatherIcon(day.weatherCode, true),
                            contentDescription = day.weatherCode?.let { LocationInfoClient.wmoWeatherLabel(it) },
                            tint = when (day.weatherCode) {
                                0, 1 -> Color(0xFFFBBF24)
                                71, 73, 75, 77, 85, 86 -> Color(0xFFBAE6FD)
                                95, 96, 99 -> Color(0xFFA78BFA)
                                51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> Color(0xFF38BDF8)
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        val prob = day.precipProbMaxPct ?: 0
                        if (prob >= 15) {
                            Text(
                                text = "$prob%",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF38BDF8),
                                maxLines = 1
                            )
                        }
                    }

                    Text(
                        text = day.tempMinC?.let { weatherUnit.formatTempShort(it) } ?: "—",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        modifier = Modifier.width(34.dp)
                    )

                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    ) {
                        val dMin = (day.tempMinC ?: weekMin).coerceIn(weekMin, weekMax)
                        val dMax = (day.tempMaxC ?: weekMax).coerceIn(dMin, weekMax)
                        val startFrac = ((dMin - weekMin) / weekSpan).toFloat().coerceIn(0f, 1f)
                        val widthFrac = ((dMax - dMin) / weekSpan).toFloat().coerceIn(0.08f, 1f - startFrac)
                        Box(
                            modifier = Modifier
                                .offset(x = maxWidth * startFrac)
                                .width(maxWidth * widthFrac)
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(barBrush)
                        )
                    }

                    Text(
                        text = day.tempMaxC?.let { weatherUnit.formatTempShort(it) } ?: "—",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        modifier = Modifier.width(34.dp)
                    )
                }
            }
        }
    }
}

private fun formatForecastDayLabel(dateIso: String): String = runCatching {
    val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val parsed = parser.parse(dateIso.take(10)) ?: return dateIso.take(5)
    SimpleDateFormat("EEE", Locale.getDefault()).format(parsed)
}.getOrDefault(dateIso.take(5))

private fun weatherIcon(code: Int?, isDay: Boolean?): ImageVector = when (code) {
    0, 1 -> if (isDay == false) Icons.Rounded.NightsStay else Icons.Rounded.WbSunny
    2, 3, 45, 48 -> Icons.Rounded.Cloud
    71, 73, 75, 77, 85, 86 -> Icons.Rounded.AcUnit
    95, 96, 99 -> Icons.Rounded.Thunderstorm
    else -> Icons.Rounded.WaterDrop
}

@Composable
private fun aqiColor(aqi: Int?): Color = when {
    aqi == null -> MaterialTheme.colorScheme.onSurfaceVariant
    aqi <= 50 -> NomadTheme.colors.ok
    aqi <= 100 -> NomadTheme.colors.warn
    aqi <= 150 -> Color(0xFFF97316)
    else -> MaterialTheme.colorScheme.error
}

@Composable
private fun PlaceRichDetailsCard(
    details: PlaceRichDetails,
    placeName: String? = null,
    onOpenUrl: (String) -> Unit,
    onDialPhone: (String) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("location_info_rich_details")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!details.summary.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp)
                    )
                    Text(
                        text = details.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val rows = buildList {
                details.category?.let { cat ->
                    add(
                        Triple(
                            inferPlaceIcon(
                                category = cat,
                                name = placeName,
                                fallback = Icons.Rounded.Category
                            ),
                            "Type",
                            cat
                        )
                    )
                }
                details.openingHours?.let { add(Triple(Icons.Rounded.Schedule, "Hours", it)) }
                details.cuisine?.let { add(Triple(Icons.Rounded.Restaurant, "Cuisine", it)) }
                details.stars?.let { add(Triple(Icons.Rounded.Star, "Rating", "$it stars")) }
                details.iata?.let { add(Triple(Icons.Rounded.Flight, "Airport Code", it)) }
                details.brand?.let { add(Triple(Icons.Rounded.Business, "Brand", it)) }
                details.operatorName?.let { add(Triple(Icons.Rounded.Business, "Operator", it)) }
                details.wheelchair?.let { add(Triple(Icons.Rounded.Accessible, "Wheelchair", it)) }
                details.internetAccess?.let { add(Triple(Icons.Rounded.Wifi, "Internet", it)) }
                details.fee?.let { add(Triple(Icons.Rounded.Payments, "Fee", it)) }
                details.capacity?.let { add(Triple(Icons.Rounded.Info, "Capacity", it)) }
            }

            if (rows.isNotEmpty() || !details.phone.isNullOrBlank() || !details.website.isNullOrBlank()) {
                if (!details.summary.isNullOrBlank()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
                rows.forEach { (icon, label, value) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(74.dp)
                        )
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                details.phone?.let { phone ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onDialPhone(phone) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Phone,
                            contentDescription = "Call phone number",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Phone",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(74.dp)
                        )
                        Text(
                            text = phone,
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                details.website?.let { site ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenUrl(site) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = "Open website",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Website",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(74.dp)
                        )
                        Text(
                            text = site.removePrefix("https://").removePrefix("http://").removeSuffix("/"),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (details.wikipediaUrl != null && !details.summary.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenUrl(details.wikipediaUrl) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = "Open Wikipedia article",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Read more on Wikipedia",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

