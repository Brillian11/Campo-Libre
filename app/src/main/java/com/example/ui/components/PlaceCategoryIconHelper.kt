package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Church
import androidx.compose.material.icons.rounded.DirectionsBoat
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.LocalPolice
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Museum
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TempleBuddhist
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.core.MapPoiCategory
import java.util.Locale

internal fun poiCategoryIcon(cat: MapPoiCategory): ImageVector = when (cat) {
    MapPoiCategory.PLACES -> Icons.Rounded.LocationCity
    MapPoiCategory.GAS_STATION -> Icons.Rounded.LocalGasStation
    MapPoiCategory.RELIGIOUS -> Icons.Rounded.TempleBuddhist
    MapPoiCategory.PORT -> Icons.Rounded.DirectionsBoat
    MapPoiCategory.AIRPORT -> Icons.Rounded.Flight
    MapPoiCategory.SCHOOL -> Icons.Rounded.School
    MapPoiCategory.SHOP -> Icons.Rounded.Storefront
    MapPoiCategory.RESTAURANT -> Icons.Rounded.Restaurant
    MapPoiCategory.MOUNTAIN -> Icons.Rounded.Terrain
    MapPoiCategory.GOVERNMENT -> Icons.Rounded.AccountBalance
    MapPoiCategory.MONUMENT -> Icons.Rounded.Flag
    MapPoiCategory.MUSEUM -> Icons.Rounded.Museum
    MapPoiCategory.BUSINESS -> Icons.Rounded.Business
    MapPoiCategory.RIVER -> Icons.Rounded.Waves
    MapPoiCategory.LAKE -> Icons.Rounded.Water
    MapPoiCategory.HOSPITAL -> Icons.Rounded.LocalHospital
    MapPoiCategory.LODGING -> Icons.Rounded.Hotel
    MapPoiCategory.PARK -> Icons.Rounded.Park
    MapPoiCategory.TRANSIT -> Icons.Rounded.Train
    MapPoiCategory.PARKING -> Icons.Rounded.LocalParking
    MapPoiCategory.BEACH -> Icons.Rounded.BeachAccess
}

internal fun inferPlaceIcon(
    category: String?,
    name: String? = null,
    subtitle: String? = null,
    fallback: ImageVector = Icons.Rounded.Place
): ImageVector {
    val cat = category?.trim()?.lowercase(Locale.US).orEmpty()
    val nm = name?.trim()?.lowercase(Locale.US).orEmpty()
    val sub = subtitle?.trim()?.lowercase(Locale.US).orEmpty()
    val combined = listOf(cat, nm).filter { it.isNotBlank() }.joinToString(" ")

    fun anyMatch(vararg keys: String): Boolean = keys.any { combined.contains(it) }

    // 1. Specific civic / emergency icons first
    if (cat.contains("police") || nm.contains("polres") || nm.contains("polsek") || nm.contains("polda") || nm.contains("police")) {
        return Icons.Rounded.LocalPolice
    }
    if (cat.contains("courthouse") || nm.contains("pengadilan") || nm.contains("kejaksaan") || nm.contains("courthouse")) {
        return Icons.Rounded.Gavel
    }
    if (cat.contains("fire_station") || cat.contains("fire station") || nm.contains("damkar") || nm.contains("fire station")) {
        return Icons.Rounded.LocalFireDepartment
    }
    if (cat.contains("post_office") || cat.contains("post office") || nm.contains("kantor pos") || nm.contains("post office")) {
        return Icons.Rounded.Mail
    }
    if (cat.contains("government") || cat.contains("townhall") || cat.contains("town hall") ||
        cat.contains("public_building") || cat.contains("public building") ||
        cat.contains("embassy") || cat.contains("civic") || cat.contains("administrative") ||
        anyMatch(
            "kantor desa", "balai desa", "kantor kelurahan", "kantor kecamatan", "kantor camat",
            "kantor bupati", "kantor gubernur", "kantor walikota", "balaikota", "balai kota",
            "kementerian", "pemkab", "pemkot", "pemprov", "dinas ", "city hall", "town hall",
            "embassy", "consulate", "ministry", "capitol", "parliament", "dpr", "dprd"
        )
    ) {
        return Icons.Rounded.AccountBalance
    }

    // 2. Religious facilities
    if (cat.contains("mosque") || cat.contains("muslim") || cat.contains("islam") ||
        nm.contains("masjid") || nm.contains("musholla") || nm.contains("mosque")
    ) {
        return Icons.Rounded.Mosque
    }
    if (cat.contains("church") || cat.contains("christian") || cat.contains("catholic") ||
        nm.contains("gereja") || nm.contains("church") || nm.contains("cathedral")
    ) {
        return Icons.Rounded.Church
    }
    if (cat.contains("religious") || cat.contains("place_of_worship") || cat.contains("place of worship") ||
        cat.contains("temple") || anyMatch("pura ", "vihara", "klenteng", "temple", "shrine", "synagogue")
    ) {
        return Icons.Rounded.TempleBuddhist
    }

    // 3. Education, healthcare, transport, commerce, nature
    if (cat.contains("school") || cat.contains("university") || cat.contains("college") || cat.contains("kindergarten") ||
        anyMatch("smk ", "sma ", "smp ", "sdn ", "madrasah", "pesantren", "sekolah", "school", "universitas", "university", "college", "institut", "politeknik")
    ) {
        return Icons.Rounded.School
    }
    if (cat.contains("hospital") || cat.contains("clinic") || cat.contains("pharmacy") || cat.contains("doctors") ||
        anyMatch("rsud", "rumah sakit", "hospital", "klinik", "clinic", "puskesmas", "pharmacy", "apotek")
    ) {
        return Icons.Rounded.LocalHospital
    }
    if (cat.contains("airport") || cat.contains("aerodrome") || cat.contains("helipad") ||
        anyMatch("bandara", "airport", "aerodrome")
    ) {
        return Icons.Rounded.Flight
    }
    if (cat.contains("port") || cat.contains("ferry") || cat.contains("harbour") || cat.contains("harbor") ||
        anyMatch("pelabuhan", "harbour", "harbor", "ferry terminal")
    ) {
        return Icons.Rounded.DirectionsBoat
    }
    if (cat.contains("transit") || cat.contains("station") || cat.contains("subway") || cat.contains("halt") || cat.contains("bus_stop") ||
        anyMatch("stasiun", "station", "terminal")
    ) {
        return Icons.Rounded.Train
    }
    if (cat.contains("fuel") || cat.contains("gas") || anyMatch("spbu", "gas station", "petrol")) {
        return Icons.Rounded.LocalGasStation
    }
    if (cat.contains("parking") || nm.contains("parkir")) {
        return Icons.Rounded.LocalParking
    }
    if (cat.contains("restaurant") || cat.contains("dining") || cat.contains("cafe") ||
        cat.contains("fast_food") || cat.contains("fast food") || cat.contains("bakery") || cat.contains("food_court") ||
        anyMatch("warung", "restoran", "restaurant", "cafe", "kafe", "bakery")
    ) {
        return Icons.Rounded.Restaurant
    }
    if (cat.contains("hotel") || cat.contains("lodging") || cat.contains("hostel") || cat.contains("guest_house") || cat.contains("camp_site") ||
        anyMatch("hotel", "resort", "hostel", "penginapan")
    ) {
        return Icons.Rounded.Hotel
    }
    if (cat.contains("museum") || cat.contains("gallery") || anyMatch("museum", "galeri", "gallery")) {
        return Icons.Rounded.Museum
    }
    if (cat.contains("monument") || cat.contains("memorial") || cat.contains("castle") || cat.contains("ruins") || cat.contains("attraction") ||
        anyMatch("monumen", "monument", "tugu ", "memorial", "candi", "castle")
    ) {
        return Icons.Rounded.Flag
    }
    if (cat.contains("shop") || cat.contains("supermarket") || cat.contains("mall") || cat.contains("convenience") || cat.contains("marketplace") ||
        anyMatch("pasar", "supermarket", "mall", "plaza", "store", "mart")
    ) {
        return Icons.Rounded.Storefront
    }
    if (cat.contains("bank") || cat.contains("atm") || cat.contains("business") || cat.contains("office")) {
        return Icons.Rounded.Business
    }
    if (cat.contains("mountain") || cat.contains("peak") || cat.contains("volcano") ||
        anyMatch("gunung", "mount ", "mt ", "volcano", "peak")
    ) {
        return Icons.Rounded.Terrain
    }
    if (cat.contains("beach") || anyMatch("pantai", "beach")) {
        return Icons.Rounded.BeachAccess
    }
    if (cat.contains("park") || cat.contains("garden") || cat.contains("nature_reserve") ||
        anyMatch("taman", "alun-alun", "alun alun", "national park")
    ) {
        return Icons.Rounded.Park
    }
    if (cat.contains("river") || cat.contains("canal") || cat.contains("stream") || anyMatch("sungai", "kali ")) {
        return Icons.Rounded.Waves
    }
    if (cat.contains("lake") || cat.contains("water") || cat.contains("bay") || anyMatch("danau", "lake", "teluk")) {
        return Icons.Rounded.Water
    }
    if (cat in setOf(
            "city", "town", "village", "suburb", "neighbourhood", "neighborhood",
            "district", "subdistrict", "regency", "municipality", "county",
            "state", "province", "region", "country", "nation", "island", "places"
        ) || sub.isBlank() && cat == "places"
    ) {
        return Icons.Rounded.LocationCity
    }
    return fallback
}
