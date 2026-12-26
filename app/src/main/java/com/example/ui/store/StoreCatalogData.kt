package com.example.ui.store

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Carpenter
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.Grass
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.core.KiwixCatalogEntry
import com.example.core.KolibriChannel
import com.example.data.db.PackEntryEntity
import java.io.File
import kotlin.math.abs

enum class StoreCategory(
    val label: String,
    val icon: ImageVector,
    val tint: Color
) {
    FOR_YOU("For you", Icons.Rounded.Star, Color(0xFFFFB74D)),
    AI_MODELS("AI Models", Icons.Rounded.Memory, Color(0xFFBA68C8)),
    RESEARCH("Research", Icons.Rounded.Science, Color(0xFF4FC3F7)),
    SURVIVAL("Survival", Icons.Rounded.Forest, Color(0xFF81C784)),
    DIY_CRAFT("DIY & Craft", Icons.Rounded.Handyman, Color(0xFFFF8A65)),
    COOKING("Cooking", Icons.Rounded.Restaurant, Color(0xFFFFD54F)),
    MEDICAL("Medical", Icons.Rounded.LocalHospital, Color(0xFFE57373)),
    ARMY_FIELD("Army & Field", Icons.Rounded.Shield, Color(0xFFA1887F)),
    LEARN("Learn", Icons.Rounded.School, Color(0xFF4DD0E1)),
    KOLIBRI("Kolibri", Icons.Rounded.LocalLibrary, Color(0xFFAB47BC))
}

data class StoreKiwixPreset(
    val label: String,
    val query: String,
    val lang: String,
    val category: StoreCategory,
    val icon: ImageVector
)

val StoreKiwixPresets = listOf(
    StoreKiwixPreset("All Kiwix Library", "", "", StoreCategory.LEARN, Icons.Rounded.Public),
    StoreKiwixPreset("Wikipedia", "wikipedia", "eng", StoreCategory.LEARN, Icons.Rounded.Public),
    StoreKiwixPreset("wikiHow", "wikihow", "", StoreCategory.DIY_CRAFT, Icons.AutoMirrored.Rounded.HelpOutline),
    StoreKiwixPreset("Wikibooks", "wikibooks", "eng", StoreCategory.LEARN, Icons.Rounded.MenuBook),
    StoreKiwixPreset("Wikiversity", "wikiversity", "eng", StoreCategory.LEARN, Icons.Rounded.School),
    StoreKiwixPreset("Vikidia (Kids)", "vikidia", "eng", StoreCategory.LEARN, Icons.Rounded.School),
    StoreKiwixPreset("Khan (Kolibri)", "khan", "eng", StoreCategory.LEARN, Icons.Rounded.School),
    StoreKiwixPreset("PhET Labs", "phet", "eng", StoreCategory.LEARN, Icons.Rounded.Science),
    StoreKiwixPreset("Travel", "wikivoyage", "eng", StoreCategory.LEARN, Icons.Rounded.Explore),
    StoreKiwixPreset("Books", "gutenberg", "eng", StoreCategory.LEARN, Icons.Rounded.AutoStories),

    StoreKiwixPreset("Survival", "outdoors", "eng", StoreCategory.SURVIVAL, Icons.Rounded.Forest),
    StoreKiwixPreset("Emergency Prep", "ready", "", StoreCategory.SURVIVAL, Icons.Rounded.Warning),
    StoreKiwixPreset("Zimgit", "zimgit", "", StoreCategory.SURVIVAL, Icons.Rounded.Forest),
    StoreKiwixPreset("Appropedia", "appropedia", "", StoreCategory.SURVIVAL, Icons.Rounded.Grass),
    StoreKiwixPreset("Sustainability", "sustainability", "eng", StoreCategory.SURVIVAL, Icons.Rounded.Grass),

    StoreKiwixPreset("Woodworking", "woodworking", "eng", StoreCategory.DIY_CRAFT, Icons.Rounded.Carpenter),
    StoreKiwixPreset("DIY & Home", "diy", "eng", StoreCategory.DIY_CRAFT, Icons.Rounded.Handyman),
    StoreKiwixPreset("iFixit Repair", "ifixit", "eng", StoreCategory.DIY_CRAFT, Icons.Rounded.Build),
    StoreKiwixPreset("Electronics", "electronics", "eng", StoreCategory.DIY_CRAFT, Icons.Rounded.ElectricBolt),
    StoreKiwixPreset("Gardening", "gardening", "eng", StoreCategory.DIY_CRAFT, Icons.Rounded.Grass),
    StoreKiwixPreset("Bicycles", "bicycles", "eng", StoreCategory.DIY_CRAFT, Icons.Rounded.Build),

    StoreKiwixPreset("Cooking Recipes", "cooking", "eng", StoreCategory.COOKING, Icons.Rounded.Restaurant),
    StoreKiwixPreset("Food & Nutrition", "food", "", StoreCategory.COOKING, Icons.Rounded.Restaurant),

    StoreKiwixPreset("WikiMed", "wikimed", "eng", StoreCategory.MEDICAL, Icons.Rounded.LocalHospital),
    StoreKiwixPreset("Health & Care", "health", "eng", StoreCategory.MEDICAL, Icons.Rounded.MedicalServices),
    StoreKiwixPreset("Medicine", "medicine", "", StoreCategory.MEDICAL, Icons.Rounded.LocalHospital),

    StoreKiwixPreset("Military & Army", "military", "", StoreCategory.ARMY_FIELD, Icons.Rounded.Shield),
    StoreKiwixPreset("Amateur Radio", "ham", "eng", StoreCategory.ARMY_FIELD, Icons.Rounded.Radio),
    StoreKiwixPreset("Auto Mechanics", "mechanics", "eng", StoreCategory.ARMY_FIELD, Icons.Rounded.DirectionsCar),
    StoreKiwixPreset("Astronomy", "astronomy", "eng", StoreCategory.ARMY_FIELD, Icons.Rounded.Explore)
)

val StoreModelPresets = listOf(
    "SmolLM2-360M" to "SmolLM2 360M",
    "Qwen2.5-0.5B" to "Qwen2.5 0.5B",
    "Qwen3-0.6B" to "Qwen3 0.6B",
    "Llama-3.2-1B" to "Llama 3.2 1B",
    "TinyLlama-1.1B" to "TinyLlama 1.1B",
    "gemma-3-1b" to "Gemma 3 1B"
)

val StoreEmbeddingPresets = listOf(
    "embeddinggemma-300m" to "EmbeddingGemma 300M",
    "All-MiniLM-L6-v2-Embedding" to "MiniLM L6 v2",
    "nomic-embed-text-v1.5" to "Nomic Embed v1.5",
    "bge-small-en-v1.5" to "BGE Small v1.5",
    "Qwen3-Embedding-0.6B" to "Qwen3 Embed 0.6B"
)

data class StoreLocalPackMatch(
    val pack: PackEntryEntity,
    val fileSizeBytes: Long,
    val hasUpdate: Boolean
)

fun buildLocalSizeMap(packs: List<PackEntryEntity>): Map<String, Long> =
    packs
        .filter { !it.localFilePath.isNullOrBlank() }
        .mapNotNull { pack ->
            val f = File(pack.localFilePath!!)
            if (f.exists() && f.length() > 0L) pack.id to f.length() else null
        }
        .toMap()

fun matchZimPackForStore(
    entry: KiwixCatalogEntry,
    packs: List<PackEntryEntity>,
    existingLocalSizes: Map<String, Long>
): StoreLocalPackMatch? {
    val exactId = "zim_${entry.id.hashCode().toUInt()}"
    val series = entry.seriesKey
    val candidates = packs.filter { it.kind == "ZIM" && existingLocalSizes.containsKey(it.id) }
    val matched = candidates.firstOrNull { it.id == exactId }
        ?: candidates.firstOrNull { !it.sourceKey.isNullOrBlank() && it.sourceKey == series }
        ?: candidates.firstOrNull { it.sourceKey.isNullOrBlank() && it.name.equals(entry.title, ignoreCase = true) }
        ?: return null

    val localBytes = existingLocalSizes[matched.id] ?: 0L
    val newerDate = entry.updated.isNotBlank() &&
        !matched.remoteVersion.isNullOrBlank() &&
        entry.updated > matched.remoteVersion
    val differentReleaseId = matched.remoteVersion.isNullOrBlank() && matched.id != exactId
    val sizeChanged = when {
        entry.sizeBytes <= 0L -> false
        matched.remoteSizeBytes != null -> abs(entry.sizeBytes - matched.remoteSizeBytes) > 4096L
        localBytes > 0L -> abs(entry.sizeBytes - localBytes) > 512L * 1024L
        else -> false
    }
    return StoreLocalPackMatch(
        pack = matched,
        fileSizeBytes = localBytes,
        hasUpdate = newerDate || differentReleaseId || sizeChanged
    )
}

fun matchGgufPackForStore(
    repoId: String,
    fileName: String,
    sourceKey: String,
    remoteSha256: String?,
    sizeBytes: Long,
    packs: List<PackEntryEntity>,
    existingLocalSizes: Map<String, Long>
): StoreLocalPackMatch? {
    val exactId = "gguf_${(repoId + "/" + fileName).hashCode().toUInt()}"
    val candidates = packs.filter { it.expectedExtension.equals("gguf", ignoreCase = true) && existingLocalSizes.containsKey(it.id) }
    val matched = candidates.firstOrNull { it.id == exactId }
        ?: candidates.firstOrNull { !it.sourceKey.isNullOrBlank() && it.sourceKey == sourceKey }
        ?: return null

    val localBytes = existingLocalSizes[matched.id] ?: 0L
    val shaChanged = !remoteSha256.isNullOrBlank() &&
        !matched.localSha256.isNullOrBlank() &&
        !remoteSha256.equals(matched.localSha256, ignoreCase = true)
    val sizeChanged = remoteSha256.isNullOrBlank() &&
        sizeBytes > 0L &&
        localBytes > 0L &&
        abs(sizeBytes - localBytes) > 4096L
    return StoreLocalPackMatch(
        pack = matched,
        fileSizeBytes = localBytes,
        hasUpdate = shaChanged || sizeChanged
    )
}

fun matchKolibriPackForStore(
    channel: KolibriChannel,
    packs: List<PackEntryEntity>,
    existingLocalSizes: Map<String, Long>
): StoreLocalPackMatch? {
    val exactId = "kolibri_${channel.id}"
    val candidates = packs.filter { it.kind == "KOLIBRI" && existingLocalSizes.containsKey(it.id) }
    val matched = candidates.firstOrNull { it.id == exactId }
        ?: candidates.firstOrNull {
            !it.sourceKey.isNullOrBlank() && (it.sourceKey == channel.id || it.sourceKey == "kolibri:${channel.id}")
        }
        ?: return null
    val localBytes = existingLocalSizes[matched.id] ?: 0L
    val newerVersion = matched.remoteVersion
        ?.removePrefix("v")
        ?.removePrefix("V")
        ?.toIntOrNull()
        ?.let { channel.version > it } == true
    return StoreLocalPackMatch(
        pack = matched,
        fileSizeBytes = localBytes,
        hasUpdate = newerVersion
    )
}
