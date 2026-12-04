package com.hsr.isertoolkit.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hsr.isertoolkit.MainViewModel
import com.hsr.isertoolkit.UiState
import com.hsr.isertoolkit.data.CustomPropKeys
import com.hsr.isertoolkit.data.DevicePresets
import com.hsr.isertoolkit.data.HSRTheme
import com.hsr.isertoolkit.data.SpoofTarget
import com.hsr.isertoolkit.data.SpoofTargets

@Composable
fun SpoofScreen(state: UiState, theme: HSRTheme, vm: MainViewModel, scroll: ScrollState) {
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(14.dp, 16.dp, 14.dp, 90.dp)) {
        ScreenTitle("Spoofing")
        Spacer(Modifier.height(16.dp))
        SpoofTargets.forEach { t ->
            val isExpanded = expanded == t.id
            val enabled = state.spoofEnabled[t.id] ?: false
            val busy = "spoof_${t.id}" in state.busy
            val bg by animateColorAsState(if (enabled) t.color.copy(alpha = 0.08f) else w(0.03f), tween(250), label = "sbg")
            val bd by animateColorAsState(if (enabled) t.color.copy(alpha = 0.35f) else w(0.06f), tween(250), label = "sbd")
            val rot by animateFloatAsState(if (isExpanded) 180f else 0f, tween(200), label = "rot")
            val headShape = RoundedCornerShape(14.dp, 14.dp, if (isExpanded) 0.dp else 14.dp, if (isExpanded) 0.dp else 14.dp)

            Column(Modifier.padding(bottom = 8.dp)) {
                Row(
                    Modifier.fillMaxWidth().clip(headShape).background(bg).border(1.dp, bd, headShape)
                        .tap { expanded = if (isExpanded) null else t.id }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(t.icon, null, tint = t.color, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = w(0.8f))
                        Text(t.desc, fontSize = 10.sp, color = w(0.3f))
                    }
                    HSwitch(enabled, t.color, enabled = !busy) { vm.setSpoofEnabled(t.id, it) }
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        Icons.Rounded.KeyboardArrowDown, null, tint = w(0.3f),
                        modifier = Modifier.size(18.dp).rotate(rot),
                    )
                }
                AnimatedVisibility(isExpanded) {
                    val bodyShape = RoundedCornerShape(0.dp, 0.dp, 14.dp, 14.dp)
                    Column(
                        Modifier.fillMaxWidth().clip(bodyShape).background(w(0.02f))
                            .border(1.dp, w(0.06f), bodyShape).padding(14.dp)
                    ) {
                        if (t.id == "custom") CustomProps(state, t, vm) else PresetList(state, t, vm)
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Global & Custom mengubah build props (butuh root/izin sistem; nilai asli disimpan dan dipulihkan saat dimatikan). " +
                "Netflix/Google Photos dikirim ke daemon vendor per aplikasi.",
            fontSize = 10.sp, color = w(0.3f),
        )
    }
}

@Composable
private fun PresetList(state: UiState, t: SpoofTarget, vm: MainViewModel) {
    val selected = state.spoofDevice[t.id] ?: t.defaultPreset
    Text("Select device preset:", fontSize = 11.sp, color = w(0.3f))
    Spacer(Modifier.height(8.dp))
    DevicePresets.forEach { d ->
        val sel = d.name == selected
        val shape = RoundedCornerShape(10.dp)
        Column(
            Modifier.fillMaxWidth().padding(bottom = 5.dp).clip(shape)
                .background(if (sel) t.color.copy(alpha = 0.15f) else w(0.03f))
                .border(1.dp, if (sel) t.color.copy(alpha = 0.4f) else w(0.06f), shape)
                .tap { vm.selectSpoofPreset(t.id, d.name) }
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                d.name, fontSize = 12.sp,
                color = if (sel) t.color else w(0.55f),
                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
            )
            Text("${d.manufacturer} · ${d.model} · ${d.device}", fontSize = 9.sp, color = w(0.25f))
        }
    }
}

@Composable
private fun CustomProps(state: UiState, t: SpoofTarget, vm: MainViewModel) {
    CustomPropKeys.forEach { key ->
        Column(Modifier.padding(bottom = 10.dp)) {
            Text(key, fontSize = 10.sp, color = Color(0xFFA78BFA), fontFamily = FontFamily.Monospace)
            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                value = state.customProps[key] ?: "",
                onValueChange = { vm.setCustomProp(key, it) },
                singleLine = true,
                textStyle = TextStyle(fontSize = 12.sp, color = Color.White),
                placeholder = {
                    Text(
                        state.spoofOriginals[key]?.ifEmpty { null } ?: key.substringAfterLast('.'),
                        fontSize = 12.sp, color = w(0.2f),
                    )
                },
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    focusedBorderColor = t.color, unfocusedBorderColor = w(0.1f),
                    cursorColor = t.color,
                    focusedContainerColor = w(0.05f), unfocusedContainerColor = w(0.05f),
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    TintButton("Apply Custom Props", t.color, enabled = "spoof_custom" !in state.busy) {
        vm.setSpoofEnabled("custom", true)
    }
    Spacer(Modifier.height(8.dp))
    TintButton("Restore Original Values", w(0.6f), enabled = "spoof_custom" !in state.busy) {
        vm.setSpoofEnabled("custom", false)
    }
}
