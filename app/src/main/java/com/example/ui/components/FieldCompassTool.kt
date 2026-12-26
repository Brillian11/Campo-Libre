package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface as DisplaySurface
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.GpsFix
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun CompassToolPane(
    gpsLocation: Pair<Double, Double>?,
    gpsFix: GpsFix?
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val sensorManager = remember {
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    }
    val rotationSensor = remember(sensorManager) {
        sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    }
    val accelSensor = remember(sensorManager, rotationSensor) {
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }
    val magSensor = remember(sensorManager) {
        sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
    }
    val hasCompassSensor = rotationSensor != null || (accelSensor != null && magSensor != null)

    var magHeadingDeg by remember { mutableFloatStateOf(0f) }
    var pitchDeg by remember { mutableFloatStateOf(0f) }
    var rollDeg by remember { mutableFloatStateOf(0f) }
    var magFieldUt by remember { mutableFloatStateOf(0f) }
    var magAccuracy by remember { mutableIntStateOf(SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM) }

    val wmmDeclinationDeg = remember(gpsLocation, gpsFix) {
        val lat = gpsFix?.latitude ?: gpsLocation?.first
        val lon = gpsFix?.longitude ?: gpsLocation?.second
        if (lat != null && lon != null) {
            runCatching {
                GeomagneticField(
                    lat.toFloat(),
                    lon.toFloat(),
                    (gpsFix?.takeIf { it.hasAltitude }?.altitudeM ?: 0.0).toFloat(),
                    System.currentTimeMillis()
                ).declination
            }.getOrNull()
        } else null
    }

    var useTrueNorth by remember(wmmDeclinationDeg != null) {
        mutableStateOf(wmmDeclinationDeg != null)
    }
    var manualDeclinationDeg by remember { mutableFloatStateOf(0f) }
    var lockedTargetDeg by remember { mutableStateOf<Float?>(null) }
    var copiedNotice by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, sensorManager) {
        if (sensorManager == null || !hasCompassSensor) {
            return@DisposableEffect onDispose {}
        }
        val rotationMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientationAngles = FloatArray(3)
        val accelValues = FloatArray(3)
        val magValues = FloatArray(3)
        var hasAccel = false
        var hasMag = false
        var smoothedDeg: Float? = null

        fun currentDisplayRotation(): Int = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.display?.rotation ?: DisplaySurface.ROTATION_0
            } else {
                @Suppress("DEPRECATION")
                (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
                    ?.defaultDisplay?.rotation ?: DisplaySurface.ROTATION_0
            }
        }.getOrDefault(DisplaySurface.ROTATION_0)

        fun pushMatrix() {
            val (axisX, axisY) = when (currentDisplayRotation()) {
                DisplaySurface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                DisplaySurface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                DisplaySurface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
            }
            if (!SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remappedMatrix)) return
            SensorManager.getOrientation(remappedMatrix, orientationAngles)
            val rawAzimuth = ((Math.toDegrees(orientationAngles[0].toDouble()).toFloat()) + 360f) % 360f
            val rawPitch = Math.toDegrees(orientationAngles[1].toDouble()).toFloat()
            val rawRoll = Math.toDegrees(orientationAngles[2].toDouble()).toFloat()

            val prev = smoothedDeg
            val next = if (prev == null) {
                rawAzimuth
            } else {
                val delta = ((rawAzimuth - prev + 540f) % 360f) - 180f
                ((prev + delta * 0.22f) + 360f) % 360f
            }
            smoothedDeg = next
            magHeadingDeg = next
            pitchDeg = pitchDeg * 0.75f + rawPitch * 0.25f
            rollDeg = rollDeg * 0.75f + rawRoll * 0.25f
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        pushMatrix()
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, accelValues, 0, 3)
                        hasAccel = true
                        if (rotationSensor == null && hasMag &&
                            SensorManager.getRotationMatrix(rotationMatrix, null, accelValues, magValues)
                        ) {
                            pushMatrix()
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, magValues, 0, 3)
                        hasMag = true
                        val mx = event.values[0]
                        val my = event.values[1]
                        val mz = event.values[2]
                        val strength = sqrt((mx * mx + my * my + mz * mz).toDouble()).toFloat()
                        magFieldUt = if (magFieldUt <= 0f) strength else magFieldUt * 0.75f + strength * 0.25f
                        if (rotationSensor == null && hasAccel &&
                            SensorManager.getRotationMatrix(rotationMatrix, null, accelValues, magValues)
                        ) {
                            pushMatrix()
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                if (sensor?.type == Sensor.TYPE_MAGNETIC_FIELD || sensor?.type == Sensor.TYPE_ROTATION_VECTOR) {
                    magAccuracy = accuracy
                }
            }
        }

        fun register() {
            if (rotationSensor != null) {
                sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
            } else {
                accelSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
            }
            magSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> register()
                Lifecycle.Event.ON_PAUSE -> sensorManager.unregisterListener(listener)
                else -> Unit
            }
        }
        register()
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sensorManager.unregisterListener(listener)
        }
    }

    val activeDeclination = wmmDeclinationDeg ?: manualDeclinationDeg
    val displayedHeading = if (useTrueNorth) {
        ((magHeadingDeg + activeDeclination) % 360f + 360f) % 360f
    } else {
        magHeadingDeg
    }
    val headingInt = displayedHeading.roundToInt().let { if (it == 360) 0 else it }
    val backAzimuthInt = (headingInt + 180) % 360
    val natoMils = (displayedHeading * (6400f / 360f)).roundToInt()
    val cardinal = cardinal16(displayedHeading)
    val tiltDeg = maxOf(abs(pitchDeg), abs(rollDeg))
    val levelOk = tiltDeg <= 10f
    val interferenceHigh = magFieldUt > 78f

    val targetDelta = lockedTargetDeg?.let { target ->
        ((target - displayedHeading + 540f) % 360f) - 180f
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("compass_tool_pane"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!hasCompassSensor) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Magnetometer not available",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "This device has no hardware magnetic compass sensor. Use solar or map bearing checks on the Map tab.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Explore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (useTrueNorth) "TRUE NORTH" else "MAGNETIC NORTH",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = when {
                                interferenceHigh -> MaterialTheme.colorScheme.errorContainer
                                magAccuracy == SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> NomadTheme.colors.okContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sensors,
                                    contentDescription = null,
                                    tint = when {
                                        interferenceHigh -> MaterialTheme.colorScheme.error
                                        magAccuracy == SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> NomadTheme.colors.ok
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = when {
                                        interferenceHigh -> "${magFieldUt.roundToInt()} µT Interference"
                                        magFieldUt > 0f -> "${magFieldUt.roundToInt()} µT"
                                        else -> if (hasCompassSensor) "Calibrating" else "No sensor"
                                    },
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        interferenceHigh -> MaterialTheme.colorScheme.onErrorContainer
                                        magAccuracy == SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> NomadTheme.colors.ok
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }

                    // Precision Tactical Compass Dial
                    CompassRoseDial(
                        headingDeg = displayedHeading,
                        lockedTargetDeg = lockedTargetDeg,
                        pitchDeg = pitchDeg,
                        rollDeg = rollDeg,
                        levelOk = levelOk,
                        modifier = Modifier.size(246.dp)
                    )

                    // Big Bearing Readout
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "%03d°", headingInt),
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("compass_heading_readout")
                        )
                        Text(
                            text = cardinal,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 3.dp)
                        )
                    }

                    Text(
                        text = String.format(
                            Locale.US,
                            "Back Azimuth %03d° %s · %d mils · %s",
                            backAzimuthInt,
                            cardinal16(backAzimuthInt.toFloat()),
                            natoMils,
                            if (levelOk) "Level OK" else "Tilt ${tiltDeg.roundToInt()}° (hold flatter)"
                        ),
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (levelOk) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                    )

                    // Locked Target Bearing Guidance
                    if (lockedTargetDeg != null && targetDelta != null) {
                        val absDiff = abs(targetDelta)
                        val steerText = when {
                            absDiff <= 3f -> "ON COURSE (±${absDiff.roundToInt()}°)"
                            targetDelta > 0f -> "TURN RIGHT ${absDiff.roundToInt()}°"
                            else -> "TURN LEFT ${absDiff.roundToInt()}°"
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (absDiff <= 3f) NomadTheme.colors.okContainer else MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(
                                1.dp,
                                if (absDiff <= 3f) NomadTheme.colors.ok.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Target ${String.format(Locale.US, "%03d°", lockedTargetDeg!!.roundToInt() % 360)}",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = steerText,
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (absDiff <= 3f) NomadTheme.colors.ok else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                lockedTargetDeg = if (lockedTargetDeg == null) displayedHeading else null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("compass_lock_bearing_button")
                        ) {
                            Icon(
                                imageVector = if (lockedTargetDeg == null) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (lockedTargetDeg == null) "Lock Bearing" else "Clear Lock")
                        }
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val refLabel = if (useTrueNorth) "True" else "Mag"
                                val summary = String.format(
                                    Locale.US,
                                    "%03d° %s (%s) | Back %03d° | %d mils",
                                    headingInt,
                                    cardinal,
                                    refLabel,
                                    backAzimuthInt,
                                    natoMils
                                )
                                cm?.setPrimaryClip(ClipData.newPlainText("Campo Libre Bearing", summary))
                                copiedNotice = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("compass_copy_bearing_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (copiedNotice) "Copied" else "Copy")
                        }
                    }
                }
            }
        }

        // North Reference & WMM Declination Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "North Reference & Declination",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !useTrueNorth,
                            onClick = { useTrueNorth = false },
                            label = { Text("Magnetic North") },
                            modifier = Modifier.testTag("compass_mode_magnetic")
                        )
                        FilterChip(
                            selected = useTrueNorth,
                            onClick = { useTrueNorth = true },
                            label = {
                                val declDir = if (activeDeclination >= 0f) "E" else "W"
                                Text(
                                    String.format(
                                        Locale.US,
                                        "True North (%+.1f° %s)",
                                        activeDeclination,
                                        declDir
                                    )
                                )
                            },
                            modifier = Modifier.testTag("compass_mode_true")
                        )
                    }
                    if (wmmDeclinationDeg != null) {
                        Text(
                            text = String.format(
                                Locale.US,
                                "Offline WMM declination from GPS: %+.2f° (%s)",
                                wmmDeclinationDeg,
                                if (wmmDeclinationDeg >= 0f) "East" else "West"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = NomadTheme.colors.ok
                        )
                    } else {
                        Text(
                            text = String.format(
                                Locale.US,
                                "Manual declination offset: %+.1f° (acquire GPS fix on Map for automatic WMM)",
                                manualDeclinationDeg
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = manualDeclinationDeg,
                            onValueChange = { manualDeclinationDeg = it },
                            valueRange = -30f..30f
                        )
                    }
                    if (magAccuracy == SensorManager.SENSOR_STATUS_UNRELIABLE ||
                        magAccuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW ||
                        interferenceHigh
                    ) {
                        Text(
                            text = "Tip: Move away from magnets, vehicles, or steel gear and trace a slow figure-8 motion to recalibrate.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompassRoseDial(
    headingDeg: Float,
    lockedTargetDeg: Float?,
    pitchDeg: Float,
    rollDeg: Float,
    levelOk: Boolean,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val ringColor = MaterialTheme.colorScheme.outlineVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val northColor = MaterialTheme.colorScheme.error
    val okColor = NomadTheme.colors.ok
    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLow

    val cardinalLabels = remember {
        listOf(0 to "N", 90 to "E", 180 to "S", 270 to "W")
    }
    val interLabels = remember {
        listOf(45 to "NE", 135 to "SE", 225 to "SW", 315 to "NW")
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f - 10.dp.toPx()
            val center = Offset(size.width / 2f, size.height / 2f)

            // Outer bezel
            drawCircle(
                color = surfaceBg,
                radius = radius,
                center = center
            )
            drawCircle(
                color = ringColor,
                radius = radius,
                center = center,
                style = Stroke(width = 2.5.dp.toPx())
            )

            // Rotating dial face (-headingDeg so current direction sits at 12 o'clock)
            rotate(degrees = -headingDeg, pivot = center) {
                for (deg in 0 until 360 step 5) {
                    val rad = Math.toRadians(deg.toDouble() - 90.0)
                    val isCardinal = deg % 90 == 0
                    val isMajor = deg % 30 == 0
                    val isMedium = deg % 15 == 0
                    val tickLen = when {
                        isCardinal -> 14.dp.toPx()
                        isMajor -> 11.dp.toPx()
                        isMedium -> 7.dp.toPx()
                        else -> 4.dp.toPx()
                    }
                    val outer = radius - 3.dp.toPx()
                    val inner = outer - tickLen
                    val cosA = cos(rad).toFloat()
                    val sinA = sin(rad).toFloat()
                    val tickColor = when {
                        deg == 0 -> northColor
                        isMajor -> onSurface
                        else -> mutedColor.copy(alpha = 0.7f)
                    }
                    drawLine(
                        color = tickColor,
                        start = Offset(center.x + inner * cosA, center.y + inner * sinA),
                        end = Offset(center.x + outer * cosA, center.y + outer * sinA),
                        strokeWidth = if (isCardinal) 2.6.dp.toPx() else if (isMajor) 1.8.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Cardinal labels (N / E / S / W)
                val cardinalR = radius - 28.dp.toPx()
                cardinalLabels.forEach { (deg, label) ->
                    val rad = Math.toRadians(deg.toDouble() - 90.0)
                    val layout = textMeasurer.measure(
                        text = label,
                        style = TextStyle(
                            color = if (deg == 0) northColor else onSurface,
                            fontSize = if (deg == 0) 16.sp else 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = MonoFontFamily
                        )
                    )
                    val tx = center.x + cardinalR * cos(rad).toFloat() - layout.size.width / 2f
                    val ty = center.y + cardinalR * sin(rad).toFloat() - layout.size.height / 2f
                    drawText(layout, topLeft = Offset(tx, ty))
                }

                // Intercardinal labels (NE / SE / SW / NW)
                val interR = radius - 28.dp.toPx()
                interLabels.forEach { (deg, label) ->
                    val rad = Math.toRadians(deg.toDouble() - 90.0)
                    val layout = textMeasurer.measure(
                        text = label,
                        style = TextStyle(
                            color = mutedColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = MonoFontFamily
                        )
                    )
                    val tx = center.x + interR * cos(rad).toFloat() - layout.size.width / 2f
                    val ty = center.y + interR * sin(rad).toFloat() - layout.size.height / 2f
                    drawText(layout, topLeft = Offset(tx, ty))
                }

                // Locked target bearing marker on rotating bezel
                if (lockedTargetDeg != null) {
                    val tRad = Math.toRadians(lockedTargetDeg.toDouble() - 90.0)
                    val markerR = radius - 4.dp.toPx()
                    val mx = center.x + markerR * cos(tRad).toFloat()
                    val my = center.y + markerR * sin(tRad).toFloat()
                    drawCircle(
                        color = okColor,
                        radius = 6.dp.toPx(),
                        center = Offset(mx, my)
                    )
                    drawLine(
                        color = okColor.copy(alpha = 0.7f),
                        start = center,
                        end = Offset(
                            center.x + (radius - 14.dp.toPx()) * cos(tRad).toFloat(),
                            center.y + (radius - 14.dp.toPx()) * sin(tRad).toFloat()
                        ),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Locked target deviation arc between lubber line (top = -90°) and target
            if (lockedTargetDeg != null) {
                val delta = ((lockedTargetDeg - headingDeg + 540f) % 360f) - 180f
                val arcRadius = radius - 4.dp.toPx()
                drawArc(
                    color = okColor.copy(alpha = 0.28f),
                    startAngle = -90f,
                    sweepAngle = delta,
                    useCenter = false,
                    topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                    size = Size(arcRadius * 2f, arcRadius * 2f),
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Center tilt-level reticle & bubble
            val reticleR = 26.dp.toPx()
            drawCircle(
                color = ringColor,
                radius = reticleR,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawLine(
                color = ringColor,
                start = Offset(center.x - reticleR * 0.7f, center.y),
                end = Offset(center.x + reticleR * 0.7f, center.y),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = ringColor,
                start = Offset(center.x, center.y - reticleR * 0.7f),
                end = Offset(center.x, center.y + reticleR * 0.7f),
                strokeWidth = 1.dp.toPx()
            )
            val bubbleOffsetX = (rollDeg / 35f).coerceIn(-1f, 1f) * (reticleR * 0.72f)
            val bubbleOffsetY = (pitchDeg / 35f).coerceIn(-1f, 1f) * (reticleR * 0.72f)
            drawCircle(
                color = if (levelOk) okColor else primaryColor,
                radius = 5.5.dp.toPx(),
                center = Offset(center.x - bubbleOffsetX, center.y + bubbleOffsetY)
            )

            // Fixed top lubber triangle pointer
            val topY = center.y - radius - 2.dp.toPx()
            val pointer = Path().apply {
                moveTo(center.x, topY + 12.dp.toPx())
                lineTo(center.x - 6.dp.toPx(), topY)
                lineTo(center.x + 6.dp.toPx(), topY)
                close()
            }
            drawPath(pointer, color = primaryColor)
        }
    }
}

private fun cardinal16(deg: Float): String {
    val dirs = listOf(
        "N", "NNE", "NE", "ENE",
        "E", "ESE", "SE", "SSE",
        "S", "SSW", "SW", "WSW",
        "W", "WNW", "NW", "NNW"
    )
    val idx = (((deg % 360f) + 360f) % 360f / 22.5f).roundToInt() % 16
    return dirs[idx]
}
