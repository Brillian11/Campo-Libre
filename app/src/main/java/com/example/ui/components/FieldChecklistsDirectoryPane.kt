package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocalPhone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.core.CountryEmergencyCatalog
import com.example.core.CountryEmergencyEntry
import com.example.core.EmergencyCommsHelper
import com.example.data.db.ChecklistGroupEntity
import com.example.data.db.ChecklistItemEntity
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme

@Composable
fun ChecklistsDirectoryPane(
    groups: List<ChecklistGroupEntity>,
    items: List<ChecklistItemEntity>,
    onToggleItem: (ChecklistItemEntity) -> Unit,
    onAddItem: (groupId: Long, label: String, isCritical: Boolean) -> Unit,
    onAddGroup: (title: String, category: String) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onDeleteGroup: (Long) -> Unit,
    onResetGroup: (Long) -> Unit
) {
    var activeSubTab by remember { mutableIntStateOf(0) } // 0 = Checklists, 1 = Global Emergency Numbers
    var selectedGroupId by remember(groups) { mutableStateOf<Long?>(null) }
    var showNewGroupDialog by remember { mutableStateOf(false) }
    var addItemTargetGroupId by remember { mutableStateOf<Long?>(null) }
    var directoryQuery by remember { mutableStateOf("") }

    val effectiveGroupId = selectedGroupId?.takeIf { id -> groups.any { it.id == id } } ?: groups.firstOrNull()?.id

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("checklists_directory_pane"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = activeSubTab == 0,
                    onClick = { activeSubTab = 0 },
                    leadingIcon = { Icon(Icons.Rounded.Checklist, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    label = { Text("Gear & Field Kits") },
                    modifier = Modifier.weight(1f).testTag("tab_checklists")
                )
                FilterChip(
                    selected = activeSubTab == 1,
                    onClick = { activeSubTab = 1 },
                    leadingIcon = { Icon(Icons.Rounded.LocalPhone, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    label = { Text("Emergency Dial (65)") },
                    modifier = Modifier.weight(1f).testTag("tab_emergency_numbers")
                )
            }
        }

        if (activeSubTab == 0) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Preparedness Checklists",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    OutlinedButton(
                        onClick = { showNewGroupDialog = true },
                        modifier = Modifier.testTag("new_checklist_group_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("New Kit")
                    }
                }
            }

            if (groups.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        groups.forEach { group ->
                            val groupItems = items.filter { it.groupId == group.id }
                            val doneCount = groupItems.count { it.isChecked }
                            val totalCount = groupItems.size
                            val selected = group.id == effectiveGroupId
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedGroupId = group.id }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = group.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = "$doneCount / $totalCount",
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { if (totalCount == 0) 0f else doneCount.toFloat() / totalCount },
                                        modifier = Modifier.fillMaxWidth().height(5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val activeGroup = groups.firstOrNull { it.id == effectiveGroupId }
            if (activeGroup != null) {
                val activeItems = items.filter { it.groupId == activeGroup.id }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${activeGroup.title} Items",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = { addItemTargetGroupId = activeGroup.id }) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add checklist item")
                            }
                            IconButton(onClick = { onResetGroup(activeGroup.id) }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Reset checklist items")
                            }
                            if (!activeGroup.isBuiltIn) {
                                IconButton(onClick = { onDeleteGroup(activeGroup.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete custom kit")
                                }
                            }
                        }
                    }
                }

                items(activeItems, key = { it.id }) { item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleItem(item) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = item.isChecked,
                                onCheckedChange = { onToggleItem(item) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                    color = if (item.isChecked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                )
                                if (item.isCritical) {
                                    Text(
                                        text = "CRITICAL GEAR",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            IconButton(onClick = { onDeleteItem(item.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete item",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        } else {
            item {
                OutlinedTextField(
                    value = directoryQuery,
                    onValueChange = { directoryQuery = it },
                    label = { Text("Search 65 countries or region (e.g. Indonesia, Japan, 112)") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("emergency_directory_search_input")
                )
            }

            val q = directoryQuery.trim().lowercase()
            val matches = CountryEmergencyCatalog.ALL.filter {
                q.isEmpty() || it.country.lowercase().contains(q) ||
                    it.region.lowercase().contains(q) ||
                    it.iso2.lowercase() == q ||
                    it.specialNotes.lowercase().contains(q)
            }

            items(matches, key = { it.iso2 }) { entry ->
                CountryEmergencyCard(entry)
            }
        }
    }

    if (showNewGroupDialog) {
        var title by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewGroupDialog = false },
            title = { Text("New Checklist Kit") },
            text = {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Kit Name (e.g. Monsoon Med Pack)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) onAddGroup(title, "CUSTOM")
                    showNewGroupDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewGroupDialog = false }) { Text("Cancel") }
            }
        )
    }

    addItemTargetGroupId?.let { groupId ->
        var label by remember { mutableStateOf("") }
        var isCritical by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { addItemTargetGroupId = null },
            title = { Text("Add Checklist Item") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Item Description") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { isCritical = !isCritical }
                    ) {
                        Checkbox(checked = isCritical, onCheckedChange = { isCritical = it })
                        Text("Mark as Critical Item")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (label.isNotBlank()) onAddItem(groupId, label, isCritical)
                    addItemTargetGroupId = null
                }) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { addItemTargetGroupId = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CountryEmergencyCard(entry: CountryEmergencyEntry) {
    val context = LocalContext.current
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${entry.country} (${entry.iso2})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "${entry.region} · Dial ${entry.dialingCode} · Plug ${entry.plugTypes} (${entry.voltage})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DialPill("Police", entry.police, Modifier.weight(1f)) {
                    EmergencyCommsHelper.launchDialer(context, entry.police.substringBefore("/").trim())
                }
                DialPill("Ambulance", entry.ambulance, Modifier.weight(1f)) {
                    EmergencyCommsHelper.launchDialer(context, entry.ambulance.substringBefore("/").trim())
                }
                DialPill("Fire", entry.fire, Modifier.weight(1f)) {
                    EmergencyCommsHelper.launchDialer(context, entry.fire.substringBefore("/").trim())
                }
            }
            if (entry.specialNotes.isNotBlank()) {
                Text(
                    text = entry.specialNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = NomadTheme.colors.info
                )
            }
        }
    }
}

@Composable
private fun DialPill(
    label: String,
    number: String,
    modifier: Modifier = Modifier,
    onDial: () -> Unit
) {
    OutlinedButton(
        onClick = onDial,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
        modifier = modifier
    ) {
        Icon(Icons.Rounded.Call, contentDescription = "Dial $label $number", modifier = Modifier.size(14.dp))
        Spacer(Modifier.size(4.dp))
        Text(
            text = "$label\n$number",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = MonoFontFamily
        )
    }
}
