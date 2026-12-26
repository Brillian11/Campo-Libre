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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.DetectedStoreRegion
import com.example.core.ResearchSource
import com.example.core.StoreLanguage
import com.example.core.StoreLanguageManager

/**
 * Unified Store Filter sheet launched from the header filter button next to Search.
 * Houses Language preference, Research source filter, and Topic/Tag presets so the
 * Store feed stays clean without duplicate filter bars in the middle of the page.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StoreFilterSheet(
    detectedRegion: DetectedStoreRegion?,
    selectedLanguage: StoreLanguage,
    selectedResearchSource: ResearchSource,
    selectedResearchTopic: String,
    researchTopics: List<Pair<String, String>>,
    kiwixPresets: List<StoreKiwixPreset>,
    selectedKiwixPresetLabel: String,
    modelPresets: List<Pair<String, String>>,
    selectedModelPreset: Pair<String, String>,
    onSelectLanguage: (StoreLanguage) -> Unit,
    onOpenFullLanguagePicker: () -> Unit,
    onSelectResearchSource: (ResearchSource) -> Unit,
    onSelectResearchTopic: (String) -> Unit,
    onSelectKiwixPreset: (StoreKiwixPreset) -> Unit,
    onSelectModelPreset: (Pair<String, String>) -> Unit,
    onOpenSourceEvaluation: () -> Unit,
    onResetFilters: () -> Unit,
    lastRepoSyncMs: Long = 0L,
    onRefreshRepositories: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val recommended = detectedRegion?.language
    val quickLangs = buildList {
        if (recommended != null && !recommended.isAll) add(recommended)
        if (none { it.code2 == "en" }) add(StoreLanguageManager.ENGLISH)
        if (none { it.code2 == selectedLanguage.code2 && it.code3 == selectedLanguage.code3 } && !selectedLanguage.isAll) {
            add(selectedLanguage)
        }
        add(StoreLanguageManager.ALL)
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Store Filters",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                TextButton(
                    onClick = onResetFilters,
                    modifier = Modifier.testTag("store_filter_reset")
                ) {
                    Text("Reset")
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Offline repository cache · Auto daily check",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val syncText = if (lastRepoSyncMs > 0L) {
                            val ageHrs = ((System.currentTimeMillis() - lastRepoSyncMs) / 3_600_000L).coerceAtLeast(0L)
                            if (ageHrs == 0L) "Updated <1 hr ago" else "Updated ${ageHrs}h ago"
                        } else {
                            "Caching as you browse"
                        }
                        Text(
                            text = syncText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = onRefreshRepositories,
                        modifier = Modifier.testTag("store_filter_refresh_cache")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Sync now")
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(440.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // 1. Language preference
                item(key = "filter_language") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (detectedRegion?.fromGps == true) Icons.Rounded.LocationOn else Icons.Rounded.Language,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Language",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                            if (detectedRegion != null && detectedRegion.countryCode.isNotBlank()) {
                                Text(
                                    text = "Detected ${detectedRegion.countryCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            quickLangs.forEach { lang ->
                                val active = selectedLanguage.code2 == lang.code2 && selectedLanguage.code3 == lang.code3
                                FilterChipPill(
                                    label = if (lang.isAll) "All languages" else lang.nativeName,
                                    active = active,
                                    onClick = { onSelectLanguage(lang) }
                                )
                            }
                            FilterChipPill(
                                label = "More languages…",
                                active = false,
                                leadingIcon = Icons.Rounded.Public,
                                onClick = {
                                    onDismiss()
                                    onOpenFullLanguagePicker()
                                }
                            )
                        }
                    }
                }

                item { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) }

                // 2. Research Source Filter
                item(key = "filter_sources") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Research & Books Source",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            TextButton(
                                onClick = {
                                    onDismiss()
                                    onOpenSourceEvaluation()
                                }
                            ) {
                                Icon(Icons.Rounded.Gavel, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Legal info")
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ResearchSource.entries.forEach { src ->
                                FilterChipPill(
                                    label = src.label,
                                    active = src == selectedResearchSource,
                                    onClick = { onSelectResearchSource(src) }
                                )
                            }
                        }
                    }
                }

                item { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) }

                // 3. Research Topic Tags
                item(key = "filter_topics") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Research Topic Tags",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            researchTopics.forEach { (label, query) ->
                                FilterChipPill(
                                    label = label,
                                    active = selectedResearchTopic == query,
                                    onClick = { onSelectResearchTopic(query) }
                                )
                            }
                        }
                    }
                }

                item { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) }

                // 4. OpenZIM Catalog Tags
                if (kiwixPresets.isNotEmpty()) {
                    item(key = "filter_kiwix_tags") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "OpenZIM Pack Tags",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                kiwixPresets.forEach { preset ->
                                    FilterChipPill(
                                        label = preset.label,
                                        active = preset.label == selectedKiwixPresetLabel,
                                        leadingIcon = preset.icon,
                                        onClick = { onSelectKiwixPreset(preset) }
                                    )
                                }
                            }
                        }
                    }
                    item { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) }
                }

                // 5. AI Model Presets
                item(key = "filter_models") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "AI Model Family",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            modelPresets.forEach { preset ->
                                FilterChipPill(
                                    label = preset.second,
                                    active = preset.first == selectedModelPreset.first,
                                    onClick = { onSelectModelPreset(preset) }
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Close")
                }
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("store_filter_apply")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Apply")
                }
            }
        }
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    active: Boolean,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
