package com.hsr.isertoolkit.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Jembatan ke init.rc (rom/init/hsr.rc), tanpa daemon dan tanpa root.
 *   app  : set  sys.hsr.req.<nama> = <nilai>     (diizinkan sepolicy untuk app ini)
 *   init : `on property:sys.hsr.req.<nama>=<nilai>` menjalankan aksi (setprop/write sysfs) sebagai init
 *   init : set  sys.hsr.ack.<nama> = <nilai>     (konfirmasi)
 * Aplikasi menunggu ack, jadi "berhasil" berarti init benar-benar menjalankannya.
 */
object InitBridge {
    private const val READY = "sys.hsr.init.ready"

    /** Blocking ringan; panggil dari thread IO. */
    fun ready(): Boolean = SystemProps.get(READY, "") == "1"

    suspend fun request(name: String, value: String, timeoutMs: Long = 2500): ActionResult =
        withContext(Dispatchers.IO) {
            if (!ready()) return@withContext ActionResult.fail("init bridge tidak aktif (hsr.rc belum terpasang)")
            val ack = "sys.hsr.ack.$name"
            SystemProps.setViaApi(ack, "")
            if (!SystemProps.setViaApi("sys.hsr.req.$name", value)) {
                return@withContext ActionResult.fail("Ditolak sepolicy: app tidak boleh menulis sys.hsr.req.$name")
            }
            var waited = 0L
            while (waited < timeoutMs) {
                if (SystemProps.get(ack, "") == value) return@withContext ActionResult.ok("$name=$value (init)")
                delay(100)
                waited += 100
            }
            ActionResult.fail("init tidak membalas ack untuk $name=$value (blok trigger belum ada di hsr.rc?)")
        }
}
