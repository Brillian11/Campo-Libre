package com.example.core

import java.util.Locale

enum class ModelCapabilityTier {
    LOW_TINY,     // <= 0.6B (e.g., 135M, 360M, 0.5B, 0.6B) or <= 450 MB unknown
    LOW_COMPACT,  // > 0.6B and < 1.5B (e.g., 1B, 1.1B, 1.2B) or <= 850 MB unknown
    STANDARD      // >= 1.5B (e.g., 1.5B, 1.7B, 3B, 7B+)
}

data class ModelCapabilityAssessment(
    val isLowModel: Boolean,
    val tier: ModelCapabilityTier,
    val paramBillions: Float?,
    val paramLabel: String,
    val familyLabel: String
) {
    val supportsKnowledgeBase: Boolean get() = !isLowModel

    fun buildModelPageDescription(s: AppStrings): String {
        val template = when (tier) {
            ModelCapabilityTier.LOW_TINY -> s.modelDescLowTiny
            ModelCapabilityTier.LOW_COMPACT -> s.modelDescLowCompact
            ModelCapabilityTier.STANDARD -> s.modelDescStandard
        }
        return template
            .replace("{family}", familyLabel)
            .replace("{params}", paramLabel)
    }

    fun buildCautionBullets(s: AppStrings): List<String> {
        return if (isLowModel) {
            listOf(
                s.lowModelCautionReason,
                s.lowModelCautionGuide,
                s.lowModelCautionKb
            )
        } else {
            listOf(s.standardModelCautionVerify)
        }
    }

    fun buildLoadAlertMessage(s: AppStrings, modelDisplayName: String): String {
        return s.lowModelAlertBody
            .replace("{model}", modelDisplayName)
            .replace("{params}", paramLabel)
    }
}

/**
 * Classifies local GGUF models by parameter scale and file footprint so the UI and RAG
 * pipeline can enforce safe capability boundaries on ultra-small / low-context models.
 */
object ModelCapabilityAdvisor {

    private val BillionParamRegex = Regex("""(?:^|[^a-z0-9])(\d+(?:[._]\d+)?)\s*b(?:[^a-z0-9]|$)""", RegexOption.IGNORE_CASE)
    private val MillionParamRegex = Regex("""(?:^|[^a-z0-9])(\d+(?:\.\d+)?)\s*m(?:[^a-z0-9]|$)""", RegexOption.IGNORE_CASE)

    fun assess(
        name: String,
        repoOrPath: String = "",
        fileSizeMb: Int = 0,
        tensorCount: Long = 0L,
        contextSize: Int = 0
    ): ModelCapabilityAssessment {
        val combined = "$name $repoOrPath".trim()
        val lower = combined.lowercase(Locale.US)

        val paramBillions = extractParamBillions(lower)
        val tier = when {
            paramBillions != null -> when {
                paramBillions <= 0.7f -> ModelCapabilityTier.LOW_TINY
                paramBillions < 1.5f -> ModelCapabilityTier.LOW_COMPACT
                else -> ModelCapabilityTier.STANDARD
            }
            fileSizeMb in 1..450 -> ModelCapabilityTier.LOW_TINY
            fileSizeMb in 451..850 -> ModelCapabilityTier.LOW_COMPACT
            fileSizeMb > 850 -> ModelCapabilityTier.STANDARD
            tensorCount in 1L..240L -> ModelCapabilityTier.LOW_COMPACT
            contextSize in 1..1024 -> ModelCapabilityTier.LOW_COMPACT
            else -> ModelCapabilityTier.LOW_COMPACT
        }

        val isLowModel = tier != ModelCapabilityTier.STANDARD
        val paramLabel = formatParamLabel(paramBillions, fileSizeMb)
        val familyLabel = detectFamily(lower)

        return ModelCapabilityAssessment(
            isLowModel = isLowModel,
            tier = tier,
            paramBillions = paramBillions,
            paramLabel = paramLabel,
            familyLabel = familyLabel
        )
    }

    private fun extractParamBillions(lower: String): Float? {
        val bMatch = BillionParamRegex.find(lower)
        if (bMatch != null) {
            val raw = bMatch.groupValues[1].replace('_', '.')
            val value = raw.toFloatOrNull()
            if (value != null && value in 0.05f..200f) {
                return value
            }
        }
        val mMatch = MillionParamRegex.find(lower)
        if (mMatch != null) {
            val value = mMatch.groupValues[1].toFloatOrNull()
            // Ignore obvious file-size tokens like "209mb" (regex checks trailing 'm' boundary, not 'mb',
            // and check typical LLM million-param counts like 135m, 360m, 500m).
            if (value != null && value in 50f..999f) {
                return value / 1000f
            }
        }
        return null
    }

    private fun formatParamLabel(paramBillions: Float?, fileSizeMb: Int): String {
        if (paramBillions != null) {
            return if (paramBillions < 1f) {
                "${(paramBillions * 1000).toInt()}M"
            } else if (paramBillions % 1f == 0f) {
                "${paramBillions.toInt()}B"
            } else {
                String.format(Locale.US, "%.1fB", paramBillions)
            }
        }
        return if (fileSizeMb > 0) "$fileSizeMb MB" else "Compact"
    }

    private fun detectFamily(lower: String): String = when {
        "smollm2" in lower -> "SmolLM2"
        "smollm" in lower -> "SmolLM"
        "qwen3" in lower -> "Qwen3"
        "qwen2.5" in lower -> "Qwen2.5"
        "qwen" in lower -> "Qwen"
        "tinyllama" in lower -> "TinyLlama"
        "llama-3.2" in lower || "llama3.2" in lower -> "Llama 3.2"
        "llama" in lower -> "Llama"
        "gemma-3" in lower || "gemma3" in lower -> "Gemma 3"
        "gemma" in lower -> "Gemma"
        "phi" in lower -> "Phi"
        "mistral" in lower -> "Mistral"
        else -> "GGUF LLM"
    }
}
