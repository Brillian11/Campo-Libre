package com.example.core

data class NavigationTarget(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val subtitle: String = "",
    val elevationM: Int = 0
)

data class CustomRouteOrigin(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val isMapPicked: Boolean = false
)

data class TrackRecordingState(
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val points: List<TrackPoint> = emptyList(),
    val distanceKm: Double = 0.0,
    val elevationGainM: Int = 0,
    val elapsedSec: Long = 0L,
    val startedAtMs: Long = 0L
)

enum class MapStyleMode(val label: String) {
    DARK("Dark"),
    STREET("Street"),
    TOPO("Topo"),
    SATELLITE("Satellite"),
    HYBRID("Hybrid"),
    LIVE_SAT("Live Sat"),
    TERRAIN_3D("3D Map"),
    CYCLING("Trails"),
    NAUTICAL("Marine"),
    NIGHT_LIGHTS("Night Lights"),
    CUSTOM("Custom");

    val lacksBuiltInLabels: Boolean
        get() = this == SATELLITE ||
            this == LIVE_SAT ||
            this == TERRAIN_3D ||
            this == NAUTICAL ||
            this == NIGHT_LIGHTS

    /**
     * Native maximum tile/source zoom level supported by this map style.
     * Zooming beyond this limit produces upscaled/missing imagery and is blocked on the map.
     */
    fun maxResolutionZoom(customMaxZoom: Int? = null): Double = when (this) {
        DARK, STREET -> 19.0
        TOPO -> 17.0
        SATELLITE, HYBRID -> 19.0
        LIVE_SAT -> 9.0
        TERRAIN_3D -> 15.0
        CYCLING -> 18.0
        NAUTICAL -> 13.0
        NIGHT_LIGHTS -> 8.0
        CUSTOM -> (customMaxZoom ?: 18).coerceIn(10, 20).toDouble()
    }
}

enum class RouteProfile(
    val label: String,
    val valhallaCosting: String,
    val etaUnit: String
) {
    DRIVE("Road", "auto", "drive"),
    WALK("Walk", "pedestrian", "walk"),
    BIKE("Bike", "bicycle", "bike")
}

data class RouteManeuver(
    val instruction: String,
    val streetName: String,
    val directionKey: String,
    val distanceKm: Double,
    val durationSec: Long,
    val lat: Double,
    val lon: Double,
    val beginShapeIndex: Int
)

data class ComputedRoute(
    val profile: RouteProfile,
    val points: List<Pair<Double, Double>>,
    val distanceKm: Double,
    val durationSec: Long,
    val sourceLabel: String,
    val maneuvers: List<RouteManeuver> = emptyList()
)

sealed interface RouteState {
    data object Idle : RouteState
    data object Loading : RouteState
    data class Ready(
        val route: ComputedRoute,
        val allRoutes: List<ComputedRoute> = listOf(route),
        val selectedIndex: Int = 0
    ) : RouteState
    data class OfflineFallback(
        val reason: String,
        val isNoRoadRoute: Boolean = false
    ) : RouteState
}

