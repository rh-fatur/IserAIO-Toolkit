package com.hsr.isertoolkit.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hsr.isertoolkit.MainViewModel
import com.hsr.isertoolkit.UiState
import com.hsr.isertoolkit.core.RomDetector
import com.hsr.isertoolkit.data.AppThemes
import com.hsr.isertoolkit.data.HSRTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(state: UiState, theme: HSRTheme, vm: MainViewModel, versionName: String, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tab by rememberSaveable { mutableStateOf("theme") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = theme.bg,
        contentColor = Color.White,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                ScreenTitle("Settings")
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(w(0.08f)).tap(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Close, null, tint = w(0.5f), modifier = Modifier.size(16.dp)) }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("theme" to "Theme", "system" to "System", "about" to "About").forEach { (id, label) ->
                    val active = tab == id
                    val shape = RoundedCornerShape(10.dp)
                    Box(
                        Modifier.weight(1f).clip(shape)
                            .background(if (active) theme.accent.copy(alpha = 0.15f) else w(0.04f))
                            .border(1.dp, if (active) theme.accent.copy(alpha = 0.35f) else w(0.08f), shape)
                            .tap { tab = id }.padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label, fontSize = 12.sp,
                            color = if (active) theme.accent else w(0.4f),
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
                when (tab) {
                    "theme" -> ThemeTab(state, vm)
                    "system" -> SystemTab(state, theme, vm)
                    else -> AboutTab(state, versionName)
                }
            }
        }
    }
}

@Composable
private fun ThemeTab(state: UiState, vm: MainViewModel) {
    AppThemes.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { th ->
                val selected = state.themeId == th.id
                val shape = RoundedCornerShape(14.dp)
                Column(
                    Modifier.weight(1f).clip(shape)
                        .border(2.dp, if (selected) th.accent else Color.Transparent, shape)
                        .tap { vm.setTheme(th.id) }
                ) {
                    Box(
                        Modifier.fillMaxWidth().height(64.dp)
                            .background(Brush.linearGradient(listOf(th.bannerStart, th.bannerEnd)))
                    ) {
                        if (selected) {
                            Box(
                                Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp).background(th.accent, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Rounded.Check, null, tint = Color.Black, modifier = Modifier.size(12.dp)) }
                        }
                        Text(
                            th.label, fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.align(Alignment.BottomStart).padding(8.dp, 6.dp),
                        )
                    }
                    Row(Modifier.fillMaxWidth().background(th.bg).padding(8.dp, 6.dp)) {
                        listOf(th.accent, th.accentSoft, w(0.2f)).forEach { c ->
                            Box(Modifier.padding(end = 4.dp).size(12.dp).background(c, CircleShape))
                        }
                    }
                }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun SystemTab(state: UiState, theme: HSRTheme, vm: MainViewModel) {
    val env = state.env
    fun st(v: Boolean?, yes: String, no: String, unknown: String = "Not checked") =
        when (v) { true -> yes; false -> no; null -> unknown }

    KeyValueSection(
        "Capabilities",
        listOf(
            "Root (su)" to st(env.root, "Granted", "Not available"),
            "Vendor daemon" to st(env.daemon, "Connected", "Offline"),
            "Init bridge (hsr.rc)" to if (env.initReady) "Active" else "Missing",
            "WRITE_SECURE_SETTINGS" to if (env.secureGranted) "Granted" else "Missing",
            "REBOOT" to if (env.rebootGranted) "Granted" else "Missing",
            "MANAGE_GAME_MODE" to if (env.gameModeGranted) "Granted" else "Missing",
            "POWER_SAVER" to if (env.powerSaverGranted) "Granted" else "Missing",
        ),
    )
    Spacer(Modifier.height(8.dp))
    TintButton("Check root & daemon", theme.accent, enabled = "env" !in state.busy) { vm.recheckEnvironment() }

    if (!env.secureGranted) {
        Spacer(Modifier.height(12.dp))
        Panel(Modifier.fillMaxWidth()) {
            Text(
                "Beri izin sekali lewat PC agar Blur, Ad Block, Rotation & animasi bisa diubah tanpa root:",
                fontSize = 11.sp, color = w(0.5f),
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    vm.secureGrantCommand, fontSize = 10.sp, color = theme.accent,
                    fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f),
                )
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(w(0.08f))
                        .tap { vm.copyToClipboard("adb", vm.secureGrantCommand) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.ContentCopy, null, tint = w(0.6f), modifier = Modifier.size(15.dp)) }
            }
        }
    }

    Spacer(Modifier.height(16.dp))
    Text("Display name", fontSize = 11.sp, color = w(0.4f))
    Spacer(Modifier.height(6.dp))
    OutlinedTextField(
        value = state.displayName,
        onValueChange = { vm.setDisplayName(it) },
        singleLine = true,
        textStyle = TextStyle(fontSize = 13.sp, color = Color.White),
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
            focusedBorderColor = theme.accent, unfocusedBorderColor = w(0.1f), cursorColor = theme.accent,
            focusedContainerColor = w(0.05f), unfocusedContainerColor = w(0.05f),
        ),
        modifier = Modifier.fillMaxWidth(),
    )

    Spacer(Modifier.height(16.dp))
    Text("ROM profile (auto-detected: ${state.rom.label})", fontSize = 11.sp, color = w(0.4f))
    Spacer(Modifier.height(6.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        RomDetector.OVERRIDES.forEach { o ->
            val active = state.romOverride == o
            val shape = RoundedCornerShape(10.dp)
            Box(
                Modifier.weight(1f).clip(shape)
                    .background(if (active) theme.accent.copy(alpha = 0.15f) else w(0.04f))
                    .border(1.dp, if (active) theme.accent.copy(alpha = 0.35f) else w(0.08f), shape)
                    .tap { vm.setRomOverride(o) }.padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    o.replaceFirstChar { it.uppercase() }, fontSize = 10.sp, maxLines = 1,
                    color = if (active) theme.accent else w(0.4f),
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun AboutTab(state: UiState, versionName: String) {
    val d = state.device
    val rom = state.rom
    KeyValueSection("About Toolkit", listOf("Name" to "IserToolkit", "Version" to "V$versionName", "Author" to "haiser"))
    Spacer(Modifier.height(10.dp))
    KeyValueSection(
        "About ROM",
        listOf(
            "ROM Name" to rom.label,
            "Android" to (d?.androidVer ?: "…"),
            "OS Version" to if (rom.osVersion > 0) rom.osVersion.toString() else "-",
        ),
    )
    Spacer(Modifier.height(10.dp))
    KeyValueSection(
        "About Device",
        listOf(
            "Device" to (d?.deviceName ?: "…"),
            "Model" to (d?.model ?: "…"),
            "Chipset" to (d?.chipset ?: "…"),
            "Kernel" to (d?.kernelVer ?: "…"),
            "RAM" to (d?.let { "%.1f GB".format(it.ramTotalGb) } ?: "…"),
        ),
    )
}
