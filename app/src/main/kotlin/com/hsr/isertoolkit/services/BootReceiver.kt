package com.hsr.isertoolkit.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hsr.isertoolkit.core.BatteryTuner
import com.hsr.isertoolkit.core.CpuTuner
import com.hsr.isertoolkit.core.DisplayTuner
import com.hsr.isertoolkit.core.InitBridge
import com.hsr.isertoolkit.core.IoTuner
import com.hsr.isertoolkit.core.SystemController
import com.hsr.isertoolkit.core.ThermalTuner
import com.hsr.isertoolkit.data.Prefs
import com.hsr.isertoolkit.data.Tweaks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Menerapkan ulang setelan yang hilang saat reboot (governor, scheduler, thermal, warna, pengisian, prop debug). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(60_000) { BootApplier(app).run() }
            } finally {
                pending.finish()
            }
        }
    }
}

class BootApplier(private val ctx: Context) {
    private val prefs = Prefs(ctx)

    suspend fun run() {
        // init bridge baru siap setelah sys.boot_completed; tunggu sebentar bila ada.
        var waited = 0
        while (!InitBridge.ready() && waited < 20) { delay(1000); waited++ }

        val ctl = SystemController(ctx)
        val results = mutableListOf<Boolean>()
        fun note(ok: Boolean?) { if (ok != null) results += ok }

        val profile = prefs.activeProfile
        if (profile != "balanced") note(ctl.applyProfile(profile).result.ok)
        note(ThermalTuner(ctx).applySaved()?.ok)
        note(CpuTuner(ctx).applySaved()?.ok)
        note(IoTuner(ctx).applySaved()?.ok)
        note(DisplayTuner(ctx).applySavedColor()?.ok)
        note(BatteryTuner(ctx).applySaved()?.ok)

        // Prop non-persisten (mis. debug.hwui.renderer) dan tweak aktif lain.
        for (d in Tweaks.all) {
            if (d.id == "thermal" || d.id == "selinux" || d.dev) continue
            if (prefs.toggle(d.id) == true) note(d.execute(ctl, true).ok)
        }
        EnforceDozeService.sync(ctx)
        prefs.setStr("boot.last", "${results.count { it }}/${results.size} diterapkan")
    }
}
