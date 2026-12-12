package com.hsr.isertoolkit.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hsr.isertoolkit.MainViewModel
import com.hsr.isertoolkit.UiState
import com.hsr.isertoolkit.core.ThermalTuner
import com.hsr.isertoolkit.data.Prefs
import com.hsr.isertoolkit.data.Tweaks

@Composable
private fun HubPage(title: String, sub: String, scroll: ScrollState, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(20.dp, 10.dp, 20.dp, 110.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column {
            Text(title, fontFamily = Condensed, fontSize = 32.sp)
            Text(sub, fontSize = 12.5.sp, color = ink(0.58f))
        }
        content()
    }
}

@Composable
fun PerformanceHub(state: UiState, vm: MainViewModel, scroll: ScrollState) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    val thermal = remember(state.toggles["thermal"], state.activeProfile) { ThermalTuner(ctx).mode }
    HubPage("Performance", "Clocks, heat and storage", scroll) {
        Group {
            item { ItemRow("CPU control", prefs.str("cpu.preset").ifEmpty { "Governor and frequency per cluster" }.replaceFirstChar { it.uppercase() },
                icon = Icons.Rounded.Memory, onClick = { vm.push("cpu") }, trailing = { Chevron() }) }
            item { ItemRow("Thermal control", "Mode: " + thermal.replaceFirstChar { it.uppercase() },
                icon = Icons.Rounded.DeviceThermostat, onClick = { vm.push("thermal") }, trailing = { Chevron() }) }
            item { ItemRow("I/O scheduler", "Choose how storage requests are ordered",
                icon = Icons.Rounded.Storage, onClick = { vm.push("io") }, trailing = { Chevron() }) }
        }
        Note("Profiles on the Home tab set these for you. Anything you save here is applied again after every restart.")
    }
}

@Composable
fun SystemHub(state: UiState, vm: MainViewModel, scroll: ScrollState) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    val tweaksOn = state.toggles.count { (k, v) -> v && Tweaks.byId[k] != null }
    val spoofOn = state.spoofEnabled.count { it.value }
    HubPage("System", "Display, battery and identity", scroll) {
        Group {
            item { ItemRow("Display", "Resolution and refresh rate", icon = Icons.Rounded.Smartphone, onClick = { vm.push("display") }, trailing = { Chevron() }) }
            item { ItemRow("Eye Care and Extra Dim", "Warm tint and a dimmer-than-minimum screen", icon = Icons.Rounded.Visibility, onClick = { vm.push("eyecare") }, trailing = { Chevron() }) }
            item { ItemRow("Color calibration", if (prefs.bool("color.on")) "Custom matrix on" else "Gains, saturation and warmth", icon = Icons.Rounded.Palette, onClick = { vm.push("color") }, trailing = { Chevron() }) }
            item { ItemRow("Battery center", "Health, charge limit, bypass and Enforce Doze", icon = Icons.Rounded.BatteryChargingFull, onClick = { vm.push("battery") }, trailing = { Chevron() }) }
        }
        Group {
            item { ItemRow("Tweaks", "$tweaksOn active", icon = Icons.Rounded.Tune, onClick = { vm.push("tweaks") }, trailing = { Chevron() }) }
            item { ItemRow("Identity and spoofing", if (spoofOn > 0) "$spoofOn active" else "Device, Netflix, Google Photos, custom", icon = Icons.Rounded.Masks, onClick = { vm.push("spoof") }, trailing = { Chevron() }) }
        }
        Group {
            item { ItemRow("Settings", "Appearance, language, safety mode", icon = Icons.Rounded.Settings, onClick = { vm.push("settings") }, trailing = { Chevron() }) }
            item { ItemRow("About", "Device, ROM and routes", icon = Icons.Rounded.Info, onClick = { vm.push("about") }, trailing = { Chevron() }) }
        }
        if (state.bootNote.isNotEmpty()) Note("Last restart: ${state.bootNote}.")
    }
}
