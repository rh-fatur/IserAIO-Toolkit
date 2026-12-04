package com.hsr.isertoolkit.core

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper

data class FlashOutcome(val frontHw: Boolean, val backHw: Boolean, val error: String?)

/** Senter nyata lewat Camera2 torch (tanpa izin kamera). */
class FlashlightController(ctx: Context) {
    private val cm = ctx.getSystemService(CameraManager::class.java)
    private val frontIds = mutableListOf<String>()
    private val backIds = mutableListOf<String>()
    private val active = mutableSetOf<String>()

    /** Dipanggil (thread utama) saat seluruh torch mati. */
    var onAllOff: (() -> Unit)? = null

    val hasFrontFlash: Boolean get() = frontIds.isNotEmpty()
    val hasBackFlash: Boolean get() = backIds.isNotEmpty()
    val activeCount: Int get() = synchronized(active) { active.size }

    init {
        try {
            for (id in cm.cameraIdList) {
                val ch = cm.getCameraCharacteristics(id)
                if (ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) != true) continue
                when (ch.get(CameraCharacteristics.LENS_FACING)) {
                    CameraCharacteristics.LENS_FACING_FRONT -> frontIds += id
                    CameraCharacteristics.LENS_FACING_BACK -> backIds += id
                }
            }
        } catch (e: Exception) { /* tidak ada kamera */ }
        try {
            cm.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    val empty = synchronized(active) {
                        if (enabled) active += cameraId else active -= cameraId
                        active.isEmpty()
                    }
                    if (empty) onAllOff?.invoke()
                }
            }, Handler(Looper.getMainLooper()))
        } catch (e: Exception) { /* abaikan */ }
    }

    /** mode: "" (mati) | "front" | "both". */
    fun apply(mode: String): FlashOutcome {
        for (id in frontIds + backIds) {
            try { cm.setTorchMode(id, false) } catch (e: Exception) { /* abaikan */ }
        }
        if (mode.isEmpty()) return FlashOutcome(false, false, null)

        var err: String? = null
        var front = false
        var back = false
        for (id in frontIds) {
            try { cm.setTorchMode(id, true); front = true } catch (e: Exception) { err = e.message }
        }
        if (mode == "both") {
            for (id in backIds) {
                try { cm.setTorchMode(id, true); back = true } catch (e: Exception) { err = e.message }
            }
        }
        return FlashOutcome(front, back, err)
    }
}
