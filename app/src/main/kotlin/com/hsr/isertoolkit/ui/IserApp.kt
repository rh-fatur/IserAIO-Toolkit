package com.hsr.isertoolkit.ui

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hsr.isertoolkit.MainViewModel
import com.hsr.isertoolkit.UiState
import com.hsr.isertoolkit.core.UiBus
import java.util.Locale

fun capsOf(s: UiState): Map<String, Boolean> = mapOf(
    "init" to s.env.initReady, "perm" to s.env.secureGranted,
    "root" to (s.env.root == true), "daemon" to (s.env.daemon == true),
)

/** Jalur eksekusi tiap tweak (untuk glyph rute). */
fun tweakVia(id: String): String = when (id) {
    "blur", "rotation_btn", "adblock" -> "perm"
    "selinux" -> "root"
    else -> "init"
}

fun routeLocked(id: String, caps: Map<String, Boolean>): Boolean =
    caps[tweakVia(id)] != true && caps["root"] != true

private data class TabDef(val id: String, val label: String, val icon: ImageVector)

private val TABS = listOf(
    TabDef("home", "Home", Icons.Rounded.Home),
    TabDef("perf", "Performance", Icons.Rounded.Speed),
    TabDef("system", "System", Icons.Rounded.Tune),
    TabDef("apps", "Apps", Icons.Rounded.Apps),
)

@Composable
fun IserApp(vm: MainViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val toast by UiBus.toast.collectAsStateWithLifecycle()
    val confirm by UiBus.confirm.collectAsStateWithLifecycle()
    val pal = palById(state.themeId)
    val ctx = LocalContext.current

    // Ikon status bar/navigasi mengikuti palet: gelap di tema terang, terang di tema gelap.
    val view = LocalView.current
    SideEffect {
        val w = (ctx as? Activity)?.window
        if (w != null) {
            val c = WindowCompat.getInsetsController(w, view)
            c.isAppearanceLightStatusBars = !pal.dark
            c.isAppearanceLightNavigationBars = !pal.dark
        }
    }

    LaunchedEffect(state.language) { Tr.lang = Tr.resolve(state.language, Locale.getDefault().language) }

    val homeScroll = rememberScrollState()
    val perfScroll = rememberScrollState()
    val sysScroll = rememberScrollState()
    val appsList = rememberLazyListState()

    // Lampu layar: kecerahan maksimum selama mode "layar sebagai senter" aktif.
    DisposableEffect(state.screenLight) {
        val window = (ctx as? Activity)?.window
        if (state.screenLight && window != null) {
            window.attributes = window.attributes.also { it.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL }
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (window != null) {
                window.attributes = window.attributes.also { it.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE }
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    BackHandler(enabled = state.stack.isNotEmpty()) { vm.pop() }

    CompositionLocalProvider(LocalPal provides pal) {
        Box(Modifier.fillMaxSize().background(pal.bg)) {
            Box(Modifier.fillMaxSize().systemBarsPadding()) {
                if (state.showSetup) {
                    SetupWizard(state, vm)
                } else {
                    AnimatedContent(
                        targetState = state.stack,
                        transitionSpec = {
                            if (targetState.size > initialState.size)
                                (slideInHorizontally { it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 6 } + fadeOut())
                            else
                                (slideInHorizontally { -it / 6 } + fadeIn()) togetherWith (slideOutHorizontally { it / 4 } + fadeOut())
                        },
                        label = "nav",
                    ) { stack ->
                        if (stack.isEmpty()) {
                            when (state.activeTab) {
                                "home" -> HomeScreen(state, vm, homeScroll)
                                "perf" -> PerformanceHub(state, vm, perfScroll)
                                "system" -> SystemHub(state, vm, sysScroll)
                                else -> AppsScreen(state, vm, appsList)
                            }
                        } else RouteScreen(stack.last(), state, vm)
                    }
                    if (state.stack.isEmpty()) {
                        Dock(state.activeTab, vm::selectTab, Modifier.align(Alignment.BottomCenter))
                    }
                }

                toast?.let { msg ->
                    Box(
                        Modifier.align(Alignment.BottomCenter).padding(bottom = if (state.stack.isEmpty() && !state.showSetup) 86.dp else 24.dp, start = 24.dp, end = 24.dp)
                            .clip(RoundedCornerShape(10.dp)).background(pal.ink).padding(horizontal = 16.dp, vertical = 10.dp).zIndex(5f)
                    ) { Text(msg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = pal.bg) }
                }
            }

            confirm?.let { ConfirmDialog(it) { UiBus.dismissConfirm() } }
            state.restartPrompt?.let { feature -> RestartDialog(feature, vm::dismissRestart, vm::confirmRestart) }

            if (state.screenLight) {
                Box(
                    Modifier.fillMaxSize().zIndex(10f).background(Color.White).tap { vm.stopFlash() },
                    contentAlignment = Alignment.BottomCenter,
                ) { Text("Tap to turn off", fontSize = 12.sp, color = Color.Black.copy(alpha = 0.4f), modifier = Modifier.padding(bottom = 56.dp)) }
            }
        }
    }
}

@Composable
private fun RouteScreen(route: String, state: UiState, vm: MainViewModel) {
    val back = { vm.pop(); Unit }
    when (route) {
        "cpu" -> CpuScreen(back)
        "thermal" -> ThermalScreen(back)
        "io" -> IoScreen(back)
        "display" -> DisplayScreen(back)
        "eyecare" -> EyeCareScreen(back)
        "color" -> ColorScreen(back)
        "battery" -> BatteryScreen(back)
        "tweaks" -> TweaksScreen(state, vm, back)
        "spoof" -> SpoofScreen(state, vm, back)
        "settings" -> SettingsScreen(state, vm, back)
        "about" -> AboutScreen(state, back)
        else -> Detail("Not found", back) { Text("Unknown screen: $route") }
    }
}

@Composable
private fun Dock(active: String, onSelect: (String) -> Unit, modifier: Modifier) {
    val p = LocalPal.current
    BoxWithConstraints(modifier.fillMaxWidth().height(68.dp).background(p.panel)) {
        val tabW = maxWidth / TABS.size
        val x by animateDpAsState(tabW * TABS.indexOfFirst { it.id == active }.coerceAtLeast(0), spring(dampingRatio = 0.7f), label = "ind")
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.ink.copy(alpha = 0.14f)))
        Box(Modifier.offset(x, 0.dp).width(tabW).height(3.dp).background(p.acc))
        Row(Modifier.fillMaxSize()) {
            TABS.forEach { t ->
                val on = t.id == active
                Column(
                    Modifier.weight(1f).fillMaxHeight().tap(role = androidx.compose.ui.semantics.Role.Tab) { onSelect(t.id) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Icon(t.icon, null, tint = if (on) p.acc else p.ink.copy(alpha = 0.55f), modifier = Modifier.size(22.dp))
                    Spacer(Modifier.height(3.dp))
                    Text(t.label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = if (on) p.acc else p.ink.copy(alpha = 0.55f), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun RestartDialog(feature: String, onLater: () -> Unit, onNow: () -> Unit) {
    val p = LocalPal.current
    Dialog(onDismissRequest = onLater) {
        Column(
            Modifier.clip(RoundedCornerShape(20.dp)).background(p.bg).border(1.dp, p.ink.copy(alpha = 0.14f), RoundedCornerShape(20.dp)).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Restart to finish", fontFamily = Condensed, fontSize = 24.sp)
            Text("$feature takes effect after the phone restarts.", fontSize = 14.sp, color = ink(0.75f))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
                Btn("Later", Modifier.weight(1f), ghost = true, onClick = onLater)
                Btn("Restart now", Modifier.weight(1f), onClick = onNow)
            }
        }
    }
}
