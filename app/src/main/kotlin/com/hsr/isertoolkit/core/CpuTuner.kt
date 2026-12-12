package com.hsr.isertoolkit.core

import android.content.Context
import com.hsr.isertoolkit.data.Prefs

data class Cluster(
    val policy: Int, val cpus: String, val freqs: List<Int>,
    val hwMin: Int, val hwMax: Int, val govs: List<String>,
    val gov: String, val min: Int, val max: Int,
)

data class ClusterCfg(val gov: String, val min: Int, val max: Int)

/** Kontrol CPU per cluster (cpufreq policyN). Menulis lewat init bridge; fallback root. */
class CpuTuner(ctx: Context) {
    private val prefs = Prefs(ctx)
    private val base = "/sys/devices/system/cpu/cpufreq"

    companion object {
        val PRESETS = listOf("performance", "balanced", "powersave", "ultra")
    }

    /** Blocking; panggil dari thread IO. */
    fun scan(): List<Cluster> {
        val dirs = Sysfs.list(base).filter { it.name.matches(Regex("policy\\d+")) }
            .sortedBy { it.name.removePrefix("policy").toInt() }
        return dirs.mapNotNull { d ->
            val p = d.name.removePrefix("policy").toInt()
            val hwMin = Sysfs.readInt("${d.path}/cpuinfo_min_freq") ?: return@mapNotNull null
            val hwMax = Sysfs.readInt("${d.path}/cpuinfo_max_freq") ?: return@mapNotNull null
            val freqs = Sysfs.read("${d.path}/scaling_available_frequencies")
                ?.split(Regex("\\s+"))?.mapNotNull { it.toIntOrNull() }?.sorted()
                ?.takeIf { it.isNotEmpty() } ?: listOf(hwMin, hwMax)
            Cluster(
                policy = p,
                cpus = Sysfs.read("${d.path}/related_cpus") ?: "",
                freqs = freqs, hwMin = hwMin, hwMax = hwMax,
                govs = Sysfs.read("${d.path}/scaling_available_governors")?.split(Regex("\\s+"))?.filter { it.isNotEmpty() }
                    ?: emptyList(),
                gov = Sysfs.read("${d.path}/scaling_governor") ?: "",
                min = Sysfs.readInt("${d.path}/scaling_min_freq") ?: hwMin,
                max = Sysfs.readInt("${d.path}/scaling_max_freq") ?: hwMax,
            )
        }
    }

    private fun nearestAtOrBelow(c: Cluster, target: Int): Int =
        c.freqs.lastOrNull { it <= target } ?: c.freqs.first()

    private fun pickGov(c: Cluster, vararg prefer: String): String =
        prefer.firstOrNull { it in c.govs } ?: c.gov.ifEmpty { c.govs.firstOrNull() ?: "schedutil" }

    fun plan(preset: String, clusters: List<Cluster>): Map<Int, ClusterCfg> = clusters.associate { c ->
        c.policy to when (preset) {
            "performance" -> ClusterCfg(pickGov(c, "performance"), c.hwMax, c.hwMax)
            "powersave" -> ClusterCfg(pickGov(c, "powersave", "conservative", "schedutil"), c.hwMin, nearestAtOrBelow(c, c.hwMax * 7 / 10))
            "ultra" -> ClusterCfg(pickGov(c, "powersave", "conservative", "schedutil"), c.hwMin, nearestAtOrBelow(c, c.hwMax / 2))
            else -> ClusterCfg(pickGov(c, "schedutil", "walt", "interactive", "ondemand"), c.hwMin, c.hwMax)
        }
    }

    suspend fun apply(cfg: Map<Int, ClusterCfg>, clusters: List<Cluster>): ActionResult {
        val byPolicy = clusters.associateBy { it.policy }
        val args = LinkedHashMap<String, String>()
        for ((p, c) in cfg) {
            val hw = byPolicy[p] ?: continue
            args["gov$p"] = c.gov; args["min$p"] = c.min.toString(); args["max$p"] = c.max.toString(); args["lo$p"] = hw.hwMin.toString()
        }
        if (args.isEmpty()) return ActionResult.fail("Tidak ada cluster CPU yang terbaca")
        var r = InitBridge.requestArgs("cpu", args)
        if (!r.ok && RootShell.isRootAvailable()) {
            val script = cfg.entries.joinToString("\n") { (p, c) ->
                val d = "$base/policy$p"; val lo = byPolicy[p]?.hwMin ?: c.min
                "echo $lo > $d/scaling_min_freq; echo ${c.max} > $d/scaling_max_freq; echo ${c.min} > $d/scaling_min_freq; echo ${c.gov} > $d/scaling_governor"
            }
            val s = RootShell.exec(script)
            r = if (s.ok) ActionResult.ok("CPU diterapkan (root)") else ActionResult.fail("Gagal menulis cpufreq: ${s.err.ifEmpty { r.message }}")
        }
        if (r.ok) save(cfg)
        return if (r.ok) ActionResult.ok("CPU diterapkan: ${cfg.size} cluster") else r
    }

    private fun save(cfg: Map<Int, ClusterCfg>) {
        prefs.setStr("cpu.saved", cfg.keys.joinToString(","))
        for ((p, c) in cfg) { prefs.setStr("cpu.gov.$p", c.gov); prefs.setInt("cpu.min.$p", c.min); prefs.setInt("cpu.max.$p", c.max) }
    }

    fun saved(): Map<Int, ClusterCfg>? {
        val ids = prefs.str("cpu.saved").split(",").mapNotNull { it.toIntOrNull() }
        if (ids.isEmpty()) return null
        return ids.associateWith { ClusterCfg(prefs.str("cpu.gov.$it"), prefs.int("cpu.min.$it"), prefs.int("cpu.max.$it")) }
    }

    suspend fun applySaved(): ActionResult? {
        val cfg = saved() ?: return null
        return apply(cfg, scan())
    }
}
