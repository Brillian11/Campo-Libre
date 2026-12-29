package com.example.core

import android.app.ActivityManager
import android.content.Context
import android.os.Environment
import android.os.StatFs
import java.io.File
import kotlin.math.roundToInt

/**
 * Snapshot of real on-device hardware telemetry displayed on the Device Status widget.
 * Never fabricates random readings; unavailable kernel paths fall back cleanly to
 * sysfs CPU frequency scaling ratio or 0% with explicit labels.
 */
data class DeviceTelemetry(
    val cpuRatio: Float = 0f,
    val cpuPercent: Int = 0,
    val cpuLabel: String = "CPU",
    val cpuDetail: String = "",
    val cpuCores: Int = 1,
    val ramUsedMb: Long = 0L,
    val ramTotalMb: Long = 0L,
    val ramRatio: Float = 0f,
    val diskUsedGb: Float = 0f,
    val diskTotalGb: Float = 0f,
    val diskRatio: Float = 0f
)

object DeviceTelemetryCollector {
    private const val BYTES_PER_GB = 1024f * 1024f * 1024f
    private const val BYTES_PER_MB = 1024L * 1024L

    @Volatile
    private var prevProcTotal: Long = -1L

    @Volatile
    private var prevProcIdle: Long = -1L

    fun collect(context: Context, fallbackHardware: HardwareSnapshot? = null): DeviceTelemetry {
        val ram = readRam(context, fallbackHardware)
        val disk = readDisk()
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val cpu = readCpu(cores)

        return DeviceTelemetry(
            cpuRatio = cpu.ratio,
            cpuPercent = (cpu.ratio * 100f).roundToInt().coerceIn(0, 100),
            cpuLabel = cpu.label,
            cpuDetail = cpu.detail,
            cpuCores = cores,
            ramUsedMb = ram.first,
            ramTotalMb = ram.second,
            ramRatio = if (ram.second > 0L) (ram.first.toFloat() / ram.second.toFloat()).coerceIn(0f, 1f) else 0f,
            diskUsedGb = disk.first,
            diskTotalGb = disk.second,
            diskRatio = if (disk.second > 0f) (disk.first / disk.second).coerceIn(0f, 1f) else 0f
        )
    }

    private fun readRam(context: Context, fallbackHardware: HardwareSnapshot?): Pair<Long, Long> {
        val fromSystem = runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                ?: return@runCatching null
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            val totalMb = (info.totalMem / BYTES_PER_MB).coerceAtLeast(0L)
            val availMb = (info.availMem / BYTES_PER_MB).coerceAtLeast(0L)
            val usedMb = (totalMb - availMb).coerceAtLeast(0L)
            usedMb to totalMb
        }.getOrNull()

        if (fromSystem != null && fromSystem.second > 0L) return fromSystem

        val total = fallbackHardware?.totalRamMb ?: 0L
        val avail = fallbackHardware?.availRamMb ?: 0L
        return (total - avail).coerceAtLeast(0L) to total
    }

    private fun readDisk(): Pair<Float, Float> = runCatching {
        val path = Environment.getDataDirectory().path
        val stat = StatFs(path)
        val total = stat.totalBytes.toFloat() / BYTES_PER_GB
        val avail = stat.availableBytes.toFloat() / BYTES_PER_GB
        val used = (total - avail).coerceAtLeast(0f)
        used to total
    }.getOrElse { 0f to 0f }

    private data class CpuReading(val ratio: Float, val label: String, val detail: String)

    private fun readCpu(cores: Int): CpuReading {
        // 1) Try /proc/stat delta (works on older Android & permissive kernels)
        val procReading = readProcStatCpu(cores)
        if (procReading != null) return procReading

        // 2) Fallback: real scaling frequency ratio across CPU cores via sysfs
        val freqReading = readSysfsCpuFreq(cores)
        if (freqReading != null) return freqReading

        return CpuReading(ratio = 0f, label = "CPU", detail = "${cores}c ready")
    }

    private fun readProcStatCpu(cores: Int): CpuReading? = runCatching {
        val file = File("/proc/stat")
        if (!file.canRead()) return@runCatching null
        val firstLine = file.bufferedReader().use { it.readLine() } ?: return@runCatching null
        if (!firstLine.startsWith("cpu ")) return@runCatching null
        val parts = firstLine.trim().split(Regex("\\s+")).drop(1)
        if (parts.size < 4) return@runCatching null
        val nums = parts.mapNotNull { it.toLongOrNull() }
        if (nums.size < 4) return@runCatching null
        val idle = nums[3] + (nums.getOrNull(4) ?: 0L)
        val total = nums.sum()

        val prevT = prevProcTotal
        val prevI = prevProcIdle
        prevProcTotal = total
        prevProcIdle = idle

        if (prevT > 0L && total > prevT) {
            val dTotal = (total - prevT).toFloat()
            val dIdle = (idle - prevI).coerceAtLeast(0L).toFloat()
            val busy = ((dTotal - dIdle) / dTotal).coerceIn(0f, 1f)
            return@runCatching CpuReading(busy, "CPU", "${cores} cores")
        }

        // First sample baseline
        if (total > 0L) {
            val busy = ((total - idle).toFloat() / total.toFloat()).coerceIn(0f, 1f)
            return@runCatching CpuReading(busy, "CPU", "${cores} cores")
        }
        null
    }.getOrNull()

    private fun readSysfsCpuFreq(cores: Int): CpuReading? = runCatching {
        var ratioSum = 0f
        var curSumKhz = 0L
        var count = 0
        val maxCheck = cores.coerceAtMost(16)
        for (i in 0 until maxCheck) {
            val curFile = File("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq")
            val maxFile = File("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq")
            if (!curFile.canRead() || !maxFile.canRead()) continue
            val cur = curFile.readText().trim().toLongOrNull() ?: continue
            val max = maxFile.readText().trim().toLongOrNull() ?: continue
            if (max > 0L && cur >= 0L) {
                ratioSum += (cur.toFloat() / max.toFloat()).coerceIn(0f, 1f)
                curSumKhz += cur
                count++
            }
        }
        if (count == 0) return@runCatching null
        val avgRatio = (ratioSum / count).coerceIn(0f, 1f)
        val avgGhz = curSumKhz.toFloat() / count / 1_000_000f
        CpuReading(
            ratio = avgRatio,
            label = "CPU",
            detail = String.format(java.util.Locale.US, "%.1f GHz · %dc", avgGhz, cores)
        )
    }.getOrNull()
}
