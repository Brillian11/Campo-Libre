package com.example.ui.store

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.HardwareSnapshot
import com.example.core.HfGgufFile
import com.example.core.HfGgufModel
import com.example.core.KiwixCatalogEntry
import com.example.core.KolibriChannel
import com.example.core.LocalAppStrings
import com.example.core.ModelCapabilityAdvisor
import com.example.core.ModelRoleClassifier
import com.example.data.db.PackEntryEntity
import com.example.ui.components.LicenseBadge
import com.example.ui.components.StatusTag
import com.example.ui.components.ZimPackageThumbnail
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme

@Composable
fun PlayStoreZimRowItem(
    entry: KiwixCatalogEntry,
    installedPacks: List<PackEntryEntity>,
    existingLocalSizes: Map<String, Long>,
    activeDownloadId: String?,
    activeDownloadProgress: Float,
    activeDownloadLabel: String,
    onDownloadEntry: (KiwixCatalogEntry) -> Unit,
    onCancelDownload: () -> Unit,
    onOpenPack: (PackEntryEntity) -> Unit,
    onOpenDetail: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDownloading = activeDownloadId == entry.id
    val localMatch = remember(installedPacks, existingLocalSizes, entry) {
        matchZimPackForStore(entry, installedPacks, existingLocalSizes)
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                enabled = onOpenDetail != null || (!isDownloading && (localMatch != null || activeDownloadId == null))
            ) {
                when {
                    onOpenDetail != null -> onOpenDetail()
                    localMatch != null -> onOpenPack(localMatch.pack)
                    else -> onDownloadEntry(entry)
                }
            }
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ZimPackageThumbnail(
                title = entry.title,
                zimFilePath = localMatch?.pack?.localFilePath,
                remoteUrl = entry.thumbnailUrl,
                size = 56.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${entry.language.uppercase()} • ${entry.sizeLabel}" +
                        if (entry.articleCount > 0) " • ${formatShortCount(entry.articleCount)}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val isHugeArchive = entry.sizeBytes >= 5L * 1024L * 1024L * 1024L
                    when {
                        localMatch?.hasUpdate == true -> MicroPillTag(
                            label = "Update",
                            icon = Icons.Rounded.SystemUpdateAlt,
                            tint = NomadTheme.colors.warn,
                            containerColor = NomadTheme.colors.warnContainer
                        )
                        localMatch != null -> MicroPillTag(
                            label = "Installed",
                            icon = Icons.Rounded.CheckCircle,
                            tint = NomadTheme.colors.ok,
                            containerColor = NomadTheme.colors.okContainer
                        )
                        isHugeArchive -> MicroPillTag(
                            label = "Large >5GB",
                            tint = NomadTheme.colors.warn,
                            containerColor = NomadTheme.colors.warnContainer
                        )
                        else -> MicroPillTag(label = "ZIM Pack")
                    }
                    if (entry.updated.isNotBlank()) {
                        MicroPillTag(label = entry.updated.take(10))
                    }
                }
            }
            if (!isDownloading) {
                Button(
                    onClick = {
                        when {
                            localMatch?.hasUpdate == true -> onDownloadEntry(entry)
                            localMatch != null -> onOpenPack(localMatch.pack)
                            else -> onDownloadEntry(entry)
                        }
                    },
                    enabled = (localMatch != null && !localMatch.hasUpdate) || activeDownloadId == null,
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (localMatch != null && !localMatch.hasUpdate) {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        contentColor = if (localMatch != null && !localMatch.hasUpdate) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        }
                    )
                ) {
                    Text(
                        text = when {
                            localMatch?.hasUpdate == true -> "Update"
                            localMatch != null -> "Open"
                            else -> "Get"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }
        if (isDownloading) {
            LinearProgressIndicator(
                progress = { activeDownloadProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = NomadTheme.colors.ok
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${(activeDownloadProgress * 100).toInt()}% · $activeDownloadLabel",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = NomadTheme.colors.ok,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onCancelDownload) {
                    Icon(
                        Icons.Rounded.Cancel,
                        contentDescription = "Cancel download",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayStoreHfModelCard(
    repo: HfGgufModel,
    expanded: Boolean,
    hardware: HardwareSnapshot,
    files: List<HfGgufFile>,
    filesLoading: Boolean,
    installedPacks: List<PackEntryEntity>,
    existingLocalSizes: Map<String, Long>,
    activeDownloadId: String?,
    activeDownloadProgress: Float,
    activeDownloadLabel: String,
    onToggleExpand: () -> Unit,
    onDownloadFile: (HfGgufFile) -> Unit,
    onCancelDownload: () -> Unit,
    onOpenPack: (PackEntryEntity) -> Unit,
    onOpenDetail: (() -> Unit)? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = { onOpenDetail?.invoke() ?: onToggleExpand() }),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AiModelThumbnail(
                    repoName = repo.displayName,
                    size = 54.dp,
                    repoId = repo.repoId
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        repo.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${repo.author} • ${repo.downloads} dl • ${repo.likes} likes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(3.dp))
                    val s = LocalAppStrings.current
                    val isEmbed = remember(repo.repoId, repo.displayName) {
                        ModelRoleClassifier.isEmbeddingRepo(repo)
                    }
                    val isLow = remember(repo.repoId, repo.displayName, isEmbed) {
                        !isEmbed && ModelCapabilityAdvisor.assess(repo.displayName, repo.repoId).isLowModel
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LicenseBadge(label = repo.licenseTag, isWarning = repo.isLicenseRestricted)
                        if (isEmbed) {
                            LicenseBadge(label = "EMBED · RAG ONLY", isWarning = false)
                        } else if (isLow) {
                            LicenseBadge(label = s.smallModelTag, isWarning = true)
                        }
                    }
                }
                IconButton(onClick = onToggleExpand) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Collapse files" else "Show GGUF files"
                    )
                }
            }

            if (expanded) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                if (filesLoading) {
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("Loading .gguf quantizations…", style = MaterialTheme.typography.bodySmall)
                    }
                } else if (files.isEmpty()) {
                    Text(
                        "No direct .gguf files found in repo main branch.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    files.take(6).forEach { file ->
                        val dlKey = "hf:${file.repoId}/${file.fileName}"
                        val isDownloading = activeDownloadId == dlKey
                        val fits = file.estRamMb <= hardware.tier.llmRamBudgetMb
                        val localMatch = remember(installedPacks, existingLocalSizes, file) {
                            matchGgufPackForStore(
                                repoId = file.repoId,
                                fileName = file.fileName,
                                sourceKey = file.sourceKey,
                                remoteSha256 = file.remoteSha256,
                                sizeBytes = file.sizeBytes,
                                packs = installedPacks,
                                existingLocalSizes = existingLocalSizes
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            file.fileName,
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${file.quantHint} · ${file.sizeLabel} · ~${file.estRamMb} MB RAM",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusTag(
                                        label = when {
                                            localMatch?.hasUpdate == true -> "UPDATE"
                                            localMatch != null -> "SAVED"
                                            fits -> "FITS"
                                            else -> "HEAVY"
                                        },
                                        toneColor = when {
                                            localMatch?.hasUpdate == true -> NomadTheme.colors.warn
                                            localMatch != null -> NomadTheme.colors.ok
                                            fits -> NomadTheme.colors.ok
                                            else -> NomadTheme.colors.warn
                                        },
                                        containerColor = when {
                                            localMatch?.hasUpdate == true -> NomadTheme.colors.warnContainer
                                            localMatch != null -> NomadTheme.colors.okContainer
                                            fits -> NomadTheme.colors.okContainer
                                            else -> NomadTheme.colors.warnContainer
                                        }
                                    )
                                }
                                if (isDownloading) {
                                    LinearProgressIndicator(
                                        progress = { activeDownloadProgress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(999.dp)),
                                        color = NomadTheme.colors.ok
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "${(activeDownloadProgress * 100).toInt()}% · $activeDownloadLabel",
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NomadTheme.colors.ok
                                        )
                                        IconButton(onClick = onCancelDownload) {
                                            Icon(Icons.Rounded.Cancel, contentDescription = "Cancel", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                } else {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (localMatch != null) {
                                            Button(
                                                onClick = { onOpenPack(localMatch.pack) },
                                                shape = RoundedCornerShape(999.dp),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                                modifier = Modifier.testTag("open_gguf_${localMatch.pack.id}")
                                            ) {
                                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(5.dp))
                                                Text("Open")
                                            }
                                            if (localMatch.hasUpdate) {
                                                OutlinedButton(
                                                    onClick = { onDownloadFile(file) },
                                                    enabled = activeDownloadId == null,
                                                    shape = RoundedCornerShape(999.dp),
                                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                                ) { Text("Update") }
                                            }
                                        } else {
                                            Button(
                                                onClick = { onDownloadFile(file) },
                                                enabled = activeDownloadId == null,
                                                shape = RoundedCornerShape(999.dp),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                            ) {
                                                Text("Get (${file.sizeLabel})")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatShortCount(count: Long): String = when {
    count >= 1_000_000L -> "${"%.1f".format(count / 1_000_000f)}M art."
    count >= 1_000L -> "${count / 1_000L}k art."
    else -> "$count art."
}

@Composable
fun KolibriChannelThumbnail(
    title: String,
    thumbnailUrl: String?,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val decodedDataBmp = remember(thumbnailUrl) {
        if (thumbnailUrl != null && thumbnailUrl.startsWith("data:image", ignoreCase = true) && thumbnailUrl.contains(",")) {
            runCatching {
                val b64 = thumbnailUrl.substringAfter(",")
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        } else null
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier.size(size)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(Color(0xFF8E24AA), Color(0xFF4A148C)))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.LocalLibrary,
                contentDescription = title,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(size * 0.52f)
            )
            when {
                decodedDataBmp != null -> {
                    Image(
                        bitmap = decodedDataBmp,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                !thumbnailUrl.isNullOrBlank() && thumbnailUrl.startsWith("http", ignoreCase = true) -> {
                    AsyncImage(
                        model = thumbnailUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
fun PlayStoreKolibriRowItem(
    channel: KolibriChannel,
    installedPacks: List<PackEntryEntity>,
    existingLocalSizes: Map<String, Long>,
    activeDownloadId: String?,
    activeDownloadProgress: Float,
    activeDownloadLabel: String,
    onDownloadChannel: (KolibriChannel) -> Unit,
    onCancelDownload: () -> Unit,
    onOpenPack: (PackEntryEntity) -> Unit,
    onOpenDetail: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val dlId = "kolibri_${channel.id}"
    val isDownloading = activeDownloadId == dlId
    val localMatch = remember(installedPacks, existingLocalSizes, channel) {
        matchKolibriPackForStore(channel, installedPacks, existingLocalSizes)
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                enabled = onOpenDetail != null || (!isDownloading && (localMatch != null || activeDownloadId == null))
            ) {
                when {
                    onOpenDetail != null -> onOpenDetail()
                    localMatch != null -> onOpenPack(localMatch.pack)
                    else -> onDownloadChannel(channel)
                }
            }
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .testTag("store_kolibri_${channel.id}"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            KolibriChannelThumbnail(
                title = channel.name,
                thumbnailUrl = channel.thumbnailUrl,
                size = 56.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${channel.primaryLanguage} • ${channel.totalResources} items • ${channel.indexSizeHint} (${channel.sizeLabel} media)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    when {
                        localMatch?.hasUpdate == true -> MicroPillTag(
                            label = "Update",
                            icon = Icons.Rounded.SystemUpdateAlt,
                            tint = NomadTheme.colors.warn,
                            containerColor = NomadTheme.colors.warnContainer
                        )
                        localMatch != null -> MicroPillTag(
                            label = "Installed",
                            icon = Icons.Rounded.CheckCircle,
                            tint = NomadTheme.colors.ok,
                            containerColor = NomadTheme.colors.okContainer
                        )
                        else -> MicroPillTag(
                            label = "Kolibri",
                            tint = Color(0xFFAB47BC),
                            containerColor = Color(0xFFAB47BC).copy(alpha = 0.14f)
                        )
                    }
                    MicroPillTag(label = "v${channel.version}")
                }
            }
            if (!isDownloading) {
                Button(
                    onClick = {
                        when {
                            localMatch?.hasUpdate == true -> onDownloadChannel(channel)
                            localMatch != null -> onOpenPack(localMatch.pack)
                            else -> onDownloadChannel(channel)
                        }
                    },
                    enabled = (localMatch != null && !localMatch.hasUpdate) || activeDownloadId == null,
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (localMatch != null && !localMatch.hasUpdate) {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        contentColor = if (localMatch != null && !localMatch.hasUpdate) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        }
                    )
                ) {
                    Text(
                        text = when {
                            localMatch?.hasUpdate == true -> "Update"
                            localMatch != null -> "Open"
                            else -> "Get Index"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }
        if (isDownloading) {
            if (activeDownloadProgress > 0.01f) {
                LinearProgressIndicator(
                    progress = { activeDownloadProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = NomadTheme.colors.ok
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = NomadTheme.colors.ok
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (activeDownloadProgress > 0.01f) {
                        "${(activeDownloadProgress * 100).toInt()}% · $activeDownloadLabel"
                    } else {
                        activeDownloadLabel.ifBlank { "Downloading index…" }
                    },
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = NomadTheme.colors.ok,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onCancelDownload) {
                    Icon(
                        Icons.Rounded.Cancel,
                        contentDescription = "Cancel download",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
