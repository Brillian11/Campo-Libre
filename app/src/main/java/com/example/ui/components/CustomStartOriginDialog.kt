package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CustomRouteOrigin
import com.example.core.GeoMath
import com.example.core.MapTools
import com.example.core.OnlinePlaceGeocoder
import com.example.core.OnlinePlaceHit
import com.example.core.TempSearchPin
import com.example.data.db.FieldPinEntity
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import kotlinx.coroutines.delay

@Composable
fun CustomStartOriginDialog(
    currentCustomOrigin: CustomRouteOrigin?,
    hasLiveGps: Boolean,
    pins: List<FieldPinEntity>,
    droppedPin: TempSearchPin?,
    onSelectLiveGps: () -> Unit,
    onPickOnMap: () -> Unit,
    onSelectOrigin: (CustomRouteOrigin) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<OnlinePlaceHit>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    val parsedCoord = remember(query) { MapTools.parseCoordinates(query) }

    LaunchedEffect(query, parsedCoord) {
        if (query.trim().length < 3 || parsedCoord != null) {
            searchResults = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        delay(380L)
        isSearching = true
        val res = OnlinePlaceGeocoder.search(query.trim())
        searchResults = res.getOrDefault(emptyList())
        isSearching = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose Starting Point") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Live GPS row
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (currentCustomOrigin == null) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (currentCustomOrigin == null) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onSelectLiveGps()
                            onDismiss()
                        }
                        .testTag("origin_pick_live_gps")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.MyLocation,
                            contentDescription = null,
                            tint = if (hasLiveGps) NomadTheme.colors.ok else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Your location (Live GPS)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = if (hasLiveGps) "Use real-time GPS fix" else "Uses map center until GPS locks",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Pick directly on map
                OutlinedButton(
                    onClick = {
                        onPickOnMap()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("origin_pick_on_map")
                ) {
                    Icon(Icons.Rounded.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Tap on map to set start")
                }

                // Search input
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search place or coordinates") },
                    singleLine = true,
                    leadingIcon = {
                        if (isSearching) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("origin_search_input")
                )

                // Results list
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (parsedCoord != null) {
                        item(key = "parsed_coord") {
                            OriginOptionRow(
                                title = "Coordinate",
                                subtitle = parsedCoord.formatted,
                                onClick = {
                                    onSelectOrigin(
                                        CustomRouteOrigin(
                                            name = parsedCoord.formatted,
                                            latitude = parsedCoord.latitude,
                                            longitude = parsedCoord.longitude
                                        )
                                    )
                                    onDismiss()
                                }
                            )
                        }
                    }

                    if (searchResults.isNotEmpty()) {
                        items(searchResults, key = { "geo_${it.latitude}_${it.longitude}" }) { hit ->
                            OriginOptionRow(
                                title = hit.shortName,
                                subtitle = hit.subtitle,
                                onClick = {
                                    onSelectOrigin(
                                        CustomRouteOrigin(
                                            name = hit.shortName,
                                            latitude = hit.latitude,
                                            longitude = hit.longitude
                                        )
                                    )
                                    onDismiss()
                                }
                            )
                        }
                    } else if (query.isBlank()) {
                        if (droppedPin != null) {
                            item(key = "dropped_pin") {
                                OriginOptionRow(
                                    title = droppedPin.name,
                                    subtitle = "Dropped pin · ${GeoMath.formatCoord(droppedPin.latitude, droppedPin.longitude)}",
                                    onClick = {
                                        onSelectOrigin(
                                            CustomRouteOrigin(
                                                name = droppedPin.name,
                                                latitude = droppedPin.latitude,
                                                longitude = droppedPin.longitude
                                            )
                                        )
                                        onDismiss()
                                    }
                                )
                            }
                        }
                        if (pins.isNotEmpty()) {
                            item(key = "saved_hdr") {
                                Column {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 4.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                    Text(
                                        text = "SAVED WAYPOINTS",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            items(
                                items = pins.take(8),
                                key = { "pin_${it.id}" }
                            ) { pin ->
                                OriginOptionRow(
                                    title = pin.name,
                                    subtitle = "${pin.category} · ${GeoMath.formatCoord(pin.latitude, pin.longitude)}",
                                    onClick = {
                                        onSelectOrigin(
                                            CustomRouteOrigin(
                                                name = pin.name,
                                                latitude = pin.latitude,
                                                longitude = pin.longitude
                                            )
                                        )
                                        onDismiss()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun OriginOptionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Rounded.Place,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
