package com.hsr.isertoolkit.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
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
import com.hsr.isertoolkit.data.DevicePresets
import com.hsr.isertoolkit.data.PerAppOptions

@Composable
fun AppsScreen(state: UiState, vm: MainViewModel, listState: LazyListState) {
    val p = LocalPal.current
    val caps = capsOf(state)
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val q = state.appQuery.trim()
    val apps = if (q.isEmpty()) state.apps else state.apps.filter { it.label.contains(q, true) || it.pkg.contains(q, true) }

    LazyColumn(
        state = listState, modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp, 10.dp, 20.dp, 110.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text("Apps", fontFamily = Condensed, fontSize = 32.sp)
                    Text("Settings and spoof profiles for one app at a time", fontSize = 12.5.sp, color = ink(0.58f))
                }
                Field(state.appQuery, { vm.setAppQuery(it) }, "Search apps or package", leading = Icons.Rounded.Search)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn("Apply saved", Modifier.weight(1f), ghost = true, enabled = "pa_sync" !in state.busy) { vm.syncPerApp() }
                    Btn("Export", Modifier.weight(1f), ghost = true) { vm.exportPerApp() }
                    Btn("Import", Modifier.weight(1f), ghost = true) { vm.importPerApp() }
                }
            }
        }
        if (state.appsLoading) item { Text("Loading apps", fontSize = 13.sp, color = ink(0.55f)) }
        else if (apps.isEmpty()) item { Text("No app matches. Try the package name instead.", fontSize = 13.sp, color = ink(0.55f)) }

        items(apps, key = { it.pkg }) { app ->
            val isOpen = open == app.pkg
            val cfg = state.perApp[app.pkg].orEmpty()
            val custom = cfg.values.any { it }
            val shape = RoundedCornerShape(14.dp)
            Column(
                Modifier.fillMaxWidth().clip(shape).background(p.panel)
                    .border(1.dp, if (isOpen) p.acc.copy(alpha = 0.5f) else p.ink.copy(alpha = 0.10f), shape)
            ) {
                Row(
                    Modifier.fillMaxWidth().tap { open = if (isOpen) null else app.pkg }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AppIcon(app.pkg, 38.dp)
                    Column(Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(app.label, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                            if (custom) Tag("custom", accent = true)
                        }
                        Text(app.pkg, fontSize = 11.sp, color = ink(0.5f), fontFamily = FontFamily.Monospace, maxLines = 1)
                    }
                    Icon(Icons.Rounded.ExpandMore, null, tint = ink(0.45f), modifier = Modifier.size(20.dp).rotate(if (isOpen) 180f else 0f))
                }
                if (isOpen) {
                    Hairline()
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        PerAppOptions.forEach { o ->
                            val via = if (o.key == "perf_mode") "perm" else "daemon"
                            val locked = if (o.key == "perf_mode") !(state.env.gameModeGranted || state.env.root == true) else caps["daemon"] != true
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(o.label, fontSize = 14.sp)
                                    Route(via, caps + (if (o.key == "perf_mode") mapOf("perm" to (state.env.gameModeGranted || state.env.root == true)) else emptyMap()))
                                }
                                Rocker(cfg[o.key] == true, "${o.label} for ${app.label}", locked, "pa_${app.pkg}_${o.key}" in state.busy) { vm.setPerApp(app.pkg, o.key, it) }
                            }
                            if (o.key == "spoof" && cfg["spoof"] == true) {
                                val chosen = state.perAppPresets[app.pkg].orEmpty()
                                Text("Game profile: device to present", fontSize = 12.sp, color = ink(0.58f))
                                Chips(DevicePresets.map { it.name }, chosen.ifEmpty { null }) { vm.setPerAppPreset(app.pkg, it); open = app.pkg }
                            }
                        }
                        if (state.apps.isNotEmpty()) Note("Options are saved on this phone and published for the framework hook. Items marked offline apply once that route is available.")
                    }
                }
            }
        }
    }
}
