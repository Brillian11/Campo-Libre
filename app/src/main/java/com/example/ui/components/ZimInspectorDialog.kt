package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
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
import com.example.core.ZimHeaderInfo
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme

@Composable
fun ZimInspectorDialog(
    info: ZimHeaderInfo,
    onDismiss: () -> Unit
) {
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
                Icon(Icons.Rounded.Archive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = "OpenZIM Header Inspector",
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = info.fileName,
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

                ZimRow("Magic", info.magicHex)
                ZimRow("Spec Version", "v${info.majorVersion}.${info.minorVersion}")
                ZimRow("Entries / Clusters", "${info.articleCount} / ${info.clusterCount}")
                ZimRow("Main / Layout Idx", "${info.mainPageIndex} / ${info.layoutPageIndex}")
                ZimRow("UUID", info.uuidHex.take(18) + if (info.uuidHex.length > 18) "…" else "")
                ZimRow("URL Ptr Offset", "${info.urlPtrPos} B")
                ZimRow("Title Ptr Offset", "${info.titlePtrPos} B")
                ZimRow("Cluster Ptr Offset", "${info.clusterPtrPos} B")
                ZimRow("Checksum Offset", "${info.checksumPos} B")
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
private fun ZimRow(label: String, value: String) {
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
