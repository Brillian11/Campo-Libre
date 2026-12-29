package com.example.core

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat

data class GpsFix(
    val latitude: Double,
    val longitude: Double,
    val altitudeM: Double = 0.0,
    val hasAltitude: Boolean = false,
    val accuracyM: Float = 0f,
    val hasAccuracy: Boolean = false,
    val bearingDeg: Float = 0f,
    val hasBearing: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis(),
    val provider: String = ""
) {
    val pair: Pair<Double, Double> get() = latitude to longitude
}

data class GnssSatInfo(
    val svid: Int,
    val constellation: String,
    val azimuthDeg: Float,
    val elevationDeg: Float,
    val cn0DbHz: Float,
    val usedInFix: Boolean
)

data class GnssSnapshot(
    val satellites: List<GnssSatInfo> = emptyList(),
    val usedCount: Int = 0,
    val totalCount: Int = 0,
    val avgCn0: Float = 0f,
    val updatedAtMs: Long = 0L
)

/**
 * Lightweight zero-dependency LocationManager wrapper supporting offline hardware GPS,
 * GNSS satellite status diagnostics, and fallback network/passive providers.
 */
class LocationTracker(private val context: Context) {

    private val lm: LocationManager? =
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private var activeListener: LocationListener? = null
    private var activeGnssCallback: GnssStatus.Callback? = null

    fun hasPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun getLastKnownFix(): GpsFix? {
        if (!hasPermission()) return null
        val manager = lm ?: return null
        val best = listOfNotNull(
            runCatching { manager.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull(),
            runCatching { manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) }.getOrNull(),
            runCatching { manager.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER) }.getOrNull()
        ).maxByOrNull { it.time }
        return best?.toGpsFix()
    }

    @SuppressLint("MissingPermission")
    fun startUpdates(
        minTimeMs: Long = 2000L,
        minDistanceM: Float = 2f,
        onFix: (GpsFix) -> Unit
    ): Boolean {
        if (!hasPermission()) return false
        val manager = lm ?: return false
        stopUpdates()

        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                onFix(location.toGpsFix())
            }

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
        }
        activeListener = listener

        var subscribed = false
        for (provider in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
            runCatching {
                if (manager.isProviderEnabled(provider)) {
                    manager.requestLocationUpdates(
                        provider,
                        minTimeMs,
                        minDistanceM,
                        listener,
                        Looper.getMainLooper()
                    )
                    subscribed = true
                }
            }
        }
        // Fallback to passive provider if GPS/network toggles are restricted indoors/emulators
        if (!subscribed) {
            runCatching {
                manager.requestLocationUpdates(
                    LocationManager.PASSIVE_PROVIDER,
                    minTimeMs,
                    minDistanceM,
                    listener,
                    Looper.getMainLooper()
                )
                subscribed = true
            }
        }
        return subscribed
    }

    fun stopUpdates() {
        val listener = activeListener ?: return
        activeListener = null
        runCatching { lm?.removeUpdates(listener) }
    }

    @SuppressLint("MissingPermission")
    fun startGnssStatusUpdates(onUpdate: (GnssSnapshot) -> Unit): Boolean {
        if (!hasPermission() || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
        val manager = lm ?: return false
        stopGnssStatusUpdates()
        val cb = object : GnssStatus.Callback() {
            override fun onSatelliteStatusChanged(status: GnssStatus) {
                val count = status.satelliteCount
                val list = ArrayList<GnssSatInfo>(count)
                var used = 0
                var cn0Sum = 0f
                var cn0Count = 0
                for (i in 0 until count) {
                    val usedFix = status.usedInFix(i)
                    if (usedFix) used++
                    val cn0 = status.getCn0DbHz(i)
                    if (cn0 > 0f) {
                        cn0Sum += cn0
                        cn0Count++
                    }
                    list.add(
                        GnssSatInfo(
                            svid = status.getSvid(i),
                            constellation = constellationLabel(status.getConstellationType(i)),
                            azimuthDeg = status.getAzimuthDegrees(i),
                            elevationDeg = status.getElevationDegrees(i),
                            cn0DbHz = cn0,
                            usedInFix = usedFix
                        )
                    )
                }
                onUpdate(
                    GnssSnapshot(
                        satellites = list.sortedByDescending { it.cn0DbHz },
                        usedCount = used,
                        totalCount = count,
                        avgCn0 = if (cn0Count > 0) cn0Sum / cn0Count else 0f,
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
            }
        }
        activeGnssCallback = cb
        return runCatching {
            manager.registerGnssStatusCallback(cb, Handler(Looper.getMainLooper()))
        }.getOrDefault(false)
    }

    fun stopGnssStatusUpdates() {
        val cb = activeGnssCallback ?: return
        activeGnssCallback = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching { lm?.unregisterGnssStatusCallback(cb) }
        }
    }

    private fun constellationLabel(type: Int): String = when (type) {
        GnssStatus.CONSTELLATION_GPS -> "GPS"
        GnssStatus.CONSTELLATION_SBAS -> "SBAS"
        GnssStatus.CONSTELLATION_GLONASS -> "GLONASS"
        GnssStatus.CONSTELLATION_QZSS -> "QZSS"
        GnssStatus.CONSTELLATION_BEIDOU -> "BEIDOU"
        GnssStatus.CONSTELLATION_GALILEO -> "GALILEO"
        7 -> "IRNSS"
        else -> "GNSS"
    }

    private fun Location.toGpsFix() = GpsFix(
        latitude = latitude,
        longitude = longitude,
        altitudeM = if (hasAltitude()) altitude else 0.0,
        hasAltitude = hasAltitude(),
        accuracyM = if (hasAccuracy()) accuracy else 0f,
        hasAccuracy = hasAccuracy(),
        bearingDeg = if (hasBearing()) bearing else 0f,
        hasBearing = hasBearing(),
        timestampMs = if (time > 0L) time else System.currentTimeMillis(),
        provider = provider.orEmpty()
    )
}
