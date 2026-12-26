package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.DeviceTier
import com.example.core.HardwareSnapshot
import com.example.core.LoadedModelState
import com.example.data.db.BenchmarkResultEntity
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme

private data class ModelRecommendationSpec(
    val tierTitle: String,
    val primaryPick: String,
    val lightPick: String,
    val ragAdvice: String,
    val isTightRam: Boolean
)

private fun recommendModelForDevice(hw: HardwareSnapshot): ModelRecommendationSpec {
    return when {
        hw.isLowRamDevice || hw.tier == DeviceTier.COMPACT_4GB || hw.availRamMb < 2200L -> {
            ModelRecommendationSpec(
                tierTitle = "Compact RAM (${hw.totalRamMb} MB total · ${hw.availRamMb} MB free)",
                primaryPick = "SmolLM2-360M (~209 MB) or Qwen3-0.6B (~400 MB)",
                lightPick = "~209 MB ultra-light models run fastest here for quick rewrites, checklists, and basic chat.",
                ragAdvice = "Knowledge Base citations are disabled on <1.5B models to prevent context truncation; keep Q&A direct or use Library search.",
                isTightRam = true
            )
        }
        hw.tier == DeviceTier.STANDARD_8GB || hw.availRamMb < 4500L -> {
            ModelRecommendationSpec(
                tierTitle = "Balanced RAM (${hw.totalRamMb} MB total · ${hw.availRamMb} MB free)",
                primaryPick = "Qwen3-1.7B / Llama-3.2-1B–1.5B Q4_K_M (~0.9–1.2 GB)",
                lightPick = "Choose ~209 MB SmolLM2-360M only when battery or speed matters most; pick 1.5B+ for grounded document Q&A.",
                ragAdvice = "Models >= 1.5B unlock Knowledge Base RAG citations and multi-step reasoning reliably.",
                isTightRam = false
            )
        }
        else -> {
            ModelRecommendationSpec(
                tierTitle = "High-Memory Device (${hw.totalRamMb} MB total · ${hw.availRamMb} MB free)",
                primaryPick = "Qwen3-1.7B or 3B Q4_K_M (1.1–2.1 GB)",
                lightPick = "Plenty of headroom for full 4096-token context windows, Knowledge Base RAG, and stronger logical reasoning.",
                ragAdvice = "Use Q4_K_M 1.7B–3B as your main assistant; keep a ~209 MB model only as an instant battery-saver.",
                isTightRam = false
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryBenchmarkAdvisorCard(
    hardware: HardwareSnapshot?,
    benchmarks: List<BenchmarkResultEntity>,
    loadedModel: LoadedModelState?,
    isBusy: Boolean,
    onRefreshHardware: () -> Unit,
    onRunBenchmarks: () -> Unit,
    onRunLlmThreadBenchmark: () -> Unit,
    onBrowseAiModels: () -> Unit,
    modifier: Modifier = Modifier
) {
    val recommendation = remember(hardware) {
        hardware?.let(::recommendModelForDevice)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, NomadTheme.colors.info.copy(alpha = 0.55f)),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = NomadTheme.colors.info,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Device Benchmark & Model Advisor",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = hardware?.tier?.label ?: "Reading hardware specs…",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onRefreshHardware,
                    modifier = Modifier.testTag("library_refresh_hardware_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh device hardware metrics",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (hardware != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BenchmarkSpecChip("RAM ${hardware.availRamMb}/${hardware.totalRamMb} MB")
                    BenchmarkSpecChip("${hardware.cpuCores} cores · ${hardware.primaryAbi}")
                    BenchmarkSpecChip("SIMD: ${hardware.cpuSimd.summary}")
                    if (hardware.thermalSeverity >= 2) {
                        BenchmarkSpecChip(
                            label = "Thermal: ${hardware.thermalStatusLabel}",
                            highlightWarn = true
                        )
                    }
                }
            }

            if (recommendation != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Best fit: ${recommendation.primaryPick}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = recommendation.lightPick,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = recommendation.ragAdvice,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (recommendation.isTightRam) NomadTheme.colors.warn else NomadTheme.colors.ok
                        )
                    }
                }
            }

            if (loadedModel != null) {
                val isSmallModel = loadedModel.fileSizeMb < 750
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isSmallModel) NomadTheme.colors.warn.copy(alpha = 0.45f)
                        else NomadTheme.colors.ok.copy(alpha = 0.45f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = null,
                            tint = if (isSmallModel) NomadTheme.colors.warn else NomadTheme.colors.ok,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Loaded: ${loadedModel.name} (${loadedModel.fileSizeMb} MB)",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append("${loadedModel.threads} threads · ${loadedModel.contextSize} ctx")
                                    if (isSmallModel) append(" · KB RAG disabled on compact models")
                                },
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRunBenchmarks,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("library_run_benchmark_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Running…")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Benchmark")
                    }
                }

                OutlinedButton(
                    onClick = onBrowseAiModels,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("library_browse_models_button")
                ) {
                    Text("Models")
                }
            }

            OutlinedButton(
                onClick = onRunLlmThreadBenchmark,
                enabled = !isBusy && loadedModel != null,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("library_run_thread_benchmark_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (loadedModel != null) {
                        "Sweep Loaded Model Threads (2 / 4 / 6)"
                    } else {
                        "Load a Model in Ask to Benchmark tok/s"
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (benchmarks.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "LATEST BENCHMARK RESULTS",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    benchmarks.take(5).forEach { result ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = result.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = result.detail,
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = result.metricValue,
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = NomadTheme.colors.ok
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BenchmarkSpecChip(
    label: String,
    highlightWarn: Boolean = false
) {
    Surface(
        color = if (highlightWarn) NomadTheme.colors.warnContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(
            1.dp,
            if (highlightWarn) NomadTheme.colors.warn.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Text(
            text = label,
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlightWarn) NomadTheme.colors.warn else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryBenchmarkAdvisorSheet(
    hardware: HardwareSnapshot?,
    benchmarks: List<BenchmarkResultEntity>,
    loadedModel: LoadedModelState?,
    isBusy: Boolean,
    onRefreshHardware: () -> Unit,
    onRunBenchmarks: () -> Unit,
    onRunLlmThreadBenchmark: () -> Unit,
    onBrowseAiModels: () -> Unit,
    onOpenGuide: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI Model Benchmark",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "Measure your device speed and pick the right offline LLM size",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenGuide()
                    },
                    modifier = Modifier.testTag("benchmark_sheet_open_guide_button")
                ) {
                    Text("Read Guide")
                }
            }

            LibraryBenchmarkAdvisorCard(
                hardware = hardware,
                benchmarks = benchmarks,
                loadedModel = loadedModel,
                isBusy = isBusy,
                onRefreshHardware = onRefreshHardware,
                onRunBenchmarks = onRunBenchmarks,
                onRunLlmThreadBenchmark = onRunLlmThreadBenchmark,
                onBrowseAiModels = {
                    onDismiss()
                    onBrowseAiModels()
                }
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}
