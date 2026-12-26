package com.example.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

data class CountryEmergencyEntry(
    val iso2: String,
    val country: String,
    val region: String,
    val police: String,
    val ambulance: String,
    val fire: String,
    val dialingCode: String,
    val plugTypes: String,
    val voltage: String,
    val driveSide: String,
    val specialNotes: String = ""
)

object CountryEmergencyCatalog {
    val ALL: List<CountryEmergencyEntry> = listOf(
        CountryEmergencyEntry("ID", "Indonesia", "SE Asia", "110", "118 / 119", "113", "+62", "C, F", "230V · 50Hz", "Left", "BASARNAS Rescue: 115 · Disaster BNPB: 117"),
        CountryEmergencyEntry("SG", "Singapore", "SE Asia", "999", "995", "995", "+65", "G", "230V · 50Hz", "Left", "Non-emergency ambulance: 1777"),
        CountryEmergencyEntry("MY", "Malaysia", "SE Asia", "999", "999", "994", "+60", "G", "240V · 50Hz", "Left", "Universal mobile emergency: 112"),
        CountryEmergencyEntry("TH", "Thailand", "SE Asia", "191", "1669", "199", "+66", "A, B, C, O", "230V · 50Hz", "Left", "Tourist Police (English): 1155"),
        CountryEmergencyEntry("PH", "Philippines", "SE Asia", "911", "911", "911", "+63", "A, B, C", "220V · 60Hz", "Right", "Red Cross: 143 · Coast Guard: (02) 8527-8481"),
        CountryEmergencyEntry("VN", "Vietnam", "SE Asia", "113", "115", "114", "+84", "A, C, F", "220V · 50Hz", "Right", "English limited outside major hubs; carry offline phrase card"),
        CountryEmergencyEntry("KH", "Cambodia", "SE Asia", "117", "119", "118", "+855", "A, C, G", "230V · 50Hz", "Right", "Tourist Police: +855 12 942 484"),
        CountryEmergencyEntry("MM", "Myanmar", "SE Asia", "199", "192", "191", "+95", "A, C, D, G, I", "230V · 50Hz", "Right", "Carry local emergency clinic contacts offline"),
        CountryEmergencyEntry("LA", "Laos", "SE Asia", "191", "195", "190", "+856", "A, B, C, E, F", "230V · 50Hz", "Right", "Tourist Police: 1192"),
        CountryEmergencyEntry("BN", "Brunei", "SE Asia", "993", "991", "995", "+673", "G", "240V · 50Hz", "Left", "Search & Rescue: 998"),
        CountryEmergencyEntry("TL", "Timor-Leste", "SE Asia", "112", "110", "115", "+670", "C, E, F, I", "220V · 50Hz", "Left", "Dili National Hospital: +670 331 1044"),
        CountryEmergencyEntry("US", "United States", "North America", "911", "911", "911", "+1", "A, B", "120V · 60Hz", "Right", "Coast Guard / Mountain SAR dispatched via 911 · Poison: 1-800-222-1222"),
        CountryEmergencyEntry("CA", "Canada", "North America", "911", "911", "911", "+1", "A, B", "120V · 60Hz", "Right", "Remote satellite SOS coordinates directly to SAR"),
        CountryEmergencyEntry("MX", "Mexico", "North America", "911", "911", "911", "+52", "A, B", "127V · 60Hz", "Right", "Red Cross: 065 · Green Angels Highway Aid: 078"),
        CountryEmergencyEntry("CR", "Costa Rica", "North America", "911", "911", "911", "+506", "A, B", "120V · 60Hz", "Right", "OIJ Judicial Police: 800-8000-645"),
        CountryEmergencyEntry("PA", "Panama", "North America", "104", "911", "103", "+507", "A, B", "110V · 60Hz", "Right", "Civil Protection SINAPROC: *335"),
        CountryEmergencyEntry("BR", "Brazil", "South America", "190", "192", "193", "+55", "N", "127/220V · 60Hz", "Right", "Universal backup: 112 / 911 · Civil Defense: 199"),
        CountryEmergencyEntry("AR", "Argentina", "South America", "101 / 911", "107", "100", "+54", "C, I", "220V · 50Hz", "Right", "Civil Defense: 103"),
        CountryEmergencyEntry("CL", "Chile", "South America", "133", "131", "132", "+56", "C, L", "220V · 50Hz", "Right", "Mountain Rescue (Socorro Andino): 136 · Maritime: 137"),
        CountryEmergencyEntry("PE", "Peru", "South America", "105", "106", "116", "+51", "A, B, C", "220V · 60Hz", "Right", "High-altitude rescue: Cusco Tourism Police +51 84 235 123"),
        CountryEmergencyEntry("CO", "Colombia", "South America", "123", "123", "123", "+57", "A, B", "110V · 60Hz", "Right", "Disaster Risk UNGRD: 111"),
        CountryEmergencyEntry("EC", "Ecuador", "South America", "911", "911", "911", "+593", "A, B", "120V · 60Hz", "Right", "Unified ECU-911 across mainland & Galapagos"),
        CountryEmergencyEntry("GB", "United Kingdom", "Europe", "999 / 112", "999 / 112", "999 / 112", "+44", "G", "230V · 50Hz", "Left", "Mountain & Cave Rescue: dial 999, ask for Police then Mountain Rescue"),
        CountryEmergencyEntry("IE", "Ireland", "Europe", "999 / 112", "999 / 112", "999 / 112", "+353", "G", "230V · 50Hz", "Left", "Coast Guard / Mountain Rescue via 112"),
        CountryEmergencyEntry("FR", "France", "Europe", "17 / 112", "15", "18", "+33", "C, E", "230V · 50Hz", "Right", "SMS emergency (deaf/low-signal): 114 · Maritime: 196"),
        CountryEmergencyEntry("DE", "Germany", "Europe", "110", "112", "112", "+49", "C, F", "230V · 50Hz", "Right", "Mountain rescue Alpine SAR via 112"),
        CountryEmergencyEntry("CH", "Switzerland", "Europe", "117", "144", "118", "+41", "C, J", "230V · 50Hz", "Right", "REGA Air/Alpine Rescue: 1414 · European 112 works"),
        CountryEmergencyEntry("AT", "Austria", "Europe", "133", "144", "122", "+43", "C, F", "230V · 50Hz", "Right", "Alpine Mountain Rescue: 140"),
        CountryEmergencyEntry("IT", "Italy", "Europe", "112", "118 / 112", "115 / 112", "+39", "C, F, L", "230V · 50Hz", "Right", "Alpine Rescue CNSAS: 112 / 118 · Sea Guard: 1530"),
        CountryEmergencyEntry("ES", "Spain", "Europe", "112", "112", "112", "+34", "C, F", "230V · 50Hz", "Right", "National Police: 091 · Guardia Civil (rural/mountain): 062"),
        CountryEmergencyEntry("PT", "Portugal", "Europe", "112", "112", "112", "+351", "C, F", "230V · 50Hz", "Right", "Forest Fire Alert Line: 117"),
        CountryEmergencyEntry("NL", "Netherlands", "Europe", "112", "112", "112", "+31", "C, F", "230V · 50Hz", "Right", "Non-urgent police: 0900-8844"),
        CountryEmergencyEntry("BE", "Belgium", "Europe", "101 / 112", "112", "112", "+32", "C, E", "230V · 50Hz", "Right", "Unified EU 112"),
        CountryEmergencyEntry("NO", "Norway", "Europe", "112", "113", "110", "+47", "C, F", "230V · 50Hz", "Right", "Arctic / Sea Rescue JRCC: 120"),
        CountryEmergencyEntry("SE", "Sweden", "Europe", "112", "112", "112", "+46", "C, F", "230V · 50Hz", "Right", "SOS Alarm SMS if pre-registered / 112 app"),
        CountryEmergencyEntry("FI", "Finland", "Europe", "112", "112", "112", "+358", "C, F", "230V · 50Hz", "Right", "Maritime Rescue: 0294 1000"),
        CountryEmergencyEntry("IS", "Iceland", "Europe", "112", "112", "112", "+354", "C, F", "230V · 50Hz", "Right", "Register travel plan at safetravel.is before highlands"),
        CountryEmergencyEntry("PL", "Poland", "Europe", "997 / 112", "999 / 112", "998 / 112", "+48", "C, E", "230V · 50Hz", "Right", "Mountain Rescue GOPR/TOPR: 985 / 601-100-300"),
        CountryEmergencyEntry("GR", "Greece", "Europe", "100 / 112", "166 / 112", "199 / 112", "+30", "C, F", "230V · 50Hz", "Right", "Coast Guard: 108 · Tourist Police: 1571"),
        CountryEmergencyEntry("TR", "Turkey", "Europe / Middle East", "112", "112", "112", "+90", "C, F", "230V · 50Hz", "Right", "AFAD Disaster Response & Gendarmerie unified on 112"),
        CountryEmergencyEntry("UA", "Ukraine", "Europe", "102 / 112", "103 / 112", "101 / 112", "+380", "C, F", "230V · 50Hz", "Right", "Gas Emergency: 104 · State Emergency DSNS: 101"),
        CountryEmergencyEntry("JP", "Japan", "East Asia", "110", "119", "119", "+81", "A, B", "100V · 50/60Hz", "Left", "Coast Guard: 118 · Disaster Voice Board: 171 · English Helpline: 0570-000-911"),
        CountryEmergencyEntry("KR", "South Korea", "East Asia", "112", "119", "119", "+82", "C, F", "220V · 60Hz", "Right", "Interpretation via 1330 · Coast Guard: 119"),
        CountryEmergencyEntry("TW", "Taiwan", "East Asia", "110", "119", "119", "+886", "A, B", "110V · 60Hz", "Right", "Mountain Rescue & Typhoon SAR unified under 119 / 112"),
        CountryEmergencyEntry("CN", "China", "East Asia", "110", "120", "119", "+86", "A, C, I", "220V · 50Hz", "Right", "Traffic Accident: 122 · Maritime SOS: 12395"),
        CountryEmergencyEntry("HK", "Hong Kong", "East Asia", "999", "999", "999", "+852", "G", "220V · 50Hz", "Left", "112 works on mobile networks"),
        CountryEmergencyEntry("IN", "India", "South Asia", "112 / 100", "112 / 108", "112 / 101", "+91", "C, D, M", "230V · 50Hz", "Left", "Disaster NDMA Helpline: 1078 · Women Helpline: 1091"),
        CountryEmergencyEntry("NP", "Nepal", "South Asia", "100", "102", "101", "+977", "C, D, M", "230V · 50Hz", "Left", "Tourist Police: 1144 · Carry trekking heli evacuation insurance info"),
        CountryEmergencyEntry("PK", "Pakistan", "South Asia", "15", "1122 / 115", "16", "+92", "C, D", "230V · 50Hz", "Left", "Rescue 1122 operates in major provinces"),
        CountryEmergencyEntry("BD", "Bangladesh", "South Asia", "999", "999", "999", "+880", "C, D, G, K", "220V · 50Hz", "Left", "Cyclone Early Warning: 1090"),
        CountryEmergencyEntry("LK", "Sri Lanka", "South Asia", "119", "1990", "110", "+94", "D, G", "230V · 50Hz", "Left", "Disaster Management Center: 117"),
        CountryEmergencyEntry("AU", "Australia", "Oceania", "000", "000", "000", "+61", "I", "230V · 50Hz", "Left", "SES Flood/Storm: 132 500 · 112 works from mobile"),
        CountryEmergencyEntry("NZ", "New Zealand", "Oceania", "111", "111", "111", "+64", "I", "230V · 50Hz", "Left", "Mountain Safety / LandSAR dispatched via 111"),
        CountryEmergencyEntry("PG", "Papua New Guinea", "Oceania", "112", "111", "110", "+675", "I", "240V · 50Hz", "Left", "St John Ambulance: 111 · Satellite comms strongly advised in highlands"),
        CountryEmergencyEntry("AE", "United Arab Emirates", "Middle East", "999", "998", "997", "+971", "G", "230V · 50Hz", "Right", "Coast Guard: 996"),
        CountryEmergencyEntry("SA", "Saudi Arabia", "Middle East", "911 / 999", "911 / 997", "911 / 998", "+966", "G", "230V · 60Hz", "Right", "Unified 911 active in Riyadh, Makkah & Eastern Province"),
        CountryEmergencyEntry("IL", "Israel", "Middle East", "100", "101", "102", "+972", "C, H", "230V · 50Hz", "Right", "Home Front Command: 104"),
        CountryEmergencyEntry("JO", "Jordan", "Middle East", "911", "911", "911", "+962", "C, D, F, G, J", "230V · 50Hz", "Right", "Desert/Wadi Rum rescue coordinated via 911"),
        CountryEmergencyEntry("EG", "Egypt", "Africa", "122", "123", "180", "+20", "C, F", "220V · 50Hz", "Right", "Tourist Police: 126"),
        CountryEmergencyEntry("MA", "Morocco", "Africa", "19 / 112", "15", "15", "+212", "C, E", "220V · 50Hz", "Right", "Royal Gendarmerie (rural/mountains): 177"),
        CountryEmergencyEntry("ZA", "South Africa", "Africa", "10111", "10177", "10177", "+27", "C, M, N", "230V · 50Hz", "Left", "Mobile Emergency: 112 · NSRI Sea Rescue: 087 094 9774"),
        CountryEmergencyEntry("KE", "Kenya", "Africa", "999 / 112", "999 / 112", "999 / 112", "+254", "G", "240V · 50Hz", "Left", "Kenya Red Cross Ambulance: 1199"),
        CountryEmergencyEntry("TZ", "Tanzania", "Africa", "112", "114 / 112", "114", "+255", "D, G", "230V · 50Hz", "Left", "Kilimanjaro / Park SAR through Park HQ & AMREF Flying Doctors"),
        CountryEmergencyEntry("NG", "Nigeria", "Africa", "112", "112", "112", "+234", "D, G", "230V · 50Hz", "Right", "Lagos State Emergency: 767 / 112"),
        CountryEmergencyEntry("ET", "Ethiopia", "Africa", "991", "907", "939", "+251", "C, F", "220V · 50Hz", "Right", "Red Cross Addis Ababa: +251 11 551 7092")
    )
}

data class FxRatesState(
    val ratesVsUsd: Map<String, Double>,
    val updatedAtMs: Long,
    val isLiveFetched: Boolean
)

/**
 * Offline-first currency converter seeded with 36 common global & regional travel currencies
 * plus optional silent live refresh from free open.er-api.com (zero API key required).
 */
object TravelCurrencyCatalog {

    val CURRENCY_NAMES: Map<String, String> = linkedMapOf(
        "USD" to "US Dollar",
        "EUR" to "Euro",
        "GBP" to "British Pound",
        "JPY" to "Japanese Yen",
        "IDR" to "Indonesian Rupiah",
        "SGD" to "Singapore Dollar",
        "MYR" to "Malaysian Ringgit",
        "THB" to "Thai Baht",
        "PHP" to "Philippine Peso",
        "VND" to "Vietnamese Dong",
        "AUD" to "Australian Dollar",
        "NZD" to "New Zealand Dollar",
        "CAD" to "Canadian Dollar",
        "CHF" to "Swiss Franc",
        "CNY" to "Chinese Yuan",
        "HKD" to "Hong Kong Dollar",
        "TWD" to "Taiwan Dollar",
        "KRW" to "South Korean Won",
        "INR" to "Indian Rupee",
        "NPR" to "Nepalese Rupee",
        "PKR" to "Pakistani Rupee",
        "BDT" to "Bangladeshi Taka",
        "LKR" to "Sri Lankan Rupee",
        "AED" to "UAE Dirham",
        "SAR" to "Saudi Riyal",
        "TRY" to "Turkish Lira",
        "EGP" to "Egyptian Pound",
        "ZAR" to "South African Rand",
        "KES" to "Kenyan Shilling",
        "NGN" to "Nigerian Naira",
        "BRL" to "Brazilian Real",
        "MXN" to "Mexican Peso",
        "COP" to "Colombian Peso",
        "PEN" to "Peruvian Sol",
        "NOK" to "Norwegian Krone",
        "SEK" to "Swedish Krona"
    )

    val BASELINE_RATES_USD: Map<String, Double> = mapOf(
        "USD" to 1.0,
        "EUR" to 0.92,
        "GBP" to 0.79,
        "JPY" to 154.0,
        "IDR" to 16200.0,
        "SGD" to 1.35,
        "MYR" to 4.46,
        "THB" to 34.4,
        "PHP" to 58.2,
        "VND" to 25400.0,
        "AUD" to 1.56,
        "NZD" to 1.71,
        "CAD" to 1.42,
        "CHF" to 0.89,
        "CNY" to 7.26,
        "HKD" to 7.78,
        "TWD" to 32.5,
        "KRW" to 1435.0,
        "INR" to 85.2,
        "NPR" to 136.3,
        "PKR" to 278.5,
        "BDT" to 119.5,
        "LKR" to 293.0,
        "AED" to 3.6725,
        "SAR" to 3.75,
        "TRY" to 35.2,
        "EGP" to 50.6,
        "ZAR" to 18.4,
        "KES" to 129.0,
        "NGN" to 1540.0,
        "BRL" to 6.08,
        "MXN" to 20.3,
        "COP" to 4380.0,
        "PEN" to 3.74,
        "NOK" to 11.2,
        "SEK" to 11.0
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    fun parseCached(json: String, updatedAtMs: Long): FxRatesState {
        if (json.isBlank()) {
            return FxRatesState(BASELINE_RATES_USD, updatedAtMs, isLiveFetched = false)
        }
        return runCatching {
            val obj = JSONObject(json)
            val map = BASELINE_RATES_USD.toMutableMap()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optDouble(k, Double.NaN)
                if (v.isFinite() && v > 0.0) map[k] = v
            }
            FxRatesState(map, updatedAtMs, isLiveFetched = updatedAtMs > 0L)
        }.getOrDefault(FxRatesState(BASELINE_RATES_USD, 0L, isLiveFetched = false))
    }

    fun convert(amount: Double, from: String, to: String, rates: Map<String, Double>): Double {
        val rFrom = rates[from]?.takeIf { it > 0.0 } ?: return amount
        val rTo = rates[to]?.takeIf { it > 0.0 } ?: return amount
        return (amount / rFrom) * rTo
    }

    suspend fun fetchLiveUsdRatesJson(): String? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://open.er-api.com/v6/latest/USD")
                .header("User-Agent", "CampoLibreAndroid/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string().orEmpty()
                val root = JSONObject(body)
                if (root.optString("result") != "success") return@runCatching null
                val ratesObj = root.optJSONObject("rates") ?: return@runCatching null
                val compact = JSONObject()
                for (code in CURRENCY_NAMES.keys) {
                    val v = ratesObj.optDouble(code, Double.NaN)
                    if (v.isFinite() && v > 0.0) compact.put(code, v)
                }
                compact.toString()
            }
        }.getOrNull()
    }
}

data class WorldClockCity(
    val city: String,
    val zoneId: String,
    val region: String
)

object WorldClockCatalog {
    val ALL: List<WorldClockCity> = listOf(
        WorldClockCity("UTC / Zulu", "UTC", "Universal"),
        WorldClockCity("Jakarta (WIB)", "Asia/Jakarta", "SE Asia"),
        WorldClockCity("Makassar / Bali (WITA)", "Asia/Makassar", "SE Asia"),
        WorldClockCity("Jayapura (WIT)", "Asia/Jayapura", "SE Asia"),
        WorldClockCity("Singapore", "Asia/Singapore", "SE Asia"),
        WorldClockCity("Manila", "Asia/Manila", "SE Asia"),
        WorldClockCity("Bangkok", "Asia/Bangkok", "SE Asia"),
        WorldClockCity("Tokyo", "Asia/Tokyo", "East Asia"),
        WorldClockCity("Seoul", "Asia/Seoul", "East Asia"),
        WorldClockCity("New Delhi", "Asia/Kolkata", "South Asia"),
        WorldClockCity("Kathmandu", "Asia/Kathmandu", "South Asia"),
        WorldClockCity("Dubai", "Asia/Dubai", "Middle East"),
        WorldClockCity("Riyadh", "Asia/Riyadh", "Middle East"),
        WorldClockCity("London", "Europe/London", "Europe"),
        WorldClockCity("Paris / Berlin", "Europe/Berlin", "Europe"),
        WorldClockCity("Zurich", "Europe/Zurich", "Europe"),
        WorldClockCity("Istanbul", "Europe/Istanbul", "Europe"),
        WorldClockCity("Cairo", "Africa/Cairo", "Africa"),
        WorldClockCity("Nairobi", "Africa/Nairobi", "Africa"),
        WorldClockCity("Johannesburg", "Africa/Johannesburg", "Africa"),
        WorldClockCity("New York", "America/New_York", "Americas"),
        WorldClockCity("Chicago", "America/Chicago", "Americas"),
        WorldClockCity("Denver", "America/Denver", "Americas"),
        WorldClockCity("Los Angeles", "America/Los_Angeles", "Americas"),
        WorldClockCity("Sao Paulo", "America/Sao_Paulo", "Americas"),
        WorldClockCity("Lima", "America/Lima", "Americas"),
        WorldClockCity("Sydney", "Australia/Sydney", "Oceania"),
        WorldClockCity("Auckland", "Pacific/Auckland", "Oceania")
    )

    val DEFAULT_ZONES: List<String> = listOf(
        "UTC",
        "Asia/Jakarta",
        "Europe/London",
        "America/New_York",
        "Asia/Tokyo"
    )

    fun formatOffset(offsetMs: Int): String {
        val totalMin = offsetMs / 60_000
        val sign = if (totalMin >= 0) "+" else "-"
        val absMin = kotlin.math.abs(totalMin)
        val h = absMin / 60
        val m = absMin % 60
        return if (m == 0) "UTC$sign$h" else String.format(Locale.US, "UTC%s%d:%02d", sign, h, m)
    }
}
