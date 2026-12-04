package com.hsr.isertoolkit.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hsr.isertoolkit.MainViewModel
import com.hsr.isertoolkit.UiState
import com.hsr.isertoolkit.data.HSRTheme
import com.hsr.isertoolkit.data.Levels
import com.hsr.isertoolkit.data.TweakSection
import com.hsr.isertoolkit.data.Tweaks
import kotlin.math.roundToInt

@Composable
fun TweaksScreen(state: UiState, theme: HSRTheme, vm: MainViewModel, scroll: ScrollState) {
    Column(
        Modifier.fillMaxSize().verticalScroll(scroll).padding(14.dp, 16.dp, 14.dp, 90.dp),
    ) {
        ScreenTitle("System Tweaks")
        Spacer(Modifier.height(16.dp))

        TweakSection.entries.forEach { section ->
            if (!section.visible(state.rom)) return@forEach
            val defs = Tweaks.forSection(section, state.rom)
            if (section != TweakSection.COMMON) {
                Spacer(Modifier.height(8.dp))
                SectionHeader(section.title, section.color)
                Spacer(Modifier.height(8.dp))
            }
            if (section == TweakSection.HYPEROS) {
                HyperAnimCard(state, theme, vm)
                Spacer(Modifier.height(8.dp))
            }
            if (section == TweakSection.OPLUS) {
                OplusAnimCard(state, theme, vm)
            }
            defs.forEach { d ->
                ToggleCard(
                    label = d.label, sub = d.sub,
                    checked = state.toggles[d.id] ?: false,
                    color = d.color, needsRestart = d.restart, devOnly = d.dev,
                    busy = "tw_${d.id}" in state.busy,
                    modifier = Modifier.padding(bottom = 8.dp),
                ) { vm.setToggle(d.id, it) }
            }
        }
    }
}

@Composable
private fun HyperAnimCard(state: UiState, theme: HSRTheme, vm: MainViewModel) {
    Panel(Modifier.fillMaxWidth()) {
        Text("Animation Level", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = w(0.85f))
        Spacer(Modifier.height(12.dp))
        LevelRow("V", state.levels[Levels.HYPER_V] ?: 2, 3, theme.accent) { vm.setLevel(Levels.HYPER_V, it) }
        LevelRow("C", state.levels[Levels.HYPER_C] ?: 2, 3, theme.accent) { vm.setLevel(Levels.HYPER_C, it) }
        LevelRow("G", state.levels[Levels.HYPER_G] ?: 2, 3, theme.accent) { vm.setLevel(Levels.HYPER_G, it) }
        Spacer(Modifier.height(8.dp))
        TintButton("Apply", Color(0xFFFF8C00), enabled = "hyper_anim" !in state.busy) { vm.applyHyperAnimation() }
    }
}

@Composable
private fun OplusAnimCard(state: UiState, theme: HSRTheme, vm: MainViewModel) {
    Panel(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Text("Animation Level", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = w(0.85f))
        Spacer(Modifier.height(12.dp))
        LevelRow("Level", state.levels[Levels.OPLUS] ?: 3, 5, theme.accent) { vm.setLevel(Levels.OPLUS, it) }
    }
}

/** Slider bertingkat 1..max; nilai dikirim hanya saat jari dilepas. */
@Composable
private fun LevelRow(label: String, value: Int, max: Int, accent: Color, onCommit: (Int) -> Unit) {
    var local by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 11.sp, color = w(0.5f), modifier = Modifier.width(60.dp))
        Slider(
            value = local,
            onValueChange = { local = it },
            onValueChangeFinished = { onCommit(local.roundToInt()) },
            valueRange = 1f..max.toFloat(),
            steps = max - 2,
            colors = SliderDefaults.colors(
                thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = w(0.1f),
                activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent,
            ),
            modifier = Modifier.weight(1f),
        )
        Text(
            "${local.roundToInt()}", fontSize = 12.sp, color = accent, fontWeight = FontWeight.Bold,
            modifier = Modifier.width(24.dp),
        )
    }
}
