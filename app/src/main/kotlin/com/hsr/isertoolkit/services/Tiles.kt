package com.hsr.isertoolkit.services

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.hsr.isertoolkit.core.ActionResult
import com.hsr.isertoolkit.core.BatteryTuner
import com.hsr.isertoolkit.core.DisplayTuner
import com.hsr.isertoolkit.core.SystemController
import com.hsr.isertoolkit.data.Prefs
import com.hsr.isertoolkit.data.Tweaks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class TileState(val active: Boolean, val subtitle: String? = null)

/** Logika bersama seluruh tile Quick Settings. */
object TileActions {
    private val tweakIds = mapOf("blur" to "blur", "adblock" to "adblock", "thermal" to "thermal", "rotation" to "rotation_btn")
    private val cycle = listOf("balanced", "performance", "gaming", "battery")

    @Volatile private var torchOn = false
    private var torchRegistered = false

    private fun torchIds(ctx: Context): List<String> {
        val cm = ctx.getSystemService(CameraManager::class.java)
        return cm.cameraIdList.filter {
            val c = cm.getCameraCharacteristics(it)
            c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        }
    }

    private fun ensureTorchCallback(ctx: Context) {
        if (torchRegistered) return
        torchRegistered = true
        try {
            ctx.getSystemService(CameraManager::class.java).registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) { torchOn = enabled }
            }, null)
        } catch (e: Exception) { torchRegistered = false }
    }

    suspend fun state(id: String, ctx: Context): TileState = withContext(Dispatchers.IO) {
        val prefs = Prefs(ctx)
        val ctl = SystemController(ctx)
        when (id) {
            in tweakIds -> {
                val d = Tweaks.byId[tweakIds.getValue(id)]!!
                TileState(d.read(ctl) ?: prefs.toggle(d.id) ?: false)
            }
            "eyecare" -> DisplayTuner(ctx).readNight().let { TileState(it.on, "${it.kelvin} K") }
            "extradim" -> DisplayTuner(ctx).readDim().let { TileState(it.first, "${it.second}%") }
            "refresh" -> DisplayTuner(ctx).lockedRate().let { TileState(it != null, if (it != null) "$it Hz" else "Auto") }
            "doze" -> TileState(prefs.bool("doze.enabled"))
            "bypass" -> TileState(BatteryTuner(ctx).bypass)
            "profile" -> prefs.activeProfile.let { TileState(it != "balanced", it.replaceFirstChar { c -> c.uppercase() }) }
            "flashlight" -> { ensureTorchCallback(ctx); TileState(torchOn) }
            else -> TileState(false)
        }
    }

    suspend fun toggle(id: String, ctx: Context): ActionResult = withContext(Dispatchers.IO) {
        val prefs = Prefs(ctx)
        val ctl = SystemController(ctx)
        val now = state(id, ctx).active
        when (id) {
            in tweakIds -> {
                val d = Tweaks.byId[tweakIds.getValue(id)]!!
                val r = d.execute(ctl, !now)
                if (r.ok) prefs.setToggle(d.id, !now)
                r
            }
            "eyecare" -> DisplayTuner(ctx).let { it.writeNight(it.readNight().copy(on = !now)) }
            "extradim" -> DisplayTuner(ctx).let { t -> t.writeDim(!now, t.readDim().second) }
            "refresh" -> DisplayTuner(ctx).let { t ->
                if (now) t.lockRate(null) else {
                    val rates = t.refreshRates()
                    val pref = prefs.int("refresh.pref", 60)
                    t.lockRate(rates.firstOrNull { it == pref } ?: rates.minOrNull())
                }
            }
            "doze" -> { prefs.setBool("doze.enabled", !now); EnforceDozeService.sync(ctx); ActionResult.ok("Enforce Doze ${if (!now) "aktif" else "mati"}") }
            "bypass" -> BatteryTuner(ctx).let { it.apply(it.limit, it.resume, !now) }
            "profile" -> {
                val next = cycle[(cycle.indexOf(prefs.activeProfile) + 1).mod(cycle.size)]
                val out = ctl.applyProfile(next)
                if (out.result.ok) prefs.activeProfile = next
                out.result
            }
            "flashlight" -> try {
                val ids = torchIds(ctx)
                if (ids.isEmpty()) ActionResult.fail("Tidak ada flash belakang") else {
                    val cm = ctx.getSystemService(CameraManager::class.java)
                    ids.forEach { cm.setTorchMode(it, !now) }
                    torchOn = !now
                    ActionResult.ok("Senter ${if (!now) "menyala" else "mati"}")
                }
            } catch (e: Exception) { ActionResult.fail(e.message ?: "Senter gagal") }
            else -> ActionResult.fail("Tile tidak dikenal")
        }
    }
}

abstract class HsrTile(private val key: String, private val title: String) : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onStartListening() { refresh() }

    override fun onClick() {
        scope.launch {
            val r = TileActions.toggle(key, applicationContext)
            if (!r.ok) Toast.makeText(applicationContext, r.message, Toast.LENGTH_LONG).show()
            refresh()
        }
    }

    private fun refresh() {
        scope.launch {
            val s = TileActions.state(key, applicationContext)
            qsTile?.apply {
                label = title
                state = if (s.active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                subtitle = s.subtitle
                updateTile()
            }
        }
    }

    override fun onDestroy() { scope.cancel(); super.onDestroy() }
}

class FlashlightTile : HsrTile("flashlight", "Flashlight")
class BlurTile : HsrTile("blur", "Blur")
class AdBlockTile : HsrTile("adblock", "Ad block")
class ThermalTile : HsrTile("thermal", "Thermal off")
class RotationTile : HsrTile("rotation", "Hide rotate")
class EyeCareTile : HsrTile("eyecare", "Eye Care")
class ExtraDimTile : HsrTile("extradim", "Extra Dim")
class RefreshTile : HsrTile("refresh", "Refresh lock")
class DozeTile : HsrTile("doze", "Enforce Doze")
class ProfileTile : HsrTile("profile", "Profile")
class BypassTile : HsrTile("bypass", "Bypass charging")
