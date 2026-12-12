package com.hsr.isertoolkit.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hsr.isertoolkit.MainViewModel
import com.hsr.isertoolkit.UiState
import com.hsr.isertoolkit.data.Levels
import com.hsr.isertoolkit.data.TweakSection
import com.hsr.isertoolkit.data.Tweaks

@Composable
fun TweaksScreen(state: UiState, vm: MainViewModel, back: () -> Unit) {
    val caps = capsOf(state)
    Detail(
        "Tweaks", back,
        info = "Every line shows how it is applied. Filled squares in the route glyph mean that route is used; a red one means it is offline on this phone. " +
            "Sections for your ROM appear automatically; you can change the detected ROM in Settings.",
    ) {
        TweakSection.entries.forEach { sec ->
            if (!sec.visible(state.rom)) return@forEach
            SectionTitle(if (sec == TweakSection.COMMON) "All devices" else sec.title)
            if (sec == TweakSection.HYPEROS) {
                Panel {
                    Text("Animation level", fontSize = 14.5.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                    Spacer(Modifier.height(10.dp))
                    LevelLine("Visual", Levels.HYPER_V, 3, state, vm)
                    LevelLine("Cross-app", Levels.HYPER_C, 3, state, vm)
                    LevelLine("Gesture", Levels.HYPER_G, 3, state, vm)
                    Spacer(Modifier.height(6.dp))
                    Btn("Apply animation levels", Modifier.fillMaxWidth(), enabled = "hyper_anim" !in state.busy) { vm.applyHyperAnimation() }
                }
            }
            if (sec == TweakSection.OPLUS) {
                Panel {
                    Text("Animation level", fontSize = 14.5.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                    Spacer(Modifier.height(10.dp))
                    LevelLine("Level", Levels.OPLUS, 5, state, vm)
                }
            }
            val defs = Tweaks.forSection(sec, state.rom)
            if (defs.isNotEmpty()) Group {
                defs.forEach { d ->
                    item {
                        val locked = routeLocked(d.id, caps)
                        ItemRow(
                            d.label, d.sub, locked = locked,
                            tags = buildList { if (d.restart) add("reboot" to false); if (d.dev) add("developer" to true) },
                            below = { Route(tweakVia(d.id), caps) },
                            trailing = { Rocker(state.toggles[d.id] == true, d.label, locked, "tw_${d.id}" in state.busy) { vm.setToggle(d.id, it) } },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelLine(label: String, key: String, max: Int, state: UiState, vm: MainViewModel) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 14.sp)
        Detent(state.levels[key] ?: (max / 2 + 1), max, "$label animation level") { vm.setLevel(key, it) }
    }
}
