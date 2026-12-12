package com.hsr.isertoolkit.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hsr.isertoolkit.BatteryViewModel
import com.hsr.isertoolkit.DisplayViewModel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private fun hhmm(min: Int): String = "%02d:%02d".format((min / 60) % 24, min % 60)

// =============================================================== Display

@Composable
fun DisplayScreen(back: () -> Unit, vm: DisplayViewModel = viewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    Detail(
        "Display", back,
        info = "Resolution scales the whole screen down to save power and speed up games. Every change has a 15 second confirmation, and the old size returns by itself if you do not confirm. " +
            "Refresh rate lock keeps the panel at one rate instead of switching automatically.",
    ) {
        SectionTitle("Resolution", "${ui.current.first} x ${ui.current.second}")
        if (ui.pendingPct != null) {
            Panel {
                Text("Keep this resolution?", fontFamily = Condensed, fontSize = 22.sp)
                Text("Going back in ${ui.countdown} seconds", fontSize = 13.sp, color = ink(0.65f))
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Btn("Revert", Modifier.weight(1f), ghost = true) { vm.revertResolution() }
                    Btn("Keep", Modifier.weight(1f)) { vm.confirmResolution() }
                }
            }
        }
        Group {
            ui.presets.forEach { (pct, w, h) ->
                item {
                    val on = ui.current.first == w && ui.current.second == h
                    ItemRow("$pct%", "$w x $h" + if (pct == 100) "  (native)" else "", onClick = { if (!on) vm.pickResolution(pct, w, h) },
                        trailing = { if (on) Tag("current", accent = true) })
                }
            }
        }
        if (ui.current != ui.native) Btn("Reset to native", Modifier.fillMaxWidth(), ghost = true) { vm.resetResolution() }

        SectionTitle("Refresh rate", ui.lockedRate?.let { "locked at $it Hz" } ?: "automatic")
        if (ui.rates.isEmpty()) Note("This panel reports a single refresh rate.")
        else {
            Column {
                Chips(listOf("Auto") + ui.rates.map { "$it Hz" }, ui.lockedRate?.let { "$it Hz" } ?: "Auto") { label ->
                    vm.lockRate(if (label == "Auto") null else label.removeSuffix(" Hz").toInt())
                }
            }
            Note("Some ROMs override the lock while an app asks for a different rate.")
        }
    }
}

// =============================================================== Eye Care + Extra Dim

@Composable
fun EyeCareScreen(back: () -> Unit, vm: DisplayViewModel = viewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val n = ui.night
    Detail(
        "Eye Care and Extra Dim", back,
        info = "Eye Care uses the system Night Light: a warm tint that is easier on the eyes at night. Extra Dim lowers brightness below the normal minimum. " +
            "Both are system settings, so they keep working without this app.",
    ) {
        SectionTitle("Eye Care")
        Panel {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Warm tint", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    Text(if (n.on) "On" else "Off", fontSize = 12.5.sp, color = ink(0.58f))
                }
                Rocker(n.on, "Eye Care") { vm.setNight(n.copy(on = it)) }
            }
            Spacer(Modifier.height(8.dp))
            SliderRow("Warmth", { "${it.roundToInt()} K" }, n.kelvin.toFloat(), 2000f..5000f, 29, onChange = {}) { vm.setNight(n.copy(kelvin = it.roundToInt())) }
            Spacer(Modifier.height(6.dp))
            Text("Schedule", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Seg(listOf("0" to "Manual", "1" to "Custom", "2" to "Sunset"), n.auto.toString()) { vm.setNight(n.copy(auto = it.toInt())) }
            if (n.auto == 1) {
                Spacer(Modifier.height(8.dp))
                SliderRow("Start", { hhmm(it.roundToInt()) }, n.startMin.toFloat(), 0f..1425f, 94, onChange = {}) { vm.setNight(n.copy(startMin = (it / 15).roundToInt() * 15)) }
                SliderRow("End", { hhmm(it.roundToInt()) }, n.endMin.toFloat(), 0f..1425f, 94, onChange = {}) { vm.setNight(n.copy(endMin = (it / 15).roundToInt() * 15)) }
            }
        }
        SectionTitle("Extra Dim")
        Panel {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Dimmer than minimum", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    Text(if (ui.dimOn) "On" else "Off", fontSize = 12.5.sp, color = ink(0.58f))
                }
                Rocker(ui.dimOn, "Extra Dim") { vm.setDim(it, ui.dimLevel) }
            }
            Spacer(Modifier.height(8.dp))
            SliderRow("Strength", { "${it.roundToInt()}%" }, ui.dimLevel.toFloat(), 0f..100f, 19, onChange = {}) { vm.setDim(ui.dimOn, it.roundToInt()) }
        }
        Note("These settings need the WRITE_SECURE_SETTINGS permission. Check Settings, System status.")
    }
}

// =============================================================== Color

@Composable
fun ColorScreen(back: () -> Unit, vm: DisplayViewModel = viewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val apply = { if (ui.colorOn) vm.applyColor(true) }
    Detail(
        "Color calibration", back,
        info = "Scales red, green and blue and changes saturation and warmth with a color matrix sent to SurfaceFlinger. " +
            "This runs through hsr.rc and may need extra sepolicy rules on your ROM. If the screen looks wrong, tap Reset.",
    ) {
        Panel {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Custom colors", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    Text(if (ui.colorOn) "On" else "Off", fontSize = 12.5.sp, color = ink(0.58f))
                }
                Rocker(ui.colorOn, "Custom colors", busy = ui.busy) { vm.applyColor(it) }
            }
        }
        SectionTitle("Presets")
        Column {
            val names = listOf("warm" to "Warm", "cool" to "Cool", "vivid" to "Vivid", "soft" to "Soft")
            Chips(names.map { it.second }, null) { label -> vm.presetColor(names.first { it.second == label }.first) }
        }
        Panel {
            SliderRow("Red", { "${it.roundToInt()}%" }, ui.r.toFloat(), 50f..100f, 49) { vm.editColor(r = it.roundToInt()); apply() }
            SliderRow("Green", { "${it.roundToInt()}%" }, ui.g.toFloat(), 50f..100f, 49) { vm.editColor(g = it.roundToInt()); apply() }
            SliderRow("Blue", { "${it.roundToInt()}%" }, ui.b.toFloat(), 50f..100f, 49) { vm.editColor(b = it.roundToInt()); apply() }
            SliderRow("Saturation", { "${it.roundToInt()}%" }, ui.sat.toFloat(), 0f..150f, 29) { vm.editColor(sat = it.roundToInt()); apply() }
            SliderRow("Warmth", { "${it.roundToInt()}" }, ui.warm.toFloat(), -100f..100f, 39) { vm.editColor(warm = it.roundToInt()); apply() }
        }
        Btn("Reset", Modifier.fillMaxWidth(), ghost = true) { vm.resetColor() }
    }
}

// =============================================================== Battery center

@Composable
fun BatteryScreen(back: () -> Unit, vm: BatteryViewModel = viewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { while (true) { vm.refresh(); delay(3000) } }
    val info = ui.info
    val showCharge = ui.limitNode || ui.bypassNode || ui.force
    Detail(
        "Battery center", back,
        info = "Health and cycle count come from Android 14 and newer. Charge limit and bypass write kernel nodes through hsr.rc, so they only work on kernels that expose them. " +
            "Enforce Doze forces deep sleep a while after the screen turns off.",
    ) {
        Panel {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.Bottom) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.Bottom) {
                    Text(info?.level?.toString() ?: "--", fontFamily = Condensed, fontSize = 56.sp)
                    Text("%", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 10.dp))
                }
                Text(info?.status ?: "", fontSize = 13.sp, color = ink(0.65f), modifier = Modifier.padding(bottom = 10.dp))
            }
        }
        Group {
            item { ItemRow("Health", info?.let { it.health + (it.healthPct?.let { p -> ", $p%" } ?: "") } ?: "--") }
            item { ItemRow("Cycles", info?.cycles?.toString() ?: "Needs Android 14 or newer") }
            item { ItemRow("Temperature", info?.tempC?.let { "%.1f °C".format(it) } ?: "--") }
            item { ItemRow("Voltage", info?.let { "${it.voltageMv} mV" } ?: "--") }
            item { ItemRow("Current", info?.currentMa?.let { "$it mA" } ?: "--") }
        }

        SectionTitle("Charging")
        if (!showCharge) {
            Note("No charge control node was found. Your kernel may not support it, or the ROM blocks reading it.")
        }
        Group {
            item {
                ItemRow("Show controls anyway", "Use if your kernel has the node but this app cannot see it", trailing = {
                    Rocker(ui.force, "Show controls anyway") { vm.setForce(it) }
                })
            }
        }
        if (showCharge) {
            Panel {
                SliderRow("Stop charging at", { "${it.roundToInt()}%" }, ui.limit.toFloat(), 50f..100f, 49, onChange = { vm.setLimit(it.roundToInt()) }) { vm.setLimit(it.roundToInt()) }
                SliderRow("Resume at", { "${it.roundToInt()}%" }, ui.resume.toFloat(), 40f..99f, 59, onChange = { vm.setResume(it.roundToInt()) }) { vm.setResume(it.roundToInt()) }
                Spacer(Modifier.height(8.dp))
                Btn("Apply limit", Modifier.fillMaxWidth(), enabled = !ui.busy) { vm.applyCharge() }
            }
            Group {
                item {
                    ItemRow("Bypass charging", "Run from the charger and rest the battery", tags = listOf("Risky" to true), trailing = {
                        Rocker(ui.bypass, "Bypass charging", busy = ui.busy) { vm.toggleBypass(it) }
                    })
                }
            }
        }

        SectionTitle("Enforce Doze")
        Group {
            item {
                ItemRow("Force deep sleep", "After the screen has been off for ${ui.dozeDelay} seconds", trailing = {
                    Rocker(ui.dozeOn, "Enforce Doze") { vm.setDoze(it) }
                })
            }
        }
        if (ui.dozeOn) {
            Panel {
                SliderRow("Wait before sleeping", { "${it.roundToInt()} s" }, ui.dozeDelay.toFloat(), 10f..300f, 28, onChange = {}) { vm.setDozeDelay(it.roundToInt()) }
            }
            Group {
                item { ItemRow("Restrict sensors", trailing = { Rocker(ui.dozeSensors, "Restrict sensors") { vm.setDozeOpt("sensors", it) } }) }
                item { ItemRow("Turn off Wi-Fi", trailing = { Rocker(ui.dozeWifi, "Turn off Wi-Fi") { vm.setDozeOpt("wifi", it) } }) }
                item { ItemRow("Turn off mobile data", trailing = { Rocker(ui.dozeData, "Turn off mobile data") { vm.setDozeOpt("data", it) } }) }
            }
            if (ui.dozeError.isNotEmpty()) Note("Last attempt failed: ${ui.dozeError}. Enforce Doze needs the DUMP and DEVICE_POWER permissions or root.", warn = true)
        }
    }
}
