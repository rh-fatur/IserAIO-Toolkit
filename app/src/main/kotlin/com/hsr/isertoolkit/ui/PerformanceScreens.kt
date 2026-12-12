package com.hsr.isertoolkit.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hsr.isertoolkit.CpuViewModel
import com.hsr.isertoolkit.IoViewModel
import com.hsr.isertoolkit.ThermalViewModel
import com.hsr.isertoolkit.core.Cluster
import com.hsr.isertoolkit.core.ClusterCfg
import kotlin.math.roundToInt

private val CpuPresets = listOf("performance" to "Performance", "balanced" to "Balanced", "powersave" to "Power save", "ultra" to "Ultra saver")

@Composable
fun CpuScreen(back: () -> Unit, vm: CpuViewModel = viewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    Detail(
        "CPU control", back,
        info = "Sets the governor and the lowest and highest clock for every CPU cluster. Presets pick sensible values for each cluster. " +
            "Settings are written through init.rc, so they need the hsr.rc bridge or root, and they are applied again after every restart.",
    ) {
        when {
            ui.loading -> Text("Reading clusters", color = ink(0.6f))
            ui.clusters.isEmpty() -> Note("The cpufreq folder cannot be read. The ROM sepolicy may block app reads, or this kernel does not expose cpufreq.", warn = true)
            else -> {
                SectionTitle("Preset")
                Column {
                    Chips(CpuPresets.map { it.second }, CpuPresets.firstOrNull { it.first == ui.preset }?.second) { label ->
                        vm.applyPreset(CpuPresets.first { it.second == label }.first)
                    }
                }
                Group {
                    item {
                        ItemRow("Advanced", "Pick governor and limits for each cluster", trailing = {
                            Rocker(ui.advanced, "Advanced") { vm.setAdvanced(it) }
                        })
                    }
                }
                if (ui.advanced) {
                    ui.clusters.forEach { c -> ClusterPanel(c, ui.draft[c.policy] ?: ClusterCfg(c.gov, c.min, c.max)) { vm.edit(c.policy, it) } }
                    Btn("Apply CPU settings", Modifier.fillMaxWidth(), enabled = !ui.busy) { vm.applyDraft() }
                }
                Note("Now: " + ui.clusters.joinToString("   ") { "cpu${it.cpus.replace(" ", ",")} ${it.gov} ${fmtMhz(it.min)} to ${fmtMhz(it.max)}" })
            }
        }
    }
}

@Composable
private fun ClusterPanel(c: Cluster, cfg: ClusterCfg, onChange: (ClusterCfg) -> Unit) {
    Panel {
        Text("Cluster ${c.policy}", fontFamily = Condensed, fontSize = 20.sp)
        Text("CPUs ${c.cpus.replace(" ", ", ")}", fontSize = 12.sp, color = ink(0.58f))
        Spacer(Modifier.height(10.dp))
        if (c.govs.isNotEmpty()) Chips(c.govs, cfg.gov) { onChange(cfg.copy(gov = it)) }
        val n = c.freqs.size
        val steps = (n - 2).coerceAtLeast(0)
        fun idx(f: Int) = c.freqs.indexOfFirst { it >= f }.let { if (it < 0) n - 1 else it }.toFloat()
        SliderRow("Minimum", { fmtMhz(c.freqs[it.roundToInt().coerceIn(0, n - 1)]) }, idx(cfg.min), 0f..(n - 1).toFloat(), steps) { v ->
            val f = c.freqs[v.roundToInt().coerceIn(0, n - 1)]
            onChange(cfg.copy(min = f, max = maxOf(cfg.max, f)))
        }
        SliderRow("Maximum", { fmtMhz(c.freqs[it.roundToInt().coerceIn(0, n - 1)]) }, idx(cfg.max), 0f..(n - 1).toFloat(), steps) { v ->
            val f = c.freqs[v.roundToInt().coerceIn(0, n - 1)]
            onChange(cfg.copy(max = f, min = minOf(cfg.min, f)))
        }
    }
}

private val ThermalModes = listOf("default" to "Default", "adaptive" to "Adaptive", "disabled" to "Disabled", "custom" to "Custom")

@Composable
fun ThermalScreen(back: () -> Unit, vm: ThermalViewModel = viewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    Detail(
        "Thermal control", back,
        info = "Default keeps the stock behavior. Adaptive drops to the Cool Down profile when the CPU passes your limit, and only works while the app is open. " +
            "Disabled switches thermal throttling off. Custom writes a trip temperature to the kernel; the node differs between devices.",
    ) {
        SectionTitle("Mode")
        Column {
            Chips(ThermalModes.map { it.second }, ThermalModes.firstOrNull { it.first == ui.mode }?.second) { label ->
                vm.setMode(ThermalModes.first { it.second == label }.first)
            }
        }
        if (ui.mode == "adaptive") {
            Panel {
                SliderRow("Cool down above", { "${it.roundToInt()} °C" }, ui.adaptiveC.toFloat(), 38f..55f, 16) { vm.setAdaptive(it.roundToInt()) }
            }
        }
        if (ui.mode == "custom") {
            Panel {
                SliderRow("Throttle at", { "${it.roundToInt()} °C" }, ui.capC.toFloat(), 40f..70f, 29, onChange = {}) { vm.setCap(it.roundToInt()) }
                Spacer(Modifier.height(10.dp))
                Btn("Apply limit", Modifier.fillMaxWidth(), enabled = !ui.busy) { vm.setMode("custom") }
            }
        }
        if (ui.mode == "disabled") Note("Thermal throttling is off. Watch the temperature on Home and switch back if it keeps climbing.", warn = true)
    }
}

@Composable
fun IoScreen(back: () -> Unit, vm: IoViewModel = viewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    Detail(
        "I/O scheduler", back,
        info = "The scheduler decides the order of reads and writes to storage. 'none' is usually fastest on flash storage, 'mq-deadline' and 'bfq' favor fairness. " +
            "Only the devices listed in hsr.rc can be changed.",
    ) {
        when {
            ui.loading -> Text("Reading block devices", color = ink(0.6f))
            ui.devs.isEmpty() -> Note("No block device with a readable scheduler. The ROM sepolicy may block /sys/block.", warn = true)
            else -> {
                ui.devs.forEach { d ->
                    Panel {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(d.name, fontFamily = Condensed, fontSize = 20.sp)
                            Text("now: ${d.current}", fontSize = 12.sp, color = ink(0.58f))
                        }
                        Spacer(Modifier.height(10.dp))
                        Chips(d.available, ui.choice[d.name]) { vm.pick(d.name, it) }
                    }
                }
                Btn("Apply", Modifier.fillMaxWidth(), enabled = !ui.busy) { vm.apply() }
            }
        }
    }
}
