package com.hsr.isertoolkit.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.hsr.isertoolkit.data.HSRTheme
import com.hsr.isertoolkit.data.PerAppOptions

@Composable
fun PerAppScreen(state: UiState, theme: HSRTheme, vm: MainViewModel, listState: LazyListState) {
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    val q = state.appQuery.trim()
    val apps = if (q.isEmpty()) state.apps
    else state.apps.filter { it.label.contains(q, true) || it.pkg.contains(q, true) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp, 16.dp, 14.dp, 90.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Column {
                ScreenTitle("Per-app Settings")
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = state.appQuery,
                    onValueChange = { vm.setAppQuery(it) },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 13.sp, color = Color.White),
                    placeholder = { Text("Search app or package", fontSize = 13.sp, color = w(0.25f)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = w(0.35f), modifier = Modifier.size(18.dp)) },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = theme.accent, unfocusedBorderColor = w(0.1f),
                        cursorColor = theme.accent,
                        focusedContainerColor = w(0.05f), unfocusedContainerColor = w(0.05f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .background(theme.accent.copy(alpha = 0.12f))
                        .border(1.dp, theme.accentBorder, RoundedCornerShape(10.dp))
                        .tap("pa_sync" !in state.busy) { vm.syncPerApp() }
                        .padding(vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Sync, null, tint = theme.accent, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sync active options", fontSize = 12.sp, color = theme.accent, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (state.appsLoading) {
            item { Text("Loading apps…", fontSize = 12.sp, color = w(0.4f)) }
        } else if (apps.isEmpty()) {
            item { Text("No apps found", fontSize = 12.sp, color = w(0.4f)) }
        }
        items(apps, key = { it.pkg }) { app ->
            val isExpanded = expanded == app.pkg
            val opts = state.perApp[app.pkg].orEmpty()
            val hasCustom = opts.values.any { it }
            val rot by animateFloatAsState(if (isExpanded) 180f else 0f, tween(200), label = "rot")
            val headShape = RoundedCornerShape(14.dp, 14.dp, if (isExpanded) 0.dp else 14.dp, if (isExpanded) 0.dp else 14.dp)
            Column {
                Row(
                    Modifier.fillMaxWidth().clip(headShape).background(w(0.03f))
                        .border(1.dp, w(0.06f), headShape)
                        .tap { expanded = if (isExpanded) null else app.pkg }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(app.pkg, 34.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(app.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = w(0.8f), maxLines = 1)
                        Text(app.pkg, fontSize = 10.sp, color = w(0.25f), fontFamily = FontFamily.Monospace, maxLines = 1)
                    }
                    if (hasCustom) { Badge("CUSTOM", Color(0xFF00C2FF)); Spacer(Modifier.width(8.dp)) }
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
                        PerAppOptions.forEach { opt ->
                            Row(
                                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(opt.label, fontSize = 12.sp, color = w(0.6f))
                                HSwitch(
                                    opts[opt.key] ?: false, opt.color,
                                    enabled = "pa_${app.pkg}_${opt.key}" !in state.busy,
                                ) { vm.setPerApp(app.pkg, opt.key, it) }
                            }
                        }
                    }
                }
            }
        }
    }
}
