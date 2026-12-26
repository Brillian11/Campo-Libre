package com.example.core

import dev.ffmpegkit.llama.Llama
import dev.ffmpegkit.llama.LlamaConfig
import dev.ffmpegkit.llama.LlamaModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * On-device GGUF text embedding engine powered by llama.cpp (`Llama.embed`).
 * Strictly dedicated to semantic vector indexing and retrieval (RAG) — separate
 * from conversational chatbot LLM inference in [LocalLlamaEngine].
 */
object LocalEmbeddingEngine {

    private val mutex = Mutex()
    private var loadedHandle: LlamaModel? = null
    private var loadedPath: String? = null

    val isLoaded: Boolean get() = loadedHandle != null
    val activeModelPath: String? get() = loadedPath

    suspend fun loadModel(
        modelPath: String,
        threads: Int = 2,
        contextSize: Int = 512,
        forceReload: Boolean = false
    ): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                val maxCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
                val safeThreads = threads.coerceIn(1, maxCores.coerceAtMost(4))
                val safeCtx = contextSize.coerceIn(256, 2048)
                if (!forceReload && loadedPath == modelPath && loadedHandle != null) {
                    return@runCatching
                }
                releaseLocked()
                val config = LlamaConfig(
                    contextSize = safeCtx,
                    threads = safeThreads
                )
                loadedHandle = Llama.loadModel(modelPath = modelPath, config = config)
                loadedPath = modelPath
            }
        }
    }

    suspend fun embed(text: String): Result<FloatArray> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                val handle = loadedHandle
                    ?: error("No semantic embedding model is loaded.")
                val trimmed = text.trim()
                require(trimmed.isNotEmpty()) { "Cannot embed blank text." }
                val raw = Llama.embed(handle, trimmed)
                require(raw.isNotEmpty()) { "Embedding model returned an empty vector." }
                require(raw.none { it.isNaN() || it.isInfinite() }) {
                    "Embedding model returned invalid NaN/Infinite values."
                }
                var sumSq = 0.0
                for (v in raw) sumSq += v.toDouble() * v.toDouble()
                require(sumSq > 1e-9) {
                    "This GGUF model produced a zero embedding vector and does not support semantic embeddings."
                }
                normalizeL2(raw)
            }
        }
    }

    suspend fun unload() = withContext(Dispatchers.IO) {
        mutex.withLock {
            releaseLocked()
        }
    }

    private suspend fun releaseLocked() {
        val current = loadedHandle
        loadedHandle = null
        loadedPath = null
        if (current != null) {
            runCatching { Llama.releaseModel(current) }
        }
    }

    fun normalizeL2(vector: FloatArray): FloatArray {
        if (vector.isEmpty()) return vector
        var sumSq = 0.0
        for (v in vector) {
            sumSq += v.toDouble() * v.toDouble()
        }
        if (sumSq <= 1e-12) return vector
        val invNorm = (1.0 / sqrt(sumSq)).toFloat()
        val out = FloatArray(vector.size)
        for (i in vector.indices) {
            out[i] = vector[i] * invNorm
        }
        return out
    }

    fun cosineSimilarity(a: FloatArray, b: FloatArray): Double {
        if (a.isEmpty() || b.isEmpty() || a.size != b.size) return 0.0
        var dot = 0.0
        var magA = 0.0
        var magB = 0.0
        for (i in a.indices) {
            val va = a[i].toDouble()
            val vb = b[i].toDouble()
            dot += va * vb
            magA += va * va
            magB += vb * vb
        }
        val denom = sqrt(magA) * sqrt(magB)
        return if (denom <= 1e-12) 0.0 else (dot / denom).coerceIn(-1.0, 1.0)
    }

    fun floatArrayToBlob(vector: FloatArray): ByteArray {
        val buffer = ByteBuffer.allocate(vector.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (v in vector) {
            buffer.putFloat(v)
        }
        return buffer.array()
    }

    fun blobToFloatArray(blob: ByteArray): FloatArray {
        if (blob.isEmpty() || blob.size % 4 != 0) return FloatArray(0)
        val buffer = ByteBuffer.wrap(blob).order(ByteOrder.LITTLE_ENDIAN)
        val count = blob.size / 4
        val out = FloatArray(count)
        for (i in 0 until count) {
            out[i] = buffer.getFloat()
        }
        return out
    }
}
