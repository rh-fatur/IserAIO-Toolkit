package com.hsr.isertoolkit.core

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import com.hsr.isertoolkit.data.Prefs

data class BatteryInfo(
    val level: Int, val tempC: Float?, val voltageMv: Int, val currentMa: Int?,
    val status: String, val health: String, val healthPct: Int?, val cycles: Int?, val plugged: Boolean,
)

/** Info baterai (API publik) + batas pengisian / bypass lewat init bridge (butuh node kernel). */
class BatteryTuner(private val ctx: Context) {
    private val prefs = Prefs(ctx)

    companion object {
        const val NODE_LIMIT = "/sys/class/power_supply/battery/charge_control_end_threshold"
        const val NODE_START = "/sys/class/power_supply/battery/charge_control_start_threshold"
        const val NODE_BYPASS = "/sys/class/power_supply/battery/input_suspend"
    }

    fun read(): BatteryInfo {
        val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val bm = ctx.getSystemService(BatteryManager::class.java)
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
        val scale = (i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100).coerceAtLeast(1)
        val temp = i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val status = when (i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
            else -> "Unknown"
        }
        val health = when (i?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
            else -> "Unknown"
        }
        val sdk34 = Build.VERSION.SDK_INT >= 34
        val cycles = if (sdk34) i?.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1)?.takeIf { it >= 0 } else null
        // BATTERY_PROPERTY_STATE_OF_HEALTH (=10) tidak ada di SDK 34; pakai nilai literal, aman bila tidak didukung.
        val pct = if (sdk34) {
            try { bm.getIntProperty(10).takeIf { it in 1..100 } } catch (e: Exception) { null }
        } else null
        val cur = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW).takeIf { it != Int.MIN_VALUE && it != 0 }
        return BatteryInfo(
            level = level * 100 / scale,
            tempC = if (temp != Int.MIN_VALUE) temp / 10f else null,
            voltageMv = i?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0,
            currentMa = cur?.let { kotlin.math.abs(it) / 1000 },
            status = status, health = health, healthPct = pct, cycles = cycles,
            plugged = (i?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0,
        )
    }

    fun limitNodeVisible(): Boolean = Sysfs.exists(NODE_LIMIT)
    fun bypassNodeVisible(): Boolean = Sysfs.exists(NODE_BYPASS)

    var limit: Int
        get() = prefs.int("charge.limit", 100)
        set(v) { prefs.setInt("charge.limit", v) }
    var resume: Int
        get() = prefs.int("charge.resume", 90)
        set(v) { prefs.setInt("charge.resume", v) }
    var bypass: Boolean
        get() = prefs.bool("charge.bypass")
        set(v) { prefs.setBool("charge.bypass", v) }
    var forceControls: Boolean
        get() = prefs.bool("charge.force")
        set(v) { prefs.setBool("charge.force", v) }

    suspend fun apply(limit: Int, resume: Int, bypass: Boolean): ActionResult {
        val args = mapOf("limit" to limit.toString(), "start" to resume.toString(), "bypass" to if (bypass) "1" else "0")
        var r = InitBridge.requestArgs("charge", args)
        if (!r.ok && RootShell.isRootAvailable()) {
            val s = RootShell.exec(
                "echo $limit > $NODE_LIMIT; echo $resume > $NODE_START; echo ${if (bypass) 1 else 0} > $NODE_BYPASS"
            )
            r = if (s.ok) ActionResult.ok("Pengisian diatur (root)") else ActionResult.fail("Node pengisian tidak bisa ditulis: ${s.err.ifEmpty { r.message }}")
        }
        if (r.ok) { this.limit = limit; this.resume = resume; this.bypass = bypass }
        return if (r.ok) ActionResult.ok("Batas pengisian $limit%${if (bypass) ", bypass aktif" else ""}") else r
    }

    suspend fun applySaved(): ActionResult? =
        if (limit >= 100 && !bypass) null else apply(limit, resume, bypass)
}
