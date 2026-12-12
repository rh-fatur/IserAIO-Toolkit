package com.hsr.isertoolkit.core

import android.content.Context
import com.hsr.isertoolkit.data.Prefs

data class IoDev(val name: String, val current: String, val available: List<String>)

/** I/O scheduler per block device. Daftar perangkat yang dikenali hsr.rc harus sama dengan KNOWN. */
class IoTuner(ctx: Context) {
    private val prefs = Prefs(ctx)

    companion object {
        val KNOWN = listOf("mmcblk0", "mmcblk1", "sda", "sdb", "sdc", "sdd", "sde", "sdf", "nvme0n1")
    }

    fun scan(): List<IoDev> = KNOWN.mapNotNull { n ->
        val raw = Sysfs.read("/sys/block/$n/queue/scheduler") ?: return@mapNotNull null
        val items = raw.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val cur = items.firstOrNull { it.startsWith("[") }?.trim('[', ']') ?: ""
        IoDev(n, cur, items.map { it.trim('[', ']') })
    }

    suspend fun apply(choice: Map<String, String>): ActionResult {
        if (choice.isEmpty()) return ActionResult.fail("Tidak ada perangkat block yang terbaca")
        var r = InitBridge.requestArgs("io", choice)
        if (!r.ok && RootShell.isRootAvailable()) {
            val s = RootShell.exec(choice.entries.joinToString("\n") { "echo ${it.value} > /sys/block/${it.key}/queue/scheduler" })
            r = if (s.ok) ActionResult.ok("I/O scheduler diterapkan (root)") else ActionResult.fail("Gagal: ${s.err.ifEmpty { r.message }}")
        }
        if (r.ok) choice.forEach { (d, s) -> prefs.setStr("io.$d", s) }
        return if (r.ok) ActionResult.ok("I/O scheduler diterapkan") else r
    }

    suspend fun applySaved(): ActionResult? {
        val saved = KNOWN.mapNotNull { d -> prefs.str("io.$d").takeIf { it.isNotEmpty() }?.let { d to it } }.toMap()
        return if (saved.isEmpty()) null else apply(saved)
    }
}
