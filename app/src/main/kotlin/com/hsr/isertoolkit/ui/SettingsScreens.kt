package com.hsr.isertoolkit.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hsr.isertoolkit.MainViewModel
import com.hsr.isertoolkit.UiState
import com.hsr.isertoolkit.core.RomDetector

@Composable
fun SettingsScreen(state: UiState, vm: MainViewModel, back: () -> Unit) {
    val p = LocalPal.current
    var iconVisible by remember { mutableStateOf(vm.launcherIconVisible()) }
    val env = state.env
    fun yn(v: Boolean?, yes: String, no: String, unknown: String = "Not checked") = when (v) { true -> yes; false -> no; null -> unknown }

    Detail("Settings", back) {
        SectionTitle("Appearance")
        Palettes.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { pal ->
                    val sel = pal.id == state.themeId
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                            .border(if (sel) 2.dp else 1.dp, if (sel) p.acc else p.ink.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                            .tap(role = androidx.compose.ui.semantics.Role.RadioButton) { vm.setTheme(pal.id) }.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(8.dp)).background(pal.bg).padding(7.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(pal.panel, pal.acc, pal.ink).forEach { c -> Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(c)) }
                        }
                        Text(pal.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(if (pal.dark) "Dark" else "Light", fontSize = 11.5.sp, color = ink(0.55f))
                    }
                }
            }
        }

        SectionTitle("General")
        Group {
            item {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Language", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    Seg(listOf("auto" to "Automatic", "en" to "English", "id" to "Indonesia"), state.language) { vm.setLanguage(it) }
                }
            }
            item {
                ItemRow("Safety mode", "Ask before risky changes such as thermal off or a new resolution", trailing = {
                    Rocker(state.safety, "Safety mode") { vm.setSafety(it) }
                })
            }
            item {
                ItemRow("Show launcher icon", "Hide it and open the app from a Quick Settings tile instead", trailing = {
                    Rocker(iconVisible, "Show launcher icon") { iconVisible = it; vm.setLauncherIcon(it) }
                })
            }
            item {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Display name", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    Field(state.displayName, { vm.setDisplayName(it) }, "Your name")
                }
            }
        }

        SectionTitle("This device")
        Group {
            item { ItemRow("init.rc bridge", if (env.initReady) "Active" else "Missing: hsr.rc is not installed") }
            item { ItemRow("Privileged permissions", if (env.secureGranted) "WRITE_SECURE_SETTINGS granted" else "WRITE_SECURE_SETTINGS missing") }
            item { ItemRow("Root", yn(env.root, "Granted", "Not available")) }
            item { ItemRow("Vendor daemon", yn(env.daemon, "Connected", "Offline")) }
            item { ItemRow("Game mode and reboot", (if (env.gameModeGranted) "MANAGE_GAME_MODE ok" else "MANAGE_GAME_MODE missing") + ", " + (if (env.rebootGranted) "REBOOT ok" else "REBOOT missing")) }
        }
        Btn("Check root and daemon", Modifier.fillMaxWidth(), ghost = true, enabled = "env" !in state.busy) { vm.recheckEnvironment() }
        if (!env.secureGranted) {
            Panel {
                Text("Grant once from a computer so settings can change without root:", fontSize = 12.5.sp, color = ink(0.7f))
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(vm.secureGrantCommand, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = p.acc, modifier = Modifier.weight(1f))
                    IconBtn(Icons.Rounded.ContentCopy, "Copy command") { vm.copyToClipboard("adb", vm.secureGrantCommand) }
                }
            }
        }

        SectionTitle("ROM layout", "detected: ${state.rom.label}")
        Seg(RomDetector.OVERRIDES.map { it to it.replaceFirstChar { c -> c.uppercase() } }, state.romOverride) { vm.setRomOverride(it) }
        Btn("Run setup again", Modifier.fillMaxWidth(), ghost = true) { vm.resetSetup() }
    }
}

@Composable
fun AboutScreen(state: UiState, back: () -> Unit) {
    val d = state.device
    val rom = state.rom
    Detail("About", back) {
        Group {
            item { ItemRow("App", "IserToolkit 2.0") }
            item { ItemRow("Author", "haiser") }
        }
        Group {
            item { ItemRow("ROM", rom.label + if (rom.osVersion > 0) " ${rom.osVersion}" else "") }
            item { ItemRow("Android", d?.androidVer ?: "...") }
            item { ItemRow("Device", d?.let { "${it.deviceName} (${it.model})" } ?: "...") }
            item { ItemRow("Chipset", d?.chipset ?: "...") }
            item { ItemRow("Kernel", d?.kernelVer ?: "...") }
            item { ItemRow("Memory", d?.let { "%.1f GB".format(it.ramTotalGb) } ?: "...") }
        }
        Note("Some screen layouts were inspired by Xinya Toolkit, used with the author's permission.")
    }
}
