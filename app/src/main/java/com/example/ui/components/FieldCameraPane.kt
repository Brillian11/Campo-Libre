package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.location.LocationManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Grid3x3
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PinDrop
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.CapturedMediaItem
import com.example.core.FieldMediaType
import com.example.core.FieldPhotoStorage
import com.example.core.FieldQrDecoder
import com.example.core.FieldToolkitMath
import com.example.core.GeoMath
import com.example.core.GeoWatermarkConfig
import com.example.core.GeoWatermarkConfigStore
import com.example.core.GeoWatermarkData
import com.example.core.GeoWatermarkRenderer
import com.example.core.GpsFix
import com.example.core.LocationInfoClient
import com.example.core.LocationInfoData
import com.example.core.LocationTracker
import com.example.core.MeasurementUnit
import com.example.core.ParsedQrResult
import com.example.core.SavedFieldPhoto
import com.example.core.SpotWeatherSnapshot
import com.example.core.VideoWatermarkEffectController
import com.example.core.WeatherDataSource
import com.example.core.WeatherUnit
import com.example.widgets.WidgetSnapshotStore
import com.example.ui.theme.LocalMeasurementUnit
import com.example.ui.theme.LocalWeatherUnit
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Lightweight live compass azimuth listener respecting display rotation via DisplayManager/LocalView.
 */
@Composable
private fun rememberLiveHeadingDeg(): Int? {
    val context = LocalContext.current
    val view = LocalView.current
    var headingDeg by remember { mutableStateOf<Int?>(null) }

    DisposableEffect(context) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotSensor = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (sm == null || rotSensor == null) {
            return@DisposableEffect onDispose { }
        }
        val rotMat = FloatArray(9)
        val remapMat = FloatArray(9)
        val orient = FloatArray(3)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rotMat, event.values)
                val rotation = view.display?.rotation ?: Surface.ROTATION_0
                val (ax, ay) = when (rotation) {
                    Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                    Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                    Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                }
                SensorManager.remapCoordinateSystem(rotMat, ax, ay, remapMat)
                SensorManager.getOrientation(remapMat, orient)
                val deg = ((Math.toDegrees(orient[0].toDouble()) + 360.0) % 360.0).roundToInt() % 360
                headingDeg = deg
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sm.registerListener(listener, rotSensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }
    return headingDeg
}

@Composable
private fun CameraPermissionGate(
    title: String,
    subtitle: String,
    onBack: (() -> Unit)? = null,
    onGranted: @Composable () -> Unit
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }

    if (hasPermission) {
        onGranted()
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF050706))
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .testTag("camera_permission_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = { launcher.launch(Manifest.permission.CAMERA) },
                modifier = Modifier.testTag("camera_permission_grant_btn")
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Allow Camera")
            }
            }
        }
    }
}

enum class FieldCameraMode { PHOTO, VIDEO }

/**
 * Unified iOS-style Field Camera combining:
 * - Photo capture with compact, icon-rich live geotag & weather watermark
 * - Video recording with optional audio & pulsing elapsed timer
 * - Smart live ZXing QR code detection pill (zero interruption to shooting)
 * - Bottom-left recent media preview button opening the in-camera gallery & video player
 */
@Composable
fun GeoCameraToolPane(
    gpsLocation: Pair<Double, Double>?,
    gpsFix: GpsFix?,
    forecastBaseUrl: String = WeatherDataSource.OPEN_METEO.baseUrl,
    onSavePhotoPin: (name: String, lat: Double, lon: Double, elevationM: Int, notes: String, photoUri: String) -> Unit,
    onSaveSitrep: (String, String, String, Int, Double, Double, String, Boolean) -> Unit,
    onNotify: (String) -> Unit,
    onConnectLanUrl: (String) -> Unit = {},
    onDropPin: (name: String, lat: Double, lon: Double, notes: String) -> Unit = { _, _, _, _ -> },
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val clipboard = LocalClipboardManager.current
    val displayRotation = LocalView.current.display?.rotation ?: Surface.ROTATION_0
    val scope = rememberCoroutineScope()
    val liveHeading = rememberLiveHeadingDeg()
    val weatherUnit = LocalWeatherUnit.current
    val measurementUnit = LocalMeasurementUnit.current

    var cameraMode by remember { mutableStateOf(FieldCameraMode.PHOTO) }
    var noteText by remember { mutableStateOf("") }
    var showNoteField by remember { mutableStateOf(false) }
    var stampEnabled by remember { mutableStateOf(true) }
    var watermarkConfig by remember { mutableStateOf(GeoWatermarkConfigStore.load(context)) }
    var showWatermarkSettings by remember { mutableStateOf(false) }
    var cameraSettings by remember { mutableStateOf(CameraCaptureSettingsStore.load(context)) }
    var showCameraControls by remember { mutableStateOf(false) }
    var supportedIsoRange by remember { mutableStateOf<IntRange?>(null) }
    var exposureRange by remember { mutableStateOf(0..0) }
    var exposureStepEv by remember { mutableStateOf(0f) }
    var timerCountdown by remember { mutableIntStateOf(0) }
    var timerJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    // Tap-to-focus, AE/AF lock, and inline exposure (EV) slider state
    var focusPointPx by remember { mutableStateOf<Offset?>(null) }
    var isFocusLocked by remember { mutableStateOf(false) }
    var showFocusHud by remember { mutableStateOf(false) }
    var focusHudTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(showFocusHud, isFocusLocked, focusHudTick) {
        if (showFocusHud && !isFocusLocked) {
            delay(4500L)
            showFocusHud = false
        }
    }

    var torchEnabled by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    var showFlash by remember { mutableStateOf(false) }
    var liveClockMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var refreshNonce by remember { mutableIntStateOf(0) }
    var isFetchingEnv by remember { mutableStateOf(false) }
    var envInfo by remember { mutableStateOf<LocationInfoData?>(null) }

    // Camera-scoped GPS + Network location tracker & runtime permission
    val locationTracker = remember(context) { LocationTracker(context) }
    var hasLocationPermission by remember {
        mutableStateOf(locationTracker.hasPermission())
    }
    var localFix by remember {
        mutableStateOf<GpsFix?>(if (locationTracker.hasPermission()) locationTracker.getLastKnownFix() else null)
    }
    var askedLocationOnce by remember { mutableStateOf(false) }
    val locationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.any { it } || locationTracker.hasPermission()
        hasLocationPermission = granted
        if (granted) {
            localFix = locationTracker.getLastKnownFix() ?: localFix
            locationTracker.startUpdates(minTimeMs = 1500L, minDistanceM = 1f) { fix ->
                localFix = fix
            }
            refreshNonce++
        } else {
            onNotify("Location permission denied — watermark will omit GPS coordinates")
        }
    }

    LaunchedEffect(Unit) {
        if (!hasLocationPermission && !askedLocationOnce) {
            askedLocationOnce = true
            locationPermLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    DisposableEffect(hasLocationPermission, locationTracker) {
        if (hasLocationPermission) {
            localFix = locationTracker.getLastKnownFix() ?: localFix
            locationTracker.startUpdates(minTimeMs = 1500L, minDistanceM = 1f) { fix ->
                localFix = fix
            }
        }
        onDispose {
            locationTracker.stopUpdates()
        }
    }

    // Smart QR detection state (non-blocking floating pill, like iOS Camera)
    var detectedQr by remember { mutableStateOf<ParsedQrResult?>(null) }
    var lastQrRaw by remember { mutableStateOf<String?>(null) }
    var lastQrSeenMs by remember { mutableLongStateOf(0L) }
    var dismissedQrRaw by remember { mutableStateOf<String?>(null) }

    // Video recording state
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var isRecordingVideo by remember { mutableStateOf(false) }
    var recordingStartMs by remember { mutableLongStateOf(0L) }
    var recordingElapsedSec by remember { mutableIntStateOf(0) }
    var pendingRecordWithAudio by remember { mutableStateOf(false) }
    var videoCaptureRef by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }

    // Recent media gallery state (for preview button on left of shutter)
    var mediaItems by remember { mutableStateOf<List<CapturedMediaItem>>(emptyList()) }
    var latestThumb by remember { mutableStateOf<Bitmap?>(null) }
    var showGallery by remember { mutableStateOf(false) }
    var mediaRefreshTick by remember { mutableIntStateOf(0) }
    var lastSavedToast by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            liveClockMs = System.currentTimeMillis()
            if (detectedQr != null && lastQrSeenMs > 0L && (liveClockMs - lastQrSeenMs) > 3500L) {
                detectedQr = null
                lastQrRaw = null
            }
            if (isRecordingVideo && recordingStartMs > 0L) {
                recordingElapsedSec = ((liveClockMs - recordingStartMs) / 1000L).toInt().coerceAtLeast(0)
            }
            delay(1000L)
        }
    }

    LaunchedEffect(lastSavedToast) {
        if (lastSavedToast != null) {
            delay(2600L)
            lastSavedToast = null
        }
    }

    LaunchedEffect(mediaRefreshTick) {
        val list = withContext(Dispatchers.IO) { FieldPhotoStorage.listMedia(context) }
        mediaItems = list
        latestThumb = withContext(Dispatchers.IO) {
            list.firstOrNull()?.let { FieldPhotoStorage.loadThumbnail(it, maxSidePx = 160) }
        }
    }

    // Prefer freshest fix across parent GPS feed and camera-scoped GPS/Network tracker
    val activeFix = remember(gpsFix, localFix) {
        when {
            gpsFix != null && localFix != null -> {
                if (localFix!!.timestampMs >= gpsFix.timestampMs - 5_000L &&
                    (localFix!!.accuracyM <= gpsFix.accuracyM || gpsFix.timestampMs < localFix!!.timestampMs - 15_000L)
                ) localFix else gpsFix
            }
            localFix != null -> localFix
            else -> gpsFix
        }
    }
    val locationSourceLabel = remember(activeFix) {
        when (activeFix?.provider?.lowercase(Locale.US)) {
            LocationManager.GPS_PROVIDER -> "GPS"
            LocationManager.NETWORK_PROVIDER -> "NET"
            LocationManager.PASSIVE_PROVIDER -> "LOC"
            else -> if (activeFix != null) "GPS" else ""
        }
    }
    val lat = activeFix?.latitude ?: gpsLocation?.first
    val lon = activeFix?.longitude ?: gpsLocation?.second
    val geoFetchKey = remember(lat, lon) {
        if (lat != null && lon != null) {
            "${(lat / 0.002).roundToLong()}_${(lon / 0.002).roundToLong()}"
        } else null
    }

    // Fetch live reverse-geocoded address, DEM elevation, weather, AQI & sun times when GPS moves ~200m,
    // when the user changes weather source, or periodically (every 10 min) while camera is open.
    LaunchedEffect(geoFetchKey, refreshNonce, forecastBaseUrl) {
        if (lat == null || lon == null || geoFetchKey == null) return@LaunchedEffect
        while (true) {
            isFetchingEnv = true
            val result = runCatching {
                LocationInfoClient.fetch(
                    lat = lat,
                    lon = lon,
                    isFromGps = activeFix != null,
                    sourceTitle = "Current Location",
                    gpsFix = activeFix,
                    forecastBaseUrl = forecastBaseUrl
                )
            }.getOrNull()
            if (result != null && !result.isOfflineFallback) {
                envInfo = result
                if (result.temperatureC != null) {
                    WidgetSnapshotStore.saveSpotWeather(
                        context,
                        SpotWeatherSnapshot(
                            latitude = lat,
                            longitude = lon,
                            forecastBaseUrl = forecastBaseUrl,
                            tempC = result.temperatureC,
                            apparentTempC = result.apparentTempC,
                            weatherCode = result.weatherCode,
                            isDay = result.isDay,
                            humidityPct = result.humidityPct,
                            windSpeedKmh = result.windSpeedKmh,
                            windDirDeg = result.windDirDeg?.toDouble(),
                            cloudPct = result.cloudPct,
                            timezoneId = result.timezoneId,
                            fetchedAtMs = result.fetchedAtMs
                        )
                    )
                }
            } else {
                val cachedSpot = WidgetSnapshotStore.loadSpotWeather(context)?.takeIf { spot ->
                    spot.tempC != null &&
                        spot.forecastBaseUrl.equals(forecastBaseUrl, ignoreCase = true) &&
                        GeoMath.haversineKm(lat, lon, spot.latitude, spot.longitude) <= 25.0
                }
                if (envInfo == null && cachedSpot != null) {
                    envInfo = LocationInfoData(
                        latitude = lat,
                        longitude = lon,
                        isFromGps = activeFix != null,
                        temperatureC = cachedSpot.tempC,
                        apparentTempC = cachedSpot.apparentTempC,
                        weatherCode = cachedSpot.weatherCode,
                        weatherLabel = cachedSpot.weatherCode?.let { LocationInfoClient.wmoWeatherLabel(it) },
                        isDay = cachedSpot.isDay,
                        humidityPct = cachedSpot.humidityPct,
                        windSpeedKmh = cachedSpot.windSpeedKmh,
                        windDirDeg = cachedSpot.windDirDeg?.roundToInt(),
                        cloudPct = cachedSpot.cloudPct,
                        timezoneId = cachedSpot.timezoneId,
                        isOfflineFallback = true,
                        fetchedAtMs = cachedSpot.fetchedAtMs
                    )
                } else if (result != null && envInfo == null) {
                    envInfo = result
                }
            }
            isFetchingEnv = false
            delay(10 * 60_000L)
        }
    }

    val mgrs = remember(lat, lon) {
        if (lat != null && lon != null) FieldToolkitMath.toMgrs(lat, lon) else ""
    }
    val dms = remember(lat, lon) {
        if (lat != null && lon != null) LocationInfoClient.formatDms(lat, lon) else ""
    }
    val gpsElevM = activeFix?.takeIf { it.hasAltitude }?.altitudeM
    val effectiveElevM = gpsElevM ?: envInfo?.elevationM
    val effectiveElevSource = when {
        gpsElevM != null -> locationSourceLabel.ifBlank { "GPS" }
        envInfo?.elevationSource?.isNotBlank() == true && envInfo?.elevationSource != "Unavailable" ->
            envInfo?.elevationSource.orEmpty()
        else -> ""
    }
    val elevText = remember(effectiveElevM, measurementUnit) {
        effectiveElevM?.let { GeoMath.formatElevation(it.roundToInt(), measurementUnit) }.orEmpty()
    }
    val accM = activeFix?.accuracyM
    val cardinal = liveHeading?.let { GeoMath.cardinal(it.toDouble()) }.orEmpty()
    val windText = remember(envInfo?.windSpeedKmh, envInfo?.windDirDeg, weatherUnit) {
        envInfo?.windSpeedKmh?.let { kmh ->
            val speedStr = weatherUnit.formatWind(kmh, decimals = 1)
            val dir = envInfo?.windDirDeg?.let { " ${GeoMath.cardinal(it.toDouble())}" }.orEmpty()
            "$speedStr$dir"
        }.orEmpty()
    }
    val pmText = remember(envInfo?.pm25, envInfo?.pm10) {
        val pm25 = envInfo?.pm25
        val pm10 = envInfo?.pm10
        when {
            pm25 != null && pm10 != null -> "${"%.0f".format(Locale.US, pm25)} / ${"%.0f".format(Locale.US, pm10)} µg/m³"
            pm25 != null -> "${"%.1f".format(Locale.US, pm25)} µg/m³"
            else -> ""
        }
    }
    val tempText = remember(envInfo?.temperatureC, weatherUnit) {
        envInfo?.temperatureC?.let { weatherUnit.formatTemp(it) }.orEmpty()
    }
    val feelsLikeText = remember(envInfo?.apparentTempC, weatherUnit) {
        envInfo?.apparentTempC?.let { weatherUnit.formatTemp(it) }.orEmpty()
    }

    val liveWatermarkData = GeoWatermarkData(
        latitude = lat,
        longitude = lon,
        dmsCoords = dms,
        mgrs = mgrs,
        placeTitle = envInfo?.placeName.orEmpty(),
        addressLine = envInfo?.addressLine.orEmpty(),
        elevationM = effectiveElevM?.roundToInt(),
        elevationText = elevText,
        elevationSource = effectiveElevSource,
        headingDeg = liveHeading,
        headingCardinal = cardinal,
        accuracyM = accM,
        tempText = tempText,
        weatherCondition = envInfo?.weatherLabel.orEmpty(),
        weatherCode = envInfo?.weatherCode,
        isDay = envInfo?.isDay,
        feelsLikeText = feelsLikeText,
        humidityPct = envInfo?.humidityPct,
        windText = windText,
        aqi = envInfo?.usAqi,
        aqiLabel = envInfo?.aqiCategory.orEmpty(),
        pmText = pmText,
        sunrise = envInfo?.sunrise.orEmpty(),
        sunset = envInfo?.sunset.orEmpty(),
        timestampMs = liveClockMs,
        noteLabel = noteText,
        locationSourceLabel = locationSourceLabel
    )

    fun startVideoRecording(withAudio: Boolean) {
        val vc = videoCaptureRef ?: return
        if (isRecordingVideo) return
        val outFile = FieldPhotoStorage.createVideoFile(context)
        val outputOptions = FileOutputOptions.Builder(outFile).build()
        val hasAudioPerm = withAudio && ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        var pending = vc.output.prepareRecording(context, outputOptions)
        if (hasAudioPerm) {
            pending = pending.withAudioEnabled()
        }
        val rec = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    isRecordingVideo = true
                    recordingStartMs = System.currentTimeMillis()
                    recordingElapsedSec = 0
                }
                is VideoRecordEvent.Finalize -> {
                    isRecordingVideo = false
                    activeRecording = null
                    recordingStartMs = 0L
                    recordingElapsedSec = 0
                    if (!event.hasError()) {
                        scope.launch {
                            val galleryUri = withContext(Dispatchers.IO) {
                                FieldPhotoStorage.exportVideoToMediaStore(context, outFile)
                            }
                            mediaRefreshTick++
                            lastSavedToast = if (galleryUri != null) {
                                "Video saved to Movies/Campo Libre"
                            } else "Video saved locally"
                            onNotify(lastSavedToast!!)
                        }
                    } else {
                        runCatching { outFile.delete() }
                        onNotify("Video recording error (${event.error})")
                    }
                }
                else -> Unit
            }
        }
        activeRecording = rec
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (pendingRecordWithAudio) {
            pendingRecordWithAudio = false
            if (!granted) onNotify("Recording silent video (mic permission denied)")
            startVideoRecording(withAudio = granted)
        }
    }

    val qrPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val decoded = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val bmp = BitmapFactory.decodeStream(stream)
                        val text = if (bmp != null) FieldQrDecoder.decodeBitmap(bmp) else null
                        bmp?.recycle()
                        text
                    }
                }.getOrNull()
            }
            if (!decoded.isNullOrBlank()) {
                dismissedQrRaw = null
                lastQrRaw = decoded
                lastQrSeenMs = System.currentTimeMillis()
                detectedQr = FieldQrDecoder.parseQrTarget(decoded)
            } else {
                onNotify("No QR code found in selected image")
            }
        }
    }

    fun buildMediaNotes(fileName: String): String = buildString {
        if (liveWatermarkData.addressLine.isNotBlank()) append("${liveWatermarkData.addressLine}\n")
        if (liveWatermarkData.hasLocation) append("Coords: ${liveWatermarkData.formattedCoords()}\n")
        val dmsLine = liveWatermarkData.resolvedDmsCoords()
        if (dmsLine.isNotBlank()) append("DMS: $dmsLine\n")
        if (liveWatermarkData.mgrs.isNotBlank()) append("MGRS: ${liveWatermarkData.mgrs}\n")
        if (liveWatermarkData.resolvedElevationText().isNotBlank()) {
            val src = liveWatermarkData.elevationSource.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            append("Elevation: ${liveWatermarkData.resolvedElevationText()}$src\n")
        }
        if (liveWatermarkData.hasWeatherTile) {
            append("Weather: ${liveWatermarkData.tempText} ${liveWatermarkData.weatherCondition}".trim() + "\n")
        }
        if (liveWatermarkData.aqi != null) {
            append("AQI: ${liveWatermarkData.aqi} (${liveWatermarkData.aqiLabel})\n")
        }
        append("Photo: $fileName")
    }

    CameraPermissionGate(
        title = "Field Camera",
        subtitle = "Capture geotagged photos and videos with live address, weather, AQI & coordinates — plus automatic smart QR scanning — all in one camera.",
        onBack = onBack
    ) {
        val executor = remember { Executors.newSingleThreadExecutor() }
        val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
        val lastAnalysisMs = remember { AtomicBoolean(false) }
        val lastQrScanTime = remember { longArrayOf(0L) }
        var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
        var cameraRef by remember { mutableStateOf<Camera?>(null) }
        var previewView by remember { mutableStateOf<PreviewView?>(null) }
        val videoWatermarkController = remember {
            VideoWatermarkEffectController { err ->
                scope.launch(Dispatchers.Main) {
                    onNotify("Video watermark overlay fallback: ${err.message ?: "unavailable"}")
                }
            }
        }

        LaunchedEffect(stampEnabled, liveWatermarkData, watermarkConfig, displayRotation) {
            val rotDeg = when (displayRotation) {
                Surface.ROTATION_90 -> 90
                Surface.ROTATION_180 -> 180
                Surface.ROTATION_270 -> 270
                else -> 0
            }
            videoWatermarkController.updateState(
                enabled = stampEnabled,
                data = liveWatermarkData,
                config = watermarkConfig,
                displayRotationDegrees = rotDeg
            )
        }

        DisposableEffect(Unit) {
            onDispose {
                timerJob?.cancel()
                runCatching { activeRecording?.stop() }
                videoWatermarkController.release()
                runCatching { ProcessCameraProvider.getInstance(context).get().unbindAll() }
                executor.shutdown()
                analysisExecutor.shutdown()
            }
        }

        LaunchedEffect(useFrontCamera, cameraMode, previewView, cameraSettings.videoQuality) {
            val pv = previewView ?: return@LaunchedEffect
            val providerFuture = ProcessCameraProvider.getInstance(context)
            providerFuture.addListener({
                runCatching {
                    val provider = providerFuture.get()
                    provider.unbindAll()
                    val frameAspectStrategy = if (cameraMode == FieldCameraMode.PHOTO) {
                        AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY
                    } else {
                        AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY
                    }
                    val frameResolutionSelector = ResolutionSelector.Builder()
                        .setAspectRatioStrategy(frameAspectStrategy)
                        .build()
                    val preview = Preview.Builder()
                        .setResolutionSelector(frameResolutionSelector)
                        .build()
                        .also {
                            it.surfaceProvider = pv.surfaceProvider
                        }
                    val selector = if (useFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }

                    if (cameraMode == FieldCameraMode.PHOTO) {
                        videoWatermarkController.release()
                        val capture = ImageCapture.Builder()
                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                            .setResolutionSelector(frameResolutionSelector)
                            .setTargetRotation(displayRotation)
                            .build()
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .setResolutionSelector(frameResolutionSelector)
                            .setTargetRotation(displayRotation)
                            .build()
                            .also { ia ->
                                ia.setAnalyzer(analysisExecutor) { proxy ->
                                    val now = System.currentTimeMillis()
                                    if (now - lastQrScanTime[0] < 450L || lastAnalysisMs.get()) {
                                        proxy.close()
                                        return@setAnalyzer
                                    }
                                    lastAnalysisMs.set(true)
                                    lastQrScanTime[0] = now
                                    val decoded = runCatching {
                                        val plane = proxy.planes[0]
                                        val buf = plane.buffer
                                        val bytes = ByteArray(buf.remaining())
                                        buf.get(bytes)
                                        FieldQrDecoder.decodeYuvPlane(bytes, plane.rowStride, proxy.width, proxy.height)
                                    }.getOrNull()
                                    proxy.close()
                                    lastAnalysisMs.set(false)
                                    if (!decoded.isNullOrBlank() && decoded != dismissedQrRaw) {
                                        scope.launch(Dispatchers.Main) {
                                            lastQrSeenMs = System.currentTimeMillis()
                                            if (decoded != lastQrRaw) {
                                                lastQrRaw = decoded
                                                detectedQr = FieldQrDecoder.parseQrTarget(decoded)
                                            }
                                        }
                                    }
                                }
                            }
                        cameraRef = runCatching {
                            provider.bindToLifecycle(lifecycleOwner, selector, preview, capture, analysis)
                        }.getOrElse {
                            provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                        }
                        imageCapture = capture
                        videoCaptureRef = null
                    } else {
                        val qualityOrder = when (cameraSettings.videoQuality) {
                            CameraVideoQuality.FHD -> listOf(Quality.FHD, Quality.HD, Quality.SD, Quality.LOWEST)
                            CameraVideoQuality.HD -> listOf(Quality.HD, Quality.SD, Quality.LOWEST)
                            CameraVideoQuality.SD -> listOf(Quality.SD, Quality.LOWEST)
                        }
                        val recorder = Recorder.Builder()
                            .setQualitySelector(
                                QualitySelector.fromOrderedList(
                                    qualityOrder,
                                    FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                                )
                            )
                            .build()
                        val vc = VideoCapture.withOutput(recorder).also {
                            it.targetRotation = displayRotation
                        }
                        // Burn the live expedition watermark into recorded video frames via CameraX OverlayEffect
                        val effect = runCatching { videoWatermarkController.createEffect() }.getOrNull()
                        cameraRef = if (effect != null) {
                            runCatching {
                                val group = UseCaseGroup.Builder()
                                    .addUseCase(preview)
                                    .addUseCase(vc)
                                    .addEffect(effect)
                                    .build()
                                provider.bindToLifecycle(lifecycleOwner, selector, group)
                            }.getOrElse {
                                videoWatermarkController.release()
                                provider.bindToLifecycle(lifecycleOwner, selector, preview, vc)
                            }
                        } else {
                            provider.bindToLifecycle(lifecycleOwner, selector, preview, vc)
                        }
                        videoCaptureRef = vc
                        imageCapture = null
                        detectedQr = null
                    }

                    // Query real hardware exposure & ISO ranges
                    cameraRef?.cameraInfo?.let { info ->
                        val exp = info.exposureState
                        exposureRange = exp.exposureCompensationRange.let { it.lower..it.upper }
                        exposureStepEv = runCatching { exp.exposureCompensationStep.toFloat() }.getOrDefault(0f)
                        @OptIn(ExperimentalCamera2Interop::class)
                        supportedIsoRange = runCatching {
                            val c2 = Camera2CameraInfo.from(info)
                            c2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
                                ?.let { it.lower..it.upper }
                        }.getOrNull()
                    }
                    cameraRef?.cameraControl?.enableTorch(torchEnabled && !useFrontCamera)
                }.onFailure {
                    onNotify("Camera preview unavailable: ${it.message}")
                }
            }, ContextCompat.getMainExecutor(context))
        }

        // Apply ISO & EV camera controls live
        LaunchedEffect(cameraRef, cameraSettings.iso, cameraSettings.exposureIndex, exposureRange, supportedIsoRange) {
            val cam = cameraRef ?: return@LaunchedEffect
            val ctrl = cam.cameraControl
            val targetIso = cameraSettings.iso
            @OptIn(ExperimentalCamera2Interop::class)
            if (targetIso != null && supportedIsoRange != null && targetIso in supportedIsoRange!!) {
                runCatching {
                    val opts = CaptureRequestOptions.Builder()
                        .setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
                        .setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, targetIso)
                        .build()
                    Camera2CameraControl.from(ctrl).setCaptureRequestOptions(opts)
                }
            } else {
                @OptIn(ExperimentalCamera2Interop::class)
                runCatching {
                    Camera2CameraControl.from(ctrl).clearCaptureRequestOptions()
                }
                if (exposureRange.first < exposureRange.last) {
                    val idx = cameraSettings.exposureIndex.coerceIn(exposureRange.first, exposureRange.last)
                    runCatching { ctrl.setExposureCompensationIndex(idx) }
                }
            }
        }

        LaunchedEffect(displayRotation, imageCapture, videoCaptureRef) {
            imageCapture?.targetRotation = displayRotation
            videoCaptureRef?.targetRotation = displayRotation
        }

        LaunchedEffect(torchEnabled, useFrontCamera, cameraRef) {
            cameraRef?.cameraControl?.enableTorch(torchEnabled && !useFrontCamera)
        }

        val executeShutterNow: () -> Unit = {
            if (cameraMode == FieldCameraMode.PHOTO) {
                val cap = imageCapture
                if (cap != null && !isCapturing) {
                    isCapturing = true
                    showFlash = true
                    val snapData = liveWatermarkData.copy(timestampMs = System.currentTimeMillis())
                    val snapConfig = watermarkConfig
                    cap.takePicture(
                        executor,
                        object : ImageCapture.OnImageCapturedCallback() {
                            override fun onCaptureSuccess(image: ImageProxy) {
                                val rawBmp = runCatching {
                                    val buf = image.planes[0].buffer
                                    val bytes = ByteArray(buf.remaining())
                                    buf.get(bytes)
                                    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                    if (decoded != null) {
                                        GeoWatermarkRenderer.rotateBitmapIfNeeded(decoded, image.imageInfo.rotationDegrees)
                                    } else null
                                }.getOrNull()
                                image.close()

                                if (rawBmp == null) {
                                    scope.launch(Dispatchers.Main) {
                                        isCapturing = false
                                        showFlash = false
                                        onNotify("Could not decode captured photo")
                                    }
                                    return
                                }
                                scope.launch {
                                    val finalBmp = withContext(Dispatchers.Default) {
                                        if (stampEnabled) GeoWatermarkRenderer.stampBitmap(rawBmp, snapData, snapConfig)
                                        else rawBmp
                                    }
                                    val stored = withContext(Dispatchers.IO) {
                                        FieldPhotoStorage.savePhoto(context, finalBmp)
                                    }
                                    mediaRefreshTick++
                                    isCapturing = false
                                    showFlash = false
                                    lastSavedToast = if (stored.galleryUri != null) {
                                        "Saved to Pictures/Campo Libre"
                                    } else "Photo saved"
                                }
                            }

                            override fun onError(exception: ImageCaptureException) {
                                scope.launch(Dispatchers.Main) {
                                    isCapturing = false
                                    showFlash = false
                                    onNotify("Capture failed: ${exception.message}")
                                }
                            }
                        }
                    )
                }
            } else {
                if (isRecordingVideo) {
                    activeRecording?.stop()
                } else {
                    val hasAudio = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasAudio) {
                        startVideoRecording(withAudio = true)
                    } else {
                        pendingRecordWithAudio = true
                        audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            }
        }

        val onShutterClick: () -> Unit = {
            if (timerCountdown > 0) {
                timerJob?.cancel()
                timerJob = null
                timerCountdown = 0
            } else if (isRecordingVideo || cameraSettings.timerSec <= 0) {
                executeShutterNow()
            } else {
                val secs = cameraSettings.timerSec
                timerJob = scope.launch {
                    for (t in secs downTo 1) {
                        timerCountdown = t
                        delay(1000L)
                    }
                    timerCountdown = 0
                    timerJob = null
                    executeShutterNow()
                }
            }
        }

        val onPreviewClick: () -> Unit = {
            if (mediaItems.isNotEmpty()) {
                showGallery = true
            } else {
                onNotify("No photos or videos captured yet")
            }
        }

        val onRefreshClick: () -> Unit = {
            if (!hasLocationPermission) {
                locationPermLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            } else {
                localFix = locationTracker.getLastKnownFix() ?: localFix
                locationTracker.startUpdates(minTimeMs = 1500L, minDistanceM = 1f) { fix ->
                    localFix = fix
                }
                if (lat != null && lon != null) refreshNonce++
                else onNotify("Searching GPS & network location…")
            }
        }

        val onPickQrClick: () -> Unit = {
            qrPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        val onQrAction: (ParsedQrResult) -> Unit = { qr ->
            when (qr) {
                is ParsedQrResult.LanServer -> {
                    onConnectLanUrl(qr.url)
                    detectedQr = null
                }
                is ParsedQrResult.GeoLocation -> {
                    onDropPin(qr.label, qr.lat, qr.lon, "Added from smart QR scan")
                    onNotify("Pinned \"${qr.label}\" to Map")
                    detectedQr = null
                }
                is ParsedQrResult.PlainText -> {
                    clipboard.setText(AnnotatedString(qr.raw))
                    onNotify("Copied QR text to clipboard")
                    detectedQr = null
                }
            }
        }

        val clockStr = remember(liveClockMs) {
            SimpleDateFormat("yyyy-MM-dd HH:mm z", Locale.getDefault()).format(Date(liveClockMs))
        }

        val studioMatteBlack = Color(0xFF050706)
        var viewportCenterPx by remember { mutableStateOf(Offset(240f, 320f)) }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(studioMatteBlack)
                .testTag("geo_camera_viewfinder")
        ) {
            val isLandscape = maxWidth > maxHeight

            // Trigger CameraX AF/AE focus & metering at a tapped viewfinder point inside the capture frame
            val triggerFocusAt: (Offset, Boolean) -> Unit = { offset, lock ->
                focusPointPx = offset
                isFocusLocked = lock
                showFocusHud = true
                focusHudTick++
                val pv = previewView
                val cam = cameraRef
                if (pv != null && cam != null) {
                    runCatching {
                        val pt = pv.meteringPointFactory.createPoint(offset.x, offset.y)
                        val builder = FocusMeteringAction.Builder(
                            pt,
                            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                        )
                        if (lock) {
                            builder.disableAutoCancel()
                        } else {
                            builder.setAutoCancelDuration(5, TimeUnit.SECONDS)
                        }
                        cam.cameraControl.startFocusAndMetering(builder.build())
                    }
                }
            }

            val toggleFocusLock: () -> Unit = {
                val pt = focusPointPx
                if (isFocusLocked) {
                    isFocusLocked = false
                    focusHudTick++
                    runCatching { cameraRef?.cameraControl?.cancelFocusAndMetering() }
                    onNotify("Focus unlocked")
                } else if (pt != null) {
                    triggerFocusAt(pt, true)
                    onNotify("AF/AE Focus locked")
                }
            }

            val hasExposureOverride = cameraSettings.exposureIndex != 0 &&
                exposureRange.first < exposureRange.last && exposureStepEv > 0f
            val watermarkInFrame = stampEnabled && watermarkConfig.visibleCount > 0

            // Reusable recording indicator pill (always OUTSIDE the captured picture)
            val recordingPill: @Composable (Modifier) -> Unit = { mod ->
                if (isRecordingVideo) {
                    val pulse = rememberInfiniteTransition(label = "rec_pulse").animateFloat(
                        initialValue = 1f,
                        targetValue = 0.3f,
                        animationSpec = infiniteRepeatable(tween(550, easing = LinearEasing), RepeatMode.Reverse),
                        label = "rec_alpha"
                    )
                    val mins = recordingElapsedSec / 60
                    val secs = recordingElapsedSec % 60
                    Surface(
                        color = Color(0xDDE11D48),
                        shape = RoundedCornerShape(20.dp),
                        modifier = mod.testTag("geo_camera_rec_timer")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = pulse.value))
                            )
                            Text(
                                text = "%02d:%02d".format(Locale.US, mins, secs),
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Outside focus/EV/ISO status pill
            val focusStatusChip: @Composable () -> Unit = {
                if (isFocusLocked || hasExposureOverride || cameraSettings.iso != null) {
                    Surface(
                        onClick = {
                            if (focusPointPx == null) {
                                focusPointPx = viewportCenterPx
                            }
                            showFocusHud = true
                            focusHudTick++
                        },
                        color = if (isFocusLocked) Color(0xE6F59E0B) else Color(0xFF131B18),
                        border = BorderStroke(
                            width = 0.7.dp,
                            color = if (isFocusLocked) Color(0xFFFDE68A) else Color(0xFFFCD34D).copy(alpha = 0.45f)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("geo_camera_focus_exposure_status_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isFocusLocked) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = Color(0xFF1F1300),
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                            val chipLabel = listOfNotNull(
                                if (isFocusLocked) "AF/AE LOCKED" else null,
                                if (hasExposureOverride) "${formatExposureEv(cameraSettings.exposureIndex, exposureStepEv)} EV" else null,
                                cameraSettings.iso?.let { "ISO $it" }
                            ).joinToString(" · ")
                            Text(
                                text = chipLabel,
                                fontFamily = MonoFontFamily,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isFocusLocked) Color(0xFF1F1300) else Color(0xFFFCD34D)
                            )
                        }
                    }
                }
            }

            // Outside frame boundary & status bar separating control deck from capture viewport
            val frameStatusStrip: @Composable (Modifier) -> Unit = { mod ->
                Row(
                    modifier = mod
                        .horizontalScroll(rememberScrollState())
                        .testTag("geo_camera_frame_boundary_bar"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color(0xFF111815),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.16f))
                    ) {
                        Text(
                            text = if (cameraMode == FieldCameraMode.VIDEO) {
                                "16:9 VIDEO · ${cameraSettings.videoQuality.label}"
                            } else {
                                "4:3 PHOTO FRAME"
                            },
                            fontFamily = MonoFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFCBD5E1),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    Surface(
                        onClick = { showWatermarkSettings = true },
                        color = if (watermarkInFrame) Color(0x28F59E0B) else Color(0xFF111815),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            0.7.dp,
                            if (watermarkInFrame) Color(0xFFF59E0B).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier.testTag("geo_camera_stamp_indicator_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (watermarkInFrame) Color(0xFFFBBF24) else Color(0xFF64748B))
                            )
                            Text(
                                text = if (watermarkInFrame) "STAMP IN PIC" else "CLEAN FRAME",
                                fontFamily = MonoFontFamily,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (watermarkInFrame) Color(0xFFFCD34D) else Color(0xFF94A3B8)
                            )
                        }
                    }

                    recordingPill(Modifier)
                    focusStatusChip()
                }
            }

            // Outside banners & inputs (QR results, save toast, location prompt, caption input — NEVER inside photo area)
            val hasOutsideBanner = detectedQr != null || lastSavedToast != null || !hasLocationPermission || showNoteField
            val outsideInfoStack: @Composable (Modifier) -> Unit = { mod ->
                Column(
                    modifier = mod,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AnimatedVisibility(visible = detectedQr != null, enter = fadeIn(tween(180)), exit = fadeOut(tween(180))) {
                        val qr = detectedQr
                        if (qr != null) {
                            SmartQrOverlayPill(
                                result = qr,
                                onAction = { onQrAction(qr) },
                                onDismiss = {
                                    dismissedQrRaw = lastQrRaw
                                    detectedQr = null
                                }
                            )
                        }
                    }

                    AnimatedVisibility(visible = lastSavedToast != null, enter = fadeIn(tween(150)), exit = fadeOut(tween(220))) {
                        lastSavedToast?.let { msg ->
                            Surface(
                                color = Color(0xFF0E291C),
                                border = BorderStroke(0.7.dp, Color(0xFF4ADE80).copy(alpha = 0.65f)),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF4ADE80), modifier = Modifier.size(14.dp))
                                    Text(msg, style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }
                        }
                    }

                    if (!hasLocationPermission) {
                        Surface(
                            onClick = onRefreshClick,
                            color = Color(0xFF141D26),
                            border = BorderStroke(0.8.dp, Color(0xFFF59E0B).copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .testTag("geo_camera_enable_location_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = Color(0xFFFCD34D), modifier = Modifier.size(15.dp))
                                Text(
                                    text = "Tap to enable GPS / Network Location",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White
                                )
                            }
                        }
                    }

                    if (showNoteField) {
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { noteText = it.take(80) },
                            placeholder = { Text("Caption for photo watermark (e.g., Trail bridge)") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFFF59E0B),
                                unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                                focusedContainerColor = Color(0xFF101714),
                                unfocusedContainerColor = Color(0xFF101714),
                                focusedPlaceholderColor = Color.White.copy(alpha = 0.6f),
                                unfocusedPlaceholderColor = Color.White.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("geo_camera_caption_input")
                        )
                    }
                }
            }

            // Strictly INSIDE THE PIC viewport: exact capture aspect ratio with corner viewfinder brackets
            // containing ONLY the live camera feed, focus/exposure reticle, grid/level, countdown, flash, and burned-in watermark HUD.
            val captureFrameViewport: @Composable (Dp, Dp) -> Unit = { frameW, frameH ->
                val frameShape = RoundedCornerShape(12.dp)
                Box(
                    modifier = Modifier
                        .size(width = frameW, height = frameH)
                        .clip(frameShape)
                        .background(Color.Black)
                        .border(1.2.dp, Color.White.copy(alpha = 0.28f), frameShape)
                        .onSizeChanged { sz ->
                            if (sz.width > 0 && sz.height > 0) {
                                viewportCenterPx = Offset(sz.width * 0.5f, sz.height * 0.5f)
                            }
                        }
                        .testTag("geo_camera_capture_frame")
                ) {
                    AndroidView(
                        factory = { ctx ->
                            PreviewView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                                previewView = this
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Tap anywhere inside picture frame to focus & reveal exposure slider; long-press to lock AF/AE
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = { offset -> triggerFocusAt(offset, false) },
                                    onLongPress = { offset ->
                                        triggerFocusAt(offset, true)
                                        onNotify("AF/AE Focus locked")
                                    }
                                )
                            }
                            .testTag("geo_camera_tap_focus_surface")
                    )

                    CameraGridOverlay(mode = cameraSettings.gridMode)
                    CameraLevelOverlay(enabled = cameraSettings.showLevel)

                    CameraFocusExposureOverlay(
                        visible = showFocusHud,
                        focusPointPx = focusPointPx,
                        isFocusLocked = isFocusLocked,
                        exposureIndex = cameraSettings.exposureIndex,
                        exposureRange = exposureRange,
                        exposureStepEv = exposureStepEv,
                        onToggleLock = toggleFocusLock,
                        onExposureChange = { newIndex ->
                            val updated = cameraSettings.copy(
                                exposureIndex = newIndex,
                                iso = null
                            )
                            cameraSettings = updated
                            CameraCaptureSettingsStore.save(context, updated)
                        },
                        onInteract = { focusHudTick++ }
                    )

                    // Burned-in watermark live preview anchored strictly inside the bottom of the photo/video frame
                    if (watermarkInFrame) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            LiveWatermarkHudCard(
                                data = liveWatermarkData,
                                config = watermarkConfig,
                                clockStr = clockStr,
                                isFetchingEnv = isFetchingEnv,
                                onClick = { showWatermarkSettings = true }
                            )
                        }
                    }

                    // Corner L-bracket viewfinder guides clearly outlining the picture boundary
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val bLen = 14.dp.toPx()
                        val bStroke = 2.2.dp.toPx()
                        val bColor = Color(0xFFFCD34D).copy(alpha = 0.85f)
                        val pad = 1.dp.toPx()
                        // Top-left
                        drawLine(bColor, Offset(pad, pad + bLen), Offset(pad, pad), bStroke)
                        drawLine(bColor, Offset(pad, pad), Offset(pad + bLen, pad), bStroke)
                        // Top-right
                        drawLine(bColor, Offset(size.width - pad - bLen, pad), Offset(size.width - pad, pad), bStroke)
                        drawLine(bColor, Offset(size.width - pad, pad), Offset(size.width - pad, pad + bLen), bStroke)
                        // Bottom-left
                        drawLine(bColor, Offset(pad, size.height - pad - bLen), Offset(pad, size.height - pad), bStroke)
                        drawLine(bColor, Offset(pad, size.height - pad), Offset(pad + bLen, size.height - pad), bStroke)
                        // Bottom-right
                        drawLine(bColor, Offset(size.width - pad - bLen, size.height - pad), Offset(size.width - pad, size.height - pad), bStroke)
                        drawLine(bColor, Offset(size.width - pad, size.height - pad - bLen), Offset(size.width - pad, size.height - pad), bStroke)
                    }

                    if (timerCountdown > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.65f),
                                shape = CircleShape,
                                border = BorderStroke(2.dp, Color(0xFFF59E0B)),
                                modifier = Modifier.size(104.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "$timerCountdown",
                                        fontFamily = MonoFontFamily,
                                        fontSize = 48.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = showFlash, enter = fadeIn(tween(50)), exit = fadeOut(tween(180))) {
                        Box(modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.65f)))
                    }
                }
            }

            if (isLandscape) {
                // === LANDSCAPE FULL-SCREEN STUDIO LAYOUT ===
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(studioMatteBlack)
                ) {
                    // OUTSIDE LEFT RAIL: Camera controls
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .background(studioMatteBlack)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            color = Color(0xFF111815),
                            shape = RoundedCornerShape(26.dp),
                            border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier.testTag("geo_camera_toolbar_island")
                        ) {
                            Column(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CameraControlIcons(
                                    onBack = onBack?.let { cb ->
                                        {
                                            if (isRecordingVideo) activeRecording?.stop()
                                            cb()
                                        }
                                    },
                                    torchEnabled = torchEnabled,
                                    onToggleTorch = { torchEnabled = !torchEnabled },
                                    stampEnabled = stampEnabled,
                                    onOpenWatermarkSettings = { showWatermarkSettings = true },
                                    hasActiveCameraControls = cameraSettings.hasActiveOverride,
                                    onOpenCameraControls = { showCameraControls = true },
                                    isFetchingEnv = isFetchingEnv,
                                    onRefresh = onRefreshClick,
                                    showNoteField = showNoteField || noteText.isNotBlank(),
                                    onToggleNote = { showNoteField = !showNoteField },
                                    onPickQr = onPickQrClick
                                )
                            }
                        }
                    }

                    // CENTER STAGE: Outside status strip + Exact Picture/Video Viewport + Outside caption/QR tray
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        frameStatusStrip(Modifier.fillMaxWidth())

                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            val targetAspect = if (cameraMode == FieldCameraMode.VIDEO) 16f / 9f else 4f / 3f
                            val availW = maxWidth
                            val availH = maxHeight
                            val (frameW, frameH) = if (availW / availH > targetAspect) {
                                (availH * targetAspect) to availH
                            } else {
                                availW to (availW / targetAspect)
                            }
                            captureFrameViewport(frameW, frameH)
                        }

                        if (hasOutsideBanner) {
                            outsideInfoStack(
                                Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 540.dp)
                            )
                        }
                    }

                    // OUTSIDE RIGHT RAIL: Flip, Photo/Video Mode, Shutter, Gallery Preview
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .background(studioMatteBlack)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Vertical))
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CameraFlipButton(
                            enabled = !isRecordingVideo,
                            onClick = { if (!isRecordingVideo) useFrontCamera = !useFrontCamera }
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CameraModeChip(
                                label = "PHOTO",
                                contentDesc = "Photo mode",
                                selected = cameraMode == FieldCameraMode.PHOTO,
                                enabled = !isRecordingVideo,
                                onClick = { cameraMode = FieldCameraMode.PHOTO },
                                compact = true,
                                modifier = Modifier.testTag("geo_camera_mode_photo")
                            )
                            CameraShutterButton(
                                cameraMode = cameraMode,
                                isRecordingVideo = isRecordingVideo,
                                isCapturing = isCapturing,
                                onClick = onShutterClick
                            )
                            CameraModeChip(
                                label = "VIDEO",
                                contentDesc = "Video mode",
                                selected = cameraMode == FieldCameraMode.VIDEO,
                                enabled = !isRecordingVideo,
                                onClick = { cameraMode = FieldCameraMode.VIDEO },
                                compact = true,
                                modifier = Modifier.testTag("geo_camera_mode_video")
                            )
                        }

                        CameraPreviewThumbButton(
                            latestItem = mediaItems.firstOrNull(),
                            latestThumb = latestThumb,
                            onClick = onPreviewClick
                        )
                    }
                }
            } else {
                // === PORTRAIT FULL-SCREEN STUDIO LAYOUT ===
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(studioMatteBlack)
                ) {
                    // OUTSIDE TOP CONTROL DECK (Toolbar island + Frame/Stamp/Focus boundary strip)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(studioMatteBlack)
                            .statusBarsPadding()
                            .padding(top = 6.dp, bottom = 6.dp, start = 10.dp, end = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = Color(0xFF111815),
                            shape = CircleShape,
                            border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier.testTag("geo_camera_toolbar_island")
                        ) {
                            Row(
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CameraControlIcons(
                                    onBack = onBack?.let { cb ->
                                        {
                                            if (isRecordingVideo) activeRecording?.stop()
                                            cb()
                                        }
                                    },
                                    torchEnabled = torchEnabled,
                                    onToggleTorch = { torchEnabled = !torchEnabled },
                                    stampEnabled = stampEnabled,
                                    onOpenWatermarkSettings = { showWatermarkSettings = true },
                                    hasActiveCameraControls = cameraSettings.hasActiveOverride,
                                    onOpenCameraControls = { showCameraControls = true },
                                    isFetchingEnv = isFetchingEnv,
                                    onRefresh = onRefreshClick,
                                    showNoteField = showNoteField || noteText.isNotBlank(),
                                    onToggleNote = { showNoteField = !showNoteField },
                                    onPickQr = onPickQrClick
                                )
                            }
                        }

                        frameStatusStrip(Modifier.fillMaxWidth())
                    }

                    // CENTER CAPTURE STAGE: Exact 3:4 Photo or 9:16 Video frame framed cleanly on matte black
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val targetAspect = if (cameraMode == FieldCameraMode.VIDEO) 9f / 16f else 3f / 4f
                        val availW = maxWidth
                        val availH = maxHeight
                        val (frameW, frameH) = if (availW / availH > targetAspect) {
                            (availH * targetAspect) to availH
                        } else {
                            availW to (availW / targetAspect)
                        }
                        captureFrameViewport(frameW, frameH)
                    }

                    // OUTSIDE BOTTOM SHUTTER DECK (QR/GPS/Caption inputs + Mode Switcher + Shutter Row)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(studioMatteBlack)
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (hasOutsideBanner) {
                            outsideInfoStack(Modifier.fillMaxWidth())
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CameraModeChip(
                                label = "PHOTO",
                                selected = cameraMode == FieldCameraMode.PHOTO,
                                enabled = !isRecordingVideo,
                                onClick = { cameraMode = FieldCameraMode.PHOTO },
                                modifier = Modifier.testTag("geo_camera_mode_photo")
                            )
                            Spacer(Modifier.width(8.dp))
                            CameraModeChip(
                                label = "VIDEO",
                                selected = cameraMode == FieldCameraMode.VIDEO,
                                enabled = !isRecordingVideo,
                                onClick = { cameraMode = FieldCameraMode.VIDEO },
                                modifier = Modifier.testTag("geo_camera_mode_video")
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CameraPreviewThumbButton(
                                latestItem = mediaItems.firstOrNull(),
                                latestThumb = latestThumb,
                                onClick = onPreviewClick
                            )
                            CameraShutterButton(
                                cameraMode = cameraMode,
                                isRecordingVideo = isRecordingVideo,
                                isCapturing = isCapturing,
                                onClick = onShutterClick
                            )
                            CameraFlipButton(
                                enabled = !isRecordingVideo,
                                onClick = { if (!isRecordingVideo) useFrontCamera = !useFrontCamera }
                            )
                        }
                    }
                }
            }
        }

        if (showWatermarkSettings) {
            WatermarkFieldsDialog(
                watermarkEnabled = stampEnabled,
                onWatermarkEnabledChange = { stampEnabled = it },
                config = watermarkConfig,
                onConfigChange = { updated ->
                    watermarkConfig = updated
                    GeoWatermarkConfigStore.save(context, updated)
                },
                onDismiss = { showWatermarkSettings = false }
            )
        }

        if (showCameraControls) {
            CameraControlsDialog(
                settings = cameraSettings,
                supportedIsoRange = supportedIsoRange,
                onSettingsChange = { updated ->
                    cameraSettings = updated
                    CameraCaptureSettingsStore.save(context, updated)
                },
                onDismiss = { showCameraControls = false }
            )
        }

        if (showGallery) {
            FieldMediaPreviewDialog(
                items = mediaItems,
                initialIndex = 0,
                onDeleteItem = { item ->
                    scope.launch {
                        withContext(Dispatchers.IO) { FieldPhotoStorage.deleteMedia(item) }
                        mediaRefreshTick++
                        if (mediaItems.size <= 1) showGallery = false
                        onNotify("Deleted ${item.file.name}")
                    }
                },
                onPinPhoto = { item ->
                    if (lat == null || lon == null) {
                        onNotify("No GPS fix yet — enable location to pin photo")
                    } else {
                        val title = noteText.trim().ifBlank { liveWatermarkData.placeTitle.ifBlank { "Field Photo" } }
                        onSavePhotoPin(title, lat, lon, liveWatermarkData.elevationM ?: 0, buildMediaNotes(item.file.name), item.uri)
                        onNotify("Pinned \"$title\" to Map with photo")
                        showGallery = false
                    }
                },
                onLogSitrep = { item ->
                    if (lat == null || lon == null) {
                        onNotify("No GPS fix yet — enable location to log SITREP")
                    } else {
                        val title = noteText.trim().ifBlank { liveWatermarkData.placeTitle.ifBlank { "Photo Field Log" } }
                        onSaveSitrep(title, "HAZARD", "MODERATE", 0, lat, lon, buildMediaNotes(item.file.name), true)
                        onNotify("Logged SITREP \"$title\"")
                        showGallery = false
                    }
                },
                onNotify = onNotify,
                onDismiss = { showGallery = false }
            )
        }
    }
}

@Composable
private fun CameraControlIcons(
    onBack: (() -> Unit)?,
    torchEnabled: Boolean,
    onToggleTorch: () -> Unit,
    stampEnabled: Boolean,
    onOpenWatermarkSettings: () -> Unit,
    hasActiveCameraControls: Boolean,
    onOpenCameraControls: () -> Unit,
    isFetchingEnv: Boolean,
    onRefresh: () -> Unit,
    showNoteField: Boolean,
    onToggleNote: () -> Unit,
    onPickQr: () -> Unit
) {
    if (onBack != null) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("geo_camera_back_btn")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back to Field Toolkit",
                tint = Color.White
            )
        }
    }
    IconButton(
        onClick = onToggleTorch,
        modifier = Modifier.testTag("geo_camera_torch_btn")
    ) {
        Icon(
            imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
            contentDescription = "Toggle torch",
            tint = if (torchEnabled) Color(0xFFFCD34D) else Color.White
        )
    }
    IconButton(
        onClick = onOpenWatermarkSettings,
        modifier = Modifier.testTag("geo_camera_watermark_btn")
    ) {
        Icon(
            imageVector = Icons.Rounded.Layers,
            contentDescription = if (stampEnabled) "Watermark settings (ON)" else "Watermark settings (OFF)",
            tint = if (stampEnabled) Color(0xFFFBBF24) else Color.White
        )
    }
    IconButton(
        onClick = onOpenCameraControls,
        modifier = Modifier.testTag("geo_camera_controls_btn")
    ) {
        Icon(
            imageVector = Icons.Rounded.Tune,
            contentDescription = "Camera controls (ISO, timer, grid, quality)",
            tint = if (hasActiveCameraControls) Color(0xFFFBBF24) else Color.White
        )
    }
    IconButton(
        onClick = onRefresh,
        modifier = Modifier.testTag("geo_camera_refresh_env_btn")
    ) {
        if (isFetchingEnv) {
            CircularProgressIndicator(
                color = Color(0xFFFCD34D),
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp)
            )
        } else {
            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh weather and address", tint = Color.White)
        }
    }
    IconButton(
        onClick = onToggleNote,
        modifier = Modifier.testTag("geo_camera_note_toggle")
    ) {
        Icon(
            Icons.Rounded.Edit,
            contentDescription = "Add caption note",
            tint = if (showNoteField) Color(0xFFFBBF24) else Color.White
        )
    }
    IconButton(
        onClick = onPickQr,
        modifier = Modifier.testTag("geo_camera_pick_qr_btn")
    ) {
        Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Scan QR from image", tint = Color.White)
    }
}

@Composable
private fun CameraPreviewThumbButton(
    latestItem: CapturedMediaItem?,
    latestThumb: Bitmap?,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF1E293B).copy(alpha = 0.85f),
        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.65f)),
        modifier = Modifier
            .size(50.dp)
            .testTag("geo_camera_preview_btn")
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (latestThumb != null) {
                Image(
                    bitmap = latestThumb.asImageBitmap(),
                    contentDescription = "Open recent captures",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (latestItem?.type == FieldMediaType.VIDEO) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            } else {
                Icon(
                    Icons.Rounded.PhotoLibrary,
                    contentDescription = "No captures yet",
                    tint = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun CameraShutterButton(
    cameraMode: FieldCameraMode,
    isRecordingVideo: Boolean,
    isCapturing: Boolean,
    onClick: () -> Unit
) {
    val innerCorner by animateDpAsState(
        targetValue = if (isRecordingVideo) 8.dp else 30.dp,
        label = "shutter_corner"
    )
    val innerSize by animateDpAsState(
        targetValue = if (isRecordingVideo) 28.dp else 56.dp,
        label = "shutter_size"
    )
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Transparent,
        border = BorderStroke(4.dp, Color.White),
        modifier = Modifier
            .size(72.dp)
            .testTag("geo_camera_shutter_btn")
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (isCapturing) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(30.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(innerSize)
                        .clip(RoundedCornerShape(innerCorner))
                        .background(
                            if (cameraMode == FieldCameraMode.VIDEO) Color(0xFFEF4444) else Color.White
                        )
                )
            }
        }
    }
}

@Composable
private fun CameraFlipButton(
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = Color.Black.copy(alpha = 0.55f),
        shape = CircleShape
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier
                .size(50.dp)
                .testTag("geo_camera_switch_btn")
        ) {
            Icon(
                imageVector = Icons.Rounded.Cameraswitch,
                contentDescription = "Switch camera",
                tint = if (!enabled) Color.White.copy(alpha = 0.35f) else Color.White
            )
        }
    }
}

@Composable
private fun CameraModeChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    contentDesc: String? = null
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) Color(0xFFF59E0B) else Color.Black.copy(alpha = 0.42f),
        modifier = modifier.then(
            if (contentDesc != null) Modifier.semantics { contentDescription = contentDesc } else Modifier
        )
    ) {
        Text(
            text = label,
            fontFamily = MonoFontFamily,
            fontSize = if (compact) 10.sp else 11.sp,
            fontWeight = FontWeight.Bold,
            color = when {
                !enabled -> Color.White.copy(alpha = 0.4f)
                selected -> Color(0xFF1F1300)
                else -> Color.White.copy(alpha = 0.85f)
            },
            modifier = Modifier.padding(
                horizontal = if (compact) 9.dp else 14.dp,
                vertical = if (compact) 5.dp else 6.dp
            )
        )
    }
}

private data class QrPillUi(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val actionLabel: String
)

@Composable
private fun SmartQrOverlayPill(
    result: ParsedQrResult,
    onAction: () -> Unit,
    onDismiss: () -> Unit
) {
    val ui = when (result) {
        is ParsedQrResult.LanServer -> QrPillUi(Icons.Rounded.Link, "LAN Server QR", result.url, "Connect")
        is ParsedQrResult.GeoLocation -> QrPillUi(
            Icons.Rounded.PinDrop,
            result.label,
            FieldToolkitMath.formatDecimalDegrees(result.lat, result.lon),
            "Pin"
        )
        is ParsedQrResult.PlainText -> QrPillUi(Icons.Rounded.QrCodeScanner, "QR Detected", result.raw, "Copy")
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xF0F59E0B),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("geo_camera_smart_qr_pill")
    ) {
        Row(
            modifier = Modifier
                .clickable(onClick = onAction)
                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = ui.icon,
                contentDescription = null,
                tint = Color(0xFF1F1300),
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = ui.title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFF1F1300),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = ui.subtitle,
                    fontFamily = MonoFontFamily,
                    fontSize = 10.sp,
                    color = Color(0xFF3F2700),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF1F1300)
            ) {
                Text(
                    text = ui.actionLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFFFCD34D),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Dismiss QR", tint = Color(0xFF1F1300))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveWatermarkHudCard(
    data: GeoWatermarkData,
    config: GeoWatermarkConfig = GeoWatermarkConfig(),
    clockStr: String,
    isFetchingEnv: Boolean,
    onClick: (() -> Unit)? = null
) {
    val showHeader = config.showBrandTitle || config.showTimestamp || config.showAccuracy
    val showAddr = config.showAddress && data.addressLine.isNotBlank()
    val ele = data.resolvedElevationText()
    val showEleChip = config.showElevation && (ele.isNotBlank() || (config.showWeather && data.hasWeatherTile) || (config.showAqi && data.hasAqiTile))
    val showWeatherChip = config.showWeather && data.hasWeatherTile
    val showAqiChip = config.showAqi && data.hasAqiTile
    val showKpiRow = showEleChip || showWeatherChip || showAqiChip
    val showFeels = config.showFeelsLike && data.feelsLikeText.isNotBlank()
    val showHumidity = config.showHumidity && data.humidityPct != null
    val showWind = config.showWind && data.windText.isNotBlank()
    val showPm = config.showPm && data.pmText.isNotBlank()
    val showSunrise = config.showSunTimes && data.sunrise.isNotBlank()
    val showSunset = config.showSunTimes && data.sunset.isNotBlank()
    val showEnvStrip = showFeels || showHumidity || showWind || showPm || showSunrise || showSunset
    val dmsStr = if (config.showDmsCoords) data.resolvedDmsCoords() else ""
    val showCoordsRow = config.showDecimalCoords || dmsStr.isNotBlank()
    val showMgrs = config.showMgrs && data.mgrs.isNotBlank()
    val showHeading = config.showBearingSpeed && data.headingDeg != null
    val showMetaRow = showMgrs || showHeading
    val showNoteRow = config.showNote && data.noteLabel.isNotBlank()

    if (!showHeader && !showAddr && !showKpiRow && !showEnvStrip && !showCoordsRow && !showMetaRow && !showNoteRow) {
        return
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xDC0A110F),
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.22f)),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .testTag("geo_camera_live_hud")
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 9.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(
                        when {
                            showKpiRow && showEnvStrip -> 72.dp
                            showKpiRow || showEnvStrip -> 54.dp
                            else -> 36.dp
                        }
                    )
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFFF59E0B))
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (showHeader) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (config.showBrandTitle) {
                            val title = data.placeTitle.ifBlank { "FIELD LOG" }
                            Text(
                                text = "CAMPO LIBRE · $title",
                                fontFamily = MonoFontFamily,
                                fontSize = 9.5.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFCD34D),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        val timeAcc = listOfNotNull(
                            if (config.showTimestamp) clockStr else null,
                            if (config.showAccuracy) data.accuracyM?.let { "±${it.roundToInt()}m" } else null
                        ).joinToString(" · ")
                        if (timeAcc.isNotBlank()) {
                            Row(
                                modifier = Modifier.weight(1f, fill = false),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = Color(0xFF94A3B8),
                                    modifier = Modifier.size(10.dp)
                                )
                                Text(
                                    text = timeAcc,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 9.sp,
                                    lineHeight = 11.sp,
                                    color = Color(0xFFCBD5E1),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (data.locationSourceLabel.isNotBlank() && data.hasLocation) {
                            Text(
                                text = data.locationSourceLabel,
                                fontFamily = MonoFontFamily,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF4ADE80),
                                maxLines = 1
                            )
                        }
                        if (isFetchingEnv) {
                            CircularProgressIndicator(
                                color = Color(0xFFFCD34D),
                                strokeWidth = 1.6.dp,
                                modifier = Modifier.size(11.dp)
                            )
                        } else {
                            Icon(
                                Icons.Rounded.MyLocation,
                                contentDescription = null,
                                tint = if (data.hasLocation) Color(0xFF4ADE80) else Color(0xFFFCD34D),
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }
                }

                if (showAddr) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Place,
                            contentDescription = null,
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = data.addressLine,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFF8FAFC),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (showKpiRow) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (showEleChip) {
                            HudKpiChip(
                                icon = Icons.Rounded.Terrain,
                                value = ele.ifBlank { "—" },
                                sub = data.elevationSource.takeIf { it.isNotBlank() && it != "Unavailable" }.orEmpty(),
                                accent = Color(0xFF4ADE80),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (showWeatherChip) {
                            HudKpiChip(
                                icon = hudWeatherIcon(data.weatherCode, data.isDay),
                                value = data.tempText.ifBlank { "—" },
                                sub = data.weatherCondition,
                                accent = Color(0xFFFBBF24),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (showAqiChip) {
                            val aqiVal = data.aqi ?: 0
                            val aqiAccent = when {
                                aqiVal <= 50 -> Color(0xFF4ADE80)
                                aqiVal <= 100 -> Color(0xFFFACC15)
                                aqiVal <= 150 -> Color(0xFFFB923C)
                                else -> Color(0xFFF87171)
                            }
                            HudKpiChip(
                                icon = Icons.Rounded.Air,
                                value = "AQI $aqiVal",
                                sub = data.aqiLabel,
                                accent = aqiAccent,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (showEnvStrip) {
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = Color(0x990E1815),
                        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FlowRow(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (showFeels) {
                                HudMiniToken(Icons.Rounded.Thermostat, data.feelsLikeText, Color(0xFFFDBA74))
                            }
                            if (showHumidity) {
                                HudMiniToken(Icons.Rounded.WaterDrop, "${data.humidityPct}%", Color(0xFF38BDF8))
                            }
                            if (showWind) {
                                HudMiniToken(Icons.Rounded.Air, data.windText, Color(0xFFCBD5E1))
                            }
                            if (showPm) {
                                HudMiniToken(Icons.Rounded.Cloud, data.pmText, Color(0xFFA7F3D0))
                            }
                            if (showSunrise) {
                                HudMiniToken(Icons.Rounded.WbTwilight, data.sunrise, Color(0xFFFCD34D))
                            }
                            if (showSunset) {
                                HudMiniToken(Icons.Rounded.NightsStay, data.sunset, Color(0xFFC4B5FD))
                            }
                        }
                    }
                }

                if (showCoordsRow || showMetaRow) {
                    Column(verticalArrangement = Arrangement.spacedBy(1.5.dp)) {
                        if (showCoordsRow) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.MyLocation,
                                    contentDescription = null,
                                    tint = Color(0xFF4ADE80),
                                    modifier = Modifier.size(11.dp)
                                )
                                if (config.showDecimalCoords) {
                                    Text(
                                        text = data.formattedCoords(),
                                        fontFamily = MonoFontFamily,
                                        fontSize = 10.5.sp,
                                        lineHeight = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (dmsStr.isNotBlank()) {
                                        Text(
                                            text = dmsStr,
                                            fontFamily = MonoFontFamily,
                                            fontSize = 9.sp,
                                            lineHeight = 11.sp,
                                            color = Color(0xFFCBD5E1),
                                            maxLines = 1
                                        )
                                    }
                                } else {
                                    Text(
                                        text = dmsStr,
                                        fontFamily = MonoFontFamily,
                                        fontSize = 10.sp,
                                        lineHeight = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        if (showMetaRow) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (showMgrs) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Grid3x3,
                                            contentDescription = null,
                                            tint = Color(0xFF7DD3FC),
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = data.mgrs,
                                            fontFamily = MonoFontFamily,
                                            fontSize = 9.5.sp,
                                            lineHeight = 11.sp,
                                            color = Color(0xFF7DD3FC),
                                            maxLines = 1
                                        )
                                    }
                                }
                                if (showHeading) {
                                    data.headingDeg?.let {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Explore,
                                                contentDescription = null,
                                                tint = Color(0xFFFCD34D),
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Text(
                                                text = "${it}° ${data.headingCardinal}",
                                                fontFamily = MonoFontFamily,
                                                fontSize = 9.5.sp,
                                                lineHeight = 11.sp,
                                                color = Color(0xFFFCD34D),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showNoteRow) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = Color(0xFFFCD34D),
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "“${data.noteLabel.trim()}”",
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            color = Color(0xFFFEF3C7),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HudKpiChip(
    icon: ImageVector,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = Color(0xBA14201C),
        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.16f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
            if (sub.isNotBlank()) {
                Text(
                    text = sub,
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    color = Color(0xFFCBD5E1),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HudMiniToken(
    icon: ImageVector,
    text: String,
    tint: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(11.dp)
        )
        Text(
            text = text,
            fontFamily = MonoFontFamily,
            fontSize = 9.5.sp,
            lineHeight = 11.sp,
            color = Color(0xFFE2E8F0),
            maxLines = 1
        )
    }
}

private fun hudWeatherIcon(code: Int?, isDay: Boolean?): ImageVector = when (code) {
    0, 1 -> if (isDay == false) Icons.Rounded.NightsStay else Icons.Rounded.WbSunny
    2, 3, 45, 48 -> Icons.Rounded.Cloud
    71, 73, 75, 77, 85, 86 -> Icons.Rounded.AcUnit
    95, 96, 99 -> Icons.Rounded.Thunderstorm
    else -> Icons.Rounded.WaterDrop
}

/**
 * Full-screen modal QR scanner launched directly from FieldServerConnectSheet or Widgets Hub.
 */
@Composable
fun QrScannerDialog(
    onQrResult: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = Color.Black
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("qr_scanner_close_btn")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close scanner", tint = Color.White)
                    }
                    Text(
                        text = "Scan LAN Server QR",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    QrScannerToolPane(
                        onConnectLanUrl = { url ->
                            onQrResult(url)
                            onDismiss()
                        },
                        onDropPin = { _, _, _, _ -> },
                        onNotify = {}
                    )
                }
            }
        }
    }
}

/**
 * 100% offline QR Scanner using CameraX ImageAnalysis + ZXing pure-Java decoding.
 * Recognizes LAN Field Server URLs, geo: coordinates, and plain text, plus Photo Picker import.
 */
@Composable
fun QrScannerToolPane(
    onConnectLanUrl: (String) -> Unit,
    onDropPin: (name: String, lat: Double, lon: Double, notes: String) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var torchEnabled by remember { mutableStateOf(false) }
    var scannedResult by remember { mutableStateOf<ParsedQrResult?>(null) }
    var scanCount by remember { mutableIntStateOf(0) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val decoded = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val bmp = BitmapFactory.decodeStream(stream)
                        val text = if (bmp != null) FieldQrDecoder.decodeBitmap(bmp) else null
                        bmp?.recycle()
                        text
                    }
                }.getOrNull()
            }
            if (!decoded.isNullOrBlank()) {
                scannedResult = FieldQrDecoder.parseQrTarget(decoded)
                scanCount++
            } else {
                onNotify("No QR code found in selected image")
            }
        }
    }

    CameraPermissionGate(
        title = "Offline QR Scanner",
        subtitle = "Scan any Campo Libre LAN Server QR code to connect instantly over Wi-Fi, or scan geo: coordinate QR codes — works 100% offline."
    ) {
        val currentResult = scannedResult
        if (currentResult != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(68.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when (currentResult) {
                                is ParsedQrResult.LanServer -> Icons.Rounded.Link
                                is ParsedQrResult.GeoLocation -> Icons.Rounded.PinDrop
                                is ParsedQrResult.PlainText -> Icons.Rounded.QrCodeScanner
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                when (currentResult) {
                    is ParsedQrResult.LanServer -> {
                        Text(
                            text = "Field Server Found",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = currentResult.url,
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(20.dp))
                        Button(
                            onClick = { onConnectLanUrl(currentResult.url) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("qr_connect_lan_btn")
                        ) {
                            Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Connect to Server")
                        }
                    }
                    is ParsedQrResult.GeoLocation -> {
                        Text(
                            text = currentResult.label,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = FieldToolkitMath.formatDecimalDegrees(currentResult.lat, currentResult.lon),
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(20.dp))
                        Button(
                            onClick = {
                                onDropPin(currentResult.label, currentResult.lat, currentResult.lon, "Added from QR code")
                                onNotify("Pinned \"${currentResult.label}\" to Map")
                                scannedResult = null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("qr_pin_geo_btn")
                        ) {
                            Icon(Icons.Rounded.PinDrop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Pin Location on Map")
                        }
                    }
                    is ParsedQrResult.PlainText -> {
                        Text(
                            text = "QR Code Scanned",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = currentResult.raw,
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = {
                                clipboard.setText(AnnotatedString(currentResult.raw))
                                onNotify("Copied QR text")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("qr_copy_text_btn")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Copy Text")
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { scannedResult = null },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("qr_scan_again_btn")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Scan Again")
                }
            }
        } else {
            val executor = remember { Executors.newSingleThreadExecutor() }
            val decoding = remember { AtomicBoolean(false) }
            var cameraRef by remember { mutableStateOf<Camera?>(null) }
            var previewView by remember { mutableStateOf<PreviewView?>(null) }

            DisposableEffect(Unit) {
                onDispose {
                    runCatching { ProcessCameraProvider.getInstance(context).get().unbindAll() }
                    executor.shutdown()
                }
            }

            LaunchedEffect(previewView) {
                val pv = previewView ?: return@LaunchedEffect
                val providerFuture = ProcessCameraProvider.getInstance(context)
                providerFuture.addListener({
                    runCatching {
                        val provider = providerFuture.get()
                        provider.unbindAll()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = pv.surfaceProvider
                        }
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                        analysis.setAnalyzer(executor) { proxy ->
                            if (decoding.compareAndSet(false, true)) {
                                runCatching {
                                    val plane = proxy.planes[0]
                                    val buf = plane.buffer
                                    val bytes = ByteArray(buf.remaining())
                                    buf.get(bytes)
                                    val text = FieldQrDecoder.decodeYuvPlane(
                                        yData = bytes,
                                        rowStride = plane.rowStride,
                                        width = proxy.width,
                                        height = proxy.height
                                    )
                                    if (!text.isNullOrBlank()) {
                                        val parsed = FieldQrDecoder.parseQrTarget(text)
                                        scope.launch(Dispatchers.Main) {
                                            if (scannedResult == null) {
                                                scannedResult = parsed
                                                scanCount++
                                            }
                                        }
                                    }
                                }
                                decoding.set(false)
                            }
                            proxy.close()
                        }
                        cameraRef = provider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            analysis
                        )
                        cameraRef?.cameraControl?.enableTorch(torchEnabled)
                    }.onFailure {
                        onNotify("QR camera unavailable: ${it.message}")
                    }
                }, ContextCompat.getMainExecutor(context))
            }

            LaunchedEffect(torchEnabled, cameraRef) {
                cameraRef?.cameraControl?.enableTorch(torchEnabled)
            }

            val infinite = rememberInfiniteTransition(label = "qr_scan_beam")
            val beamFrac by infinite.animateFloat(
                initialValue = 0.08f,
                targetValue = 0.92f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1700, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "qr_beam_y"
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("qr_scanner_viewfinder")
            ) {
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            previewView = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Targeting reticle overlay
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val side = size.minDimension * 0.64f
                    val left = (size.width - side) * 0.5f
                    val top = (size.height - side) * 0.44f
                    val r = 24.dp.toPx()
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.85f),
                        topLeft = Offset(left, top),
                        size = Size(side, side),
                        cornerRadius = CornerRadius(r, r),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx())
                    )
                    val beamY = top + side * beamFrac
                    drawLine(
                        color = Color(0xFFF59E0B),
                        start = Offset(left + 16.dp.toPx(), beamY),
                        end = Offset(left + side - 16.dp.toPx(), beamY),
                        strokeWidth = 3.dp.toPx()
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.58f))
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Point at a Campo Libre LAN Server or geo: QR code",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(
                            onClick = { torchEnabled = !torchEnabled },
                            modifier = Modifier.testTag("qr_scanner_torch_btn")
                        ) {
                            Icon(
                                if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (torchEnabled) "Light On" else "Light")
                        }
                        OutlinedButton(
                            onClick = {
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.testTag("qr_scanner_pick_image_btn")
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("From Image", color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
