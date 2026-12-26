package com.example.core

import com.example.data.db.PackEntryEntity

/**
 * Keeps semantic embedding models strictly separated from conversational Chatbot LLMs.
 */
object ModelRoleClassifier {

    private val embeddingKeywords = listOf(
        "embeddinggemma",
        "nomic-embed",
        "minilm",
        "all-minilm",
        "bge-",
        "e5-",
        "gte-",
        "arctic-embed",
        "mxbai-embed",
        "qwen3-embedding",
        "qwen2-embedding",
        "jina-embeddings",
        "stella",
        "granite-embedding",
        "-embed",
        "_embed",
        "/embed",
        "embeddings"
    )

    fun isEmbeddingNameOrRepo(text: String): Boolean {
        val lower = text.trim().lowercase()
        if (lower.isEmpty()) return false
        return embeddingKeywords.any { lower.contains(it) }
    }

    fun isEmbeddingModel(pack: PackEntryEntity): Boolean {
        if (pack.kind.equals("EMBED", ignoreCase = true)) return true
        if (isEmbeddingNameOrRepo(pack.name)) return true
        if (isEmbeddingNameOrRepo(pack.sourceKey.orEmpty())) return true
        if (isEmbeddingNameOrRepo(pack.localFilePath.orEmpty())) return true
        return false
    }

    fun isEmbeddingRepo(repo: HfGgufModel): Boolean =
        isEmbeddingNameOrRepo("${repo.repoId} ${repo.displayName}")

    fun isChatbotGgufPack(pack: PackEntryEntity): Boolean =
        !pack.localFilePath.isNullOrBlank() &&
            pack.expectedExtension.equals("gguf", ignoreCase = true) &&
            !isEmbeddingModel(pack)

    fun isEmbeddingGgufPack(pack: PackEntryEntity): Boolean =
        !pack.localFilePath.isNullOrBlank() &&
            pack.expectedExtension.equals("gguf", ignoreCase = true) &&
            isEmbeddingModel(pack)

    fun resolvePackKind(repoId: String, fileName: String): String =
        if (isEmbeddingNameOrRepo("$repoId/$fileName")) "EMBED" else "LLM"
}
