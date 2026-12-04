package com.hsr.isertoolkit.ui

import android.app.Activity
import android.content.pm.PackageManager
import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Masks
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hsr.isertoolkit.MainViewModel
import com.hsr.isertoolkit.data.themeById

private val Tabs = listOf(
    DockTab("home", Icons.Rounded.Home, "Home"),
    DockTab("tweaks", Icons.Rounded.Tune, "Tweaks"),
    DockTab("spoof", Icons.Rounded.Masks, "Spoof"),
    DockTab("perapp", Icons.Rounded.Apps, "Per-app"),
)

@Composable
fun IserApp(vm: MainViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val theme = themeById(state.themeId)
    val ctx = LocalContext.current
    val versionName = remember {
        try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?" }
        catch (e: PackageManager.NameNotFoundException) { "?" }
    }

    val bg by animateColorAsState(theme.bg, tween(400), label = "bg")
    var showSettings by remember { mutableStateOf(false) }

    val homeScroll = rememberScrollState()
    val tweaksScroll = rememberScrollState()
    val spoofScroll = rememberScrollState()
    val perAppList = rememberLazyListState()

    // Mode "layar sebagai lampu": kecerahan maksimum selama aktif.
    DisposableEffect(state.screenLight) {
        val window = (ctx as? Activity)?.window
        if (state.screenLight && window != null) {
            val lp = window.attributes
            lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
            window.attributes = lp
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (window != null) {
                val lp = window.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = lp
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = theme.accent)) {
        Box(Modifier.fillMaxSize().background(bg)) {
            Box(Modifier.fillMaxSize().systemBarsPadding()) {
                when (state.activeTab) {
                    "home" -> HomeScreen(state, theme, vm, homeScroll)
                    "tweaks" -> TweaksScreen(state, theme, vm, tweaksScroll)
                    "spoof" -> SpoofScreen(state, theme, vm, spoofScroll)
                    else -> PerAppScreen(state, theme, vm, perAppList)
                }

                Box(
                    Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 16.dp).size(28.dp)
                        .clip(CircleShape).background(w(0.07f))
                        .border(1.dp, theme.accentBorder, CircleShape)
                        .tap { showSettings = true },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Settings, "Settings", tint = theme.accent, modifier = Modifier.size(14.dp)) }

                LiquidDock(
                    Tabs, state.activeTab, theme, vm::selectTab,
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp),
                )

                state.toast?.let { msg ->
                    Box(
                        Modifier.align(Alignment.BottomCenter).padding(bottom = 90.dp, start = 24.dp, end = 24.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF141420).copy(alpha = 0.95f))
                            .border(1.dp, w(0.12f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 18.dp, vertical = 9.dp)
                    ) { Text(msg, fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f)) }
                }
            }

            if (showSettings) {
                SettingsSheet(state, theme, vm, versionName) { showSettings = false }
            }

            state.restartPrompt?.let { feature ->
                RestartDialog(feature, onLater = vm::dismissRestart, onNow = vm::confirmRestart)
            }

            if (state.screenLight) {
                Box(
                    Modifier.fillMaxSize().zIndex(10f).background(Color.White).tap { vm.stopFlash() },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Text("Tap to turn off", fontSize = 12.sp, color = Color.Black.copy(alpha = 0.35f), modifier = Modifier.padding(bottom = 48.dp))
                }
            }
        }
    }
}

@Composable
private fun RestartDialog(feature: String, onLater: () -> Unit, onNow: () -> Unit) {
    Dialog(onDismissRequest = onLater) {
        val shape = RoundedCornerShape(24.dp)
        Column(
            Modifier.clip(shape).background(Color(0xFF1A1A26)).border(1.dp, w(0.1f), shape).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Restart Required", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(Modifier.size(6.dp))
            Text("$feature needs a reboot to apply.", fontSize = 12.sp, color = w(0.4f))
            Spacer(Modifier.size(24.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(w(0.06f))
                        .border(1.dp, w(0.1f), RoundedCornerShape(14.dp)).tap(onClick = onLater).padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Later", fontSize = 13.sp, color = w(0.55f), fontWeight = FontWeight.SemiBold) }
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFF00C2FF), Color(0xFF0077BB))))
                        .tap(onClick = onNow).padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Restart Now", fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.Bold) }
            }
        }
    }
}
