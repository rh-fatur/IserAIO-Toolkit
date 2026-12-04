package com.hsr.isertoolkit.core

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.PowerManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ProfileOutcome(
    val result: ActionResult,
    /** true/false bila profil mengubah status thermal control; null bila tidak diketahui. */
    val thermalOff: Boolean?,
    /** true bila profil mematikan blur. */
    val blurOff: Boolean?,
)

/**
 * Semua aksi sistem. Urutan strategi: daemon vendor -> API langsung (Settings / SystemProperties)
 * -> root. Hasil selalu jujur: gagal = ActionResult.fail dengan alasan.
 */
class SystemController(ctx: Context) {
    private val app: Context = ctx.applicationContext
    val secure = SecureSettings(app)

    companion object {
        const val AD_DNS = "dns.adguard-dns.com"
        const val PERM_GAME_MODE = "android.permission.MANAGE_GAME_MODE"
        const val PERM_POWER_SAVER = "android.permission.POWER_SAVER"
    }


    // ------------------------------------------------------------------ API berbasis izin privapp (tanpa root)

    fun hasPerm(name: String): Boolean =
        app.checkSelfPermission(name) == PackageManager.PERMISSION_GRANTED

    /** GameManager.setGameMode(pkg, mode) — butuh MANAGE_GAME_MODE. 1 = standard, 2 = performance. */
    fun setGameModeApi(pkg: String, performance: Boolean): ActionResult {
        if (!hasPerm(PERM_GAME_MODE)) return ActionResult.fail("Izin MANAGE_GAME_MODE belum diberikan")
        return try {
            val gm = app.getSystemService("game") ?: return ActionResult.fail("GameManager tidak tersedia")
            val m = gm.javaClass.getMethod("setGameMode", String::class.java, Int::class.javaPrimitiveType)
            m.invoke(gm, pkg, if (performance) 2 else 1)
            ActionResult.ok("Game mode ${if (performance) "Performance" else "Standard"} → $pkg")
        } catch (e: Exception) {
            ActionResult.fail("setGameMode gagal: ${e.cause?.message ?: e.message}")
        }
    }

    /** PowerManager.setPowerSaveModeEnabled — butuh POWER_SAVER. */
    fun setPowerSaveApi(on: Boolean): ActionResult {
        if (!hasPerm(PERM_POWER_SAVER)) return ActionResult.fail("Izin POWER_SAVER belum diberikan")
        return try {
            val pm = app.getSystemService(PowerManager::class.java)
            val m = PowerManager::class.java.getMethod("setPowerSaveModeEnabled", Boolean::class.javaPrimitiveType)
            val done = m.invoke(pm, on) as? Boolean ?: false
            if (done) ActionResult.ok("Power Saver ${if (on) "ON" else "OFF"}") else ActionResult.fail("Power Saver ditolak sistem")
        } catch (e: Exception) {
            ActionResult.fail("Power Saver gagal: ${e.cause?.message ?: e.message}")
        }
    }

    private suspend fun applyProfilePermissionOnly(id: String, reason: String): ProfileOutcome {
        if (id == "gaming" || id == "performance") {
            return ProfileOutcome(
                ActionResult.fail("Profil $id butuh daemon/root (governor & thermal tidak bisa lewat permission). $reason"),
                null, null,
            )
        }
        val saver = id == "battery" || id == "cooldown"
        val ps = setPowerSaveApi(saver)
        if (!ps.ok) {
            return ProfileOutcome(ActionResult.fail("${ps.message}. $reason"), null, null)
        }
        val blurOff = if (id == "battery") setBlur(false).ok else null
        return ProfileOutcome(
            ActionResult.ok("Profile ${id.replaceFirstChar { it.uppercase() }}: ${ps.message} (governor tidak diubah tanpa root/daemon)"),
            null, blurOff,
        )
    }

    // ------------------------------------------------------------------ properti

    fun readProp(key: String): String? = SystemProps.get(key, "").takeIf { it.isNotEmpty() }

    /** Tweak berbasis prop: init bridge bila ada (tanpa root), selain itu tulis langsung / root. */
    suspend fun applyTweakProps(id: String, on: Boolean, props: Map<String, String>): ActionResult {
        if (InitBridge.ready()) {
            val r = InitBridge.request(id, if (on) "1" else "0")
            if (r.ok) return r
        }
        return applyProps(props)
    }

    suspend fun applyProps(props: Map<String, String>): ActionResult {
        var okCount = 0
        var lastErr = ""
        for ((k, v) in props) {
            val r = SystemProps.set(k, v)
            if (r.ok) okCount++ else lastErr = r.message
        }
        return if (okCount == props.size) {
            ActionResult.ok("$okCount/${props.size} property diterapkan")
        } else {
            ActionResult.fail("$okCount/${props.size} property diterapkan. $lastErr")
        }
    }

    // ------------------------------------------------------------------ thermal

    suspend fun setThermalOff(off: Boolean): ActionResult {
        val d = DaemonClient.send("SET_THERMAL", if (off) "0" else "1")
        if (d.ok) return ActionResult.ok("Thermal control ${if (off) "OFF" else "ON"} (daemon)")
        val i = InitBridge.request("thermal", if (off) "0" else "1")
        if (i.ok) return ActionResult.ok("Thermal control ${if (off) "OFF" else "ON"} (init)")
        return setThermalOffLocal(off, "${d.message} · ${i.message}")
    }

    private suspend fun setThermalOffLocal(off: Boolean, daemonMsg: String): ActionResult {
        if (!RootShell.isRootAvailable()) {
            return ActionResult.fail("$daemonMsg · root tidak tersedia")
        }
        val mode = if (off) "disabled" else "enabled"
        val script = listOf(
            "n=0",
            "for z in /sys/class/thermal/thermal_zone*; do",
            "  if [ -w \"\$z/mode\" ]; then echo $mode > \"\$z/mode\" && n=\$((n+1)); fi",
            "done",
            "echo \$n",
        ).joinToString("\n")
        val r = RootShell.exec(script)
        val n = r.out.lines().lastOrNull()?.trim()?.toIntOrNull() ?: 0
        return if (r.ok && n > 0) {
            ActionResult.ok("Thermal ${if (off) "OFF" else "ON"} ($n zona, root)")
        } else {
            ActionResult.fail("Tidak ada thermal zone yang bisa diubah (dikunci kernel/vendor). Gunakan daemon vendor.")
        }
    }

    // ------------------------------------------------------------------ governor / profil

    private suspend fun setGovernor(candidates: List<String>): ActionResult {
        val list = candidates.joinToString(" ")
        val script = listOf(
            "n=0",
            "for p in /sys/devices/system/cpu/cpu[0-9]*/cpufreq; do",
            "  av=\$(cat \"\$p/scaling_available_governors\" 2>/dev/null)",
            "  for g in $list; do",
            "    case \" \$av \" in",
            "      *\" \$g \"*) echo \$g > \"\$p/scaling_governor\" 2>/dev/null && n=\$((n+1)); break;;",
            "    esac",
            "  done",
            "done",
            "echo \$n",
        ).joinToString("\n")
        val r = RootShell.exec(script)
        val n = r.out.lines().lastOrNull()?.trim()?.toIntOrNull() ?: 0
        return if (r.ok && n > 0) {
            ActionResult.ok("governor ${candidates.first()} → $n core/policy")
        } else {
            ActionResult.fail("Governor tidak bisa diubah (${r.err.ifEmpty { "tidak ada governor yang cocok" }})")
        }
    }

    suspend fun applyProfile(id: String): ProfileOutcome {
        val thermalOff = id == "gaming" || id == "performance"
        val daemon = DaemonClient.send("SET_PROFILE", id)
        if (daemon.ok) {
            return ProfileOutcome(
                ActionResult.ok("Profile ${id.replaceFirstChar { it.uppercase() }} aktif (daemon)"),
                thermalOff,
                if (id == "battery") true else null,
            )
        }
        val init = InitBridge.request("profile", id)
        if (init.ok) {
            val blurOff = if (id == "battery") setBlur(false).ok else null
            return ProfileOutcome(
                ActionResult.ok("Profile ${id.replaceFirstChar { it.uppercase() }} aktif (init)"),
                thermalOff, blurOff,
            )
        }
        if (!RootShell.isRootAvailable()) {
            return applyProfilePermissionOnly(id, "${daemon.message} · ${init.message}")
        }
        val candidates = when (id) {
            "gaming", "performance" -> listOf("performance")
            "battery", "cooldown" -> listOf("powersave", "conservative")
            else -> listOf("schedutil", "walt", "interactive", "ondemand")
        }
        val gov = setGovernor(candidates)
        if (!gov.ok) return ProfileOutcome(gov, null, null)

        val th = setThermalOffLocal(thermalOff, "")
        var blurOff: Boolean? = null
        when (id) {
            "gaming" -> killBackground()
            "daily" -> RootShell.exec("dumpsys deviceidle enable all")
            "battery" -> blurOff = setBlur(false).ok
        }
        val note = if (th.ok) "" else " (thermal tidak berubah)"
        return ProfileOutcome(
            ActionResult.ok("Profile ${id.replaceFirstChar { it.uppercase() }} aktif · ${gov.message}$note"),
            if (th.ok) thermalOff else null,
            blurOff,
        )
    }

    // ------------------------------------------------------------------ blur / DNS / rotasi / SELinux

    suspend fun setBlur(enabled: Boolean): ActionResult =
        secure.putGlobal("disable_window_blurs", if (enabled) "0" else "1")

    fun readBlur(): Boolean? = secure.getGlobal("disable_window_blurs")?.let { it != "1" }

    suspend fun setAdBlock(enabled: Boolean): ActionResult {
        if (!enabled) return secure.putGlobal("private_dns_mode", "opportunistic")
        val a = secure.putGlobal("private_dns_specifier", AD_DNS)
        if (!a.ok) return a
        return secure.putGlobal("private_dns_mode", "hostname")
    }

    fun readAdBlock(): Boolean? {
        val mode = secure.getGlobal("private_dns_mode") ?: return null
        val host = secure.getGlobal("private_dns_specifier").orEmpty()
        return mode == "hostname" && host == AD_DNS
    }

    suspend fun setRotationButtonHidden(hidden: Boolean): ActionResult =
        secure.putSecure("show_rotation_suggestions", if (hidden) "0" else "1")

    fun readRotationButtonHidden(): Boolean? = secure.getSecure("show_rotation_suggestions")?.let { it == "0" }

    suspend fun setSelinuxPermissive(permissive: Boolean): ActionResult {
        if (!RootShell.isRootAvailable()) return ActionResult.fail("setenforce butuh root")
        val r = RootShell.exec("setenforce ${if (permissive) 0 else 1}")
        return if (r.ok) {
            ActionResult.ok("SELinux ${if (permissive) "Permissive" else "Enforcing"}")
        } else {
            ActionResult.fail("setenforce gagal: ${r.err}")
        }
    }

    fun readSelinuxPermissive(): Boolean? = try {
        File("/sys/fs/selinux/enforce").readText().trim().let { it == "0" }
    } catch (e: Exception) { null }

    // ------------------------------------------------------------------ animasi

    private fun levelToScale(level: Int): String = when (level) {
        1 -> "0.5"
        3 -> "1.5"
        else -> "1.0"
    }

    /** Fallback tanpa daemon: V→window, C→transition, G→animator duration scale. */
    suspend fun setAnimationScales(v: Int, c: Int, g: Int): ActionResult {
        val results = listOf(
            secure.putGlobal("window_animation_scale", levelToScale(v)),
            secure.putGlobal("transition_animation_scale", levelToScale(c)),
            secure.putGlobal("animator_duration_scale", levelToScale(g)),
        )
        val bad = results.firstOrNull { !it.ok }
        return bad ?: ActionResult.ok("Animasi V$v · C$c · G$g diterapkan")
    }

    suspend fun setHyperAnimation(v: Int, c: Int, g: Int): ActionResult {
        val d = DaemonClient.send("SET_ANIM_HYPER", "v:$v,c:$c,g:$g")
        if (d.ok) return ActionResult.ok("Animasi V$v · C$c · G$g diterapkan (daemon)")
        return setAnimationScales(v, c, g)
    }

    // ------------------------------------------------------------------ RAM

    suspend fun killBackground(): ActionResult = withContext(Dispatchers.IO) {
        val am = app.getSystemService(ActivityManager::class.java)
        val apps = AppRepository.launcherApps(app)
        var n = 0
        for (a in apps) {
            try { am.killBackgroundProcesses(a.pkg); n++ } catch (e: Exception) { /* lewati */ }
        }
        DaemonClient.send("KILL_BG", "") // best effort, hasil diabaikan
        ActionResult.ok("Proses background dibersihkan dari $n aplikasi")
    }

    // ------------------------------------------------------------------ per-app

    suspend fun setPerAppOption(pkg: String, key: String, on: Boolean, spoofProps: Map<String, String>): ActionResult {
        if (key == "perf_mode") {
            val api = setGameModeApi(pkg, on)
            if (api.ok) return api
            if (RootShell.isRootAvailable()) {
                val r = RootShell.exec("cmd game mode ${if (on) "performance" else "standard"} ${shQuote(pkg)}")
                if (r.ok) return ActionResult.ok("Game mode ${if (on) "Performance" else "Standard"} → $pkg")
            }
            val d = DaemonClient.send("SET_PERAPP", "$pkg:$key:${if (on) 1 else 0}")
            return if (d.ok) ActionResult.ok("Diterapkan via daemon") else ActionResult.fail("${api.message}; atau butuh root/daemon")
        }
        if (key == "spoof") {
            return if (on) spoofApp(pkg, spoofProps) else clearSpoofApp(pkg)
        }
        val d = DaemonClient.send("SET_PERAPP", "$pkg:$key:${if (on) 1 else 0}")
        return if (d.ok) ActionResult.ok("Diterapkan via daemon") else ActionResult.fail("Butuh daemon vendor. ${d.message}")
    }

    suspend fun spoofApp(pkg: String, props: Map<String, String>): ActionResult {
        val payload = "$pkg:" + props.entries.joinToString(";") { "${it.key}=${it.value}" }
        val d = DaemonClient.send("SET_SPOOF", payload)
        return if (d.ok) ActionResult.ok("Spoof $pkg aktif (daemon)") else ActionResult.fail("Spoof per-app butuh daemon vendor. ${d.message}")
    }

    suspend fun clearSpoofApp(pkg: String): ActionResult {
        val d = DaemonClient.send("CLEAR_SPOOF", pkg)
        return if (d.ok) ActionResult.ok("Spoof $pkg dimatikan (daemon)") else ActionResult.fail("Butuh daemon vendor. ${d.message}")
    }

    // ------------------------------------------------------------------ reboot

    suspend fun reboot(): ActionResult = withContext(Dispatchers.IO) {
        try {
            app.getSystemService(PowerManager::class.java).reboot(null)
            return@withContext ActionResult.ok("Rebooting…")
        } catch (e: Exception) { /* bukan app sistem; coba root */ }
        if (!RootShell.isRootAvailable()) {
            return@withContext ActionResult.fail("Reboot butuh root / app sistem. Restart manual perangkat.")
        }
        val r = RootShell.exec("svc power reboot || reboot")
        if (r.ok) ActionResult.ok("Rebooting…") else ActionResult.fail("Reboot gagal: ${r.err}")
    }
}
