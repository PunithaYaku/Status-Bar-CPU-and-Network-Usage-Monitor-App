package com.punitha.status_bar_monitor

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.TrafficStats
import android.os.BatteryManager
import java.io.File
import java.io.RandomAccessFile

class StatsPlugin(private val context: Context) {

    private var lastRxBytes  = TrafficStats.getTotalRxBytes()
    private var lastTimeMs   = System.currentTimeMillis()
    private var lastCpuTotal = 0L
    private var lastCpuIdle  = 0L

    fun getStats(): Map<String, Any> = mapOf(
        "cpu"          to getCpuUsage(),
        "ram"          to getRamInfo(),
        "networkSpeed" to getNetworkSpeed(),
        "temperature"  to getTemperature(),
    )

    // ── CPU ──────────────────────────────────────────────────────────────────

    private fun getCpuUsage(): Double {
        // Android 9+ restricts /proc/stat for privacy (returns all-zero rows).
        // Fall through three methods until one gives a usable value.
        val stat = readProcStat()
        if (stat != null) return stat
        val avg = readLoadAvg()
        if (avg != null) return avg
        val freq = readCpuFreq()
        if (freq != null) return freq
        return 0.0
    }

    private fun readProcStat(): Double? {
        return try {
            val line  = RandomAccessFile("/proc/stat", "r").use { it.readLine() } ?: return null
            val parts = line.trim().split("\\s+".toRegex())
            if (parts.size < 8) return null
            val user    = parts[1].toLong()
            val nice    = parts[2].toLong()
            val system  = parts[3].toLong()
            val idle    = parts[4].toLong()
            val iowait  = parts[5].toLong()
            val irq     = parts[6].toLong()
            val softirq = parts[7].toLong()
            val total   = user + nice + system + idle + iowait + irq + softirq
            // If all fields are zero, Android has blocked this file.
            if (total == 0L) return null
            val totalDiff = total - lastCpuTotal
            val idleDiff  = idle  - lastCpuIdle
            lastCpuTotal  = total
            lastCpuIdle   = idle
            // First call or no change → inconclusive, try next method.
            if (totalDiff <= 0L) return null
            ((totalDiff - idleDiff).toDouble() / totalDiff * 100.0).coerceIn(0.0, 100.0)
        } catch (_: Exception) {
            null
        }
    }

    // /proc/loadavg is usually still accessible on Android 9+.
    // Dividing 1-min load by core count converts it to a CPU-% estimate.
    private fun readLoadAvg(): Double? {
        return try {
            val text = File("/proc/loadavg").readText().trim()
            val load = text.split(" ").firstOrNull()?.toDouble() ?: return null
            if (load <= 0.0) return null
            val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
            (load / cores * 100.0).coerceAtMost(100.0)
        } catch (_: Exception) {
            null
        }
    }

    // Fallback: ratio of current CPU frequency to maximum frequency across all cores.
    // Not true utilisation, but shows non-zero when the phone is actually busy.
    private fun readCpuFreq(): Double? {
        return try {
            val cpuBase  = File("/sys/devices/system/cpu")
            var curTotal = 0L
            var maxTotal = 0L
            cpuBase.listFiles()
                ?.filter  { it.name.matches(Regex("cpu\\d+")) }
                ?.forEach { core ->
                    val cur = File(core, "cpufreq/scaling_cur_freq")
                    val max = File(core, "cpufreq/cpuinfo_max_freq")
                    if (cur.exists() && max.exists()) {
                        curTotal += cur.readText().trim().toLongOrNull() ?: 0L
                        maxTotal += max.readText().trim().toLongOrNull() ?: 0L
                    }
                }
            if (maxTotal == 0L) null
            else (curTotal.toDouble() / maxTotal * 100.0).coerceIn(0.0, 100.0)
        } catch (_: Exception) {
            null
        }
    }

    // ── RAM ──────────────────────────────────────────────────────────────────

    private fun getRamInfo(): Map<String, Long> {
        val mi = ActivityManager.MemoryInfo()
        (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mi)
        return mapOf(
            "total"     to mi.totalMem,
            "available" to mi.availMem,
            "used"      to (mi.totalMem - mi.availMem),
        )
    }

    // ── Network ──────────────────────────────────────────────────────────────

    private fun getNetworkSpeed(): Double {
        val now     = System.currentTimeMillis()
        val rx      = TrafficStats.getTotalRxBytes()
        val elapsed = (now - lastTimeMs).coerceAtLeast(1)
        val speed   = ((rx - lastRxBytes).coerceAtLeast(0) * 1000.0) / elapsed
        lastRxBytes = rx
        lastTimeMs  = now
        return speed
    }

    // ── Temperature ──────────────────────────────────────────────────────────

    private fun getTemperature(): Float {
        File("/sys/class/thermal").takeIf { it.exists() }
            ?.listFiles()
            ?.filter { it.name.startsWith("thermal_zone") }
            ?.forEach { zone ->
                val type = File(zone, "type").takeIf { it.exists() }
                    ?.readText()?.trim()?.lowercase() ?: return@forEach
                val raw  = File(zone, "temp").takeIf { it.exists() }
                    ?.readText()?.trim()?.toLongOrNull() ?: return@forEach
                if (type.contains("cpu") || type.contains("soc") || type.contains("skin")) {
                    val c = if (raw > 1000) raw / 1000f else raw.toFloat()
                    if (c in 0f..120f) return c
                }
            }
        return getBatteryTemperature()
    }

    private fun getBatteryTemperature(): Float {
        val raw = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        return raw / 10f
    }
}
