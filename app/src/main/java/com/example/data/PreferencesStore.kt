package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.StorageLocationManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nomadDataStore by preferencesDataStore(name = "nomad_settings")

class PreferencesStore(private val context: Context) {
    private val darkThemeKey = booleanPreferencesKey("expedition_dark_theme")
    private val lastTabKey = intPreferencesKey("last_nav_tab")
    private val downloadVolumeIdKey = stringPreferencesKey("download_volume_id")
    private val customSafTreeUriKey = stringPreferencesKey("custom_saf_tree_uri")
    private val lastAskModeKey = stringPreferencesKey("last_ask_mode")
    private val lastLocalModelPackIdKey = stringPreferencesKey("last_local_model_pack_id")
    private val offlineLlmProfileKey = stringPreferencesKey("offline_llm_profile")
    private val measurementUnitKey = stringPreferencesKey("map_measurement_unit")
    private val weatherUnitKey = stringPreferencesKey("map_weather_unit")
    private val weatherDataSourceKey = stringPreferencesKey("map_weather_data_source")
    private val weatherCustomSourceUrlKey = stringPreferencesKey("map_weather_custom_source_url")
    private val autoRecordNavTrackKey = booleanPreferencesKey("map_auto_record_nav_track")
    private val aiMaxModeKey = booleanPreferencesKey("ai_max_mode")
    private val serverNameKey = stringPreferencesKey("field_server_name")
    private val serverPortKey = intPreferencesKey("field_server_port")
    private val serverLockEnabledKey = booleanPreferencesKey("field_server_lock_enabled")
    private val serverPasswordSaltKey = stringPreferencesKey("field_server_password_salt")
    private val serverPasswordHashKey = stringPreferencesKey("field_server_password_hash")
    private val serverAllowUploadsKey = booleanPreferencesKey("field_server_allow_uploads")
    private val guideLanguageCodeKey = stringPreferencesKey("field_guide_language_code")
    private val appLanguageFollowSystemKey = booleanPreferencesKey("app_language_follow_system")
    private val appLanguageCodeKey = stringPreferencesKey("app_language_code")
    private val semanticSearchEnabledKey = booleanPreferencesKey("semantic_search_enabled")
    private val selectedEmbeddingPackIdKey = stringPreferencesKey("selected_embedding_pack_id")
    private val mapVoiceGuidanceKey = booleanPreferencesKey("map_voice_guidance_enabled")
    private val mapAutoRerouteKey = booleanPreferencesKey("map_auto_reroute_enabled")
    private val mapPipAutoEnterKey = booleanPreferencesKey("map_pip_auto_enter_enabled")
    private val mapWakeOnTurnKey = booleanPreferencesKey("map_wake_on_turn_enabled")
    private val mapShowOfflineBordersKey = booleanPreferencesKey("map_show_offline_borders_enabled")
    private val mapWeatherAutoCacheKey = booleanPreferencesKey("map_weather_auto_cache_enabled")
    private val mapCustomTileLayersKey = stringPreferencesKey("map_custom_tile_layers_json")
    private val mapActiveCustomLayerIdKey = stringPreferencesKey("map_active_custom_layer_id")
    private val iceProfileJsonKey = stringPreferencesKey("emergency_ice_profile_json")
    private val safetyTimerTargetMsKey = longPreferencesKey("emergency_safety_timer_target_ms")
    private val safetyTimerLabelKey = stringPreferencesKey("emergency_safety_timer_label")
    private val safetyTimerContactKey = stringPreferencesKey("emergency_safety_timer_contact")
    private val nightVisionEnabledKey = booleanPreferencesKey("field_night_vision_enabled")
    private val expeditionPowerModeKey = booleanPreferencesKey("field_expedition_power_mode")
    private val cachedFxJsonKey = stringPreferencesKey("travel_cached_fx_json")
    private val cachedFxUpdatedMsKey = longPreferencesKey("travel_cached_fx_updated_ms")
    private val worldClockZonesJsonKey = stringPreferencesKey("travel_world_clock_zones_json")

    val darkTheme: Flow<Boolean> = context.nomadDataStore.data.map { prefs ->
        prefs[darkThemeKey] ?: true
    }

    val lastTab: Flow<Int> = context.nomadDataStore.data.map { prefs ->
        prefs[lastTabKey] ?: 0
    }

    val downloadVolumeId: Flow<String> = context.nomadDataStore.data.map { prefs ->
        prefs[downloadVolumeIdKey] ?: StorageLocationManager.PREF_AUTO
    }

    val customSafTreeUri: Flow<String?> = context.nomadDataStore.data.map { prefs ->
        prefs[customSafTreeUriKey]?.takeIf { it.isNotBlank() }
    }

    val lastAskMode: Flow<String?> = context.nomadDataStore.data.map { prefs ->
        prefs[lastAskModeKey]?.takeIf { it.isNotBlank() }
    }

    val lastLocalModelPackId: Flow<String?> = context.nomadDataStore.data.map { prefs ->
        prefs[lastLocalModelPackIdKey]?.takeIf { it.isNotBlank() }
    }

    val offlineLlmProfile: Flow<String> = context.nomadDataStore.data.map { prefs ->
        prefs[offlineLlmProfileKey]?.takeIf { it.isNotBlank() } ?: "BALANCED"
    }

    val measurementUnit: Flow<String> = context.nomadDataStore.data.map { prefs ->
        prefs[measurementUnitKey]?.takeIf { it.isNotBlank() } ?: "METRIC"
    }

    val weatherUnit: Flow<String> = context.nomadDataStore.data.map { prefs ->
        prefs[weatherUnitKey]?.takeIf { it.isNotBlank() } ?: "CELSIUS"
    }

    val weatherDataSource: Flow<String> = context.nomadDataStore.data.map { prefs ->
        prefs[weatherDataSourceKey]?.takeIf { it.isNotBlank() } ?: "OPEN_METEO"
    }

    val weatherCustomSourceUrl: Flow<String> = context.nomadDataStore.data.map { prefs ->
        prefs[weatherCustomSourceUrlKey].orEmpty()
    }

    val autoRecordNavTrack: Flow<Boolean> = context.nomadDataStore.data.map { prefs ->
        prefs[autoRecordNavTrackKey] ?: false
    }

    val aiMaxMode: Flow<Boolean> = context.nomadDataStore.data.map { prefs ->
        prefs[aiMaxModeKey] ?: false
    }

    val serverName: Flow<String> = context.nomadDataStore.data.map { prefs ->
        prefs[serverNameKey]?.takeIf { it.isNotBlank() } ?: "Campo Libre Hub"
    }

    val serverPort: Flow<Int> = context.nomadDataStore.data.map { prefs ->
        (prefs[serverPortKey] ?: 8765).coerceIn(1024, 65535)
    }

    val serverLockEnabled: Flow<Boolean> = context.nomadDataStore.data.map { prefs ->
        prefs[serverLockEnabledKey] ?: false
    }

    val serverPasswordSalt: Flow<String> = context.nomadDataStore.data.map { prefs ->
        prefs[serverPasswordSaltKey].orEmpty()
    }

    val serverPasswordHash: Flow<String> = context.nomadDataStore.data.map { prefs ->
        prefs[serverPasswordHashKey].orEmpty()
    }

    val serverAllowUploads: Flow<Boolean> = context.nomadDataStore.data.map { prefs ->
        prefs[serverAllowUploadsKey] ?: true
    }

    val guideLanguageCode: Flow<String> = context.nomadDataStore.data.map { prefs ->
        prefs[guideLanguageCodeKey]?.takeIf { it.isNotBlank() } ?: "en"
    }

    val rawGuideLanguageCode: Flow<String?> = context.nomadDataStore.data.map { prefs ->
        prefs[guideLanguageCodeKey]?.takeIf { it.isNotBlank() }
    }

    val appLanguageFollowSystem: Flow<Boolean> = context.nomadDataStore.data.map { prefs ->
        prefs[appLanguageFollowSystemKey] ?: true
    }

    val appLanguageCode: Flow<String> = context.nomadDataStore.data.map { prefs ->
        prefs[appLanguageCodeKey]?.takeIf { it.isNotBlank() } ?: "en"
    }

    val semanticSearchEnabled: Flow<Boolean> = context.nomadDataStore.data.map { prefs ->
        prefs[semanticSearchEnabledKey] ?: false
    }

    val selectedEmbeddingPackId: Flow<String?> = context.nomadDataStore.data.map { prefs ->
        prefs[selectedEmbeddingPackIdKey]?.takeIf { it.isNotBlank() }
    }

    val mapVoiceGuidanceEnabled: Flow<Boolean> = context.nomadDataStore.data.map { prefs ->
        prefs[mapVoiceGuidanceKey] ?: true
    }

    val mapAutoRerouteEnabled: Flow<Boolean> = context.nomadDataStore.data.map { prefs ->
        prefs[mapAutoRerouteKey] ?: true
    }

    val mapPipAutoEnterEnabled: Flow<Boolean> = context.nomadDataStore.data.map { prefs ->
        prefs[mapPipAutoEnterKey] ?: true
    }

    val mapWakeOnTurnEnabled: Flow<Boolean> = context.nomadDataStore.data.map { prefs ->
        prefs[mapWakeOnTurnKey] ?: true
    }

    val mapShowOfflineBordersEnabled: Flow<Boolean> = context.nomadDataStore.data.map { prefs ->
        prefs[mapShowOfflineBordersKey] ?: true
    }

    val mapWeatherAutoCacheEnabled: Flow<Boolean> = context.nomadDataStore.data.map { prefs ->
        prefs[mapWeatherAutoCacheKey] ?: true
    }

    val mapCustomTileLayersJson: Flow<String> = context.nomadDataStore.data.map { prefs ->
        prefs[mapCustomTileLayersKey].orEmpty()
    }

    val mapActiveCustomLayerId: Flow<String?> = context.nomadDataStore.data.map { prefs ->
        prefs[mapActiveCustomLayerIdKey]?.takeIf { it.isNotBlank() }
    }

    val iceProfileJson: Flow<String> = context.nomadDataStore.data.map { prefs ->
        prefs[iceProfileJsonKey].orEmpty()
    }

    val safetyTimerTargetMs: Flow<Long> = context.nomadDataStore.data.map { prefs ->
        prefs[safetyTimerTargetMsKey] ?: 0L
    }

    val safetyTimerLabel: Flow<String> = context.nomadDataStore.data.map { prefs ->
        prefs[safetyTimerLabelKey].orEmpty()
    }

    val safetyTimerContact: Flow<String> = context.nomadDataStore.data.map { prefs ->
        prefs[safetyTimerContactKey].orEmpty()
    }

    val nightVisionEnabled: Flow<Boolean> = context.nomadDataStore.data.map { prefs ->
        prefs[nightVisionEnabledKey] ?: false
    }

    val expeditionPowerModeEnabled: Flow<Boolean> = context.nomadDataStore.data.map { prefs ->
        prefs[expeditionPowerModeKey] ?: false
    }

    val cachedFxJson: Flow<String> = context.nomadDataStore.data.map { prefs ->
        prefs[cachedFxJsonKey].orEmpty()
    }

    val cachedFxUpdatedMs: Flow<Long> = context.nomadDataStore.data.map { prefs ->
        prefs[cachedFxUpdatedMsKey] ?: 0L
    }

    val worldClockZonesJson: Flow<String> = context.nomadDataStore.data.map { prefs ->
        prefs[worldClockZonesJsonKey].orEmpty()
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.nomadDataStore.edit { it[darkThemeKey] = enabled }
    }

    suspend fun setLastTab(tab: Int) {
        context.nomadDataStore.edit { it[lastTabKey] = tab }
    }

    suspend fun setDownloadVolumeId(volumeId: String) {
        context.nomadDataStore.edit { it[downloadVolumeIdKey] = volumeId }
    }

    suspend fun setCustomSafTreeUri(uri: String?) {
        context.nomadDataStore.edit { prefs ->
            if (uri.isNullOrBlank()) prefs.remove(customSafTreeUriKey)
            else prefs[customSafTreeUriKey] = uri
        }
    }

    suspend fun setLastAskMode(modeName: String) {
        context.nomadDataStore.edit { it[lastAskModeKey] = modeName }
    }

    suspend fun setLastLocalModelPackId(packId: String?) {
        context.nomadDataStore.edit { prefs ->
            if (packId.isNullOrBlank()) prefs.remove(lastLocalModelPackIdKey)
            else prefs[lastLocalModelPackIdKey] = packId
        }
    }

    suspend fun setOfflineLlmProfile(profileName: String) {
        context.nomadDataStore.edit { it[offlineLlmProfileKey] = profileName }
    }

    suspend fun setMeasurementUnit(unitPrefValue: String) {
        context.nomadDataStore.edit { it[measurementUnitKey] = unitPrefValue }
    }

    suspend fun setWeatherUnit(unitPrefValue: String) {
        context.nomadDataStore.edit { it[weatherUnitKey] = unitPrefValue }
    }

    suspend fun setWeatherDataSource(sourcePrefValue: String) {
        context.nomadDataStore.edit { it[weatherDataSourceKey] = sourcePrefValue }
    }

    suspend fun setWeatherCustomSourceUrl(url: String) {
        context.nomadDataStore.edit { it[weatherCustomSourceUrlKey] = url.trim().take(240) }
    }

    suspend fun setAutoRecordNavTrack(enabled: Boolean) {
        context.nomadDataStore.edit { it[autoRecordNavTrackKey] = enabled }
    }

    suspend fun setAiMaxMode(enabled: Boolean) {
        context.nomadDataStore.edit { it[aiMaxModeKey] = enabled }
    }

    suspend fun setServerName(name: String) {
        context.nomadDataStore.edit {
            it[serverNameKey] = name.trim().take(40).ifBlank { "Campo Libre Hub" }
        }
    }

    suspend fun setServerPort(port: Int) {
        context.nomadDataStore.edit { it[serverPortKey] = port.coerceIn(1024, 65535) }
    }

    suspend fun setServerLockEnabled(enabled: Boolean) {
        context.nomadDataStore.edit { it[serverLockEnabledKey] = enabled }
    }

    suspend fun setServerPasswordCredential(saltHex: String, hashHex: String) {
        context.nomadDataStore.edit { prefs ->
            if (saltHex.isBlank() || hashHex.isBlank()) {
                prefs.remove(serverPasswordSaltKey)
                prefs.remove(serverPasswordHashKey)
            } else {
                prefs[serverPasswordSaltKey] = saltHex
                prefs[serverPasswordHashKey] = hashHex
            }
        }
    }

    suspend fun setServerAllowUploads(enabled: Boolean) {
        context.nomadDataStore.edit { it[serverAllowUploadsKey] = enabled }
    }

    suspend fun setGuideLanguageCode(code: String) {
        context.nomadDataStore.edit {
            it[guideLanguageCodeKey] = code.lowercase().trim().ifBlank { "en" }
        }
    }

    suspend fun setAppLanguageFollowSystem(enabled: Boolean) {
        context.nomadDataStore.edit {
            it[appLanguageFollowSystemKey] = enabled
        }
    }

    suspend fun setAppLanguageCode(code: String) {
        context.nomadDataStore.edit {
            it[appLanguageCodeKey] = code.lowercase().trim().ifBlank { "en" }
        }
    }

    suspend fun setSemanticSearchEnabled(enabled: Boolean) {
        context.nomadDataStore.edit {
            it[semanticSearchEnabledKey] = enabled
        }
    }

    suspend fun setSelectedEmbeddingPackId(packId: String?) {
        context.nomadDataStore.edit { prefs ->
            if (packId.isNullOrBlank()) prefs.remove(selectedEmbeddingPackIdKey)
            else prefs[selectedEmbeddingPackIdKey] = packId
        }
    }

    suspend fun setMapVoiceGuidanceEnabled(enabled: Boolean) {
        context.nomadDataStore.edit { it[mapVoiceGuidanceKey] = enabled }
    }

    suspend fun setMapAutoRerouteEnabled(enabled: Boolean) {
        context.nomadDataStore.edit { it[mapAutoRerouteKey] = enabled }
    }

    suspend fun setMapPipAutoEnterEnabled(enabled: Boolean) {
        context.nomadDataStore.edit { it[mapPipAutoEnterKey] = enabled }
    }

    suspend fun setMapWakeOnTurnEnabled(enabled: Boolean) {
        context.nomadDataStore.edit { it[mapWakeOnTurnKey] = enabled }
    }

    suspend fun setMapShowOfflineBordersEnabled(enabled: Boolean) {
        context.nomadDataStore.edit { it[mapShowOfflineBordersKey] = enabled }
    }

    suspend fun setMapWeatherAutoCacheEnabled(enabled: Boolean) {
        context.nomadDataStore.edit { it[mapWeatherAutoCacheKey] = enabled }
    }

    suspend fun setMapCustomTileLayersJson(json: String) {
        context.nomadDataStore.edit { it[mapCustomTileLayersKey] = json }
    }

    suspend fun setMapActiveCustomLayerId(layerId: String?) {
        context.nomadDataStore.edit { prefs ->
            if (layerId.isNullOrBlank()) prefs.remove(mapActiveCustomLayerIdKey)
            else prefs[mapActiveCustomLayerIdKey] = layerId
        }
    }

    suspend fun setIceProfileJson(json: String) {
        context.nomadDataStore.edit { it[iceProfileJsonKey] = json }
    }

    suspend fun setSafetyTimer(targetMs: Long, label: String, contact: String) {
        context.nomadDataStore.edit { prefs ->
            prefs[safetyTimerTargetMsKey] = targetMs
            prefs[safetyTimerLabelKey] = label.trim().take(80)
            prefs[safetyTimerContactKey] = contact.trim().take(40)
        }
    }

    suspend fun clearSafetyTimer() {
        context.nomadDataStore.edit { prefs ->
            prefs[safetyTimerTargetMsKey] = 0L
            prefs.remove(safetyTimerLabelKey)
        }
    }

    suspend fun setNightVisionEnabled(enabled: Boolean) {
        context.nomadDataStore.edit { it[nightVisionEnabledKey] = enabled }
    }

    suspend fun setExpeditionPowerModeEnabled(enabled: Boolean) {
        context.nomadDataStore.edit { it[expeditionPowerModeKey] = enabled }
    }

    suspend fun setCachedFx(json: String, updatedMs: Long) {
        context.nomadDataStore.edit { prefs ->
            prefs[cachedFxJsonKey] = json
            prefs[cachedFxUpdatedMsKey] = updatedMs
        }
    }

    suspend fun setWorldClockZonesJson(json: String) {
        context.nomadDataStore.edit { it[worldClockZonesJsonKey] = json }
    }
}
