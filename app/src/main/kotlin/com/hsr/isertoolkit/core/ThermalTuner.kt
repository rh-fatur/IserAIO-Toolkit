package com.hsr.isertoolkit.core

import android.content.Context
import com.hsr.isertoolkit.data.Prefs

/** Mode thermal: default | adaptive | disabled | custom. Adaptive berjalan di app (saat app terbuka). */
class ThermalTuner(ctx: Context) {
    private val prefs = Prefs(ctx)
    private val ctl = SystemController(ctx)

    var mode: String
        get() = prefs.str("thermal.mode", "default")
        set(v) = prefs.setStr("thermal.mode", v)
    var capC: Int
        get() = prefs.int("thermal.cap", 45)
        set(v) = prefs.setInt("thermal.cap", v)
    var adaptiveC: Int
        get() = prefs.int("thermal.adaptive", 44)
        set(v) = prefs.setInt("thermal.adaptive", v)

    suspend fun apply(newMode: String, cap: Int = capC): ActionResult {
        val r = when (newMode) {
            "disabled" -> ctl.setThermalOff(true)
            "custom" -> {
                val on = ctl.setThermalOff(false)
                if (!on.ok) on else InitBridge.requestArgs("thermalcap", mapOf("temp" to (cap * 1000).toString()))
            }
            else -> ctl.setThermalOff(false) // default dan adaptive
        }
        if (r.ok) { mode = newMode; if (newMode == "custom") capC = cap }
        return r
    }

    suspend fun applySaved(): ActionResult? = if (mode == "default") null else apply(mode)
}
