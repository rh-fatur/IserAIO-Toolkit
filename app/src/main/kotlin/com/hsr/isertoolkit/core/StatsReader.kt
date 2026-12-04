package com.hsr.isertoolkit.core

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Nilai null = tidak bisa dibaca di perangkat ini (ditampilkan "--", bukan angka karangan). */
data class SystemStats(
    val cpuPercent: Float?,
    val gpuPercent: Float?,
    val cpuTemp: Float?,
    val gpuTemp: Float?,
    val ramUsedGb: Float,
    val ramTotalGb: Float,
    val batteryPercent: Int,
    val batteryTemp: Float?,
    val charging: Boolean,
)

class StatsReader(private val ctx: Context) {
    private var prevTotal = 0L
    private var prevIdle = 0L
    private var zones: List<Pair<File, String>>? = null

    suspend fun read(): SystemStats = withContext(Dispatchers.IO) {
        val am = ctx.getSystemService(ActivityManager::class.java)
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val gb = 1024f * 1024f * 1024f

        val bat = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = bat?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = bat?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val temp = bat?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val status = bat?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        SystemStats(
            cpuPercent = cpuLoad(),
            gpuPercent = gpuLoad(),
            cpuTemp = zoneTemp(listOf("cpu", "soc", "tsens_tz_sensor", "mtktscpu", "cpuss", "big", "little")),
            gpuTemp = zoneTemp(listOf("gpu", "gpuss", "mtktsgpu")),
            ramUsedGb = (mi.totalMem - mi.availMem) / gb,
            ramTotalGb = mi.totalMem / gb,
            batteryPercent = if (level >= 0 && scale > 0) level * 100 / scale else 0,
            batteryTemp = if (temp != Int.MIN_VALUE) temp / 10f else null,
            charging = charging,
        )
    }

    // ---------------------------------------------------------------- CPU

    private suspend fun cpuLoad(): Float? {
        var line: String? = try {
            File("/proc/stat").bufferedReader().use { it.readLine() }
        } catch (e: Exception) { null }

        // Android 8+ memblokir /proc/stat untuk app biasa; pakai root hanya jika sudah pernah diberikan.
        if (line.isNullOrBlank() && RootShell.knownRoot == true) {
            line = RootShell.exec("head -n1 /proc/stat", 3000).out.ifBlank { null }
        }
        if (!line.isNullOrBlank()) {
            val parts = line.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
            if (parts.size >= 5) {
                val total = parts.take(8).sum()
                val idle = parts[3] + parts[4]
                val dTotal = total - prevTotal
                val dIdle = idle - prevIdle
                val first = prevTotal == 0L
                prevTotal = total
                prevIdle = idle
                if (!first && dTotal > 0) {
                    return ((dTotal - dIdle) * 100f / dTotal).coerceIn(0f, 100f)
                }
            }
        }
        return cpuFreqLoad()
    }

    /** Perkiraan beban dari rasio frekuensi berjalan terhadap frekuensi maksimum seluruh core. */
    private fun cpuFreqLoad(): Float? {
        val dirs = File("/sys/devices/system/cpu").listFiles { f -> f.name.matches(Regex("cpu\\d+")) } ?: return null
        var sum = 0f
        var n = 0
        for (d in dirs) {
            val cur = readLong(File(d, "cpufreq/scaling_cur_freq")) ?: continue
            val max = readLong(File(d, "cpufreq/cpuinfo_max_freq")) ?: continue
            if (max > 0) { sum += cur.toFloat() / max; n++ }
        }
        return if (n > 0) (sum / n * 100f).coerceIn(0f, 100f) else null
    }

    // ---------------------------------------------------------------- GPU

    private val gpuPaths = listOf(
        "/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage",
        "/sys/class/kgsl/kgsl-3d0/gpubusy",
        "/sys/kernel/gpu/gpu_busy",
        "/sys/kernel/ged/hal/gpu_utilization",
        "/proc/mali/utilization",
        "/sys/module/ged/parameters/gpu_loading",
    )

    private fun gpuLoad(): Float? {
        for (path in gpuPaths) {
            val text = try { File(path).readText() } catch (e: Exception) { continue }
            val nums = Regex("\\d+").findAll(text).mapNotNull { it.value.toLongOrNull() }.toList()
            if (nums.isEmpty()) continue
            val v = if (path.endsWith("gpubusy") && nums.size >= 2 && nums[1] > 0) {
                nums[0] * 100f / nums[1]
            } else {
                nums[0].toFloat()
            }
            if (v in 0f..100f) return v
        }
        return null
    }

    // ---------------------------------------------------------------- Suhu

    private fun zoneTemp(keys: List<String>): Float? {
        val list = zones ?: scanZones().also { zones = it }
        for ((dir, type) in list) {
            if (keys.none { type.contains(it, ignoreCase = true) }) continue
            val raw = readLong(File(dir, "temp")) ?: continue
            val c = if (raw > 1000 || raw < -1000) raw / 1000f else raw.toFloat()
            if (c in 1f..120f) return c
        }
        return null
    }

    private fun scanZones(): List<Pair<File, String>> {
        val dirs = File("/sys/class/thermal").listFiles { f -> f.name.startsWith("thermal_zone") } ?: return emptyList()
        return dirs.sortedBy { it.name.removePrefix("thermal_zone").toIntOrNull() ?: 0 }
            .mapNotNull { d ->
                val type = try { File(d, "type").readText().trim() } catch (e: Exception) { return@mapNotNull null }
                d to type
            }
    }

    private fun readLong(f: File): Long? =
        try { f.readText().trim().toLongOrNull() } catch (e: Exception) { null }
}
