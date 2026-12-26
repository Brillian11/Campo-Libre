package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.FieldToolkitMath
import com.example.core.GpsFix
import com.example.core.SitrepExportBuilder
import com.example.data.db.FieldSitrepEntity
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SITREP_CATEGORIES = listOf("SAR", "MEDICAL", "HAZARD", "INFRASTRUCTURE", "SHELTER", "SUPPLY")
private val SITREP_SEVERITIES = listOf("LOW", "MODERATE", "HIGH", "CRITICAL")
private val SITREP_STATUSES = listOf("OPEN", "ASSISTED", "RESOLVED")

@Composable
fun SitrepLogPane(
    sitreps: List<FieldSitrepEntity>,
    gpsFix: GpsFix?,
    gpsLocation: Pair<Double, Double>?,
    onSaveSitrep: (
        title: String,
        category: String,
        severity: String,
        peopleAffected: Int,
        lat: Double,
        lon: Double,
        notes: String,
        alsoDropPin: Boolean
    ) -> Unit,
    onUpdateStatus: (id: Long, status: String) -> Unit,
    onDeleteSitrep: (FieldSitrepEntity) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var statusFilter by remember { mutableStateOf("ALL") }
    var showCreateDialog by remember { mutableStateOf(false) }

    val filtered = remember(sitreps, statusFilter) {
        if (statusFilter == "ALL") sitreps else sitreps.filter { it.status == statusFilter }
    }
    val openCount = remember(sitreps) { sitreps.count { it.status == "OPEN" } }
    val criticalCount = remember(sitreps) { sitreps.count { it.severity == "CRITICAL" && it.status != "RESOLVED" } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("sitrep_log_pane"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Field SITREP & Incident Log",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "${sitreps.size} total · $openCount open · $criticalCount critical",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { showCreateDialog = true },
                            modifier = Modifier.testTag("new_sitrep_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Log")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple("CSV", "text/csv", "sitreps.csv"),
                            Triple("GeoJSON", "application/geo+json", "sitreps.geojson"),
                            Triple("Markdown", "text/markdown", "sitreps.md")
                        ).forEach { (label, mime, fname) ->
                            OutlinedButton(
                                onClick = {
                                    if (sitreps.isEmpty()) {
                                        onNotify("Log at least one SITREP before exporting")
                                        return@OutlinedButton
                                    }
                                    val body = when (label) {
                                        "CSV" -> SitrepExportBuilder.toCsv(sitreps)
                                        "GeoJSON" -> SitrepExportBuilder.toGeoJson(sitreps)
                                        else -> SitrepExportBuilder.toMarkdown(sitreps)
                                    }
                                    SitrepExportBuilder.shareExportFile(context, fname, mime, body)
                                        .onFailure { onNotify("Export failed: ${it.message}") }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_sitrep_${label.lowercase()}_button")
                            ) {
                                Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text(label)
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (listOf("ALL") + SITREP_STATUSES).forEach { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = st },
                        label = { Text(st) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ReportProblem,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "No SITREP entries yet",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "Log hazards, casualties, road blocks or shelter capacities offline with automatic GPS + MGRS coordinates.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                SitrepItemCard(
                    sitrep = item,
                    onCycleStatus = {
                        val next = when (item.status) {
                            "OPEN" -> "ASSISTED"
                            "ASSISTED" -> "RESOLVED"
                            else -> "OPEN"
                        }
                        onUpdateStatus(item.id, next)
                    },
                    onDelete = { onDeleteSitrep(item) }
                )
            }
        }
    }

    if (showCreateDialog) {
        CreateSitrepDialog(
            gpsFix = gpsFix,
            gpsLocation = gpsLocation,
            onSave = { title, cat, sev, people, lat, lon, notes, dropPin ->
                onSaveSitrep(title, cat, sev, people, lat, lon, notes, dropPin)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }
}

@Composable
private fun SitrepItemCard(
    sitrep: FieldSitrepEntity,
    onCycleStatus: () -> Unit,
    onDelete: () -> Unit
) {
    val sevColor = when (sitrep.severity) {
        "CRITICAL" -> MaterialTheme.colorScheme.error
        "HIGH" -> NomadTheme.colors.warn
        "MODERATE" -> NomadTheme.colors.info
        else -> NomadTheme.colors.ok
    }
    val dateStr = remember(sitrep.createdAtMs) {
        SimpleDateFormat("MMM dd · HH:mm", Locale.US).format(Date(sitrep.createdAtMs))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = sevColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = sitrep.severity,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = sevColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = sitrep.category,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = sitrep.status == "RESOLVED",
                        onClick = onCycleStatus,
                        label = { Text(sitrep.status) }
                    )
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete SITREP",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                text = sitrep.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            if (sitrep.notes.isNotBlank()) {
                Text(
                    text = sitrep.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = sitrep.mgrs.ifBlank {
                            String.format(Locale.US, "%.4f, %.4f", sitrep.latitude, sitrep.longitude)
                        },
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Text(
                    text = if (sitrep.peopleAffected > 0) "${sitrep.peopleAffected} ppl · $dateStr" else dateStr,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateSitrepDialog(
    gpsFix: GpsFix?,
    gpsLocation: Pair<Double, Double>?,
    onSave: (
        title: String,
        category: String,
        severity: String,
        peopleAffected: Int,
        lat: Double,
        lon: Double,
        notes: String,
        alsoDropPin: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("HAZARD") }
    var severity by remember { mutableStateOf("MODERATE") }
    var people by remember { mutableIntStateOf(0) }
    var notes by remember { mutableStateOf("") }
    var dropPin by remember { mutableStateOf(true) }

    val lat = gpsFix?.latitude ?: gpsLocation?.first ?: 0.0
    val lon = gpsFix?.longitude ?: gpsLocation?.second ?: 0.0
    val mgrs = remember(lat, lon) { FieldToolkitMath.toMgrs(lat, lon) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Field SITREP") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Summary Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sitrep_title_input")
                )
                Text("Category", style = MaterialTheme.typography.labelSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SITREP_CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                Text("Severity", style = MaterialTheme.typography.labelSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SITREP_SEVERITIES.forEach { sev ->
                        FilterChip(
                            selected = severity == sev,
                            onClick = { severity = sev },
                            label = { Text(sev) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("People Affected", style = MaterialTheme.typography.bodyMedium)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = { if (people > 0) people-- }) { Text("-") }
                        Text("$people", fontFamily = MonoFontFamily, style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = { people++ }) { Text("+") }
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Field Observations / Needs") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sitrep_notes_input")
                )
                Text(
                    text = "Pos: ${String.format(Locale.US, "%.5f, %.5f", lat, lon)} ($mgrs)",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { dropPin = !dropPin }
                ) {
                    Checkbox(checked = dropPin, onCheckedChange = { dropPin = it })
                    Text("Also drop Hazard/Waypoint Pin on Map")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, category, severity, people, lat, lon, notes, dropPin) },
                modifier = Modifier.testTag("save_sitrep_confirm_button")
            ) {
                Text("Save Log")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
