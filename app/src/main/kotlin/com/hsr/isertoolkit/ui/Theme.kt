package com.hsr.isertoolkit.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Typeface

/** Palet "dyno sheet": kertas abu kebiruan + tinta navy + satu aksen. */
data class Pal(
    val id: String, val name: String, val dark: Boolean,
    val bg: Color, val panel: Color, val ink: Color, val acc: Color, val accInk: Color,
)

val Palettes = listOf(
    Pal("klein", "Klein", false, Color(0xFFDDE2E8), Color(0xFFEEF1F5), Color(0xFF101828), Color(0xFF2B4BFF), Color(0xFFFFFFFF)),
    Pal("pine", "Pine", false, Color(0xFFDCE5E1), Color(0xFFEDF3F0), Color(0xFF0F2420), Color(0xFF0E7C66), Color(0xFFFFFFFF)),
    Pal("lilac", "Lilac", false, Color(0xFFE3E0EA), Color(0xFFF1EFF6), Color(0xFF1B1530), Color(0xFF6B3FE0), Color(0xFFFFFFFF)),
    Pal("night", "Night Klein", true, Color(0xFF0D1322), Color(0xFF161E33), Color(0xFFE6EBFA), Color(0xFF7F96FF), Color(0xFF0D1322)),
    Pal("plum", "Plum", true, Color(0xFF1B1022), Color(0xFF26172F), Color(0xFFF3E8F7), Color(0xFFFF8AD8), Color(0xFF1B1022)),
    Pal("sodium", "Sodium", true, Color(0xFF1A160E), Color(0xFF251F14), Color(0xFFF5ECD8), Color(0xFFFFB224), Color(0xFF1A160E)),
)

fun palById(id: String): Pal = Palettes.firstOrNull { it.id == id } ?: Palettes[0]

val LocalPal = staticCompositionLocalOf { Palettes[0] }

val Warn = Color(0xFFE5484D)

/** Angka dan judul: huruf condensed bawaan Android (tanpa berkas font tambahan). */
val Condensed: FontFamily = FontFamily(
    Typeface(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD))
)

/** Bahasa antarmuka: "en" atau "id". Perubahan memicu rekomposisi seluruh teks. */
object Tr {
    var lang by mutableStateOf("en")

    private val prefixKeys = Id.keys.filter { it.endsWith(": ") }
    private val sentenceEnd = Regex("(?<=[.?!]) ")

    /** Kamus penuh, lalu per kalimat (teks info disambung lintas baris), lalu per awalan ("Mode: ..."). */
    fun t(s: String): String {
        if (lang != "id" || s.isEmpty()) return s
        Id[s]?.let { return it }
        val parts = s.split(sentenceEnd)
        if (parts.size > 1) {
            var hit = false
            val out = parts.map { part -> Id[part.trim()]?.also { hit = true } ?: part }
            if (hit) return out.joinToString(" ")
        }
        for (k in prefixKeys) if (s.startsWith(k)) return (Id[k] ?: k) + s.removePrefix(k)
        return s
    }

    fun resolve(pref: String, deviceLang: String): String = when (pref) {
        "id", "en" -> pref
        else -> if (deviceLang == "in" || deviceLang == "id") "id" else "en"
    }
}
