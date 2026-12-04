package com.hsr.isertoolkit.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Baca/tulis system property.
 *  - get : refleksi android.os.SystemProperties, fallback `getprop` (tanpa root).
 *  - set : refleksi (berhasil bila app berstatus sistem) -> root (`setprop`/`resetprop`).
 * Setiap penulisan diverifikasi dengan membaca balik, jadi "berhasil" berarti benar-benar berubah.
 */
object SystemProps {
    private val cls: Class<*>? by lazy {
        try { Class.forName("android.os.SystemProperties") } catch (e: Throwable) { null }
    }
    private val getMethod by lazy {
        try { cls?.getMethod("get", String::class.java, String::class.java) } catch (e: Throwable) { null }
    }
    private val setMethod by lazy {
        try { cls?.getMethod("set", String::class.java, String::class.java) } catch (e: Throwable) { null }
    }

    /** Blocking ringan; panggil dari thread IO. */
    fun get(key: String, default: String = ""): String {
        try {
            val v = getMethod?.invoke(null, key, "") as? String
            if (!v.isNullOrEmpty()) return v
        } catch (e: Throwable) { /* lanjut ke fallback */ }
        try {
            val p = Runtime.getRuntime().exec(arrayOf("getprop", key))
            val v = p.inputStream.bufferedReader().readText().trim()
            p.waitFor()
            if (v.isNotEmpty()) return v
        } catch (e: Throwable) { /* abaikan */ }
        return default
    }

    /** Tulis lewat API saja (tanpa root); true bila nilai terbaca balik sama. */
    fun setViaApi(key: String, value: String): Boolean = try {
        setMethod?.invoke(null, key, value)
        get(key) == value
    } catch (e: Throwable) { false }

    suspend fun set(key: String, value: String): ActionResult = withContext(Dispatchers.IO) {
        try {
            setMethod?.invoke(null, key, value)
            if (get(key) == value) return@withContext ActionResult.ok("$key=$value")
        } catch (e: Throwable) { /* bukan app sistem; coba root */ }

        if (!RootShell.isRootAvailable()) {
            return@withContext ActionResult.fail("Butuh root / izin sistem untuk menulis $key")
        }
        val k = shQuote(key)
        val v = shQuote(value)
        val cmd = if (key.startsWith("ro.")) {
            "resetprop -n $k $v || setprop $k $v"
        } else {
            "setprop $k $v || resetprop -n $k $v"
        }
        val r = RootShell.exec(cmd)
        if (r.ok && get(key) == value) {
            ActionResult.ok("$key=$value (root)")
        } else {
            ActionResult.fail("Gagal set $key: ${r.err.ifEmpty { "ditolak sistem" }}")
        }
    }
}
