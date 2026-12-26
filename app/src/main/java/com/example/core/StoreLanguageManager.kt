package com.example.core

import android.content.Context
import android.location.Geocoder
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * Represents a Store content language used across Kiwix OpenZIM (ISO 639-3),
 * Wikipedia (ISO 639-1), and Open-Access Research queries.
 */
data class StoreLanguage(
    val code2: String,
    val code3: String,
    val englishName: String,
    val nativeName: String,
    val countryCodes: Set<String> = emptySet(),
    val wikiDefaultTopic: String = "Science"
) {
    val isAll: Boolean get() = code2.isBlank() && code3.isBlank()
    val shortCodeLabel: String get() = if (isAll) "ALL" else code2.uppercase(Locale.US)
}

data class DetectedStoreRegion(
    val countryCode: String,
    val countryName: String,
    val language: StoreLanguage,
    val fromGps: Boolean
)

object StoreLanguageManager {

    val ALL = StoreLanguage(
        code2 = "",
        code3 = "",
        englishName = "All languages",
        nativeName = "All",
        wikiDefaultTopic = "Science"
    )

    val SUPPORTED_LANGUAGES: List<StoreLanguage> = listOf(
        ALL,
        StoreLanguage("en", "eng", "English", "English", setOf("US", "GB", "CA", "AU", "NZ", "IE", "SG", "PH", "ZA"), "First aid"),
        StoreLanguage("id", "ind", "Indonesian", "Bahasa Indonesia", setOf("ID"), "Pertolongan pertama"),
        StoreLanguage("fr", "fra", "French", "Français", setOf("FR", "BE", "CH", "MC", "SN", "CI", "CM", "MA", "TN", "DZ", "LU"), "Premiers secours"),
        StoreLanguage("zh", "zho", "Chinese", "中文", setOf("CN", "TW", "HK", "MO"), "急救"),
        StoreLanguage("es", "spa", "Spanish", "Español", setOf("ES", "MX", "AR", "CO", "CL", "PE", "VE", "EC", "UY", "PY", "BO", "CR", "PA", "GT", "HN", "NI", "SV", "DO", "CU"), "Primeros auxilios"),
        StoreLanguage("de", "deu", "German", "Deutsch", setOf("DE", "AT", "LI"), "Erste Hilfe"),
        StoreLanguage("ja", "jpn", "Japanese", "日本語", setOf("JP"), "応急処置"),
        StoreLanguage("ko", "kor", "Korean", "한국어", setOf("KR"), "응급처치"),
        StoreLanguage("pt", "por", "Portuguese", "Português", setOf("BR", "PT", "AO", "MZ"), "Primeiros socorros"),
        StoreLanguage("ar", "ara", "Arabic", "العربية", setOf("SA", "EG", "AE", "QA", "KW", "OM", "BH", "JO", "LB", "IQ", "SY", "YE", "LY", "SD"), "إسعافات أولية"),
        StoreLanguage("hi", "hin", "Hindi", "हिन्दी", setOf("IN"), "प्राथमिक उपचार"),
        StoreLanguage("ru", "rus", "Russian", "Русский", setOf("RU", "BY", "KZ", "KG"), "Первая помощь"),
        StoreLanguage("it", "ita", "Italian", "Italiano", setOf("IT", "SM", "VA"), "Primo soccorso"),
        StoreLanguage("nl", "nld", "Dutch", "Nederlands", setOf("NL", "SR"), "Eerste hulp"),
        StoreLanguage("vi", "vie", "Vietnamese", "Tiếng Việt", setOf("VN"), "Sơ cứu"),
        StoreLanguage("th", "tha", "Thai", "ไทย", setOf("TH"), "ปฐมพยาบาล"),
        StoreLanguage("tr", "tur", "Turkish", "Türkçe", setOf("TR"), "İlk yardım"),
        StoreLanguage("pl", "pol", "Polish", "Polski", setOf("PL"), "Pierwsza pomoc"),
        StoreLanguage("ms", "msa", "Malay", "Bahasa Melayu", setOf("MY", "BN"), "Pertolongan cemas")
    )

    val ENGLISH: StoreLanguage = SUPPORTED_LANGUAGES.first { it.code2 == "en" }

    fun findByCode2(code2: String?): StoreLanguage? {
        if (code2.isNullOrBlank()) return null
        val norm = code2.lowercase(Locale.US).take(2)
        return SUPPORTED_LANGUAGES.firstOrNull { it.code2 == norm }
    }

    fun findByCode3(code3: String?): StoreLanguage? {
        if (code3.isNullOrBlank()) return null
        val norm = code3.lowercase(Locale.US)
        return SUPPORTED_LANGUAGES.firstOrNull { it.code3 == norm }
    }

    fun findByCountryCode(countryCode: String?): StoreLanguage? {
        if (countryCode.isNullOrBlank()) return null
        val upper = countryCode.uppercase(Locale.US)
        return SUPPORTED_LANGUAGES.firstOrNull { !it.isAll && upper in it.countryCodes }
    }

    /**
     * Resolves a recommended content language from GPS coordinates via Android Geocoder,
     * falling back to coarse lat/lon bounding regions (offline-safe) and then device Locale.
     */
    suspend fun detectRegionFromLocation(
        context: Context,
        gpsLatLon: Pair<Double, Double>?
    ): DetectedStoreRegion = withContext(Dispatchers.IO) {
        if (gpsLatLon != null) {
            val (lat, lon) = gpsLatLon
            val geocoded = reverseGeocodeCountry(context, lat, lon)
            if (geocoded != null) {
                val (code, name) = geocoded
                val mapped = findByCountryCode(code) ?: ENGLISH
                return@withContext DetectedStoreRegion(
                    countryCode = code,
                    countryName = name.ifBlank { code },
                    language = mapped,
                    fromGps = true
                )
            }
            val offlineCountry = guessCountryFromCoords(lat, lon)
            if (offlineCountry != null) {
                val (code, name) = offlineCountry
                val mapped = findByCountryCode(code) ?: ENGLISH
                return@withContext DetectedStoreRegion(
                    countryCode = code,
                    countryName = name,
                    language = mapped,
                    fromGps = true
                )
            }
        }

        val locale = Locale.getDefault()
        val langFromLocale = findByCode2(locale.language)
        val langFromCountry = findByCountryCode(locale.country)
        val resolvedLang = langFromCountry ?: langFromLocale ?: ENGLISH
        val countryName = locale.displayCountry.ifBlank { resolvedLang.englishName }
        DetectedStoreRegion(
            countryCode = locale.country.uppercase(Locale.US),
            countryName = countryName,
            language = resolvedLang,
            fromGps = false
        )
    }

    private suspend fun reverseGeocodeCountry(
        context: Context,
        lat: Double,
        lon: Double
    ): Pair<String, String>? = runCatching {
        if (!Geocoder.isPresent()) return@runCatching null
        val geocoder = Geocoder(context, Locale.ENGLISH)
        val address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCoroutine { cont ->
                geocoder.getFromLocation(lat, lon, 1) { list ->
                    cont.resume(list.firstOrNull())
                }
            }
        } else {
            @Suppress("DEPRECATION")
            geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
        }
        val code = address?.countryCode?.uppercase(Locale.US).orEmpty()
        if (code.isBlank()) null else code to (address?.countryName.orEmpty().ifBlank { code })
    }.getOrNull()

    /**
     * Coarse offline-only fallback so region recommendations still respond when GPS
     * is active without cellular/Wi-Fi for Geocoder.
     */
    private fun guessCountryFromCoords(lat: Double, lon: Double): Pair<String, String>? = when {
        lat in -11.0..6.2 && lon in 95.0..141.0 -> "ID" to "Indonesia"
        lat in 42.3..51.1 && lon in -4.8..8.3 -> "FR" to "France"
        lat in 18.0..53.6 && lon in 73.5..135.0 -> "CN" to "China"
        lat in 21.8..25.4 && lon in 119.5..122.2 -> "TW" to "Taiwan"
        lat in 30.0..45.8 && lon in 129.0..146.0 -> "JP" to "Japan"
        lat in 34.0..38.7 && lon in 125.0..130.0 -> "KR" to "South Korea"
        lat in 36.0..43.8 && lon in -9.4..3.4 -> "ES" to "Spain"
        lat in 47.2..55.1 && lon in 5.8..15.1 -> "DE" to "Germany"
        lat in 36.6..47.1 && lon in 6.6..18.6 -> "IT" to "Italy"
        lat in 8.0..35.5 && lon in 68.0..97.4 -> "IN" to "India"
        lat in 8.5..23.4 && lon in 102.0..109.5 -> "VN" to "Vietnam"
        lat in 5.6..20.5 && lon in 97.3..105.7 -> "TH" to "Thailand"
        lat in -33.8..5.3 && lon in -74.0..-34.7 -> "BR" to "Brazil"
        lat in 35.8..42.1 && lon in 26.0..44.8 -> "TR" to "Turkey"
        lat in 49.0..54.9 && lon in 14.1..24.2 -> "PL" to "Poland"
        lat in 50.7..53.6 && lon in 3.3..7.3 -> "NL" to "Netherlands"
        lat in 1.0..7.5 && lon in 99.6..119.3 -> "MY" to "Malaysia"
        lat in 24.5..49.4 && lon in -125.0..-66.9 -> "US" to "United States"
        lat in 49.9..58.7 && lon in -8.6..1.8 -> "GB" to "United Kingdom"
        else -> null
    }
}
