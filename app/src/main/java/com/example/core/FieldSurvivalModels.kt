package com.example.core

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import android.os.BatteryManager
import androidx.core.content.FileProvider
import com.example.data.db.FieldSitrepEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

data class IceMedicalProfile(
    val fullName: String = "",
    val bloodType: String = "Unknown",
    val allergies: String = "",
    val medicalConditions: String = "",
    val medications: String = "",
    val primaryContactName: String = "",
    val primaryContactPhone: String = "",
    val secondaryContactName: String = "",
    val secondaryContactPhone: String = "",
    val emergencyNotes: String = "",
    val organDonor: Boolean = false
) {
    fun isConfigured(): Boolean =
        fullName.isNotBlank() || primaryContactPhone.isNotBlank() || bloodType != "Unknown" ||
            allergies.isNotBlank() || medicalConditions.isNotBlank()

    fun toJson(): String = JSONObject()
        .put("fullName", fullName)
        .put("bloodType", bloodType)
        .put("allergies", allergies)
        .put("medicalConditions", medicalConditions)
        .put("medications", medications)
        .put("primaryContactName", primaryContactName)
        .put("primaryContactPhone", primaryContactPhone)
        .put("secondaryContactName", secondaryContactName)
        .put("secondaryContactPhone", secondaryContactPhone)
        .put("emergencyNotes", emergencyNotes)
        .put("organDonor", organDonor)
        .toString()

    fun toQrSummary(): String = buildString {
        appendLine("ICE EMERGENCY CARD")
        if (fullName.isNotBlank()) appendLine("Name: $fullName")
        appendLine("Blood: $bloodType${if (organDonor) " · Organ Donor" else ""}")
        if (allergies.isNotBlank()) appendLine("Allergies: $allergies")
        if (medicalConditions.isNotBlank()) appendLine("Conditions: $medicalConditions")
        if (medications.isNotBlank()) appendLine("Meds: $medications")
        if (primaryContactPhone.isNotBlank()) {
            appendLine("ICE 1: ${primaryContactName.ifBlank { "Contact" }} $primaryContactPhone")
        }
        if (secondaryContactPhone.isNotBlank()) {
            appendLine("ICE 2: ${secondaryContactName.ifBlank { "Backup" }} $secondaryContactPhone")
        }
        if (emergencyNotes.isNotBlank()) appendLine("Notes: $emergencyNotes")
    }.trim()

    companion object {
        fun fromJson(raw: String): IceMedicalProfile {
            if (raw.isBlank()) return IceMedicalProfile()
            return runCatching {
                val o = JSONObject(raw)
                IceMedicalProfile(
                    fullName = o.optString("fullName"),
                    bloodType = o.optString("bloodType", "Unknown").ifBlank { "Unknown" },
                    allergies = o.optString("allergies"),
                    medicalConditions = o.optString("medicalConditions"),
                    medications = o.optString("medications"),
                    primaryContactName = o.optString("primaryContactName"),
                    primaryContactPhone = o.optString("primaryContactPhone"),
                    secondaryContactName = o.optString("secondaryContactName"),
                    secondaryContactPhone = o.optString("secondaryContactPhone"),
                    emergencyNotes = o.optString("emergencyNotes"),
                    organDonor = o.optBoolean("organDonor", false)
                )
            }.getOrDefault(IceMedicalProfile())
        }
    }
}

object EmergencyCommsHelper {

    fun readBatteryPct(context: Context): Int? {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return null
        val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return pct.takeIf { it in 0..100 }
    }

    fun buildCheckInMessage(
        context: Context,
        isDistress: Boolean,
        gpsFix: GpsFix?,
        fallbackLatLon: Pair<Double, Double>?,
        profile: IceMedicalProfile,
        customNote: String = ""
    ): String {
        val lat = gpsFix?.latitude ?: fallbackLatLon?.first
        val lon = gpsFix?.longitude ?: fallbackLatLon?.second
        val battery = readBatteryPct(context)
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        return buildString {
            append(if (isDistress) "[SOS DISTRESS]" else "[FIELD CHECK-IN OK]")
            if (profile.fullName.isNotBlank()) append(" ${profile.fullName}")
            appendLine()
            appendLine("Time: $ts")
            if (lat != null && lon != null) {
                val dd = String.format(Locale.US, "%.5f, %.5f", lat, lon)
                val mgrs = FieldToolkitMath.toMgrs(lat, lon)
                appendLine("Pos: $dd")
                appendLine("MGRS: $mgrs")
                if (gpsFix?.hasAltitude == true) {
                    appendLine("Alt: ${gpsFix.altitudeM.roundToInt()} m (±${gpsFix.accuracyM.roundToInt()} m)")
                }
                appendLine("Map: https://maps.google.com/?q=$dd")
            } else {
                appendLine("Pos: GPS fix pending")
            }
            if (battery != null) appendLine("Battery: $battery%")
            if (isDistress && profile.bloodType != "Unknown") {
                appendLine("Blood: ${profile.bloodType}${if (profile.allergies.isNotBlank()) " | Allergies: ${profile.allergies}" else ""}")
            }
            if (customNote.isNotBlank()) appendLine("Note: ${customNote.trim()}")
        }.trim()
    }

    fun launchSmsComposer(context: Context, phoneNumber: String, body: String): Boolean {
        val cleanPhone = phoneNumber.trim()
        val uri = if (cleanPhone.isNotBlank()) Uri.parse("smsto:${Uri.encode(cleanPhone)}") else Uri.parse("smsto:")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun launchDialer(context: Context, number: String): Boolean {
        val clean = number.trim()
        if (clean.isBlank()) return false
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(clean)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}

enum class WhistlePattern { OFF, SOS_WHISTLE, CONTINUOUS_WHISTLE, RESCUE_SIREN }

/**
 * Pure Kotlin zero-permission acoustic emergency whistle/siren synthesizer using PCM AudioTrack.
 * Generates resonant ~3.15 kHz + 3.32 kHz dual-tone pea-whistle frequencies optimized for
 * phone speaker projection in outdoor & disaster environments.
 */
object SosAudioEngine {
    private var job: Job? = null
    private const val SAMPLE_RATE = 22050

    fun stop() {
        job?.cancel()
        job = null
    }

    fun start(scope: CoroutineScope, pattern: WhistlePattern) {
        stop()
        if (pattern == WhistlePattern.OFF) return
        job = scope.launch(Dispatchers.Default) {
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(SAMPLE_RATE / 4)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            try {
                track.play()
                when (pattern) {
                    WhistlePattern.CONTINUOUS_WHISTLE -> streamWhistleLoop(track, isActiveCheck = { isActive })
                    WhistlePattern.SOS_WHISTLE -> streamSosWhistle(track, isActiveCheck = { isActive })
                    WhistlePattern.RESCUE_SIREN -> streamSiren(track, isActiveCheck = { isActive })
                    WhistlePattern.OFF -> Unit
                }
            } finally {
                runCatching {
                    track.pause()
                    track.flush()
                    track.release()
                }
            }
        }
    }

    private suspend fun streamWhistleLoop(track: AudioTrack, isActiveCheck: () -> Boolean) {
        val pcm = renderPeaWhistle(durationMs = 400)
        while (isActiveCheck()) {
            track.write(pcm, 0, pcm.size)
            delay(10)
        }
    }

    private suspend fun streamSosWhistle(track: AudioTrack, isActiveCheck: () -> Boolean) {
        val unitMs = 200
        val dit = renderPeaWhistle(unitMs)
        val dah = renderPeaWhistle(unitMs * 3)
        val gap1 = ShortArray((SAMPLE_RATE * unitMs) / 1000)
        val gap3 = ShortArray((SAMPLE_RATE * unitMs * 3) / 1000)
        val gap7 = ShortArray((SAMPLE_RATE * unitMs * 7) / 1000)
        val segments = listOf(
            dit, gap1, dit, gap1, dit, gap3,
            dah, gap1, dah, gap1, dah, gap3,
            dit, gap1, dit, gap1, dit, gap7
        )
        while (isActiveCheck()) {
            for (seg in segments) {
                if (!isActiveCheck()) break
                track.write(seg, 0, seg.size)
            }
        }
    }

    private suspend fun streamSiren(track: AudioTrack, isActiveCheck: () -> Boolean) {
        val totalSamples = SAMPLE_RATE // 1-second up-down sweep
        val pcm = ShortArray(totalSamples)
        var phase = 0.0
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / totalSamples
            val tri = if (t < 0.5) t * 2.0 else (1.0 - t) * 2.0
            val freq = 950.0 + tri * 1450.0
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val s = sin(phase)
            pcm[i] = (s * 29000.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        while (isActiveCheck()) {
            track.write(pcm, 0, pcm.size)
            delay(5)
        }
    }

    private fun renderPeaWhistle(durationMs: Int): ShortArray {
        val count = ((SAMPLE_RATE * durationMs) / 1000).coerceAtLeast(1)
        val pcm = ShortArray(count)
        val fadeSamples = (SAMPLE_RATE * 12) / 1000
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            // Classic survival whistle trill around ~3.15 kHz & 3.32 kHz modulated by 28 Hz pea flutter
            val flutter = 0.85 + 0.15 * sin(2.0 * PI * 28.0 * t)
            val tone = (sin(2.0 * PI * 3150.0 * t) + 0.65 * sin(2.0 * PI * 3320.0 * t)) / 1.65
            val env = when {
                i < fadeSamples -> i.toDouble() / fadeSamples
                i > count - fadeSamples -> (count - i).toDouble().coerceAtLeast(0.0) / fadeSamples
                else -> 1.0
            }
            pcm[i] = (tone * flutter * env * 29500.0).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return pcm
    }
}

object SitrepExportBuilder {

    fun toCsv(sitreps: List<FieldSitrepEntity>): String = buildString {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        appendLine("id,timestamp_iso,category,severity,status,people_affected,latitude,longitude,mgrs,elevation_m,title,notes")
        for (s in sitreps) {
            append(s.id).append(',')
            append(csvEsc(fmt.format(Date(s.createdAtMs)))).append(',')
            append(csvEsc(s.category)).append(',')
            append(csvEsc(s.severity)).append(',')
            append(csvEsc(s.status)).append(',')
            append(s.peopleAffected).append(',')
            append(String.format(Locale.US, "%.6f", s.latitude)).append(',')
            append(String.format(Locale.US, "%.6f", s.longitude)).append(',')
            append(csvEsc(s.mgrs)).append(',')
            append(s.elevationM).append(',')
            append(csvEsc(s.title)).append(',')
            append(csvEsc(s.notes)).appendLine()
        }
    }

    fun toGeoJson(sitreps: List<FieldSitrepEntity>): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        val features = JSONArray()
        for (s in sitreps) {
            val props = JSONObject()
                .put("id", s.id)
                .put("title", s.title)
                .put("category", s.category)
                .put("severity", s.severity)
                .put("status", s.status)
                .put("peopleAffected", s.peopleAffected)
                .put("mgrs", s.mgrs)
                .put("elevationM", s.elevationM)
                .put("notes", s.notes)
                .put("timestamp", fmt.format(Date(s.createdAtMs)))
            val geom = JSONObject()
                .put("type", "Point")
                .put("coordinates", JSONArray().put(s.longitude).put(s.latitude))
            features.put(
                JSONObject()
                    .put("type", "Feature")
                    .put("geometry", geom)
                    .put("properties", props)
            )
        }
        return JSONObject()
            .put("type", "FeatureCollection")
            .put("features", features)
            .toString(2)
    }

    fun toMarkdown(sitreps: List<FieldSitrepEntity>): String = buildString {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        appendLine("# Campo Libre SITREP Log")
        appendLine("Generated: ${fmt.format(Date())} · Entries: ${sitreps.size}")
        appendLine()
        for (s in sitreps) {
            appendLine("## [${s.severity}] ${s.title} (${s.status})")
            appendLine("- **Category:** ${s.category} · **People affected:** ${s.peopleAffected}")
            appendLine("- **Location:** ${String.format(Locale.US, "%.5f, %.5f", s.latitude, s.longitude)} (`${s.mgrs}`) · **Alt:** ${s.elevationM} m")
            appendLine("- **Logged:** ${fmt.format(Date(s.createdAtMs))}")
            if (s.notes.isNotBlank()) appendLine("- **Notes:** ${s.notes}")
            appendLine()
        }
    }

    fun shareExportFile(
        context: Context,
        fileName: String,
        mimeType: String,
        content: String
    ): Result<Unit> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeText(content, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Export $fileName").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun csvEsc(raw: String): String {
        val clean = raw.replace("\r\n", " ").replace("\n", " ")
        return "\"${clean.replace("\"", "\"\"")}\""
    }
}
