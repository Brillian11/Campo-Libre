package com.example.core

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import java.io.File

enum class DeviceTier(
    val label: String,
    val shortBadge: String,
    val llmRamBudgetMb: Int,
    val recommendedModel: String,
    val recommendedCtx: Int,
    val strictSingleEngine: Boolean
) {
    COMPACT_4GB(
        label = "4 GB Compact Mode",
        shortBadge = "4GB COMPACT",
        llmRamBudgetMb = 1100,
        recommendedModel = "Qwen2.5-0.5B Q4_K_M (~400 MB)",
        recommendedCtx = 2048,
        strictSingleEngine = true
    ),
    STANDARD_8GB(
        label = "8 GB+ Standard Mode",
        shortBadge = "8GB+ STD",
        llmRamBudgetMb = 2400,
        recommendedModel = "Qwen3-1.7B Q4_K_M (~1.1 GB)",
        recommendedCtx = 4096,
        strictSingleEngine = false
    ),
    EXPEDITION_12GB(
        label = "12 GB+ Expedition Mode",
        shortBadge = "12GB+ PRO",
        llmRamBudgetMb = 4200,
        recommendedModel = "Qwen3-1.7B / 3B Q4_K_M",
        recommendedCtx = 4096,
        strictSingleEngine = false
    )
}

data class CpuSimdInfo(
    val hasNeon: Boolean,
    val hasDotProd: Boolean,
    val hasFp16: Boolean,
    val hasI8mm: Boolean,
    val hasSve: Boolean,
    val summary: String
) {
    val supportsAcceleratedMatMul: Boolean get() = hasDotProd || hasFp16 || hasI8mm
}

data class HardwareSnapshot(
    val totalRamMb: Long,
    val availRamMb: Long,
    val appHeapUsedMb: Long,
    val appHeapMaxMb: Long,
    val isLowMemory: Boolean,
    val isLowRamDevice: Boolean,
    val storageFreeGb: Float,
    val storageTotalGb: Float,
    val cpuCores: Int,
    val primaryAbi: String,
    val thermalStatusLabel: String,
    val thermalSeverity: Int,
    val thermalHeadroom: Float?,
    val androidVersion: String,
    val apiLevel: Int,
    val tier: DeviceTier,
    val externalPackDir: String,
    val cpuSimd: CpuSimdInfo = CpuSimdInfo(false, false, false, false, false, "Unknown")
)

class HardwareMonitor(private val context: Context) {

    private val cachedSimd: CpuSimdInfo by lazy { detectCpuSimd() }

    fun snapshot(): HardwareSnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val availRamMb = memInfo.availMem / (1024L * 1024L)
        val runtime = Runtime.getRuntime()
        val heapUsedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)
        val heapMaxMb = runtime.maxMemory() / (1024L * 1024L)

        val tier = when {
            am.isLowRamDevice || totalRamMb <= 5600L -> DeviceTier.COMPACT_4GB
            totalRamMb <= 10240L -> DeviceTier.STANDARD_8GB
            else -> DeviceTier.EXPEDITION_12GB
        }

        val packDir = context.getExternalFilesDir(null) ?: context.filesDir
        val stat = runCatching { StatFs(packDir.absolutePath) }
            .getOrElse { StatFs(Environment.getDataDirectory().absolutePath) }
        val freeBytes = stat.availableBlocksLong * stat.blockSizeLong
        val totalBytes = stat.blockCountLong * stat.blockSizeLong

        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val (thermalLabel, thermalSeverity) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            when (pm.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "Nominal" to 0
                PowerManager.THERMAL_STATUS_LIGHT -> "Light" to 1
                PowerManager.THERMAL_STATUS_MODERATE -> "Moderate (Throttle)" to 2
                PowerManager.THERMAL_STATUS_SEVERE -> "Severe (Pause)" to 3
                PowerManager.THERMAL_STATUS_CRITICAL -> "Critical" to 4
                PowerManager.THERMAL_STATUS_EMERGENCY,
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "Emergency" to 5
                else -> "Nominal" to 0
            }
        } else {
            "API <29 N/A" to 0
        }

        val headroom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { pm.getThermalHeadroom(10) }
                .getOrNull()
                ?.takeIf { !it.isNaN() && it >= 0f }
        } else null

        return HardwareSnapshot(
            totalRamMb = totalRamMb,
            availRamMb = availRamMb,
            appHeapUsedMb = heapUsedMb,
            appHeapMaxMb = heapMaxMb,
            isLowMemory = memInfo.lowMemory,
            isLowRamDevice = am.isLowRamDevice,
            storageFreeGb = freeBytes / (1024f * 1024f * 1024f),
            storageTotalGb = totalBytes / (1024f * 1024f * 1024f),
            cpuCores = Runtime.getRuntime().availableProcessors(),
            primaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
            thermalStatusLabel = thermalLabel,
            thermalSeverity = thermalSeverity,
            thermalHeadroom = headroom,
            androidVersion = Build.VERSION.RELEASE ?: "?",
            apiLevel = Build.VERSION.SDK_INT,
            tier = tier,
            externalPackDir = packDir.absolutePath,
            cpuSimd = cachedSimd
        )
    }

    private fun detectCpuSimd(): CpuSimdInfo {
        val tokens = runCatching {
            val file = File("/proc/cpuinfo")
            if (!file.canRead()) return@runCatching emptySet<String>()
            val set = mutableSetOf<String>()
            file.useLines { lines ->
                lines.filter { it.startsWith("Features", ignoreCase = true) || it.startsWith("flags", ignoreCase = true) }
                    .forEach { line ->
                        line.substringAfter(':').trim().split(Regex("\\s+")).forEach { tok ->
                            if (tok.isNotBlank()) set.add(tok.lowercase())
                        }
                    }
            }
            set
        }.getOrDefault(emptySet())

        val hasNeon = "asimd" in tokens || "neon" in tokens
        val hasDotProd = "asimddp" in tokens
        val hasFp16 = "fphp" in tokens || "asimdhp" in tokens
        val hasI8mm = "i8mm" in tokens
        val hasSve = "sve" in tokens || "sve2" in tokens

        val flags = buildList {
            if (hasDotProd) add("dotprod")
            if (hasFp16) add("fp16")
            if (hasI8mm) add("i8mm")
            if (hasSve) add("sve")
            if (isEmpty() && hasNeon) add("NEON")
        }
        val summary = when {
            hasI8mm -> "ARMv8.6+ (${flags.joinToString(", ")})"
            hasDotProd || hasFp16 -> "ARMv8.2+ (${flags.joinToString(", ")})"
            hasNeon -> "Baseline ARMv8 (NEON)"
            tokens.isEmpty() -> Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
            else -> "Standard (${flags.joinToString(", ").ifBlank { "no SIMD flags" }})"
        }
        return CpuSimdInfo(
            hasNeon = hasNeon,
            hasDotProd = hasDotProd,
            hasFp16 = hasFp16,
            hasI8mm = hasI8mm,
            hasSve = hasSve,
            summary = summary
        )
    }

    fun packStorageUsedBytes(): Long {
        return StorageLocationManager.allPackRoots(context).sumOf { folderSize(it) }
    }

    private fun folderSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { folderSize(it) } ?: 0L
    }
}
