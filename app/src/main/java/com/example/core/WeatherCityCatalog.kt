package com.example.core

import kotlin.math.PI
import kotlin.math.cos

data class WeatherCity(
    val name: String,
    val lat: Double,
    val lon: Double,
    /** 1 = major national/global hub, 2 = important regional city. */
    val rank: Int
)

/**
 * Built-in catalog of global and regional cities used to anchor weather map value badges
 * to real places (Zoom Earth-style) instead of plotting a uniform raw forecast grid mesh.
 */
object WeatherCityCatalog {

    val ALL_CITIES: List<WeatherCity> = listOf(
        // Indonesia & Maritime Southeast Asia (dense regional coverage)
        WeatherCity("Jakarta", -6.2088, 106.8456, 1),
        WeatherCity("Surabaya", -7.2575, 112.7521, 1),
        WeatherCity("Bandung", -6.9175, 107.6191, 2),
        WeatherCity("Medan", 3.5952, 98.6722, 1),
        WeatherCity("Banda Aceh", 5.5483, 95.3238, 1),
        WeatherCity("Padang", -0.9471, 100.4172, 1),
        WeatherCity("Pekanbaru", 0.5071, 101.4478, 2),
        WeatherCity("Palembang", -2.9761, 104.7754, 1),
        WeatherCity("Batam", 1.0456, 104.0305, 2),
        WeatherCity("Bandar Lampung", -5.4500, 105.2667, 2),
        WeatherCity("Semarang", -6.9667, 110.4167, 2),
        WeatherCity("Yogyakarta", -7.7956, 110.3695, 2),
        WeatherCity("Denpasar", -8.6705, 115.2126, 1),
        WeatherCity("Mataram", -8.5833, 116.1167, 2),
        WeatherCity("Kupang", -10.1772, 123.6070, 2),
        WeatherCity("Pontianak", -0.0263, 109.3425, 1),
        WeatherCity("Palangkaraya", -2.2161, 113.9135, 2),
        WeatherCity("Banjarmasin", -3.3194, 114.5908, 2),
        WeatherCity("Balikpapan", -1.2379, 116.8529, 2),
        WeatherCity("Samarinda", -0.5022, 117.1536, 1),
        WeatherCity("Tarakan", 3.3000, 117.6333, 2),
        WeatherCity("Makassar", -5.1477, 119.4327, 1),
        WeatherCity("Palu", -0.8917, 119.8707, 2),
        WeatherCity("Kendari", -3.9985, 122.5129, 2),
        WeatherCity("Manado", 1.4748, 124.8421, 1),
        WeatherCity("Ternate", 0.7893, 127.3771, 2),
        WeatherCity("Ambon", -3.6954, 128.1814, 1),
        WeatherCity("Sorong", -0.8762, 131.2558, 1),
        WeatherCity("Manokwari", -0.8615, 134.0620, 2),
        WeatherCity("Jayapura", -2.5916, 140.6690, 1),
        WeatherCity("Merauke", -8.4932, 140.4018, 2),
        WeatherCity("Dili", -8.5569, 125.5603, 1),
        WeatherCity("Singapore", 1.3521, 103.8198, 1),
        WeatherCity("Kuala Lumpur", 3.1390, 101.6869, 1),
        WeatherCity("George Town", 5.4141, 100.3288, 2),
        WeatherCity("Kuching", 1.5533, 110.3592, 2),
        WeatherCity("Kota Kinabalu", 5.9804, 116.0735, 1),
        WeatherCity("Bandar Seri Begawan", 4.9031, 114.9398, 2),
        WeatherCity("Manila", 14.5995, 120.9842, 1),
        WeatherCity("Cebu", 10.3157, 123.8854, 2),
        WeatherCity("Davao City", 7.1907, 125.4553, 1),
        WeatherCity("Zamboanga", 6.9214, 122.0790, 2),
        WeatherCity("Bangkok", 13.7563, 100.5018, 1),
        WeatherCity("Chiang Mai", 18.7883, 98.9853, 2),
        WeatherCity("Phuket", 7.8804, 98.3923, 1),
        WeatherCity("Ho Chi Minh", 10.8231, 106.6297, 1),
        WeatherCity("Hanoi", 21.0278, 105.8342, 1),
        WeatherCity("Da Nang", 16.0544, 108.2022, 2),
        WeatherCity("Phnom Penh", 11.5564, 104.9282, 1),
        WeatherCity("Vientiane", 17.9757, 102.6331, 2),
        WeatherCity("Yangon", 16.8661, 96.1951, 1),
        WeatherCity("Mandalay", 21.9588, 96.0891, 2),

        // East Asia
        WeatherCity("Beijing", 39.9042, 116.4074, 1),
        WeatherCity("Shanghai", 31.2304, 121.4737, 1),
        WeatherCity("Guangzhou", 23.1291, 113.2644, 1),
        WeatherCity("Hong Kong", 22.3193, 114.1694, 1),
        WeatherCity("Chengdu", 30.5728, 104.0668, 1),
        WeatherCity("Wuhan", 30.5928, 114.3055, 2),
        WeatherCity("Xi'an", 34.3416, 108.9398, 2),
        WeatherCity("Chongqing", 29.5630, 106.5516, 2),
        WeatherCity("Kunming", 24.8801, 102.8329, 2),
        WeatherCity("Harbin", 45.8038, 126.5350, 2),
        WeatherCity("Urumqi", 43.8256, 87.6168, 2),
        WeatherCity("Taipei", 25.0330, 121.5654, 1),
        WeatherCity("Seoul", 37.5665, 126.9780, 1),
        WeatherCity("Busan", 35.1796, 129.0756, 2),
        WeatherCity("Tokyo", 35.6762, 139.6503, 1),
        WeatherCity("Osaka", 34.6937, 135.5023, 1),
        WeatherCity("Sapporo", 43.0618, 141.3545, 2),
        WeatherCity("Fukuoka", 33.5902, 130.4017, 2),
        WeatherCity("Naha", 26.2124, 127.6809, 2),
        WeatherCity("Ulaanbaatar", 47.8864, 106.9057, 1),

        // South & Central Asia
        WeatherCity("New Delhi", 28.6139, 77.2090, 1),
        WeatherCity("Mumbai", 19.0760, 72.8777, 1),
        WeatherCity("Bengaluru", 12.9716, 77.5946, 1),
        WeatherCity("Kolkata", 22.5726, 88.3639, 1),
        WeatherCity("Chennai", 13.0827, 80.2707, 1),
        WeatherCity("Hyderabad", 17.3850, 78.4867, 2),
        WeatherCity("Ahmedabad", 23.0225, 72.5714, 2),
        WeatherCity("Jaipur", 26.9124, 75.7873, 2),
        WeatherCity("Kochi", 9.9312, 76.2673, 2),
        WeatherCity("Dhaka", 23.8103, 90.4125, 1),
        WeatherCity("Karachi", 24.8607, 67.0011, 1),
        WeatherCity("Lahore", 31.5204, 74.3587, 2),
        WeatherCity("Islamabad", 33.6844, 73.0479, 2),
        WeatherCity("Colombo", 6.9271, 79.8612, 1),
        WeatherCity("Kathmandu", 27.7172, 85.3240, 1),
        WeatherCity("Male", 4.1755, 73.5093, 2),
        WeatherCity("Kabul", 34.5553, 69.2075, 2),
        WeatherCity("Tashkent", 41.2995, 69.2401, 1),
        WeatherCity("Almaty", 43.2220, 76.8512, 1),

        // Oceania & Pacific
        WeatherCity("Sydney", -33.8688, 151.2093, 1),
        WeatherCity("Melbourne", -37.8136, 144.9631, 1),
        WeatherCity("Brisbane", -27.4698, 153.0251, 1),
        WeatherCity("Perth", -31.9505, 115.8605, 1),
        WeatherCity("Adelaide", -34.9285, 138.6007, 2),
        WeatherCity("Darwin", -12.4634, 130.8456, 1),
        WeatherCity("Cairns", -16.9186, 145.7781, 2),
        WeatherCity("Hobart", -42.8821, 147.3272, 2),
        WeatherCity("Alice Springs", -23.6980, 133.8807, 2),
        WeatherCity("Auckland", -36.8485, 174.7633, 1),
        WeatherCity("Wellington", -41.2866, 174.7756, 2),
        WeatherCity("Christchurch", -43.5321, 172.6362, 2),
        WeatherCity("Port Moresby", -9.4438, 147.1803, 1),
        WeatherCity("Suva", -18.1416, 178.4419, 1),
        WeatherCity("Honolulu", 21.3069, -157.8583, 1),

        // Middle East
        WeatherCity("Dubai", 25.2048, 55.2708, 1),
        WeatherCity("Riyadh", 24.7136, 46.6753, 1),
        WeatherCity("Jeddah", 21.4858, 39.1925, 2),
        WeatherCity("Doha", 25.2854, 51.5310, 2),
        WeatherCity("Muscat", 23.5880, 58.3829, 2),
        WeatherCity("Tehran", 35.6892, 51.3890, 1),
        WeatherCity("Baghdad", 33.3152, 44.3661, 1),
        WeatherCity("Istanbul", 41.0082, 28.9784, 1),
        WeatherCity("Ankara", 39.9334, 32.8597, 2),
        WeatherCity("Tel Aviv", 32.0853, 34.7818, 2),
        WeatherCity("Amman", 31.9454, 35.9284, 2),

        // Europe
        WeatherCity("London", 51.5072, -0.1276, 1),
        WeatherCity("Dublin", 53.3498, -6.2603, 2),
        WeatherCity("Edinburgh", 55.9533, -3.1883, 2),
        WeatherCity("Paris", 48.8566, 2.3522, 1),
        WeatherCity("Marseille", 43.2965, 5.3698, 2),
        WeatherCity("Madrid", 40.4168, -3.7038, 1),
        WeatherCity("Barcelona", 41.3874, 2.1686, 2),
        WeatherCity("Lisbon", 38.7223, -9.1393, 1),
        WeatherCity("Amsterdam", 52.3676, 4.9041, 1),
        WeatherCity("Brussels", 50.8503, 4.3517, 2),
        WeatherCity("Berlin", 52.5200, 13.4050, 1),
        WeatherCity("Munich", 48.1351, 11.5820, 2),
        WeatherCity("Hamburg", 53.5511, 9.9937, 2),
        WeatherCity("Zurich", 47.3769, 8.5417, 2),
        WeatherCity("Rome", 41.9028, 12.4964, 1),
        WeatherCity("Milan", 45.4642, 9.1900, 2),
        WeatherCity("Vienna", 48.2082, 16.3738, 1),
        WeatherCity("Prague", 50.0755, 14.4378, 2),
        WeatherCity("Warsaw", 52.2297, 21.0122, 1),
        WeatherCity("Budapest", 47.4979, 19.0402, 2),
        WeatherCity("Athens", 37.9838, 23.7275, 1),
        WeatherCity("Bucharest", 44.4268, 26.1025, 2),
        WeatherCity("Kyiv", 50.4501, 30.5234, 1),
        WeatherCity("Moscow", 55.7558, 37.6173, 1),
        WeatherCity("St Petersburg", 59.9311, 30.3609, 2),
        WeatherCity("Oslo", 59.9139, 10.7522, 1),
        WeatherCity("Stockholm", 59.3293, 18.0686, 1),
        WeatherCity("Copenhagen", 55.6761, 12.5683, 2),
        WeatherCity("Helsinki", 60.1699, 24.9384, 1),
        WeatherCity("Reykjavik", 64.1466, -21.9426, 1),

        // Africa
        WeatherCity("Cairo", 30.0444, 31.2357, 1),
        WeatherCity("Algiers", 36.7538, 3.0588, 1),
        WeatherCity("Casablanca", 33.5731, -7.5898, 1),
        WeatherCity("Tunis", 36.8065, 10.1815, 2),
        WeatherCity("Dakar", 14.7167, -17.4677, 1),
        WeatherCity("Lagos", 6.5244, 3.3792, 1),
        WeatherCity("Abuja", 9.0765, 7.3986, 2),
        WeatherCity("Accra", 5.6037, -0.1870, 2),
        WeatherCity("Addis Ababa", 9.0300, 38.7400, 1),
        WeatherCity("Nairobi", -1.2921, 36.8219, 1),
        WeatherCity("Dar es Salaam", -6.7924, 39.2083, 2),
        WeatherCity("Kinshasa", -4.4419, 15.2663, 1),
        WeatherCity("Luanda", -8.8390, 13.2894, 2),
        WeatherCity("Johannesburg", -26.2041, 28.0473, 1),
        WeatherCity("Cape Town", -33.9249, 18.4241, 1),
        WeatherCity("Antananarivo", -18.8792, 47.5079, 1),

        // North America
        WeatherCity("New York", 40.7128, -74.0060, 1),
        WeatherCity("Washington DC", 38.9072, -77.0369, 2),
        WeatherCity("Boston", 42.3601, -71.0589, 2),
        WeatherCity("Miami", 25.7617, -80.1918, 1),
        WeatherCity("Atlanta", 33.7490, -84.3880, 2),
        WeatherCity("Chicago", 41.8781, -87.6298, 1),
        WeatherCity("Houston", 29.7604, -95.3698, 1),
        WeatherCity("Dallas", 32.7767, -96.7970, 2),
        WeatherCity("Denver", 39.7392, -104.9903, 1),
        WeatherCity("Phoenix", 33.4484, -112.0740, 2),
        WeatherCity("Salt Lake City", 40.7608, -111.8910, 2),
        WeatherCity("Los Angeles", 34.0522, -118.2437, 1),
        WeatherCity("San Francisco", 37.7749, -122.4194, 1),
        WeatherCity("Portland", 45.5152, -122.6784, 2),
        WeatherCity("Seattle", 47.6062, -122.3321, 1),
        WeatherCity("Anchorage", 61.2181, -149.9003, 1),
        WeatherCity("Toronto", 43.6532, -79.3832, 1),
        WeatherCity("Montreal", 45.5017, -73.5673, 2),
        WeatherCity("Vancouver", 49.2827, -123.1207, 1),
        WeatherCity("Calgary", 51.0447, -114.0719, 2),
        WeatherCity("Winnipeg", 49.8951, -97.1384, 2),
        WeatherCity("Thunder Bay", 48.3809, -89.2477, 2),
        WeatherCity("Sault Ste. Marie", 46.5136, -84.3358, 2),
        WeatherCity("Sudbury", 46.4917, -80.9930, 2),
        WeatherCity("Edmonton", 53.5461, -113.4938, 2),
        WeatherCity("Mexico City", 19.4326, -99.1332, 1),
        WeatherCity("Guadalajara", 20.6597, -103.3496, 2),
        WeatherCity("Monterrey", 25.6866, -100.3161, 2),
        WeatherCity("Cancun", 21.1619, -86.8515, 2),
        WeatherCity("Havana", 23.1136, -82.3666, 1),
        WeatherCity("Panama City", 8.9824, -79.5199, 1),
        WeatherCity("San Jose", 9.9281, -84.0907, 2),

        // South America
        WeatherCity("Bogota", 4.7110, -74.0721, 1),
        WeatherCity("Caracas", 10.4806, -66.9036, 2),
        WeatherCity("Quito", -0.1807, -78.4678, 1),
        WeatherCity("Lima", -12.0464, -77.0428, 1),
        WeatherCity("La Paz", -16.4897, -68.1193, 2),
        WeatherCity("Santiago", -33.4489, -70.6693, 1),
        WeatherCity("Buenos Aires", -34.6037, -58.3816, 1),
        WeatherCity("Montevideo", -34.9011, -56.1645, 2),
        WeatherCity("Sao Paulo", -23.5505, -46.6333, 1),
        WeatherCity("Rio de Janeiro", -22.9068, -43.1729, 1),
        WeatherCity("Brasilia", -15.8267, -47.9218, 2),
        WeatherCity("Manaus", -3.1190, -60.0217, 1),
        WeatherCity("Belem", -1.4558, -48.4902, 2),
        WeatherCity("Recife", -8.0476, -34.8770, 2)
    )

    /**
     * Picks up to [maxCount] real cities inside the active weather grid bounds, prioritized by
     * [WeatherCity.rank] and greedily thinned so badges maintain at least [minSepDeg] visual spacing.
     */
    fun pickVisibleCities(
        minLat: Double,
        maxLat: Double,
        centerLon: Double,
        minLonRel: Double,
        maxLonRel: Double,
        minSepDeg: Double,
        maxCount: Int = 14
    ): List<WeatherCity> {
        val midLat = (minLat + maxLat) * 0.5
        val cosMid = cos(midLat * PI / 180.0).coerceAtLeast(0.25)
        val minSepSq = minSepDeg * minSepDeg

        val candidates = ALL_CITIES.mapNotNull { city ->
            if (city.lat < minLat || city.lat > maxLat) return@mapNotNull null
            val rel = wrapDeltaLon(city.lon, centerLon)
            if (rel < minLonRel || rel > maxLonRel) return@mapNotNull null
            Triple(city, rel, city.rank)
        }.sortedWith(compareBy<Triple<WeatherCity, Double, Int>> { it.third }.thenBy { it.first.name })

        val chosen = mutableListOf<Pair<WeatherCity, Double>>()
        for ((city, rel, _) in candidates) {
            if (chosen.size >= maxCount) break
            val tooClose = chosen.any { (other, otherRel) ->
                val dLat = city.lat - other.lat
                val dLon = (rel - otherRel) * cosMid
                (dLat * dLat + dLon * dLon) < minSepSq
            }
            if (!tooClose) {
                chosen.add(city to rel)
            }
        }
        return chosen.map { it.first }
    }

    private fun wrapDeltaLon(lon: Double, refLon: Double): Double {
        var d = lon - refLon
        while (d > 180.0) d -= 360.0
        while (d < -180.0) d += 360.0
        return d
    }
}
