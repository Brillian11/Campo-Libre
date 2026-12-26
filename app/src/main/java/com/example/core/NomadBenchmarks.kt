package com.example.core

import com.example.data.NomadRepository
import com.example.data.db.BenchmarkResultEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import kotlin.math.roundToInt

object NomadBenchmarks {

    /**
     * Executes real on-device micro-benchmarks measuring:
     * 1) Streaming SHA-256 pack verification throughput (MB/s)
     * 2) Local BM25 retrieval latency p95 across the current Room corpus (ms)
     * 3) Chunking throughput (KB/s)
     */
    suspend fun runSuite(
        repository: NomadRepository,
        deviceTierLabel: String
    ): List<BenchmarkResultEntity> = withContext(Dispatchers.IO) {
        val results = mutableListOf<BenchmarkResultEntity>()

        // 1. SHA-256 throughput over 16 MB in-memory buffer
        val payload = ByteArray(1024 * 1024) { (it * 31 + 7).toByte() }
        val digest = MessageDigest.getInstance("SHA-256")
        val shaStart = System.nanoTime()
        repeat(16) { digest.update(payload) }
        digest.digest()
        val shaMs = ((System.nanoTime() - shaStart) / 1_000_000.0).coerceAtLeast(0.5)
        val mbPerSec = (16.0 / (shaMs / 1000.0))
        results.add(
            BenchmarkResultEntity(
                label = "SHA-256 Pack Verify",
                metricValue = "${mbPerSec.roundToInt()} MB/s",
                detail = "16 MB streamed · ${"%.1f".format(shaMs)} ms",
                deviceTier = deviceTierLabel
            )
        )

        // 2. BM25 retrieval p95 across 12 queries
        val probes = listOf(
            "4 GB RAM governor unload",
            "GPL-3.0 libzim license",
            "boil water altitude minutes",
            "hypothermia treatment",
            "PMTiles MapLibre offline",
            "SHA-256 verification",
            "Haversine bearing compass",
            "air-gapped INTERNET permission",
            "Qwen3 compact model",
            "sqlite-vec FTS5 hybrid",
            "battery conservation airplane",
            "heat stroke cooling"
        )
        val latencies = mutableListOf<Long>()
        var lastCount = 0
        for (probe in probes) {
            val (_, ms, count) = repository.searchLocalCorpus(probe, topK = 4)
            latencies.add(ms)
            lastCount = count
        }
        latencies.sort()
        val p95 = latencies.getOrElse(((latencies.size - 1) * 0.95).toInt()) { latencies.last() }
        val avg = latencies.average()
        results.add(
            BenchmarkResultEntity(
                label = "BM25 Retrieval p95",
                metricValue = "$p95 ms",
                detail = "Avg ${"%.1f".format(avg)} ms · $lastCount chunks",
                deviceTier = deviceTierLabel
            )
        )

        // 3. Text Chunker throughput
        val sampleText = buildString {
            repeat(120) {
                appendLine("Section $it: Offline field notes verify water boiling duration, shelter insulation, and radio schedules without cloud dependency.\n")
            }
        }
        val chunkStart = System.nanoTime()
        val generated = LocalRetriever.chunkText(0L, sampleText)
        val chunkMs = ((System.nanoTime() - chunkStart) / 1_000_000.0).coerceAtLeast(0.5)
        val kbPerSec = ((sampleText.toByteArray().size / 1024.0) / (chunkMs / 1000.0))
        results.add(
            BenchmarkResultEntity(
                label = "Recursive Chunker",
                metricValue = "${kbPerSec.roundToInt()} KB/s",
                detail = "${generated.size} chunks · ${"%.1f".format(chunkMs)} ms",
                deviceTier = deviceTierLabel
            )
        )

        results
    }
}
