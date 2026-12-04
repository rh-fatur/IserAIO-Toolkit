package com.hsr.isertoolkit.data

import androidx.compose.ui.graphics.Color
import com.hsr.isertoolkit.core.ActionResult
import com.hsr.isertoolkit.core.RomInfo
import com.hsr.isertoolkit.core.SystemController

enum class TweakSection(val title: String, val color: Color) {
    COMMON("", Color.White),
    HYPEROS("HyperOS Exclusive", Color(0xFFFF8C00)),
    OPLUS("Oplus Exclusive", Color(0xFF00E5A0)),
    TRANOS("TranOS Exclusive", Color(0xFF67E8F9)),
    AOSP("AOSP Exclusive", Color(0xFFA78BFA));

    fun visible(rom: RomInfo): Boolean = when (this) {
        COMMON -> true
        HYPEROS -> rom.isHyperos
        OPLUS -> rom.isOplus
        TRANOS -> rom.isTranos
        AOSP -> rom.isAosp
    }
}

class TweakDef(
    val id: String,
    val label: String,
    val sub: String,
    val color: Color,
    val section: TweakSection = TweakSection.COMMON,
    val restart: Boolean = false,
    val dev: Boolean = false,
    val requires: (RomInfo) -> Boolean = { true },
    /** Status nyata dari sistem; null bila tidak bisa dibaca (dipakai nilai tersimpan). */
    val read: (SystemController) -> Boolean? = { null },
    val execute: suspend (SystemController, Boolean) -> ActionResult,
)

private class PropSpec(val key: String, val on: String, val off: String)

private fun propTweak(
    id: String, label: String, sub: String, color: Color,
    section: TweakSection = TweakSection.COMMON,
    restart: Boolean = false,
    requires: (RomInfo) -> Boolean = { true },
    specs: List<PropSpec>,
): TweakDef = TweakDef(
    id = id, label = label, sub = sub, color = color, section = section, restart = restart,
    requires = requires,
    read = { c -> c.readProp(specs.first().key)?.let { it == specs.first().on } },
    execute = { c, v -> c.applyTweakProps(id, v, specs.associate { it.key to (if (v) it.on else it.off) }) },
)

object Tweaks {
    private val cyan = Color(0xFF00C2FF)
    private val tran = Color(0xFF67E8F9)
    private val purple = Color(0xFFA78BFA)

    val all: List<TweakDef> = buildList {
        // ---------------- umum
        add(TweakDef(
            id = "thermal", label = "Thermal Control", sub = "Disable thermal throttling",
            color = Color(0xFFFF4D4D), restart = true,
            execute = { c, v -> c.setThermalOff(v) },
        ))
        add(TweakDef(
            id = "rotation_btn", label = "Hide Rotation Button", sub = "Remove corner rotation btn",
            color = Color(0xFF00E5A0),
            read = { c -> c.readRotationButtonHidden() },
            execute = { c, v -> c.setRotationButtonHidden(v) },
        ))
        add(TweakDef(
            id = "blur", label = "Blur Effects", sub = "System-wide blur toggle",
            color = cyan,
            read = { c -> c.readBlur() },
            execute = { c, v -> c.setBlur(v) },
        ))
        add(propTweak(
            "angle", "ANGLE Renderer", "Force ANGLE GPU renderer", Color(0xFFFF8C00),
            restart = true, specs = listOf(PropSpec("persist.graphics.egl", "angle", "")),
        ))
        add(propTweak(
            "skia", "SKIA Vulkan", "Force SKIA Vulkan renderer", tran,
            restart = true, specs = listOf(PropSpec("debug.hwui.renderer", "skiavk", "")),
        ))
        add(TweakDef(
            id = "adblock", label = "Ad Block", sub = "DNS-based ad blocking (Private DNS)",
            color = Color(0xFF00E5A0),
            read = { c -> c.readAdBlock() },
            execute = { c, v -> c.setAdBlock(v) },
        ))
        add(TweakDef(
            id = "selinux", label = "SELinux Permissive", sub = "Dev mode only",
            color = purple, restart = true, dev = true,
            read = { c -> c.readSelinuxPermissive() },
            execute = { c, v -> c.setSelinuxPermissive(v) },
        ))

        // ---------------- HyperOS
        add(propTweak(
            "rounded", "Rounded Corner", "Smooth corner view & window", cyan, TweakSection.HYPEROS,
            specs = listOf(
                PropSpec("persist.sys.support_view_smoothcorner", "true", "false"),
                PropSpec("persist.sys.support_window_smoothcorner", "true", "false"),
            ),
        ))
        add(propTweak(
            "blur_launch", "Blur App Launch", "Blur on app launch", cyan, TweakSection.HYPEROS,
            restart = true, specs = listOf(PropSpec("ro.launcher.blur.appLaunch", "1", "0")),
        ))
        add(propTweak(
            "glass", "Glass Effect", "HyperOS 3+ glass visual", tran, TweakSection.HYPEROS,
            requires = { it.isHyperos3 },
            specs = listOf(PropSpec("persist.sys.advanced_visual_release", "4", "0")),
        ))

        // ---------------- TranOS
        add(propTweak(
            "dockbar", "Dockbar", "Enable hotseat dockbar", tran, TweakSection.TRANOS,
            restart = true, requires = { it.isTranos15 },
            specs = listOf(PropSpec("ro.os.tran_hotseat_background", "1", "0")),
        ))
        add(propTweak(
            "dynbar", "Always Show Dynamic Bar", "Always show dynamic status bar", tran, TweakSection.TRANOS,
            restart = true, requires = { it.isTranos15Plus },
            specs = listOf(
                PropSpec("ro.tran.sw.special_status_bar_icons_space", "1", "0"),
                PropSpec("ro.os_dynamic_bar_resident_plane_support", "1", "0"),
            ),
        ))
        add(propTweak(
            "blur_recent", "Blur Recent Apps", "Blur in recent apps", tran, TweakSection.TRANOS,
            restart = true, specs = listOf(PropSpec("ro.os.recent.blur", "1", "0")),
        ))
        add(propTweak(
            "hide_freezer", "Hide Freezer", "Hide freezer from UI", tran, TweakSection.TRANOS,
            restart = true, specs = listOf(PropSpec("ro.tran.hide.freezer", "1", "0")),
        ))
        add(propTweak(
            "anti_crack", "Disable Anti-Crack", "Enable for spoofing to work", Color(0xFFFF4D4D), TweakSection.TRANOS,
            restart = true, specs = listOf(PropSpec("ro.vendor.tran.anti.crack.p7.support", "0", "1")),
        ))

        // ---------------- AOSP
        listOf(
            Triple("sf_blur", "SF Background Blur", "ro.surface_flinger.supports_background_blur"),
            Triple("sf_disable", "Disable SF Blurs", "persist.sys.sf.disable_blurs"),
            Triple("sf_media", "Media Panel Blur", "ro.surface_flinger.media_panel_bg_blur"),
            Triple("win_blur", "Disable Window Blurs", "disable_window_blurs"),
            Triple("blur_caro", "Blurs Are Caro", "ro.sf.blurs_are_caro"),
            Triple("blur_exp", "Blurs Are Expensive", "ro.sf.blurs_are_expensive"),
        ).forEach { (id, label, prop) ->
            add(propTweak(
                id, label, prop, purple, TweakSection.AOSP,
                restart = true, specs = listOf(PropSpec(prop, "1", "0")),
            ))
        }
    }

    val byId: Map<String, TweakDef> = all.associateBy { it.id }

    fun forSection(section: TweakSection, rom: RomInfo): List<TweakDef> =
        all.filter { it.section == section && it.requires(rom) }
}

/** Slider level (id → nilai awal, nilai maksimum). */
object Levels {
    const val HYPER_V = "hyper_v"
    const val HYPER_C = "hyper_c"
    const val HYPER_G = "hyper_g"
    const val OPLUS = "oplus_level"
    const val OPLUS_PROP = "persist.sys.oplus.anim_level"
}
