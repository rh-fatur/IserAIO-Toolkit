package com.hsr.isertoolkit.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hsr.isertoolkit.MainViewModel
import com.hsr.isertoolkit.UiState
import com.hsr.isertoolkit.core.SystemProps
import com.hsr.isertoolkit.data.CustomPropKeys
import com.hsr.isertoolkit.data.DevicePreset
import com.hsr.isertoolkit.data.DevicePresets
import com.hsr.isertoolkit.data.SpoofTarget
import com.hsr.isertoolkit.data.SpoofTargets
import com.hsr.isertoolkit.data.presetByName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun spoofVia(t: SpoofTarget) = if (t.pkg != null) "daemon" else "root"

@Composable
fun SpoofScreen(state: UiState, vm: MainViewModel, back: () -> Unit) {
    val caps = capsOf(state)
    var open by rememberSaveable { mutableStateOf<String?>("global") }
    Detail(
        "Identity and spoofing", back,
        info = "Changes how the phone, or one app, identifies itself. The original values are saved the first time you change them and restored when you switch off. " +
            "Whole-device changes write build properties and need root. Netflix and Google Photos are applied per app by the vendor daemon or the framework hook.",
    ) {
        SpoofTargets.forEach { t ->
            val on = state.spoofEnabled[t.id] == true
            val isOpen = open == t.id
            val via = spoofVia(t)
            val shape = RoundedCornerShape(14.dp)
            val p = LocalPal.current
            Column(
                Modifier.fillMaxWidth().clip(shape).background(p.panel)
                    .border(1.dp, if (isOpen) p.acc.copy(alpha = 0.5f) else p.ink.copy(alpha = 0.10f), shape)
            ) {
                Row(Modifier.fillMaxWidth().padding(end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f).tap { open = if (isOpen) null else t.id }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(p.acc.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                            Icon(t.icon, null, tint = p.acc, modifier = Modifier.size(19.dp))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(t.label, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                            Text(t.desc, fontSize = 12.5.sp, color = ink(0.58f))
                            Route(via, caps)
                        }
                        Icon(Icons.Rounded.ExpandMore, null, tint = ink(0.45f), modifier = Modifier.size(20.dp).rotate(if (isOpen) 180f else 0f))
                    }
                    Rocker(on, "${t.label} spoof", busy = "spoof_${t.id}" in state.busy) { vm.setSpoofEnabled(t.id, it) }
                }
                if (isOpen) {
                    Hairline()
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (t.id == "custom") CustomFields(state, vm) else PresetPicker(t, state, vm, on)
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetPicker(t: SpoofTarget, state: UiState, vm: MainViewModel, on: Boolean) {
    val selected = state.spoofDevice[t.id] ?: t.defaultPreset
    Text("Device to present", fontSize = 12.5.sp, color = ink(0.58f))
    DevicePresets.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { d ->
                val sel = d.name == selected
                val p = LocalPal.current
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                        .background(if (sel) p.acc.copy(alpha = 0.12f) else androidx.compose.ui.graphics.Color.Transparent)
                        .border(1.dp, if (sel) p.acc else p.ink.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
                        .tap(role = androidx.compose.ui.semantics.Role.RadioButton) { vm.selectSpoofPreset(t.id, d.name) }.padding(10.dp),
                ) {
                    Text(d.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(d.model, fontSize = 11.sp, color = ink(0.5f), fontFamily = FontFamily.Monospace, maxLines = 1)
                }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    presetByName(selected)?.let { DiffTable(it, on) }
}

/** Nilai asli (dibaca langsung dari sistem) dibandingkan dengan nilai preset. */
@Composable
private fun DiffTable(preset: DevicePreset, on: Boolean) {
    val keys = listOf("ro.product.model" to preset.model, "ro.product.device" to preset.device, "ro.product.manufacturer" to preset.manufacturer)
    val now by produceState<Map<String, String>>(emptyMap(), preset.name, on) {
        value = withContext(Dispatchers.IO) { keys.associate { (k, _) -> k to SystemProps.get(k, "-") } }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        keys.forEach { (k, v) ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(k, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = ink(0.55f))
                Text(if (on) (now[k] ?: "-") else (now[k] ?: "-") + "  >  " + v, fontSize = 11.sp, fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold, color = if (on) LocalPal.current.acc else LocalPal.current.ink)
            }
        }
    }
}

@Composable
private fun CustomFields(state: UiState, vm: MainViewModel) {
    CustomPropKeys.forEach { k ->
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(k, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = ink(0.6f))
            Field(state.customProps[k] ?: "", { vm.setCustomProp(k, it) }, state.spoofOriginals[k]?.ifEmpty { null } ?: k.substringAfterLast('.'), mono = true)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Btn("Apply", Modifier.weight(1f), enabled = "spoof_custom" !in state.busy) { vm.setSpoofEnabled("custom", true) }
        Btn("Restore originals", Modifier.weight(1f), ghost = true, enabled = "spoof_custom" !in state.busy) { vm.setSpoofEnabled("custom", false) }
    }
}
