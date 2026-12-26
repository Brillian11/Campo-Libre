package com.example.core

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

data class SolarLunarReport(
    val dateLabel: String,
    val timezoneLabel: String,
    val sunAltitudeDeg: Double,
    val sunAzimuthDeg: Double,
    val isDaylight: Boolean,
    val sunriseLocal: String,
    val solarNoonLocal: String,
    val sunsetLocal: String,
    val civilDawnLocal: String,
    val civilDuskLocal: String,
    val nauticalDawnLocal: String,
    val nauticalDuskLocal: String,
    val goldenHourMorningEnd: String,
    val goldenHourEveningStart: String,
    val dayLengthLabel: String,
    val moonPhaseName: String,
    val moonIlluminationPct: Int,
    val moonAgeDays: Double,
    val moonWaxing: Boolean
)

/**
 * Pure-Kotlin 100% offline NOAA solar ephemeris and synodic lunar phase calculator.
 * Accurate to within ~1-2 minutes between latitudes 65°S and 65°N with graceful polar clamping.
 */
object SolarLunarMath {

    fun compute(
        lat: Double,
        lon: Double,
        epochMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): SolarLunarReport {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMs }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val tzHours = timeZone.getOffset(epochMs) / 3_600_000.0
        val currentMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60.0 +
            cal.get(Calendar.MINUTE) + cal.get(Calendar.SECOND) / 60.0

        val jdNoon = julianDay(year, month, day) - tzHours / 24.0 + 0.5
        val tNoon = (jdNoon - 2451545.0) / 36525.0
        val eqTimeNoon = equationOfTimeMinutes(tNoon)
        val declNoonRad = sunDeclinationRad(tNoon)

        val solarNoonMin = 720.0 - 4.0 * lon - eqTimeNoon + tzHours * 60.0

        fun eventMinutes(zenithDeg: Double, isRise: Boolean): Double? {
            val ha = hourAngleDeg(lat, declNoonRad, zenithDeg) ?: return null
            val deltaMin = ha * 4.0
            val base = if (isRise) solarNoonMin - deltaMin else solarNoonMin + deltaMin
            return base
        }

        val sunriseMin = eventMinutes(90.833, true)
        val sunsetMin = eventMinutes(90.833, false)
        val civilDawnMin = eventMinutes(96.0, true)
        val civilDuskMin = eventMinutes(96.0, false)
        val nauticalDawnMin = eventMinutes(102.0, true)
        val nauticalDuskMin = eventMinutes(102.0, false)
        // Sun at +6° above horizon marks approximate end/start of photography Golden Hour
        val goldenEndMin = eventMinutes(84.0, true)
        val goldenStartMin = eventMinutes(84.0, false)

        val dayLenMin = if (sunriseMin != null && sunsetMin != null) {
            (sunsetMin - sunriseMin).coerceIn(0.0, 1440.0)
        } else if (sunPosition(lat, lon, currentMinutes, tzHours, jdNoon - 0.5).first > -0.833) {
            1440.0
        } else {
            0.0
        }

        val (altDeg, azDeg) = sunPosition(lat, lon, currentMinutes, tzHours, jdNoon - 0.5)
        val moon = computeMoonPhase(epochMs)

        val dateLabel = String.format(java.util.Locale.US, "%04d-%02d-%02d", year, month, day)
        val utcSign = if (tzHours >= 0) "+" else ""
        val tzLabel = "UTC$utcSign${if (tzHours % 1.0 == 0.0) tzHours.toInt().toString() else String.format(java.util.Locale.US, "%.1f", tzHours)}"

        return SolarLunarReport(
            dateLabel = dateLabel,
            timezoneLabel = tzLabel,
            sunAltitudeDeg = altDeg,
            sunAzimuthDeg = azDeg,
            isDaylight = altDeg >= -0.833,
            sunriseLocal = formatMin(sunriseMin, lat, declNoonRad),
            solarNoonLocal = formatMin(solarNoonMin, lat, declNoonRad),
            sunsetLocal = formatMin(sunsetMin, lat, declNoonRad),
            civilDawnLocal = formatMin(civilDawnMin, lat, declNoonRad),
            civilDuskLocal = formatMin(civilDuskMin, lat, declNoonRad),
            nauticalDawnLocal = formatMin(nauticalDawnMin, lat, declNoonRad),
            nauticalDuskLocal = formatMin(nauticalDuskMin, lat, declNoonRad),
            goldenHourMorningEnd = formatMin(goldenEndMin, lat, declNoonRad),
            goldenHourEveningStart = formatMin(goldenStartMin, lat, declNoonRad),
            dayLengthLabel = "${(dayLenMin / 60).toInt()}h ${(dayLenMin % 60).roundToInt().toString().padStart(2, '0')}m",
            moonPhaseName = moon.first,
            moonIlluminationPct = moon.second,
            moonAgeDays = moon.third,
            moonWaxing = moon.third < 14.765
        )
    }

    /** Returns Pair(altitudeDeg, azimuthDeg) for the given local clock minutes. */
    fun sunPosition(
        lat: Double,
        lon: Double,
        localMinutes: Double,
        tzHours: Double,
        jdMidnightUtc: Double
    ): Pair<Double, Double> {
        val jd = jdMidnightUtc + (localMinutes / 60.0 - tzHours) / 24.0
        val t = (jd - 2451545.0) / 36525.0
        val eqTime = equationOfTimeMinutes(t)
        val decl = sunDeclinationRad(t)
        val trueSolarTimeMin = ((localMinutes + eqTime + 4.0 * lon - 60.0 * tzHours) % 1440.0 + 1440.0) % 1440.0
        val haDeg = (trueSolarTimeMin / 4.0) - 180.0
        val haRad = haDeg * PI / 180.0
        val latRad = lat.coerceIn(-89.9, 89.9) * PI / 180.0

        val cosZenith = (sin(latRad) * sin(decl) + cos(latRad) * cos(decl) * cos(haRad)).coerceIn(-1.0, 1.0)
        val zenith = acos(cosZenith)
        val altDeg = 90.0 - (zenith * 180.0 / PI)

        val azDenom = (cos(latRad) * sin(zenith)).let { if (kotlin.math.abs(it) < 1e-6) 1e-6 else it }
        val azCos = ((sin(latRad) * cosZenith - sin(decl)) / azDenom).coerceIn(-1.0, 1.0)
        val azBaseDeg = acos(azCos) * 180.0 / PI
        val azDeg = if (haDeg > 0.0) (azBaseDeg + 180.0) % 360.0 else (540.0 - azBaseDeg) % 360.0
        return altDeg to azDeg
    }

    private fun computeMoonPhase(epochMs: Long): Triple<String, Int, Double> {
        // Known new moon reference: 2000-01-06 18:14 UTC (epoch 947182440000L)
        val synodicPeriodDays = 29.53058867
        val daysSince = (epochMs - 947182440000L) / 86_400_000.0
        val age = ((daysSince % synodicPeriodDays) + synodicPeriodDays) % synodicPeriodDays
        val phaseAngle = 2.0 * PI * (age / synodicPeriodDays)
        val illumPct = (((1.0 - cos(phaseAngle)) * 0.5) * 100.0).roundToInt().coerceIn(0, 100)
        val name = when {
            age < 1.2 || age > 28.3 -> "New Moon"
            age < 6.4 -> "Waxing Crescent"
            age < 8.4 -> "First Quarter"
            age < 13.8 -> "Waxing Gibbous"
            age < 15.8 -> "Full Moon"
            age < 21.1 -> "Waning Gibbous"
            age < 23.1 -> "Last Quarter"
            else -> "Waning Crescent"
        }
        return Triple(name, illumPct, age)
    }

    private fun julianDay(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = y / 100
        val b = 2 - a + (a / 4)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun equationOfTimeMinutes(t: Double): Double {
        val mDeg = 357.52911 + t * (35999.05029 - 0.0001537 * t)
        val l0Deg = (280.46646 + t * (36000.76983 + 0.0003032 * t)) % 360.0
        val e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
        val epsDeg = 23.439291 - t * 0.0130042
        val y = tan((epsDeg * 0.5) * PI / 180.0).let { it * it }
        val l0 = l0Deg * PI / 180.0
        val m = mDeg * PI / 180.0
        val eTimeRad = y * sin(2.0 * l0) -
            2.0 * e * sin(m) +
            4.0 * e * y * sin(m) * cos(2.0 * l0) -
            0.5 * y * y * sin(4.0 * l0) -
            1.25 * e * e * sin(2.0 * m)
        return 4.0 * (eTimeRad * 180.0 / PI)
    }

    private fun sunDeclinationRad(t: Double): Double {
        val mDeg = 357.52911 + t * (35999.05029 - 0.0001537 * t)
        val mRad = mDeg * PI / 180.0
        val l0Deg = 280.46646 + t * (36000.76983 + 0.0003032 * t)
        val cDeg = sin(mRad) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
            sin(2.0 * mRad) * (0.019993 - 0.000101 * t) +
            sin(3.0 * mRad) * 0.000289
        val omegaDeg = 125.04 - 1934.136 * t
        val lambdaDeg = l0Deg + cDeg - 0.00569 - 0.00478 * sin(omegaDeg * PI / 180.0)
        val epsDeg = 23.439291 - t * 0.0130042 + 0.00256 * cos(omegaDeg * PI / 180.0)
        return asin(sin(epsDeg * PI / 180.0) * sin(lambdaDeg * PI / 180.0))
    }

    private fun hourAngleDeg(lat: Double, declRad: Double, zenithDeg: Double): Double? {
        val latRad = lat.coerceIn(-89.9, 89.9) * PI / 180.0
        val zenRad = zenithDeg * PI / 180.0
        val cosHa = (cos(zenRad) / (cos(latRad) * cos(declRad))) - tan(latRad) * tan(declRad)
        if (cosHa !in -1.0..1.0) return null
        return acos(cosHa) * 180.0 / PI
    }

    private fun formatMin(rawMin: Double?, lat: Double, declRad: Double): String {
        if (rawMin == null) {
            return if (lat * declRad >= 0) "Midnight Sun" else "Polar Night"
        }
        val wrapped = ((rawMin.roundToInt() % 1440) + 1440) % 1440
        val h = wrapped / 60
        val m = wrapped % 60
        return String.format(java.util.Locale.US, "%02d:%02d", h, m)
    }
}
