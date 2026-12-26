package com.example.ui.store

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.HardwareSnapshot
import com.example.core.LoadedModelState
import com.example.core.OfflineLlmProfile
import com.example.data.db.BenchmarkResultEntity
import com.example.data.db.PackEntryEntity
import com.example.data.db.RoadmapTaskEntity
import com.example.ui.components.LicenseBadge
import com.example.ui.components.StatusTag
import com.example.ui.components.ZimPackageThumbnail
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme

enum class StoreUtilityView {
    HOME,
    VAULT,
    HARDWARE,
    ROADMAP
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CatalogVaultView(
    packs: List<PackEntryEntity>,
    hardware: HardwareSnapshot,
    packBytesUsed: Long,
    loadedModel: LoadedModelState?,
    isBusy: Boolean,
    onPickFile: (PackEntryEntity) -> Unit,
    onExportPack: (PackEntryEntity) -> Unit,
    onReverify: (PackEntryEntity) -> Unit,
    onInspectZim: (PackEntryEntity) -> Unit,
    onInspectGguf: (PackEntryEntity) -> Unit,
    onLoadGguf: (PackEntryEntity) -> Unit,
    onUnloadGguf: () -> Unit,
    onRemove: (PackEntryEntity) -> Unit
) {
    val usedMb = packBytesUsed / (1024f * 1024f)
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (loadedModel != null) {
            item(key = "loaded_gguf_banner") {
                Surface(
                    color = NomadTheme.colors.infoContainer,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, NomadTheme.colors.info.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Staged Model: ${loadedModel.name}", style = MaterialTheme.typography.titleSmall, color = NomadTheme.colors.info)
                            Text(
                                "GGUF v${loadedModel.ggufVersion} · ${loadedModel.estRamMb} MB est. · ${loadedModel.tensorCount} tensors" +
                                    (loadedModel.quantization?.let { " · $it" }.orEmpty()),
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = onUnloadGguf, shape = RoundedCornerShape(8.dp)) { Text("Unload") }
                    }
                }
            }
        }

        item(key = "storage_summary") {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("App-External Pack Vault", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${"%.1f".format(usedMb)} MB stored · ${"%.1f".format(hardware.storageFreeGb)} GB free · SAF sideload & SHA-256 verification",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        items(packs, key = { it.id }) { pack ->
            val fitsTier = pack.minRamMb <= hardware.totalRamMb * 0.6f
            val isImported = !pack.localFilePath.isNullOrBlank()
            val isLoadedModel = loadedModel?.packId == pack.id
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(
                    1.dp,
                    if (isImported) NomadTheme.colors.ok.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (pack.kind == "ZIM") {
                                ZimPackageThumbnail(title = pack.name, zimFilePath = pack.localFilePath, size = 44.dp)
                            } else if (pack.kind == "KOLIBRI") {
                                KolibriChannelThumbnail(title = pack.name, thumbnailUrl = null, size = 44.dp)
                            } else if (pack.expectedExtension.equals("gguf", ignoreCase = true)) {
                                AiModelThumbnail(repoName = pack.name, size = 44.dp, repoId = pack.sourceKey.orEmpty())
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pack.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${pack.kind} · ~${pack.sizeMb} MB · .${pack.expectedExtension}",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (isImported) {
                            StatusTag("VERIFIED", NomadTheme.colors.ok, NomadTheme.colors.okContainer)
                        } else {
                            StatusTag(
                                label = if (fitsTier) "FITS ${hardware.tier.shortBadge}" else "8GB+ REC",
                                toneColor = if (fitsTier) NomadTheme.colors.info else NomadTheme.colors.warn,
                                containerColor = if (fitsTier) NomadTheme.colors.infoContainer else NomadTheme.colors.warnContainer
                            )
                        }
                    }

                    Text(pack.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LicenseBadge(label = pack.license, isWarning = pack.licenseWarning)
                        if (pack.headerValid == true) LicenseBadge(label = "Magic Header OK")
                        else if (pack.headerValid == false) LicenseBadge(label = "Header Mismatch", isWarning = true)
                    }

                    if (!isImported) {
                        OutlinedButton(
                            onClick = { onPickFile(pack) },
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth().testTag("import_pack_${pack.id}"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sideload .${pack.expectedExtension}")
                        }
                    } else {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (pack.expectedExtension.equals("gguf", ignoreCase = true)) {
                                if (isLoadedModel) {
                                    OutlinedButton(onClick = onUnloadGguf, shape = RoundedCornerShape(10.dp)) { Text("Unload") }
                                } else {
                                    Button(onClick = { onLoadGguf(pack) }, enabled = !isBusy, shape = RoundedCornerShape(10.dp)) {
                                        Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Load")
                                    }
                                }
                                OutlinedButton(onClick = { onInspectGguf(pack) }, enabled = !isBusy, shape = RoundedCornerShape(10.dp)) { Text("Inspect") }
                            }
                            OutlinedButton(onClick = { onExportPack(pack) }, enabled = !isBusy, shape = RoundedCornerShape(10.dp)) {
                                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save Copy")
                            }
                            OutlinedButton(onClick = { onReverify(pack) }, enabled = !isBusy, shape = RoundedCornerShape(10.dp)) {
                                Icon(Icons.Rounded.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Verify")
                            }
                            if (pack.kind == "ZIM" || pack.kind == "KOLIBRI") {
                                Button(onClick = { onInspectZim(pack) }, enabled = !isBusy, shape = RoundedCornerShape(10.dp)) { Text("Open") }
                            }
                            IconButton(onClick = { onRemove(pack) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove pack file", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HardwareBenchmarkView(
    hardware: HardwareSnapshot,
    loadedModel: LoadedModelState?,
    offlineLlmProfile: OfflineLlmProfile,
    onSelectOfflineLlmProfile: (OfflineLlmProfile) -> Unit,
    benchmarks: List<BenchmarkResultEntity>,
    isBusy: Boolean,
    onRefresh: () -> Unit,
    onRunBenchmarks: () -> Unit,
    onRunLlmThreadBenchmark: () -> Unit
) {
    val (resolvedCtx, resolvedThreads) = offlineLlmProfile.resolveConfig(hardware)
    val thermalThrottled = hardware.thermalSeverity >= 2

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "device_specs") {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Detected Device Profile", style = MaterialTheme.typography.titleMedium)
                        }
                        IconButton(onClick = onRefresh) { Icon(Icons.Rounded.Refresh, contentDescription = "Refresh") }
                    }
                    UtilitySpecRow("Tier", hardware.tier.label)
                    UtilitySpecRow("Total / Avail RAM", "${hardware.totalRamMb} MB / ${hardware.availRamMb} MB")
                    UtilitySpecRow("Storage Free / Total", "${"%.1f".format(hardware.storageFreeGb)} GB / ${"%.1f".format(hardware.storageTotalGb)} GB")
                    UtilitySpecRow("CPU / ABI", "${hardware.cpuCores} cores · ${hardware.primaryAbi}")
                    UtilitySpecRow("CPU SIMD Flags", hardware.cpuSimd.summary)
                    UtilitySpecRow("Thermal Status", hardware.thermalStatusLabel)
                }
            }
        }

        item(key = "offline_llm_profile") {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Offline AI Engine Profile", style = MaterialTheme.typography.titleMedium)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val profiles = OfflineLlmProfile.entries
                        profiles.forEachIndexed { index, profile ->
                            SegmentedButton(
                                selected = offlineLlmProfile == profile,
                                onClick = { onSelectOfflineLlmProfile(profile) },
                                shape = SegmentedButtonDefaults.itemShape(index, profiles.size)
                            ) {
                                Text(profile.shortLabel, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Text(offlineLlmProfile.summary, style = MaterialTheme.typography.bodySmall)
                    UtilitySpecRow("Next Load Target", "${resolvedThreads} threads · $resolvedCtx ctx")
                    if (thermalThrottled) {
                        Text("Thermal protection active: capped at 2 threads.", style = MaterialTheme.typography.labelSmall, color = NomadTheme.colors.warn)
                    }
                }
            }
        }

        item(key = "bench_actions") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onRunBenchmarks, enabled = !isBusy, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBusy) "Running Suite…" else "Run On-Device Micro-Benchmarks")
                }
                OutlinedButton(onClick = onRunLlmThreadBenchmark, enabled = !isBusy && loadedModel != null, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (loadedModel != null) "Sweep Local AI Threads (2 / 4 / 6)" else "Load a GGUF Model to Benchmark")
                }
            }
        }

        items(benchmarks, key = { it.id }) { res ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(res.label, style = MaterialTheme.typography.titleSmall)
                        Text("${res.detail} · ${res.deviceTier}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(res.metricValue, fontFamily = MonoFontFamily, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = NomadTheme.colors.ok)
                }
            }
        }
    }
}

@Composable
fun RoadmapTasksView(
    tasks: List<RoadmapTaskEntity>,
    onToggle: (RoadmapTaskEntity) -> Unit
) {
    val doneCount = tasks.count { it.isDone }
    val progress = if (tasks.isEmpty()) 0f else doneCount.toFloat() / tasks.size
    val grouped = remember(tasks) { tasks.groupBy { it.phaseTitle } }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "roadmap_progress") {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Phase 0–5 Execution Progress", style = MaterialTheme.typography.titleSmall)
                        Text("$doneCount / ${tasks.size}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp)),
                        color = NomadTheme.colors.ok,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                }
            }
        }

        grouped.forEach { (phaseTitle, phaseTasks) ->
            item(key = "phase_$phaseTitle") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        Text(phaseTitle, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
                        phaseTasks.forEachIndexed { idx, task ->
                            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(horizontal = 14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { onToggle(task) }.padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (task.isDone) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                    contentDescription = if (task.isDone) "Completed" else "Pending",
                                    tint = if (task.isDone) NomadTheme.colors.ok else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp).size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(task.taskTitle, style = MaterialTheme.typography.bodyMedium)
                                    Text("Exit: ${task.exitCriteria}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UtilitySpecRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
