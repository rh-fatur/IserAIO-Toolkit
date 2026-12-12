package com.hsr.isertoolkit.data

import android.content.Context

/** Penyimpanan lokal (SharedPreferences) untuk seluruh preferensi dan state aplikasi. */
class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("isertoolkit", Context.MODE_PRIVATE)

    var themeId: String
        get() = sp.getString("theme", "mountains") ?: "mountains"
        set(v) { sp.edit().putString("theme", v).apply() }

    var activeProfile: String
        get() = sp.getString("profile", "balanced") ?: "balanced"
        set(v) { sp.edit().putString("profile", v).apply() }

    var displayName: String
        get() = sp.getString("display_name", "haiser") ?: "haiser"
        set(v) { sp.edit().putString("display_name", v).apply() }

    var romOverride: String
        get() = sp.getString("rom_override", "auto") ?: "auto"
        set(v) { sp.edit().putString("rom_override", v).apply() }

    var safetyMode: Boolean
        get() = sp.getBoolean("safety_mode", true)
        set(v) { sp.edit().putBoolean("safety_mode", v).apply() }

    var setupDone: Boolean
        get() = sp.getBoolean("setup_done", false)
        set(v) { sp.edit().putBoolean("setup_done", v).apply() }

    var language: String
        get() = sp.getString("language", "auto") ?: "auto"
        set(v) { sp.edit().putString("language", v).apply() }

    // ---- akses generik untuk fitur baru (kunci bebas)
    fun str(key: String, def: String = ""): String = sp.getString(key, def) ?: def
    fun setStr(key: String, v: String) { sp.edit().putString(key, v).apply() }
    fun int(key: String, def: Int = 0): Int = sp.getInt(key, def)
    fun setInt(key: String, v: Int) { sp.edit().putInt(key, v).apply() }
    fun bool(key: String, def: Boolean = false): Boolean = sp.getBoolean(key, def)
    fun setBool(key: String, v: Boolean) { sp.edit().putBoolean(key, v).apply() }
    fun allWithPrefix(prefix: String): Map<String, Any?> = sp.all.filterKeys { it.startsWith(prefix) }

    // ---- toggle tweak (null = belum pernah diatur)
    fun toggle(id: String): Boolean? = if (sp.contains("tw_$id")) sp.getBoolean("tw_$id", false) else null
    fun setToggle(id: String, v: Boolean) { sp.edit().putBoolean("tw_$id", v).apply() }

    // ---- slider
    fun level(id: String, def: Int): Int = sp.getInt("lv_$id", def)
    fun setLevel(id: String, v: Int) { sp.edit().putInt("lv_$id", v).apply() }

    // ---- spoof
    fun spoofEnabled(target: String): Boolean = sp.getBoolean("se_$target", false)
    fun setSpoofEnabled(target: String, v: Boolean) { sp.edit().putBoolean("se_$target", v).apply() }

    fun spoofDevice(target: String): String? = sp.getString("sd_$target", null)
    fun setSpoofDevice(target: String, name: String) { sp.edit().putString("sd_$target", name).apply() }

    fun customProp(key: String): String = sp.getString("cp_$key", "") ?: ""
    fun setCustomProp(key: String, v: String) { sp.edit().putString("cp_$key", v).apply() }

    /** Nilai asli sebuah property sebelum pertama kali di-spoof, untuk pemulihan. */
    fun original(key: String): String? = sp.getString("orig_$key", null)
    fun setOriginal(key: String, v: String) { sp.edit().putString("orig_$key", v).apply() }

    fun spoofKeys(target: String): Set<String> = HashSet(sp.getStringSet("sk_$target", emptySet()) ?: emptySet())
    fun setSpoofKeys(target: String, keys: Set<String>) { sp.edit().putStringSet("sk_$target", HashSet(keys)).apply() }

    // ---- per-app: kunci "pa|<pkg>|<opsi>"
    fun setPerApp(pkg: String, option: String, v: Boolean) { sp.edit().putBoolean("pa|$pkg|$option", v).apply() }

    fun perApp(): Map<String, Map<String, Boolean>> {
        val out = HashMap<String, HashMap<String, Boolean>>()
        for ((k, v) in sp.all) {
            if (!k.startsWith("pa|") || v !is Boolean) continue
            val parts = k.split('|')
            if (parts.size != 3) continue
            out.getOrPut(parts[1]) { HashMap() }[parts[2]] = v
        }
        return out
    }
}
