package com.hsr.isertoolkit.core

import com.hsr.isertoolkit.data.Prefs
import org.json.JSONObject

/** Ekspor/impor konfigurasi per-app (profil spoof per-game) dan publikasi ke Settings.Global untuk hook framework. */
object PerAppExport {
    const val SETTING_KEY = "hsr_perapp_config"

    fun toJson(prefs: Prefs): String {
        val root = JSONObject()
        for ((pkg, opts) in prefs.perApp()) {
            val o = JSONObject()
            for ((k, v) in opts) o.put(k, v)
            val preset = prefs.str("pa_preset|$pkg")
            if (preset.isNotEmpty()) o.put("preset", preset)
            root.put(pkg, o)
        }
        return root.toString()
    }

    /** Mengembalikan jumlah aplikasi yang diimpor, atau -1 bila JSON tidak valid. */
    fun fromJson(prefs: Prefs, json: String): Int = try {
        val root = JSONObject(json)
        var n = 0
        for (pkg in root.keys()) {
            val o = root.getJSONObject(pkg)
            for (k in o.keys()) {
                if (k == "preset") prefs.setStr("pa_preset|$pkg", o.getString(k))
                else prefs.setPerApp(pkg, k, o.getBoolean(k))
            }
            n++
        }
        n
    } catch (e: Exception) { -1 }

    /** Hook framework (rom/framework) membaca key ini. Menulis butuh WRITE_SECURE_SETTINGS. */
    suspend fun publish(secure: SecureSettings, prefs: Prefs): ActionResult =
        secure.putGlobal(SETTING_KEY, toJson(prefs))
}
