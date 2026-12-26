package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.WarningAmber
import com.example.core.GgufHeaderInfo
import com.example.core.LocalAppStrings
import com.example.core.ModelCapabilityAdvisor
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme

@Composable
fun GgufInspectorDialog(
    info: GgufHeaderInfo,
    onDismiss: () -> Unit
) {
    val sizeMb = if (info.fileSizeBytes > 0L) "%.1f MB".format(info.fileSizeBytes / (1024f * 1024f)) else "Unknown"
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (info.isValid) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = if (info.isValid) NomadTheme.colors.ok else MaterialTheme.colorScheme.error
            )
        },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("GGUF Model Inspector", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = info.modelName ?: info.fileName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    color = if (info.isValid) NomadTheme.colors.okContainer else MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(
                        0.75.dp,
                        if (info.isValid) NomadTheme.colors.ok.copy(alpha = 0.4f) else MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                    )
                ) {
                    Text(
                        text = info.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (info.isValid) NomadTheme.colors.ok else MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                GgufRow("Magic / Version", "${info.magicText} · v${info.version}")
                GgufRow("File Size", sizeMb)
                GgufRow("Architecture", info.architecture ?: "Not in header")
                GgufRow("Quantization", info.fileTypeLabel ?: "Unknown")
                GgufRow("Tensors / KV Keys", "${info.tensorCount} / ${info.metadataKvCount}")
                info.contextLength?.let { GgufRow("Context Length", "$it tokens") }
                val s = LocalAppStrings.current
                val assessment = ModelCapabilityAdvisor.assess(
                    name = info.modelName ?: info.fileName,
                    repoOrPath = info.fileName,
                    fileSizeMb = (info.fileSizeBytes / (1024L * 1024L)).toInt(),
                    tensorCount = info.tensorCount,
                    contextSize = info.contextLength?.toInt() ?: 0
                )
                if (assessment.isLowModel) {
                    Surface(
                        color = NomadTheme.colors.warnContainer,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(0.75.dp, NomadTheme.colors.warn.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = NomadTheme.colors.warn
                            )
                            Text(
                                text = "${s.modelCautionTitle}: ${s.lowModelCautionKb}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                Text(
                    text = "Runs fully offline on-device via llama.cpp (CPU). Tap Load in Vault or pick this model in Ask to chat without internet.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun GgufRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
