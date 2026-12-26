package com.example.core

import com.example.data.db.DocumentChunkEntity
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt

data class ScoredChunk(
    val chunk: DocumentChunkEntity,
    val docTitle: String,
    val docCategory: String,
    val score: Double,
    val matchedTerms: List<String>,
    val denseScore: Double = 0.0,
    val bm25Score: Double = 0.0
)

/**
 * Pure-Kotlin recursive text chunker + Hybrid Retriever combining:
 * 1) BM25 lexical ranking
 * 2) Zero-download local semantic vector cosine similarity
 *    (word unigrams + lightweight stemming + character 3/4-grams + concept synonym clusters)
 * 3) Reciprocal Rank Fusion (RRF, k = 60) across both legs.
 */
object LocalRetriever {

    private const val RRF_K = 60.0
    private const val VECTOR_BUCKETS = 4096

    private val stopWords = setOf(
        "a", "an", "and", "are", "as", "at", "be", "by", "can", "do", "does",
        "for", "from", "how", "i", "in", "is", "it", "my", "of", "on", "or",
        "should", "that", "the", "this", "to", "use", "we", "what", "when",
        "where", "which", "who", "why", "with", "you", "your", "about", "into"
    )

    private val tokenRegex = Regex("[a-z0-9][a-z0-9._-]*")

    /**
     * Curated semantic concept clusters for field research, medicine, navigation,
     * survival, weather, power, and everyday offline reference queries.
     * Any token in a cluster activates the shared concept dimension in the local vector.
     */
    private val conceptClusters: List<Set<String>> = listOf(
        setOf("water", "drink", "drinking", "potable", "purify", "purification", "filter", "boil", "boiling", "bleach", "disinfect", "chlorine", "iodine", "uv", "clean", "safe", "aqua"),
        setOf("stomach", "gut", "belly", "diarrhea", "dysentery", "cholera", "giardia", "illness", "sick", "sickness", "bug", "nausea", "vomit", "vomiting", "cramp", "cramps", "contaminated", "bad", "dirty", "parasite", "bacteria", "infection", "poisoning"),
        setOf("bleed", "bleeding", "blood", "hemorrhage", "wound", "cut", "cuts", "laceration", "gash", "bandage", "gauze", "dressing", "tourniquet", "pressure", "stitch", "suture"),
        setOf("burn", "burns", "burned", "scald", "blister", "blisters", "thermal", "sunburn", "cool", "cooling", "flame", "fire"),
        setOf("fracture", "broken", "break", "bone", "bones", "sprain", "dislocation", "splint", "sling", "brace", "immobilize", "ankle", "wrist", "leg", "arm"),
        setOf("dehydrate", "dehydration", "dehydrated", "thirst", "thirsty", "electrolyte", "electrolytes", "rehydration", "ors", "salt", "sugar", "heatstroke", "heat", "exhaustion", "dizzy", "dizziness"),
        setOf("hypothermia", "cold", "freeze", "freezing", "frostbite", "shiver", "shivering", "warm", "warmth", "insulate", "insulation", "shelter", "tarp", "tent", "bivvy", "blanket"),
        setOf("bite", "bites", "sting", "stings", "snake", "snakebite", "venom", "venomous", "insect", "bee", "wasp", "tick", "spider", "scorpion", "swelling", "allergy", "anaphylaxis"),
        setOf("cpr", "breathing", "breathe", "breath", "airway", "choking", "unconscious", "pulse", "heart", "chest", "resuscitation", "defibrillator", "aed", "faint", "fainted"),
        setOf("compass", "bearing", "azimuth", "heading", "north", "south", "east", "west", "map", "maps", "navigate", "navigation", "direction", "route", "trail", "lost", "gps", "coordinate", "coordinates", "latitude", "longitude", "topographic", "contour", "elevation"),
        setOf("fire", "flame", "tinder", "kindling", "spark", "ignite", "lighter", "match", "matches", "stove", "fuel", "cook", "cooking", "smoke", "charcoal", "wood"),
        setOf("food", "eat", "edible", "forage", "foraging", "ration", "rations", "calorie", "calories", "nutrition", "protein", "cook", "preserve", "spoiled", "mushroom", "plant", "berries"),
        setOf("knot", "knots", "rope", "cord", "cordage", "paracord", "tie", "hitch", "bowline", "clove", "taut", "anchor", "lash", "lashing"),
        setOf("weather", "storm", "storms", "rain", "lightning", "thunder", "wind", "hurricane", "cyclone", "flood", "barometer", "pressure", "cloud", "clouds", "forecast", "fog", "snow", "avalanche"),
        setOf("radio", "signal", "signals", "sos", "mayday", "emergency", "rescue", "beacon", "flare", "whistle", "mirror", "frequency", "vhf", "uhf", "ham", "antenna", "broadcast", "comms", "communication"),
        setOf("battery", "batteries", "power", "charge", "charger", "charging", "solar", "panel", "volt", "voltage", "amp", "watt", "electricity", "circuit", "wire", "fuse", "generator", "usb"),
        setOf("medicine", "medical", "drug", "pill", "tablet", "dose", "dosage", "pain", "fever", "antibiotic", "antiseptic", "allergic", "headache", "migraine", "ibuprofen", "acetaminophen", "paracetamol", "aspirin", "firstaid", "triage"),
        setOf("earthquake", "quake", "seismic", "tsunami", "eruption", "volcano", "wildfire", "landslide", "evacuate", "evacuation", "disaster", "hazard", "emergency", "kit", "bugout"),
        setOf("distance", "length", "measure", "measurement", "mile", "miles", "kilometer", "kilometers", "meter", "meters", "foot", "feet", "yard", "convert", "conversion", "scale", "speed", "pace", "stride"),
        setOf("repair", "fix", "patch", "leak", "puncture", "duct", "tape", "glue", "tool", "tools", "knife", "blade", "sharpen", "saw", "axe", "engine", "tire", "chain", "bike", "bicycle")
    )

    private val tokenToConceptIds: Map<String, List<Int>> by lazy {
        val map = HashMap<String, MutableList<Int>>()
        conceptClusters.forEachIndexed { clusterIdx, words ->
            for (word in words) {
                map.getOrPut(word) { mutableListOf() }.add(clusterIdx)
                val stemmed = simpleStem(word)
                if (stemmed != word && stemmed.length >= 3) {
                    map.getOrPut(stemmed) { mutableListOf() }.add(clusterIdx)
                }
            }
        }
        map
    }

    fun tokenize(text: String, dropStopWords: Boolean = true): List<String> {
        return tokenRegex.findAll(text.lowercase())
            .map { it.value.trimEnd('.', '-', '_') }
            .filter { it.length >= 2 && (!dropStopWords || it !in stopWords) }
            .toList()
    }

    private fun simpleStem(word: String): String {
        if (word.length <= 4) return word
        return when {
            word.endsWith("ation") && word.length > 7 -> word.removeSuffix("ation")
            word.endsWith("ment") && word.length > 6 -> word.removeSuffix("ment")
            word.endsWith("ness") && word.length > 6 -> word.removeSuffix("ness")
            word.endsWith("ing") && word.length > 5 -> word.removeSuffix("ing")
            word.endsWith("ies") && word.length > 4 -> word.removeSuffix("ies") + "y"
            word.endsWith("ed") && word.length > 4 -> word.removeSuffix("ed")
            word.endsWith("es") && word.length > 4 -> word.removeSuffix("es")
            word.endsWith("ly") && word.length > 4 -> word.removeSuffix("ly")
            word.endsWith("s") && !word.endsWith("ss") && word.length > 4 -> word.removeSuffix("s")
            else -> word
        }
    }

    /**
     * Returns expanded synonym terms for a query (useful for OpenZIM FTS4 fallback matching
     * when the user paraphrases a question using synonyms not literally in the archive title).
     */
    fun expandQuerySynonyms(rawTerms: List<String>, maxExtras: Int = 6): List<String> {
        val seen = rawTerms.map { it.lowercase() }.toMutableSet()
        val extras = mutableListOf<String>()
        for (term in rawTerms) {
            val stems = listOf(term.lowercase(), simpleStem(term.lowercase())).distinct()
            val clusterIds = stems.flatMap { tokenToConceptIds[it].orEmpty() }.distinct()
            for (cid in clusterIds) {
                for (candidate in conceptClusters[cid]) {
                    if (candidate.length >= 4 && seen.add(candidate)) {
                        extras.add(candidate)
                        if (extras.size >= maxExtras) return extras
                    }
                }
            }
        }
        return extras
    }

    private fun bucket(key: String): Int =
        (abs(key.hashCode()) % VECTOR_BUCKETS)

    private fun buildFeatureWeights(tokens: List<String>): Map<Int, Double> {
        val raw = HashMap<Int, Double>(tokens.size * 3)
        fun add(key: String, w: Double) {
            val b = bucket(key)
            raw[b] = (raw[b] ?: 0.0) + w
        }
        for (tok in tokens) {
            // Exact word dimension
            add("w:$tok", 1.0)
            // Stem dimension
            val stem = simpleStem(tok)
            if (stem != tok) add("s:$stem", 0.85)
            // Semantic concept cluster dimensions
            val cids = tokenToConceptIds[tok] ?: tokenToConceptIds[stem]
            if (cids != null) {
                for (cid in cids) {
                    add("c:$cid", 1.25)
                }
            }
            // Character 3/4-grams for typo tolerance & morphology
            if (tok.length >= 4) {
                val padded = "^${tok.take(14)}$"
                for (n in 3..4) {
                    if (padded.length >= n) {
                        for (i in 0..(padded.length - n)) {
                            add("g:${padded.substring(i, i + n)}", 0.22)
                        }
                    }
                }
            }
        }
        return raw
    }

    private fun normalizeL2(vec: Map<Int, Double>): Map<Int, Double> {
        var sqSum = 0.0
        for (v in vec.values) sqSum += v * v
        val norm = sqrt(sqSum)
        if (norm <= 1e-9) return emptyMap()
        return vec.mapValues { it.value / norm }
    }

    private fun cosine(a: Map<Int, Double>, b: Map<Int, Double>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val (small, large) = if (a.size <= b.size) a to b else b to a
        var dot = 0.0
        for ((k, v) in small) {
            val other = large[k]
            if (other != null) dot += v * other
        }
        return dot
    }

    /**
     * Reranks arbitrary text candidates (e.g., OpenZIM article titles/snippets) using
     * the same zero-download local semantic vector cosine similarity.
     */
    fun scoreSemanticText(query: String, candidateText: String): Double {
        val qTokens = tokenize(query, dropStopWords = true)
            .ifEmpty { tokenize(query, dropStopWords = false) }
        val cTokens = tokenize(candidateText, dropStopWords = true)
            .ifEmpty { tokenize(candidateText, dropStopWords = false) }
        if (qTokens.isEmpty() || cTokens.isEmpty()) return 0.0
        val qVec = normalizeL2(buildFeatureWeights(qTokens))
        val cVec = normalizeL2(buildFeatureWeights(cTokens))
        return cosine(qVec, cVec)
    }

    fun chunkText(
        documentId: Long,
        rawText: String,
        targetChars: Int = 520,
        overlapChars: Int = 80
    ): List<DocumentChunkEntity> {
        val cleaned = rawText.replace("\r\n", "\n").trim()
        if (cleaned.isEmpty()) return emptyList()

        val paragraphs = cleaned.split(Regex("\n\\s*\n"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val chunks = mutableListOf<String>()
        val buffer = StringBuilder()

        fun flushBuffer() {
            val content = buffer.toString().trim()
            if (content.isNotEmpty()) {
                chunks.add(content)
            }
            val tail = if (content.length > overlapChars) {
                content.takeLast(overlapChars).substringAfter(' ', "")
            } else ""
            buffer.clear()
            if (tail.isNotEmpty()) {
                buffer.append(tail).append("\n")
            }
        }

        for (para in paragraphs) {
            if (para.length > targetChars * 2) {
                var start = 0
                while (start < para.length) {
                    val end = (start + targetChars).coerceAtMost(para.length)
                    chunks.add(para.substring(start, end).trim())
                    if (end == para.length) break
                    start = (end - overlapChars).coerceAtLeast(start + 1)
                }
                continue
            }
            if (buffer.length + para.length > targetChars && buffer.isNotEmpty()) {
                flushBuffer()
            }
            if (buffer.isNotEmpty()) buffer.append("\n\n")
            buffer.append(para)
        }
        if (buffer.isNotEmpty()) {
            val tail = buffer.toString().trim()
            if (chunks.isEmpty() || chunks.last() != tail) {
                chunks.add(tail)
            }
        }

        return chunks.mapIndexed { idx, content ->
            DocumentChunkEntity(
                documentId = documentId,
                chunkIndex = idx,
                heading = extractHeading(content, idx),
                content = content,
                tokenCount = tokenize(content, dropStopWords = false).size
            )
        }
    }

    private fun extractHeading(text: String, idx: Int): String {
        val firstLine = text.lineSequence().firstOrNull()?.trim().orEmpty()
        return when {
            firstLine.startsWith("#") -> firstLine.trimStart('#', ' ').take(48)
            firstLine.length in 4..48 && !firstLine.endsWith(".") -> firstLine
            else -> "Passage ${idx + 1}"
        }
    }

    /**
     * Hybrid search combining BM25 lexical rank + zero-download local semantic vector
     * cosine similarity (with IDF weighting, stemming, character n-grams, and concept clusters)
     * merged via Reciprocal Rank Fusion (RRF).
     */
    fun searchHybrid(
        query: String,
        chunks: List<DocumentChunkEntity>,
        docMetaById: Map<Long, Pair<String, String>>,
        topK: Int = 4,
        k1: Double = 1.5,
        b: Double = 0.75
    ): List<ScoredChunk> {
        if (chunks.isEmpty()) return emptyList()
        val rawTerms = tokenize(query, dropStopWords = true)
            .ifEmpty { tokenize(query, dropStopWords = false) }
            .distinct()
        if (rawTerms.isEmpty()) return emptyList()

        // Pre-tokenize corpus once
        val corpusTokensAll = chunks.map { chunk ->
            val meta = docMetaById[chunk.documentId]
            val titleBoost = meta?.first.orEmpty()
            tokenize("$titleBoost ${chunk.heading} ${chunk.content}", dropStopWords = false)
        }
        val corpusTokensFiltered = corpusTokensAll.map { tokens ->
            tokens.filter { it !in stopWords }.ifEmpty { tokens }
        }

        // --- Leg 1: BM25 lexical ranking ---
        val docFreq = mutableMapOf<String, Int>()
        for (tokens in corpusTokensAll) {
            val unique = tokens.toSet()
            for (term in rawTerms) {
                if (unique.any { it == term || (term.length >= 4 && it.startsWith(term)) }) {
                    docFreq[term] = (docFreq[term] ?: 0) + 1
                }
            }
        }
        val totalDocs = chunks.size.toDouble()
        val avgDl = corpusTokensAll.map { it.size }.average().coerceAtLeast(1.0)

        val bm25Scores = DoubleArray(chunks.size)
        val matchedPerChunk = Array(chunks.size) { mutableListOf<String>() }

        for (idx in chunks.indices) {
            val tokens = corpusTokensAll[idx]
            val dl = tokens.size.toDouble()
            var score = 0.0
            for (term in rawTerms) {
                val tf = tokens.count {
                    it == term || (term.length >= 4 && it.startsWith(term))
                }.toDouble()
                if (tf > 0.0) {
                    matchedPerChunk[idx].add(term)
                    val df = (docFreq[term] ?: 1).toDouble()
                    val idf = ln(((totalDocs - df + 0.5) / (df + 0.5)) + 1.0)
                    val num = tf * (k1 + 1.0)
                    val den = tf + k1 * (1.0 - b + b * (dl / avgDl))
                    score += idf * (num / den)
                }
            }
            if (score > 0.0) {
                val titleLower = docMetaById[chunks[idx].documentId]?.first.orEmpty().lowercase()
                val titleHits = matchedPerChunk[idx].count { titleLower.contains(it) }
                bm25Scores[idx] = score + (titleHits * 0.65)
            }
        }

        // --- Leg 2: Zero-download local semantic vector cosine similarity (TF-IDF + n-gram + concept) ---
        val queryWeights = buildFeatureWeights(rawTerms)
        val chunkRawVecs = corpusTokensFiltered.map { buildFeatureWeights(it) }

        val bucketDf = HashMap<Int, Int>()
        for (vec in chunkRawVecs) {
            for (k in vec.keys) {
                bucketDf[k] = (bucketDf[k] ?: 0) + 1
            }
        }
        fun applyTfIdf(vec: Map<Int, Double>): Map<Int, Double> {
            val out = HashMap<Int, Double>(vec.size)
            for ((k, rawTf) in vec) {
                val df = (bucketDf[k] ?: 0).toDouble()
                val idf = ln(((totalDocs + 1.0) / (df + 1.0))) + 1.0
                val subTf = 1.0 + ln(rawTf.coerceAtLeast(1.0))
                out[k] = subTf * idf
            }
            return normalizeL2(out)
        }

        val queryVec = applyTfIdf(queryWeights)
        val vecScores = DoubleArray(chunks.size)
        for (idx in chunks.indices) {
            val cVec = applyTfIdf(chunkRawVecs[idx])
            vecScores[idx] = cosine(queryVec, cVec)
        }

        // --- Fusion: Reciprocal Rank Fusion (RRF, k = 60) ---
        val bm25Ranking = chunks.indices
            .filter { bm25Scores[it] > 0.0 }
            .sortedByDescending { bm25Scores[it] }
        val vecRanking = chunks.indices
            .filter { vecScores[it] >= 0.18 }
            .sortedByDescending { vecScores[it] }

        val rrfScores = HashMap<Int, Double>()
        bm25Ranking.forEachIndexed { rank, idx ->
            // Slightly favor exact lexical match on top ranks
            rrfScores[idx] = (rrfScores[idx] ?: 0.0) + (1.15 / (RRF_K + rank + 1))
        }
        vecRanking.forEachIndexed { rank, idx ->
            rrfScores[idx] = (rrfScores[idx] ?: 0.0) + (1.0 / (RRF_K + rank + 1))
        }

        val extraSynonyms = expandQuerySynonyms(rawTerms, maxExtras = 6)

        val passesGate: (Int) -> Boolean = { idx ->
            val bm25 = bm25Scores[idx]
            val vec = vecScores[idx]
            val matchCount = matchedPerChunk[idx].size
            if (rawTerms.size <= 1) {
                bm25 >= 1.15 || vec >= 0.36
            } else {
                (matchCount >= 2 && bm25 >= 1.4) ||
                    (matchCount >= 1 && bm25 >= 2.3 && vec >= 0.24) ||
                    vec >= 0.44
            }
        }

        return rrfScores.entries
            .filter { (idx, _) -> passesGate(idx) }
            .sortedByDescending { (idx, rrf) ->
                rrf + (bm25Scores[idx] * 0.002) + (vecScores[idx] * 0.015)
            }
            .take(topK)
            .map { (idx, rrf) ->
                val chunk = chunks[idx]
                val (title, category) = docMetaById[chunk.documentId] ?: ("Document" to "Note")
                val matched = matchedPerChunk[idx].toMutableList()
                if (matched.isEmpty() && extraSynonyms.isNotEmpty()) {
                    val lower = "${chunk.heading} ${chunk.content}".lowercase()
                    matched.addAll(extraSynonyms.filter { lower.contains(it) }.take(2))
                }
                // Expose an interpretable composite score (scaled nicely for UI badges)
                val displayScore = (rrf * 100.0) + (bm25Scores[idx] * 0.25) + (vecScores[idx] * 2.0)
                ScoredChunk(
                    chunk = chunk,
                    docTitle = title,
                    docCategory = category,
                    score = displayScore,
                    matchedTerms = matched.distinct(),
                    denseScore = 0.0,
                    bm25Score = bm25Scores[idx]
                )
            }
    }

    /**
     * Combines BM25 lexical rank with dense neural embedding cosine similarity via RRF.
     */
    fun searchHybridWithDenseVectors(
        query: String,
        queryVector: FloatArray,
        chunks: List<DocumentChunkEntity>,
        denseVectorsByChunkId: Map<Long, FloatArray>,
        docMetaById: Map<Long, Pair<String, String>>,
        topK: Int = 4,
        k1: Double = 1.5,
        b: Double = 0.75
    ): List<ScoredChunk> {
        if (chunks.isEmpty()) return emptyList()
        if (queryVector.isEmpty() || denseVectorsByChunkId.isEmpty()) {
            return searchHybrid(query, chunks, docMetaById, topK, k1, b)
        }
        val rawTerms = tokenize(query, dropStopWords = true)
            .ifEmpty { tokenize(query, dropStopWords = false) }
            .distinct()

        val corpusTokensAll = chunks.map { chunk ->
            val meta = docMetaById[chunk.documentId]
            val titleBoost = meta?.first.orEmpty()
            tokenize("$titleBoost ${chunk.heading} ${chunk.content}", dropStopWords = false)
        }

        val docFreq = mutableMapOf<String, Int>()
        if (rawTerms.isNotEmpty()) {
            for (tokens in corpusTokensAll) {
                val unique = tokens.toSet()
                for (term in rawTerms) {
                    if (unique.any { it == term || (term.length >= 4 && it.startsWith(term)) }) {
                        docFreq[term] = (docFreq[term] ?: 0) + 1
                    }
                }
            }
        }

        val totalDocs = chunks.size.toDouble()
        val avgDl = corpusTokensAll.map { it.size }.average().coerceAtLeast(1.0)
        val bm25Scores = DoubleArray(chunks.size)
        val matchedPerChunk = Array(chunks.size) { mutableListOf<String>() }

        for (idx in chunks.indices) {
            val tokens = corpusTokensAll[idx]
            val dl = tokens.size.toDouble()
            var score = 0.0
            for (term in rawTerms) {
                val tf = tokens.count {
                    it == term || (term.length >= 4 && it.startsWith(term))
                }.toDouble()
                if (tf > 0.0) {
                    matchedPerChunk[idx].add(term)
                    val df = (docFreq[term] ?: 1).toDouble()
                    val idf = ln(((totalDocs - df + 0.5) / (df + 0.5)) + 1.0)
                    val num = tf * (k1 + 1.0)
                    val den = tf + k1 * (1.0 - b + b * (dl / avgDl))
                    score += idf * (num / den)
                }
            }
            if (score > 0.0) {
                val titleLower = docMetaById[chunks[idx].documentId]?.first.orEmpty().lowercase()
                val titleHits = matchedPerChunk[idx].count { titleLower.contains(it) }
                bm25Scores[idx] = score + (titleHits * 0.65)
            }
        }

        val denseScores = DoubleArray(chunks.size)
        for (idx in chunks.indices) {
            val vec = denseVectorsByChunkId[chunks[idx].id]
            if (vec != null && vec.size == queryVector.size) {
                denseScores[idx] = LocalEmbeddingEngine.cosineSimilarity(queryVector, vec)
            }
        }

        val bm25Ranking = chunks.indices
            .filter { bm25Scores[it] > 0.0 }
            .sortedByDescending { bm25Scores[it] }
        val denseRanking = chunks.indices
            .filter { denseScores[it] >= 0.34 }
            .sortedByDescending { denseScores[it] }

        val rrfScores = HashMap<Int, Double>()
        bm25Ranking.forEachIndexed { rank, idx ->
            rrfScores[idx] = (rrfScores[idx] ?: 0.0) + (1.0 / (RRF_K + rank + 1))
        }
        denseRanking.forEachIndexed { rank, idx ->
            // Weight dense semantic vector ranking higher when explicit neural search is active
            rrfScores[idx] = (rrfScores[idx] ?: 0.0) + (1.35 / (RRF_K + rank + 1))
        }

        val extraSynonyms = if (rawTerms.isNotEmpty()) expandQuerySynonyms(rawTerms, maxExtras = 6) else emptyList()

        val passesGate: (Int) -> Boolean = { idx ->
            val dense = denseScores[idx]
            val bm25 = bm25Scores[idx]
            val matchCount = matchedPerChunk[idx].size
            dense >= 0.38 ||
                (dense >= 0.30 && matchCount >= 1) ||
                (rawTerms.isNotEmpty() && matchCount >= minOf(2, rawTerms.size) && bm25 >= 2.6)
        }

        return rrfScores.entries
            .filter { (idx, _) -> passesGate(idx) }
            .sortedByDescending { (idx, rrf) ->
                rrf + (bm25Scores[idx] * 0.002) + (denseScores[idx] * 0.04)
            }
            .take(topK)
            .map { (idx, rrf) ->
                val chunk = chunks[idx]
                val (title, category) = docMetaById[chunk.documentId] ?: ("Document" to "Note")
                val matched = matchedPerChunk[idx].toMutableList()
                if (matched.isEmpty() && extraSynonyms.isNotEmpty()) {
                    val lower = "${chunk.heading} ${chunk.content}".lowercase()
                    matched.addAll(extraSynonyms.filter { lower.contains(it) }.take(2))
                }
                val displayScore = (rrf * 100.0) + (bm25Scores[idx] * 0.25) + (denseScores[idx] * 8.0)
                ScoredChunk(
                    chunk = chunk,
                    docTitle = title,
                    docCategory = category,
                    score = displayScore,
                    matchedTerms = matched.distinct(),
                    denseScore = denseScores[idx],
                    bm25Score = bm25Scores[idx]
                )
            }
    }

    /** Backwards-compatible entry point delegating to hybrid retrieval. */
    fun searchBm25(
        query: String,
        chunks: List<DocumentChunkEntity>,
        docMetaById: Map<Long, Pair<String, String>>,
        topK: Int = 4,
        k1: Double = 1.5,
        b: Double = 0.75
    ): List<ScoredChunk> = searchHybrid(query, chunks, docMetaById, topK, k1, b)
}
