package com.hsr.isertoolkit.core

import android.app.ActivityManager
import android.content.Context
import android.os.Build

data class DeviceInfo(
    val deviceName: String,
    val chipset: String,
    val manufacturer: String,
    val brand: String,
    val model: String,
    val androidVer: String,
    val kernelVer: String,
    val ramTotalGb: Float,
)

object DeviceInfoReader {
    /** Blocking; panggil dari thread IO. Urutan: prop vendor ro.aiotool.hsr.* -> prop standar -> android.os.Build. */
    fun read(ctx: Context): DeviceInfo {
        fun p(key: String) = SystemProps.get(key, "")

        val deviceName = p("ro.aiotool.hsr.device_name")
            .ifEmpty { p("ro.product.device") }
            .ifEmpty { Build.DEVICE }

        val soc = listOf(Build.SOC_MANUFACTURER, Build.SOC_MODEL)
            .filter { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
            .joinToString(" ")
        val chipset = p("ro.aiotool.hsr.chipset")
            .ifEmpty { soc }
            .ifEmpty { p("ro.chipname") }
            .ifEmpty { p("ro.hardware") }
            .ifEmpty { Build.HARDWARE }

        val kernel = p("ro.aiotool.hsr.kernel_ver")
            .ifEmpty { p("ro.kernel.version") }
            .ifEmpty { System.getProperty("os.version") ?: "Unknown" }

        val am = ctx.getSystemService(ActivityManager::class.java)
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)

        return DeviceInfo(
            deviceName = deviceName,
            chipset = chipset,
            manufacturer = Build.MANUFACTURER,
            brand = Build.BRAND,
            model = Build.MODEL,
            androidVer = Build.VERSION.RELEASE,
            kernelVer = kernel,
            ramTotalGb = mi.totalMem / 1024f / 1024f / 1024f,
        )
    }
}

data class RomInfo(val name: String, val androidVer: Int, val osVersion: Int) {
    val isHyperos get() = name == "hyperos"
    val isOplus get() = name in OPLUS
    val isTranos get() = name in TRANOS
    val isAosp get() = name == "aosp"
    val isHyperos3 get() = isHyperos && osVersion >= 3
    val isTranos15 get() = isTranos && osVersion == 15
    val isTranos15Plus get() = isTranos && osVersion >= 15
    val isTranos16Plus get() = isTranos && osVersion >= 16

    val label: String
        get() = when (name) {
            "hyperos" -> "HyperOS"
            "coloros" -> "ColorOS"
            "realmeos" -> "realme UI"
            "oxygenos" -> "OxygenOS"
            "xos" -> "XOS"
            "hios" -> "HiOS"
            "itelos" -> "itel OS"
            else -> "AOSP"
        }

    companion object {
        val OPLUS = listOf("coloros", "realmeos", "oxygenos")
        val TRANOS = listOf("xos", "hios", "itelos")
    }
}

object RomDetector {
    /** Nilai override: auto | hyperos | oplus | tranos | aosp. */
    val OVERRIDES = listOf("auto", "hyperos", "oplus", "tranos", "aosp")

    /** Blocking; panggil dari thread IO. */
    fun detect(override: String = "auto"): RomInfo {
        fun p(key: String) = SystemProps.get(key, "")

        val androidMajor = Build.VERSION.RELEASE.substringBefore('.').toIntOrNull() ?: 0
        var name = p("ro.aiotool.hsr.rom_name").lowercase()
        val androidVer = p("ro.aiotool.hsr.android_ver").toIntOrNull() ?: androidMajor
        var osVer = p("ro.aiotool.hsr.os_version").toIntOrNull() ?: 0

        if (name.isEmpty()) {
            val brand = Build.BRAND.lowercase()
            val manu = Build.MANUFACTURER.lowercase()
            val miOs = p("ro.mi.os.version.name")
            when {
                miOs.isNotEmpty() -> {
                    name = "hyperos"
                    osVer = Regex("\\d+").find(miOs)?.value?.toIntOrNull() ?: 1
                }
                p("ro.build.version.oplusrom").isNotEmpty() || p("ro.build.version.opporom").isNotEmpty() -> {
                    name = when {
                        brand.contains("oneplus") -> "oxygenos"
                        brand.contains("realme") -> "realmeos"
                        else -> "coloros"
                    }
                }
                manu.contains("tecno") || brand.contains("tecno") -> { name = "hios"; osVer = androidMajor }
                manu.contains("infinix") || brand.contains("infinix") -> { name = "xos"; osVer = androidMajor }
                manu.contains("itel") || brand.contains("itel") -> { name = "itelos"; osVer = androidMajor }
                else -> name = "aosp"
            }
        }

        if (override != "auto") {
            val family = when {
                name == "hyperos" -> "hyperos"
                name in RomInfo.OPLUS -> "oplus"
                name in RomInfo.TRANOS -> "tranos"
                else -> "aosp"
            }
            if (family != override) {
                name = when (override) {
                    "hyperos" -> "hyperos"
                    "oplus" -> "coloros"
                    "tranos" -> "hios"
                    else -> "aosp"
                }
                osVer = when (override) {
                    "hyperos" -> 3
                    "tranos" -> if (androidMajor > 0) androidMajor else 15
                    else -> 0
                }
            }
        }
        return RomInfo(name, androidVer, osVer)
    }
}
