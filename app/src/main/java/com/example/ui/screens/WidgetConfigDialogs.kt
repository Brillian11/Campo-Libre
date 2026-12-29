package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.PinDrop
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.FieldToolkitMath
import com.example.data.db.FieldPinEntity
import com.example.data.db.KnowledgeDocEntity
import com.example.data.db.PackEntryEntity
import com.example.ui.components.FieldToolId
import com.example.widgets.WidgetPreferences
import com.example.widgets.WidgetSnapshotStore

@Composable
fun WidgetPinsConfigDialog(
    pins: List<FieldPinEntity>,
    initialSelectedIds: List<Long>,
    onDismiss: () -> Unit,
    onSave: (List<Long>) -> Unit
) {
    val selected = remember(initialSelectedIds) {
        mutableStateListOf<Long>().apply { addAll(initialSelectedIds) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.PinDrop, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Map Widget Pins")
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (pins.isEmpty()) {
                        "No pinned locations yet. Drop a pin on the Map tab to feature it on your widget."
                    } else {
                        "Choose up to 3 pinned locations to show on the Navigation & Map widget."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (pins.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(pins, key = { it.id }) { pin ->
                            val isChecked = pin.id in selected
                            val canToggle = isChecked || selected.size < 3
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isChecked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = canToggle) {
                                        if (isChecked) selected.remove(pin.id)
                                        else if (selected.size < 3) selected.add(pin.id)
                                    }
                                    .testTag("widget_pin_option_${pin.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        enabled = canToggle,
                                        onCheckedChange = { checked ->
                                            if (checked && selected.size < 3 && pin.id !in selected) {
                                                selected.add(pin.id)
                                            } else if (!checked) {
                                                selected.remove(pin.id)
                                            }
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pin.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${pin.category} · ${FieldToolkitMath.formatDecimalDegrees(pin.latitude, pin.longitude)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selected.toList()) },
                modifier = Modifier.testTag("widget_pins_save_btn")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (selected.isNotEmpty()) {
                    TextButton(onClick = { selected.clear() }) { Text("Auto") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun WidgetToolsConfigDialog(
    initialToolIds: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    val slots = remember(initialToolIds) {
        mutableStateListOf<String>().apply {
            addAll(WidgetSnapshotStore.normalizeToolIds(initialToolIds))
        }
    }
    var activeSlot by remember { mutableIntStateOf(0) }

    val allChoices = remember {
        buildList {
            FieldToolId.entries.forEach { add(it.name to it.title) }
            add(WidgetPreferences.TOOL_ID_ALL to "All Tools Hub")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Construction, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Manage Widget Tools")
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Tap a slot below, then pick which tool should appear there on the widget.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    slots.forEachIndexed { idx, tid ->
                        FilterChip(
                            selected = activeSlot == idx,
                            onClick = { activeSlot = idx },
                            label = {
                                Text(
                                    text = "${idx + 1}: ${WidgetSnapshotStore.resolveToolShortLabel(tid)}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("widget_tool_slot_$idx")
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(allChoices, key = { it.first }) { (id, label) ->
                        val isChosen = slots.getOrNull(activeSlot) == id
                        val toolMeta = FieldToolId.entries.firstOrNull { it.name == id }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isChosen) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { slots[activeSlot] = id }
                                .testTag("widget_tool_choice_${id.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = toolMeta?.icon ?: Icons.Rounded.Construction,
                                    contentDescription = null,
                                    tint = if (isChosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = toolMeta?.subtitle ?: "Open the full Field Toolkit grid",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isChosen) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(slots.toList()) },
                modifier = Modifier.testTag("widget_tools_save_btn")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    slots.clear()
                    slots.addAll(WidgetPreferences.DEFAULT_TOOL_IDS)
                }) { Text("Reset") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

private data class LibraryPickerOption(
    val key: String,
    val title: String,
    val subtitle: String,
    val isPack: Boolean
)

@Composable
fun WidgetLibraryPinDialog(
    docs: List<KnowledgeDocEntity>,
    packs: List<PackEntryEntity>,
    initialPinnedKeys: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    val selected = remember(initialPinnedKeys) {
        mutableStateListOf<String>().apply {
            addAll(initialPinnedKeys.take(WidgetPreferences.MAX_LIBRARY_PINS))
        }
    }
    var query by remember { mutableStateOf("") }

    val allOptions = remember(docs, packs) {
        buildList {
            docs.forEach { d ->
                add(
                    LibraryPickerOption(
                        key = WidgetSnapshotStore.buildLibraryKeyForDoc(d.id),
                        title = d.title,
                        subtitle = "${d.category} · ${d.sourceKind.replace('_', ' ')}",
                        isPack = false
                    )
                )
            }
            packs.filter { !it.localFilePath.isNullOrBlank() }.forEach { pk ->
                add(
                    LibraryPickerOption(
                        key = WidgetSnapshotStore.buildLibraryKeyForPack(pk.id),
                        title = pk.name,
                        subtitle = "${pk.kind} · ${pk.sizeMb} MB offline",
                        isPack = true
                    )
                )
            }
        }
    }
    val filtered = remember(allOptions, query) {
        val q = query.trim()
        if (q.isBlank()) allOptions
        else allOptions.filter { it.title.contains(q, ignoreCase = true) || it.subtitle.contains(q, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.AutoStories, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Pin Carousel (${selected.size}/3)")
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Pin up to 3 offline books, PDFs, or ZIM packs. They rotate inside the widget carousel with cover art.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (allOptions.size > 5) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        placeholder = { Text("Search library…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (filtered.isEmpty()) {
                    Text(
                        text = if (allOptions.isEmpty()) "No offline books or packs installed yet."
                        else "No matching assets.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filtered, key = { it.key }) { opt ->
                            val isChecked = opt.key in selected
                            val enabled = isChecked || selected.size < WidgetPreferences.MAX_LIBRARY_PINS
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isChecked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = enabled) {
                                        if (isChecked) selected.remove(opt.key)
                                        else if (selected.size < WidgetPreferences.MAX_LIBRARY_PINS) selected.add(opt.key)
                                    }
                                    .testTag("widget_lib_option_${opt.key}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        enabled = enabled,
                                        onCheckedChange = { checked ->
                                            if (checked && selected.size < WidgetPreferences.MAX_LIBRARY_PINS && opt.key !in selected) {
                                                selected.add(opt.key)
                                            } else if (!checked) {
                                                selected.remove(opt.key)
                                            }
                                        }
                                    )
                                    Icon(
                                        imageVector = if (opt.isPack) Icons.Rounded.FolderZip else Icons.Rounded.AutoStories,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = opt.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = opt.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selected.toList()) },
                modifier = Modifier.testTag("widget_lib_pins_save_btn")
            ) {
                Text("Save (${selected.size}/3)")
            }
        },
        dismissButton = {
            Row {
                if (selected.isNotEmpty()) {
                    TextButton(onClick = { selected.clear() }) { Text("Clear") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
