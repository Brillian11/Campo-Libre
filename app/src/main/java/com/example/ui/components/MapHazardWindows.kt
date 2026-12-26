package com.example.ui.components

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cyclone
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocationSearching
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.GeoMath
import com.example.core.HazardAlertsClient
import com.example.core.HazardCategory
import com.example.core.HazardEvent
import com.example.core.HazardPrecautionGuide
import com.example.core.HazardPrecautionGuides
import com.example.core.NomadNotifications
import com.example.ui.theme.LocalMeasurementUnit
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

private val FireOrange = Color(0xFFFF5722)
private val CycloneMagenta = Color(0xFFEC4899)
private val TornadoRed = Color(0xFFEF4444)
private val SevereAmber = Color(0xFFF59E0B)
private val SafeGreen = Color(0xFF22C55E)

/**
 * Dedicated searchable Active Fires window opened from the trailing arrow button
 * inside the Map Overlays menu.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveFiresWindow(
    hazards: List<HazardEvent>,
    userLat: Double,
    userLon: Double,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onFocusHazard: (HazardEvent) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val unit = LocalMeasurementUnit.current
    var query by remember { mutableStateOf("") }

    val allFires = remember(hazards, userLat, userLon) {
        hazards.filter { it.category == HazardCategory.WILDFIRE }
            .sortedBy { GeoMath.haversineKm(userLat, userLon, it.latitude, it.longitude) }
    }
    val filteredFires = remember(allFires, query) {
        val q = query.trim().lowercase(Locale.US)
        if (q.isEmpty()) allFires
        else allFires.filter {
            it.title.lowercase(Locale.US).contains(q) ||
                it.id.lowercase(Locale.US).contains(q) ||
                GeoMath.formatCoord(it.latitude, it.longitude).lowercase(Locale.US).contains(q)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(FireOrange.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = FireOrange,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Active Fires",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "${filteredFires.size} of ${allFires.size} active wildfires · Nearest first",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = !isLoading,
                    modifier = Modifier.testTag("fires_window_refresh")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh fires")
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Active Fires window")
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Search fire name, region, or ID…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fires_search_input")
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredFires.isEmpty()) {
                    item {
                        HazardEmptyState(
                            icon = Icons.Rounded.LocalFireDepartment,
                            tint = FireOrange,
                            title = if (allFires.isEmpty()) "No active fires cached" else "No matching wildfires",
                            subtitle = if (allFires.isEmpty()) {
                                "Tap refresh when online to load NASA EONET wildfire detections."
                            } else {
                                "Try a shorter region name or clear the search bar."
                            }
                        )
                    }
                } else {
                    items(filteredFires, key = { it.id }) { fire ->
                        val distKm = GeoMath.haversineKm(userLat, userLon, fire.latitude, fire.longitude)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, FireOrange.copy(alpha = 0.40f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onFocusHazard(fire)
                                    onDismiss()
                                }
                                .testTag("fire_item_${fire.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = FireOrange,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = fire.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val magText = fire.magnitudeValue?.let { "${it.toInt()} ${fire.magnitudeUnit.orEmpty()}" }.orEmpty()
                                    val meta = listOf(
                                        GeoMath.formatDistance(distKm, unit),
                                        magText,
                                        HazardAlertsClient.formatIsoShort(fire.latestDateIso)
                                    ).filter { it.isNotBlank() && it != "—" }.joinToString(" · ")
                                    Text(
                                        text = meta,
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = GeoMath.formatCoord(fire.latitude, fire.longitude),
                                        fontFamily = MonoFontFamily,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.LocationSearching,
                                    contentDescription = "Fly to fire on map",
                                    tint = FireOrange,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Offline wildfire smoke & evacuation guide at the bottom of the list
                item {
                    Spacer(Modifier.height(4.dp))
                    val smokeGuide = HazardPrecautionGuides.all.first { it.id == "wildfire_smoke" }
                    PrecautionGuideCard(guide = smokeGuide, accent = FireOrange)
                }
            }
        }
    }
}

private enum class StormFilter(val label: String) {
    ALL("All"),
    CYCLONES("Cyclones"),
    TORNADOES("Tornadoes"),
    SEVERE("Severe")
}

/**
 * Extended searchable Tropical Systems & Severe Weather window featuring:
 * - Search bar & category filter chips
 * - Active alert level summary (Red/Warning, Orange/Watch, Green/Advisory)
 * - Chronological event schedule (start/expiry windows, categories, source badges)
 * - Built-in offline precaution guides for cyclones, tornadoes, and severe storms.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TropicalSystemsWindow(
    hazards: List<HazardEvent>,
    userLat: Double,
    userLon: Double,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onFocusHazard: (HazardEvent) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val unit = LocalMeasurementUnit.current
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(StormFilter.ALL) }
    var subscribedIds by remember { mutableStateOf(StormAlertSubscriptions.load(context)) }
    var pendingNotifyEvent by remember { mutableStateOf<HazardEvent?>(null) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val ev = pendingNotifyEvent
        pendingNotifyEvent = null
        if (granted && ev != null) {
            val next = subscribedIds + ev.id
            subscribedIds = next
            StormAlertSubscriptions.save(context, next)
            NomadNotifications.postAlert(
                context = context,
                idOffset = (ev.id.hashCode() and 0x7FFF) % 500,
                title = "Storm Alert Enabled",
                message = "You'll be notified of updates for ${ev.title}."
            )
        }
    }

    fun toggleSubscription(ev: HazardEvent) {
        if (ev.id in subscribedIds) {
            val next = subscribedIds - ev.id
            subscribedIds = next
            StormAlertSubscriptions.save(context, next)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NomadNotifications.hasNotificationPermission(context)
        ) {
            pendingNotifyEvent = ev
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            val next = subscribedIds + ev.id
            subscribedIds = next
            StormAlertSubscriptions.save(context, next)
            NomadNotifications.postAlert(
                context = context,
                idOffset = (ev.id.hashCode() and 0x7FFF) % 500,
                title = "Storm Alert Enabled",
                message = "You'll be notified of updates for ${ev.title}."
            )
        }
    }

    val allStorms = remember(hazards) {
        hazards.filter { it.category == HazardCategory.CYCLONE }
    }

    val filteredStorms = remember(allStorms, query, filter) {
        val q = query.trim().lowercase(Locale.US)
        allStorms.filter { ev ->
            val catMatch = when (filter) {
                StormFilter.ALL -> true
                StormFilter.TORNADOES -> ev.isTornado || ev.categoryLabel?.contains("tornado", ignoreCase = true) == true
                StormFilter.CYCLONES -> !ev.isTornado && (
                    ev.sourceName == "GDACS" ||
                        ev.title.contains("cyclone", ignoreCase = true) ||
                        ev.title.contains("hurricane", ignoreCase = true) ||
                        ev.title.contains("typhoon", ignoreCase = true) ||
                        ev.title.contains("tropical", ignoreCase = true)
                    )
                StormFilter.SEVERE -> !ev.isTornado && ev.sourceName == "NWS" &&
                    ev.categoryLabel?.contains("thunderstorm", ignoreCase = true) == true
            }
            val queryMatch = q.isEmpty() ||
                ev.title.lowercase(Locale.US).contains(q) ||
                ev.categoryLabel?.lowercase(Locale.US)?.contains(q) == true ||
                ev.summary?.lowercase(Locale.US)?.contains(q) == true ||
                ev.sourceName.lowercase(Locale.US).contains(q)
            catMatch && queryMatch
        }
    }

    // Separate into Active Now (pinned top), Upcoming (chronological date order), and Recent Archive
    val nowMs = remember { System.currentTimeMillis() }
    val (activeStorms, upcomingStorms, archiveStorms) = remember(filteredStorms, nowMs, userLat, userLon) {
        val active = mutableListOf<HazardEvent>()
        val upcoming = mutableListOf<HazardEvent>()
        val archive = mutableListOf<HazardEvent>()
        for (ev in filteredStorms) {
            val startMs = parseEventEpochMs(ev.scheduleStartIso ?: ev.trackPoints.firstOrNull()?.dateIso ?: ev.latestDateIso)
            val endMs = parseEventEpochMs(ev.scheduleEndIso ?: ev.trackPoints.lastOrNull()?.dateIso)
            when {
                startMs != null && startMs > nowMs -> upcoming.add(ev)
                endMs != null && endMs < nowMs - 2 * 3_600_000L -> archive.add(ev)
                else -> active.add(ev)
            }
        }
        active.sortBy { GeoMath.haversineKm(userLat, userLon, it.latitude, it.longitude) }
        // Upcoming sorted strictly by start date ascending (chronological, NOT impact order)
        upcoming.sortBy {
            parseEventEpochMs(it.scheduleStartIso ?: it.trackPoints.firstOrNull()?.dateIso ?: it.latestDateIso)
                ?: Long.MAX_VALUE
        }
        archive.sortByDescending {
            parseEventEpochMs(it.scheduleStartIso ?: it.latestDateIso) ?: 0L
        }
        Triple(active, upcoming, archive)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(CycloneMagenta.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cyclone,
                        contentDescription = null,
                        tint = CycloneMagenta,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = "Tropical & Severe Events",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onRefresh,
                    enabled = !isLoading,
                    modifier = Modifier.testTag("tropical_window_refresh")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh storm alerts")
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Tropical Systems window")
                }
            }

            // Search bar (clean, no placeholder text)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search events") },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tropical_search_input")
            )

            // Filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StormFilter.entries.forEach { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f.label, maxLines = 1) },
                        modifier = Modifier.testTag("tropical_filter_${f.name.lowercase(Locale.US)}")
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Pinned Active Now section
                if (activeStorms.isNotEmpty()) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = null,
                                tint = TornadoRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Active Now (${activeStorms.size})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = TornadoRed
                            )
                        }
                    }
                    items(activeStorms, key = { "active_${it.id}" }) { ev ->
                        val distKm = GeoMath.haversineKm(userLat, userLon, ev.latitude, ev.longitude)
                        StormScheduleCard(
                            event = ev,
                            distanceLabel = GeoMath.formatDistance(distKm, unit),
                            isPinnedActive = true,
                            isAlertSubscribed = ev.id in subscribedIds,
                            onViewOnMap = {
                                onFocusHazard(ev)
                                onDismiss()
                            },
                            onToggleNotify = { toggleSubscription(ev) },
                            onClick = {
                                onFocusHazard(ev)
                                onDismiss()
                            }
                        )
                    }
                }

                // Upcoming Events in chronological date order
                if (upcomingStorms.isNotEmpty()) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = if (activeStorms.isNotEmpty()) 4.dp else 0.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = CycloneMagenta,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Upcoming Events (${upcomingStorms.size}) · By date",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = CycloneMagenta
                            )
                        }
                    }
                    items(upcomingStorms, key = { "upcoming_${it.id}" }) { ev ->
                        val distKm = GeoMath.haversineKm(userLat, userLon, ev.latitude, ev.longitude)
                        StormScheduleCard(
                            event = ev,
                            distanceLabel = GeoMath.formatDistance(distKm, unit),
                            isPinnedActive = false,
                            isAlertSubscribed = ev.id in subscribedIds,
                            onViewOnMap = {
                                onFocusHazard(ev)
                                onDismiss()
                            },
                            onToggleNotify = { toggleSubscription(ev) },
                            onClick = {
                                onFocusHazard(ev)
                                onDismiss()
                            }
                        )
                    }
                }

                // Recent / Past feed events (sorted newest first)
                if (archiveStorms.isNotEmpty()) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Recent Events (${archiveStorms.size}) · By date",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(archiveStorms, key = { "archive_${it.id}" }) { ev ->
                        val distKm = GeoMath.haversineKm(userLat, userLon, ev.latitude, ev.longitude)
                        StormScheduleCard(
                            event = ev,
                            distanceLabel = GeoMath.formatDistance(distKm, unit),
                            isPinnedActive = false,
                            isAlertSubscribed = ev.id in subscribedIds,
                            onViewOnMap = {
                                onFocusHazard(ev)
                                onDismiss()
                            },
                            onToggleNotify = { toggleSubscription(ev) },
                            onClick = {
                                onFocusHazard(ev)
                                onDismiss()
                            }
                        )
                    }
                }

                if (filteredStorms.isEmpty()) {
                    item {
                        HazardEmptyState(
                            icon = Icons.Rounded.Cyclone,
                            tint = CycloneMagenta,
                            title = if (allStorms.isEmpty()) "No active tropical/severe alerts" else "No events match filter",
                            subtitle = "Live feeds check NASA EONET, GDACS cyclones & NOAA/NWS alerts. Safety guides below remain available offline."
                        )
                    }
                }

                item {
                    Spacer(Modifier.height(4.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = SafeGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Offline Precaution Guides",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }

                items(
                    HazardPrecautionGuides.all.filter { it.id != "wildfire_smoke" },
                    key = { it.id }
                ) { guide ->
                    val accent = when (guide.id) {
                        "tornado" -> TornadoRed
                        "cyclone" -> CycloneMagenta
                        else -> SevereAmber
                    }
                    PrecautionGuideCard(guide = guide, accent = accent)
                }

                // Standardized 5-Category Force Scale Guide at the end of the page
                item {
                    Spacer(Modifier.height(4.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Spacer(Modifier.height(6.dp))
                    StormCategoryGuideSection()
                }

                item {
                    Text(
                        text = "Sources: NASA EONET, GDACS Global Alerts, NOAA/NWS Active Alerts. Built-in guides work 100% offline.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StormScheduleCard(
    event: HazardEvent,
    distanceLabel: String,
    isPinnedActive: Boolean,
    isAlertSubscribed: Boolean,
    onViewOnMap: () -> Unit,
    onToggleNotify: () -> Unit,
    onClick: () -> Unit
) {
    val force = remember(event) { classifyStormForce(event) }
    val accent = force?.color ?: when {
        event.isTornado || event.alertLevel.equals("Red", true) || event.alertLevel.equals("Warning", true) -> TornadoRed
        event.alertLevel.equals("Orange", true) || event.alertLevel.equals("Watch", true) -> SevereAmber
        else -> CycloneMagenta
    }
    val icon = when {
        event.isTornado -> Icons.Rounded.Warning
        event.sourceName == "NWS" && event.categoryLabel?.contains("thunderstorm", true) == true -> Icons.Rounded.Thunderstorm
        else -> Icons.Rounded.Cyclone
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(if (isPinnedActive) 1.5.dp else 1.dp, accent.copy(alpha = if (isPinnedActive) 0.72f else 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("storm_item_${event.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                // Standardized 5-Category Force badge
                if (force != null) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = force.color.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, force.color.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = force.badgeLabel,
                            fontFamily = MonoFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = force.color,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            maxLines = 1
                        )
                    }
                }
            }

            // Crisp single-line metadata: force speed/damage + source + distance
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val forceText = force?.let { "${it.windMph} mph · ${it.damageLabel}" }
                    ?: event.categoryLabel?.take(28)
                    ?: if (event.isTornado) "Tornado" else "Tropical System"
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Text(
                        text = forceText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = listOf(event.sourceName, distanceLabel).joinToString(" · "),
                    fontFamily = MonoFontFamily,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            // Schedule / Track window
            val startStr = HazardAlertsClient.formatIsoShort(event.scheduleStartIso ?: event.trackPoints.firstOrNull()?.dateIso ?: event.latestDateIso)
            val endStr = HazardAlertsClient.formatIsoShort(event.scheduleEndIso ?: event.trackPoints.lastOrNull()?.dateIso)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = buildString {
                        append(startStr)
                        if (endStr != "—" && endStr != startStr) append(" → $endStr")
                        if (event.trackPoints.size >= 2) append(" · ${event.trackPoints.size} pts")
                    },
                    fontFamily = MonoFontFamily,
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            event.summary?.let { summary ->
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Action row: "View on Map" for active events, Bell notification toggle for upcoming/all
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isPinnedActive) {
                    FilledTonalButton(
                        onClick = onViewOnMap,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = accent.copy(alpha = 0.20f),
                            contentColor = accent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(36.dp)
                            .testTag("storm_view_map_${event.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Map,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "View on Map",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                } else {
                    Text(
                        text = GeoMath.formatCoord(event.latitude, event.longitude),
                        fontFamily = MonoFontFamily,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 1
                    )
                }
                Spacer(Modifier.weight(1f))
                if (!isPinnedActive) {
                    IconButton(
                        onClick = onToggleNotify,
                        modifier = Modifier.testTag("storm_notify_bell_${event.id}")
                    ) {
                        Icon(
                            imageVector = if (isAlertSubscribed) Icons.Rounded.NotificationsActive else Icons.Outlined.Notifications,
                            contentDescription = if (isAlertSubscribed) "Disable alert notifications" else "Notify on event updates",
                            tint = if (isAlertSubscribed) Color(0xFFFBBF24) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrecautionGuideCard(
    guide: HazardPrecautionGuide,
    accent: Color
) {
    var expanded by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { expanded = !expanded }
            .testTag("precaution_guide_${guide.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = guide.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = guide.severityHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse guide" else "Expand guide",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    guide.steps.forEach { step ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(14.dp)
                            )
                            Text(
                                text = step,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HazardEmptyState(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint.copy(alpha = 0.7f), modifier = Modifier.size(30.dp))
            Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private data class StormForceCategory(
    val categoryNumber: Int?,
    val badgeLabel: String,
    val windMph: Int,
    val damageLabel: String,
    val color: Color
)

private data class StormScaleRow(
    val number: Int,
    val windMphRange: String,
    val windKmhRange: String,
    val damageLabel: String,
    val color: Color,
    val explanation: String
)

private val StormScaleGuideRows = listOf(
    StormScaleRow(
        number = 1,
        windMphRange = "74–95 mph",
        windKmhRange = "119–153 km/h",
        damageLabel = "SOME",
        color = Color(0xFF10B981),
        explanation = "Very dangerous winds can damage roofs, gutters, and siding. Large tree branches may snap and cause scattered power outages."
    ),
    StormScaleRow(
        number = 2,
        windMphRange = "96–110 mph",
        windKmhRange = "154–177 km/h",
        damageLabel = "EXTENSIVE",
        color = Color(0xFFEAB308),
        explanation = "Extremely dangerous winds cause major roof damage, uproot shallow-rooted trees, block roads, and trigger multi-day power loss."
    ),
    StormScaleRow(
        number = 3,
        windMphRange = "111–129 mph",
        windKmhRange = "178–208 km/h",
        damageLabel = "DEVASTATING",
        color = Color(0xFFF97316),
        explanation = "Well-built homes can lose roofs and decking. Many trees snap or uproot, and electricity and water may be unavailable for days to weeks."
    ),
    StormScaleRow(
        number = 4,
        windMphRange = "130–156 mph",
        windKmhRange = "209–251 km/h",
        damageLabel = "CATASTROPHIC",
        color = Color(0xFFEF4444),
        explanation = "Severe structural damage to exterior walls and roofs. Most trees and power poles fall, isolating affected areas for weeks or months."
    ),
    StormScaleRow(
        number = 5,
        windMphRange = "157+ mph",
        windKmhRange = "252+ km/h",
        damageLabel = "CATASTROPHIC",
        color = Color(0xFFC026D3),
        explanation = "A high percentage of framed homes will be destroyed with total roof failure and wall collapse. Areas may be uninhabitable for weeks or months."
    )
)

@Composable
private fun StormCategoryGuideSection() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("storm_category_guide_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "5-Category Wind & Damage Scale",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
        )
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CAT",
                        fontFamily = MonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(42.dp)
                    )
                    Text(
                        text = "WIND SPEED",
                        fontFamily = MonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "DAMAGE",
                        fontFamily = MonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StormScaleGuideRows.forEachIndexed { index, row ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(row.color.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(row.color),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = row.number.toString(),
                                    fontFamily = MonoFontFamily,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (row.number == 2) Color(0xFF1A1A1A) else Color.White
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.windMphRange,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = row.windKmhRange,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = row.damageLabel,
                                fontFamily = MonoFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = row.color
                            )
                        }
                        Text(
                            text = row.explanation,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                        )
                    }
                    if (index < StormScaleGuideRows.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

private val WIND_TEXT_REGEX = Regex("""(\d+(?:\.\d+)?)\s*(km/h|kph|mph|kts?|knots?|m/s)""", RegexOption.IGNORE_CASE)

private fun classifyStormForce(event: HazardEvent): StormForceCategory? {
    val rawSpeedMph: Double? = run {
        val mag = event.magnitudeValue
        val unit = event.magnitudeUnit?.lowercase(Locale.US).orEmpty()
        if (mag != null && mag > 0.0 && unit.isNotBlank()) {
            val converted = when {
                unit.contains("km") || unit.contains("kph") -> mag / 1.60934
                unit.contains("kt") || unit.contains("knot") -> mag * 1.15078
                unit.contains("m/s") -> mag * 2.23694
                unit.contains("mph") -> mag
                else -> null
            }
            if (converted != null) return@run converted
        }
        val combined = listOfNotNull(event.categoryLabel, event.summary, event.title).joinToString(" ")
        val m = WIND_TEXT_REGEX.find(combined) ?: return@run null
        val v = m.groupValues[1].toDoubleOrNull() ?: return@run null
        when (m.groupValues[2].lowercase(Locale.US)) {
            "km/h", "kph" -> v / 1.60934
            "kt", "kts", "knot", "knots" -> v * 1.15078
            "m/s" -> v * 2.23694
            else -> v
        }
    }
    val mph = rawSpeedMph?.roundToInt() ?: return null
    return when {
        mph >= 157 -> StormForceCategory(5, "CAT 5", mph, "CATASTROPHIC", Color(0xFFC026D3))
        mph >= 130 -> StormForceCategory(4, "CAT 4", mph, "CATASTROPHIC", Color(0xFFEF4444))
        mph >= 111 -> StormForceCategory(3, "CAT 3", mph, "DEVASTATING", Color(0xFFF97316))
        mph >= 96 -> StormForceCategory(2, "CAT 2", mph, "EXTENSIVE", Color(0xFFEAB308))
        mph >= 74 -> StormForceCategory(1, "CAT 1", mph, "SOME", Color(0xFF10B981))
        mph >= 39 -> StormForceCategory(null, "TS", mph, "STORM", Color(0xFF38BDF8))
        else -> StormForceCategory(null, "TD", mph, "DEPRESSION", Color(0xFF94A3B8))
    }
}

private fun parseEventEpochMs(iso: String?): Long? {
    if (iso.isNullOrBlank()) return null
    val cleaned = iso.trim().replace(" ", "T").substringBefore('.').removeSuffix("Z")
    val core = cleaned.take(19)
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd'T'HH:mm",
        "yyyy-MM-dd"
    )
    for (p in patterns) {
        val candidate = if (p.length <= core.length) core.take(p.length.coerceAtMost(core.length)) else core
        val parsed = runCatching {
            SimpleDateFormat(p, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = true
            }.parse(candidate)?.time
        }.getOrNull()
        if (parsed != null) return parsed
    }
    return null
}

private object StormAlertSubscriptions {
    private const val PREFS_NAME = "nomad_storm_alerts"
    private const val KEY_IDS = "subscribed_event_ids"

    fun load(context: Context): Set<String> =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_IDS, emptySet())
            ?.toSet() ?: emptySet()

    fun save(context: Context, ids: Set<String>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_IDS, ids)
            .apply()
    }
}
