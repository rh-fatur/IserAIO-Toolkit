package com.hsr.isertoolkit.core

import android.content.Context
import android.graphics.Point
import android.hardware.display.DisplayManager
import android.os.IBinder
import com.hsr.isertoolkit.data.Prefs
import kotlin.math.roundToInt

data class NightLight(
    val on: Boolean, val kelvin: Int, val auto: Int, val startMin: Int, val endMin: Int,
)

/** Resolusi, refresh rate, Night Light (Eye Care), Extra Dim, dan matriks warna. */
class DisplayTuner(private val ctx: Context) {
    private val secure = SecureSettings(ctx)
    private val prefs = Prefs(ctx)

    // ------------------------------------------------------------ resolusi

    private fun windowManager(): Any? = try {
        val sm = Class.forName("android.os.ServiceManager")
        val binder = sm.getMethod("getService", String::class.java).invoke(null, "window") as IBinder
        Class.forName("android.view.IWindowManager\$Stub")
            .getMethod("asInterface", IBinder::class.java).invoke(null, binder)
    } catch (e: Throwable) { null }

    /** Ukuran fisik asli panel. Blocking ringan. */
    fun nativeSize(): Pair<Int, Int> {
        try {
            val wm = windowManager()
            if (wm != null) {
                val p = Point()
                wm.javaClass.getMethod("getInitialDisplaySize", Int::class.javaPrimitiveType, Point::class.java).invoke(wm, 0, p)
                if (p.x > 0 && p.y > 0) return p.x to p.y
            }
        } catch (e: Throwable) { /* pakai ukuran saat ini */ }
        val m = ctx.resources.displayMetrics
        return m.widthPixels to m.heightPixels
    }

    fun currentSize(): Pair<Int, Int> = ctx.resources.displayMetrics.let { it.widthPixels to it.heightPixels }

    /** Skala 100/90/80/70/60 persen dari ukuran asli, dibulatkan ke genap. */
    fun presets(): List<Triple<Int, Int, Int>> {
        val (w, h) = nativeSize()
        return listOf(100, 90, 80, 70, 60).map { pct ->
            Triple(pct, (w * pct / 100 / 2) * 2, (h * pct / 100 / 2) * 2)
        }
    }

    suspend fun setSize(w: Int, h: Int): ActionResult {
        try {
            val wm = windowManager()
            if (wm != null) {
                wm.javaClass.getMethod("setForcedDisplaySize", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                    .invoke(wm, 0, w, h)
                return ActionResult.ok("Resolusi $w x $h")
            }
        } catch (e: Throwable) { /* coba root */ }
        if (!RootShell.isRootAvailable()) return ActionResult.fail("Ganti resolusi butuh WRITE_SECURE_SETTINGS (app sistem) atau root")
        val r = RootShell.exec("wm size ${w}x$h")
        return if (r.ok) ActionResult.ok("Resolusi $w x $h (root)") else ActionResult.fail("wm size gagal: ${r.err}")
    }

    suspend fun resetSize(): ActionResult {
        try {
            val wm = windowManager()
            if (wm != null) {
                wm.javaClass.getMethod("clearForcedDisplaySize", Int::class.javaPrimitiveType).invoke(wm, 0)
                return ActionResult.ok("Resolusi dikembalikan")
            }
        } catch (e: Throwable) { /* coba root */ }
        if (!RootShell.isRootAvailable()) return ActionResult.fail("Butuh app sistem atau root")
        val r = RootShell.exec("wm size reset")
        return if (r.ok) ActionResult.ok("Resolusi dikembalikan (root)") else ActionResult.fail(r.err)
    }

    // ------------------------------------------------------------ refresh rate

    fun refreshRates(): List<Int> = try {
        val dm = ctx.getSystemService(DisplayManager::class.java)
        dm.getDisplay(0).supportedModes.map { it.refreshRate.roundToInt() }.distinct().sorted()
    } catch (e: Exception) { emptyList() }

    /** Rate terkunci saat ini, atau null bila otomatis. */
    fun lockedRate(): Int? {
        val min = secure.getSystem("min_refresh_rate")?.toFloatOrNull() ?: return null
        val peak = secure.getSystem("peak_refresh_rate")?.toFloatOrNull() ?: return null
        return if (min > 0f && kotlin.math.abs(min - peak) < 0.5f) min.roundToInt() else null
    }

    /** rate = null → kembali otomatis. Memakai Settings.System min/peak_refresh_rate. */
    suspend fun lockRate(rate: Int?): ActionResult {
        val rates = refreshRates()
        val max = (rates.maxOrNull() ?: 120).toFloat()
        val a = secure.putSystem("min_refresh_rate", (rate?.toFloat() ?: 0f).toString())
        if (!a.ok) return a
        val b = secure.putSystem("peak_refresh_rate", (rate?.toFloat() ?: max).toString())
        if (b.ok) prefs.setInt("refresh.lock", rate ?: 0)
        return if (b.ok) ActionResult.ok(if (rate == null) "Refresh rate otomatis" else "Refresh rate dikunci $rate Hz") else b
    }

    // ------------------------------------------------------------ Night Light (Eye Care)

    fun readNight(): NightLight = NightLight(
        on = secure.getSecure("night_display_activated") == "1",
        kelvin = secure.getSecure("night_display_color_temperature")?.toIntOrNull() ?: 3000,
        auto = secure.getSecure("night_display_auto_mode")?.toIntOrNull() ?: 0,
        startMin = (secure.getSecure("night_display_custom_start_time")?.toIntOrNull() ?: (22 * 3600_000)) / 60_000,
        endMin = (secure.getSecure("night_display_custom_end_time")?.toIntOrNull() ?: (6 * 3600_000)) / 60_000,
    )

    suspend fun writeNight(n: NightLight): ActionResult {
        val steps = listOf(
            "night_display_color_temperature" to n.kelvin.toString(),
            "night_display_auto_mode" to n.auto.toString(),
            "night_display_custom_start_time" to (n.startMin * 60_000).toString(),
            "night_display_custom_end_time" to (n.endMin * 60_000).toString(),
            "night_display_activated" to if (n.on) "1" else "0",
        )
        for ((k, v) in steps) {
            val r = secure.putSecure(k, v)
            if (!r.ok) return r
        }
        return ActionResult.ok("Eye Care ${if (n.on) "aktif" else "mati"}")
    }

    // ------------------------------------------------------------ Extra Dim

    fun readDim(): Pair<Boolean, Int> =
        (secure.getSecure("reduce_bright_colors_activated") == "1") to
            (secure.getSecure("reduce_bright_colors_level")?.toIntOrNull() ?: 50)

    suspend fun writeDim(on: Boolean, level: Int): ActionResult {
        val a = secure.putSecure("reduce_bright_colors_level", level.coerceIn(0, 100).toString())
        if (!a.ok) return a
        secure.putSecure("reduce_bright_colors_persist_across_reboots", "1")
        val b = secure.putSecure("reduce_bright_colors_activated", if (on) "1" else "0")
        return if (b.ok) ActionResult.ok("Extra Dim ${if (on) "aktif" else "mati"}") else b
    }

    // ------------------------------------------------------------ kalibrasi warna (SurfaceFlinger via init)

    /** Matriks 4x4 kolom-mayor: gain RGB (%), saturasi (%), kehangatan (-100..100). */
    fun colorMatrix(r: Int, g: Int, b: Int, sat: Int, warmth: Int): FloatArray {
        var gr = r / 100f; var gg = g / 100f; var gb = b / 100f
        val t = warmth / 100f
        if (t > 0) { gb *= 1f - 0.30f * t; gg *= 1f - 0.08f * t } else { gr *= 1f - 0.20f * -t; gg *= 1f - 0.06f * -t }
        val s = sat / 100f
        val lr = 0.213f; val lg = 0.715f; val lb = 0.072f
        val sm = arrayOf(
            floatArrayOf(lr * (1 - s) + s, lg * (1 - s), lb * (1 - s)),
            floatArrayOf(lr * (1 - s), lg * (1 - s) + s, lb * (1 - s)),
            floatArrayOf(lr * (1 - s), lg * (1 - s), lb * (1 - s) + s),
        )
        val gains = floatArrayOf(gr, gg, gb)
        val out = FloatArray(16)
        for (col in 0 until 4) for (row in 0 until 4) {
            out[col * 4 + row] = when {
                row == 3 || col == 3 -> if (row == col) 1f else 0f
                else -> gains[row] * sm[row][col]
            }
        }
        return out
    }

    suspend fun applyColor(on: Boolean, r: Int, g: Int, b: Int, sat: Int, warmth: Int): ActionResult {
        val m = if (on) colorMatrix(r, g, b, sat, warmth) else colorMatrix(100, 100, 100, 100, 0)
        val args = LinkedHashMap<String, String>()
        args["on"] = if (on) "1" else "0"
        m.forEachIndexed { i, v -> args["m$i"] = "%.4f".format(java.util.Locale.US, v) }
        val res = InitBridge.requestArgs("color", args)
        if (res.ok) {
            prefs.setBool("color.on", on)
            prefs.setInt("color.r", r); prefs.setInt("color.g", g); prefs.setInt("color.b", b)
            prefs.setInt("color.sat", sat); prefs.setInt("color.warm", warmth)
        }
        return if (res.ok) ActionResult.ok(if (on) "Kalibrasi warna diterapkan" else "Warna dikembalikan") else res
    }

    suspend fun applySavedColor(): ActionResult? =
        if (!prefs.bool("color.on")) null
        else applyColor(true, prefs.int("color.r", 100), prefs.int("color.g", 100), prefs.int("color.b", 100), prefs.int("color.sat", 100), prefs.int("color.warm", 0))
}
