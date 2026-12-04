package com.hsr.isertoolkit.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

// ------------------------------------------------------------------ tema

data class HSRTheme(
    val id: String,
    val label: String,
    val accent: Color,
    val bg: Color,
    val bannerStart: Color,
    val bannerEnd: Color,
) {
    val accentSoft: Color get() = accent.copy(alpha = 0.15f)
    val accentBorder: Color get() = accent.copy(alpha = 0.3f)
}

val AppThemes = listOf(
    HSRTheme("mountains", "Mountains", Color(0xFF00C2FF), Color(0xFF0A1220), Color(0xFF0D1B2A), Color(0xFF2C5F8A)),
    HSRTheme("forest", "Forest", Color(0xFF00E5A0), Color(0xFF0A150D), Color(0xFF0A1A0F), Color(0xFF2A5C35)),
    HSRTheme("city", "City", Color(0xFFA78BFA), Color(0xFF0E0A18), Color(0xFF120D1F), Color(0xFF2D1A60)),
    HSRTheme("ocean", "Ocean", Color(0xFF67E8F9), Color(0xFF071318), Color(0xFF071820), Color(0xFF124A60)),
    HSRTheme("aurora", "Aurora", Color(0xFF00FFB2), Color(0xFF071510), Color(0xFF071A15), Color(0xFF104A3A)),
    HSRTheme("desert", "Desert", Color(0xFFFFB347), Color(0xFF130E05), Color(0xFF1A1005), Color(0xFF5C3A18)),
)

fun themeById(id: String): HSRTheme = AppThemes.firstOrNull { it.id == id } ?: AppThemes.first()

// ------------------------------------------------------------------ profil performa

data class ProfileData(
    val id: String,
    val label: String,
    val icon: String,
    val color: Color,
    val desc: String,
)

val Profiles = listOf(
    ProfileData("gaming", "Gaming", "⚡", Color(0xFFFF4D4D), "Max perf · Thermal OFF"),
    ProfileData("performance", "Performance", "🔥", Color(0xFFFF8C00), "High perf · Thermal OFF"),
    ProfileData("balanced", "Balanced", "⚖️", Color(0xFF00C2FF), "Default schedutil"),
    ProfileData("daily", "Daily", "☀️", Color(0xFF00E5A0), "Deep sleep · GMS doze"),
    ProfileData("battery", "Battery", "🔋", Color(0xFFA78BFA), "Powersave · Blur OFF"),
    ProfileData("cooldown", "Cool Down", "❄️", Color(0xFF67E8F9), "Powersave 2min → Balanced"),
)

const val COOLDOWN_SECONDS = 120

// ------------------------------------------------------------------ spoof

/**
 * Nilai preset bersifat indikatif (contoh yang umum dipakai). Verifikasi/ubah lewat "Custom Props"
 * bila aplikasi target menolak fingerprint tertentu.
 */
data class DevicePreset(
    val name: String,
    val manufacturer: String,
    val brand: String,
    val device: String,
    val model: String,
    val fingerprint: String,
) {
    fun props(): Map<String, String> = linkedMapOf(
        "ro.product.manufacturer" to manufacturer,
        "ro.product.brand" to brand,
        "ro.product.device" to device,
        "ro.product.model" to model,
        "ro.build.fingerprint" to fingerprint,
    )
}

val DevicePresets = listOf(
    DevicePreset("Pixel 8 Pro", "Google", "google", "husky", "Pixel 8 Pro",
        "google/husky/husky:14/UQ1A.240205.002/11224170:user/release-keys"),
    DevicePreset("Pixel XL", "Google", "google", "marlin", "Pixel XL",
        "google/marlin/marlin:10/QP1A.191005.007.A3/5972272:user/release-keys"),
    DevicePreset("Samsung Galaxy S24 Ultra", "samsung", "samsung", "e3q", "SM-S928B",
        "samsung/e3qxeea/e3q:14/UP1A.231005.007/S928BXXU1AXA1:user/release-keys"),
    DevicePreset("OnePlus 12", "OnePlus", "OnePlus", "aston", "CPH2573",
        "OnePlus/CPH2573EEA/OP595DL1:14/UKQ1.231108.001/V.1c6ea8d:user/release-keys"),
    DevicePreset("Xiaomi 14 Pro", "Xiaomi", "Xiaomi", "shennong", "23116PN5BC",
        "Xiaomi/shennong/shennong:14/UKQ1.230804.001/V816.0.5.0.UNBCNXM:user/release-keys"),
    DevicePreset("Sony Xperia 1 VI", "Sony", "Sony", "pdx245", "XQ-EC54",
        "Sony/XQ-EC54/XQ-EC54:14/65.0.A.2.59/065000A002005900301580316:user/release-keys"),
)

data class SpoofTarget(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val color: Color,
    val desc: String,
    /** null = global / custom; selain itu paket aplikasi yang di-spoof via daemon. */
    val pkg: String?,
    val defaultPreset: String,
)

val SpoofTargets = listOf(
    SpoofTarget("global", "Global Device Spoof", Icons.Rounded.PhoneAndroid, Color(0xFF00C2FF),
        "Override build props globally", null, "Pixel 8 Pro"),
    SpoofTarget("netflix", "Netflix Spoof", Icons.Rounded.Movie, Color(0xFFFF4D4D),
        "Widevine L1 + certified device", "com.netflix.mediaclient", "Pixel 8 Pro"),
    SpoofTarget("gphotos", "Google Photos Spoof", Icons.Rounded.Photo, Color(0xFF00E5A0),
        "Unlimited storage unlock", "com.google.android.apps.photos", "Pixel XL"),
    SpoofTarget("custom", "Custom Props", Icons.Rounded.Edit, Color(0xFFA78BFA),
        "Manually edit build props", null, "Pixel 8 Pro"),
)

val CustomPropKeys = listOf(
    "ro.product.manufacturer",
    "ro.product.brand",
    "ro.product.device",
    "ro.product.model",
    "ro.build.fingerprint",
    "ro.build.version.release",
)

fun presetByName(name: String?): DevicePreset? = DevicePresets.firstOrNull { it.name == name }

// ------------------------------------------------------------------ per-app

data class PerAppOption(val key: String, val label: String, val color: Color)

val PerAppOptions = listOf(
    PerAppOption("spoof", "Device Spoof", Color(0xFF00C2FF)),
    PerAppOption("flag_secure", "Disable FLAG_SECURE", Color(0xFFFF8C00)),
    PerAppOption("perf_mode", "Force Gaming Mode", Color(0xFFFF4D4D)),
    PerAppOption("no_blur", "Disable Blur", Color(0xFFA78BFA)),
)
