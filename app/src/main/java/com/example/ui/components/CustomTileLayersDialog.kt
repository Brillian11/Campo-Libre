package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.CustomTileLayer
import com.example.core.MapStyleFactory
import com.example.ui.theme.MonoFontFamily
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Dialog for adding or editing a custom XYZ raster tile layer with inline URL validation
 * and one-tap quick presets (OSM Standard, CyclOSM, Voyager Light).
 */
@Composable
fun CustomTileLayerDialog(
    initialLayer: CustomTileLayer? = null,
    onSave: (CustomTileLayer) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(initialLayer) { mutableStateOf(initialLayer?.name.orEmpty()) }
    var urlTemplate by remember(initialLayer) { mutableStateOf(initialLayer?.urlTemplate.orEmpty()) }
    var attribution by remember(initialLayer) { mutableStateOf(initialLayer?.attribution.orEmpty()) }
    var maxZoom by remember(initialLayer) { mutableIntStateOf(initialLayer?.maxZoom ?: 18) }
    var showError by remember { mutableStateOf(false) }

    val urlError = remember(urlTemplate) { MapStyleFactory.validateUrlTemplate(urlTemplate) }
    val nameError = remember(name) { if (name.trim().isEmpty()) "Enter a layer name." else null }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialLayer == null) "Add Custom Tile Layer" else "Edit Custom Layer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Quick presets:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MapStyleFactory.quickPresets.forEach { preset ->
                        SuggestionChip(
                            onClick = {
                                name = preset.name
                                urlTemplate = preset.urlTemplate
                                attribution = preset.attribution
                                maxZoom = preset.maxZoom
                                showError = false
                            },
                            label = { Text(preset.name, maxLines = 1) },
                            modifier = Modifier.testTag("preset_tile_${preset.id}")
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Layer Name") },
                    placeholder = { Text("e.g., CyclOSM Trails") },
                    singleLine = true,
                    isError = showError && nameError != null,
                    supportingText = if (showError && nameError != null) {
                        { Text(nameError) }
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_tile_name_input")
                )

                OutlinedTextField(
                    value = urlTemplate,
                    onValueChange = { urlTemplate = it },
                    label = { Text("XYZ Tile URL Template") },
                    placeholder = { Text("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png") },
                    isError = showError && urlError != null,
                    supportingText = {
                        Text(
                            text = if (showError && urlError != null) urlError
                            else "Supports {z}, {x}, {y} and optional {s} subdomains."
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_tile_url_input")
                )

                OutlinedTextField(
                    value = attribution,
                    onValueChange = { attribution = it },
                    label = { Text("Attribution (optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_tile_attribution_input")
                )

                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Max Zoom: Z$maxZoom",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Slider(
                        value = maxZoom.toFloat(),
                        onValueChange = { maxZoom = it.roundToInt().coerceIn(10, 20) },
                        valueRange = 10f..20f,
                        steps = 9,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (nameError != null || urlError != null) {
                        showError = true
                        return@Button
                    }
                    onSave(
                        CustomTileLayer(
                            id = initialLayer?.id ?: UUID.randomUUID().toString(),
                            name = name.trim(),
                            urlTemplate = urlTemplate.trim(),
                            attribution = attribution.trim(),
                            maxZoom = maxZoom.coerceIn(10, 20),
                            createdAtMs = initialLayer?.createdAtMs ?: System.currentTimeMillis()
                        )
                    )
                },
                modifier = Modifier.testTag("save_custom_tile_layer_button")
            ) {
                Text(if (initialLayer == null) "Add & Use" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
