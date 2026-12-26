package com.example.data

data class GuideLanguageOption(
    val code: String,
    val nativeName: String,
    val englishName: String,
    val shortBadge: String,
    val categoryLabel: String,
    val warningLabel: String,
    val checklistLabel: String,
    val tipLabel: String
)

data class LocalizedGuideEntry(
    val guideKey: String,
    val title: String,
    val body: String
)

data class LocalizedServerGuide(
    val guideKey: String,
    val option: GuideLanguageOption,
    val title: String,
    val category: String,
    val sections: List<Pair<String, String>>
)

object FieldGuideLanguages {

    val SUPPORTED: List<GuideLanguageOption> = listOf(
        GuideLanguageOption(
            code = "en",
            nativeName = "English",
            englishName = "English",
            shortBadge = "EN",
            categoryLabel = "Field Guide",
            warningLabel = "FIELD WARNING",
            checklistLabel = "GEAR CHECKLIST",
            tipLabel = "FIELD TIP"
        ),
        GuideLanguageOption(
            code = "id",
            nativeName = "Bahasa Indonesia",
            englishName = "Indonesian",
            shortBadge = "ID",
            categoryLabel = "Panduan Lapangan",
            warningLabel = "PERINGATAN LAPANGAN",
            checklistLabel = "DAFTAR PERLENGKAPAN",
            tipLabel = "TIPS LAPANGAN"
        ),
        GuideLanguageOption(
            code = "es",
            nativeName = "Español",
            englishName = "Spanish",
            shortBadge = "ES",
            categoryLabel = "Guía de Campo",
            warningLabel = "ADVERTENCIA DE CAMPO",
            checklistLabel = "LISTA DE EQUIPO",
            tipLabel = "CONSEJO DE CAMPO"
        ),
        GuideLanguageOption(
            code = "fr",
            nativeName = "Français",
            englishName = "French",
            shortBadge = "FR",
            categoryLabel = "Guide de Terrain",
            warningLabel = "AVERTISSEMENT TERRAIN",
            checklistLabel = "LISTE MATÉRIEL",
            tipLabel = "ASTUCE TERRAIN"
        ),
        GuideLanguageOption(
            code = "de",
            nativeName = "Deutsch",
            englishName = "German",
            shortBadge = "DE",
            categoryLabel = "Feldhandbuch",
            warningLabel = "FELDWARNUNG",
            checklistLabel = "AUSRÜSTUNGSLISTE",
            tipLabel = "FELDTIPP"
        ),
        GuideLanguageOption(
            code = "ar",
            nativeName = "العربية",
            englishName = "Arabic",
            shortBadge = "AR",
            categoryLabel = "الدليل الميداني",
            warningLabel = "تحذير ميداني",
            checklistLabel = "قائمة المعدات",
            tipLabel = "نصيحة ميدانية"
        )
    )

    fun optionFor(code: String?): GuideLanguageOption {
        val norm = code?.lowercase()?.trim() ?: "en"
        return SUPPORTED.firstOrNull { it.code == norm } ?: SUPPORTED.first()
    }

    private val translationPacks: Map<String, List<LocalizedGuideEntry>> by lazy {
        mapOf(
            "id" to GuideTranslationsIdEs.indonesianGuides,
            "es" to GuideTranslationsIdEs.spanishGuides,
            "fr" to GuideTranslationsFrDeAr.frenchGuides,
            "de" to GuideTranslationsFrDeAr.germanGuides,
            "ar" to GuideTranslationsFrDeAr.arabicGuides
        )
    }

    fun resolveArticles(languageCode: String): List<SeedArticle> {
        val opt = optionFor(languageCode)
        val entriesByKey = translationPacks[opt.code]?.associateBy { it.guideKey }.orEmpty()
        return SeedContent.articles.map { base ->
            val translated = entriesByKey[base.guideKey]
            val allTitles = collectAllTitlesForKey(base)
            if (translated != null) {
                base.copy(
                    title = translated.title,
                    category = opt.categoryLabel,
                    body = translated.body,
                    legacyTitles = allTitles
                )
            } else {
                base.copy(legacyTitles = allTitles)
            }
        }
    }

    fun findGuideKeyByTitle(title: String): String? {
        val clean = title.trim()
        if (clean.isEmpty()) return null
        return SeedContent.articles.firstOrNull { base ->
            collectAllTitlesForKey(base).any { it.equals(clean, ignoreCase = true) }
        }?.guideKey
    }

    fun detectLanguageForTitle(title: String): String {
        val clean = title.trim()
        if (clean.isEmpty()) return "en"
        for ((code, entries) in translationPacks) {
            if (entries.any { it.title.equals(clean, ignoreCase = true) }) {
                return code
            }
        }
        return "en"
    }

    fun resolveGuideForServer(title: String, languageCode: String): LocalizedServerGuide? {
        val guideKey = findGuideKeyByTitle(title) ?: return null
        val base = SeedContent.articles.firstOrNull { it.guideKey == guideKey } ?: return null
        val opt = optionFor(languageCode)
        val translated = translationPacks[opt.code]?.firstOrNull { it.guideKey == guideKey }
        val resolvedTitle = translated?.title ?: base.title
        val resolvedCategory = if (translated != null) opt.categoryLabel else base.category
        val rawBody = translated?.body ?: base.body
        val sections = splitGuideSections(rawBody)
        return LocalizedServerGuide(
            guideKey = guideKey,
            option = opt,
            title = resolvedTitle,
            category = resolvedCategory,
            sections = sections
        )
    }

    private fun splitGuideSections(rawBody: String): List<Pair<String, String>> {
        val sections = rawBody.replace("\r\n", "\n")
            .split(Regex("(?m)^(?=#\\s+)"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        return sections.mapIndexed { idx, section ->
            val heading = section.lineSequence().firstOrNull()?.trim()
                ?.trimStart('#', ' ')
                ?.take(64)
                .orEmpty()
                .ifBlank { "Section ${idx + 1}" }
            heading to section
        }
    }

    private fun collectAllTitlesForKey(base: SeedArticle): List<String> {
        val set = LinkedHashSet<String>()
        set.add(base.title)
        set.addAll(base.legacyTitles)
        translationPacks.values.forEach { pack ->
            pack.firstOrNull { it.guideKey == base.guideKey }?.let { set.add(it.title) }
        }
        return set.toList()
    }
}
