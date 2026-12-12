package com.hsr.isertoolkit.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hsr.isertoolkit.MainViewModel
import com.hsr.isertoolkit.UiState

/** Wizard awal: sambutan, cara kerja rute, status perangkat, preferensi. */
@Composable
fun SetupWizard(state: UiState, vm: MainViewModel) {
    val p = LocalPal.current
    var page by remember { mutableIntStateOf(0) }
    var hideIcon by remember { mutableStateOf(false) }
    val last = 3
    val caps = capsOf(state)

    Column(Modifier.fillMaxSize().padding(24.dp, 20.dp, 24.dp, 20.dp)) {
        Box(Modifier.weight(1f)) {
            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    if (targetState > initialState) (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut())
                    else (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { it / 3 } + fadeOut())
                },
                label = "wizard",
            ) { pg ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    when (pg) {
                        0 -> {
                            Spacer(Modifier.height(24.dp))
                            Dial(38f, 16f)
                            Text("Welcome to IserToolkit", fontFamily = Condensed, fontSize = 36.sp, lineHeight = 38.sp)
                            Text("Tune performance, display and battery, and see exactly how each change is applied. This takes a minute.", fontSize = 15.sp, lineHeight = 21.sp, color = ink(0.75f))
                        }
                        1 -> {
                            Text("How changes are applied", fontFamily = Condensed, fontSize = 32.sp)
                            Text("Android only lets an app change some things. IserToolkit uses four routes and always shows which one a setting needs.", fontSize = 14.sp, lineHeight = 20.sp, color = ink(0.75f))
                            Group {
                                listOf(
                                    "init" to "A boot script run by Android itself. No root, but the ROM must include it.",
                                    "perm" to "A privileged permission granted by the ROM or with one adb command.",
                                    "root" to "Magisk or KernelSU. Works anywhere, asks for permission.",
                                    "daemon" to "A vendor service the ROM can ship for per-app features.",
                                ).forEach { (v, text) -> item { ItemRow(ViaLong.getValue(v), text, below = { Route(v, mapOf(v to true)) }) } }
                            }
                        }
                        2 -> {
                            Text("What this phone can do", fontFamily = Condensed, fontSize = 32.sp)
                            Group {
                                item { ItemRow("init.rc bridge", if (state.env.initReady) "Active" else "Not installed", below = { Route("init", caps) }) }
                                item { ItemRow("Privileged permissions", if (state.env.secureGranted) "Granted" else "Missing", below = { Route("perm", caps) }) }
                                item { ItemRow("Root", when (state.env.root) { true -> "Granted"; false -> "Not available"; null -> "Not checked" }, below = { Route("root", caps) }) }
                                item { ItemRow("Vendor daemon", if (state.env.daemon == true) "Connected" else "Offline", below = { Route("daemon", caps) }) }
                            }
                            Btn("Check root and daemon", Modifier.fillMaxWidth(), ghost = true, enabled = "env" !in state.busy) { vm.recheckEnvironment() }
                            if (!state.env.secureGranted) {
                                Text("Without a custom ROM, grant the permission once from a computer:", fontSize = 12.5.sp, color = ink(0.7f))
                                Text(vm.secureGrantCommand, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = p.acc)
                            }
                        }
                        else -> {
                            Text("Your preferences", fontFamily = Condensed, fontSize = 32.sp)
                            Group {
                                item {
                                    ItemRow("Safety mode", "Ask before risky changes. Recommended.", trailing = {
                                        Rocker(state.safety, "Safety mode") { vm.setSafety(it) }
                                    })
                                }
                                item {
                                    ItemRow("Hide launcher icon", "Open the app from a Quick Settings tile instead", trailing = {
                                        Rocker(hideIcon, "Hide launcher icon") { hideIcon = it }
                                    })
                                }
                                item {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Language", fontSize = 14.5.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                                        Seg(listOf("auto" to "Automatic", "en" to "English", "id" to "Indonesia"), state.language) { vm.setLanguage(it) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            repeat(last + 1) { i ->
                Box(Modifier.padding(horizontal = 4.dp).size(if (i == page) 22.dp else 7.dp, 7.dp).clip(CircleShape).background(if (i == page) p.acc else ink(0.2f)))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (page > 0) Btn("Back", Modifier.weight(1f), ghost = true) { page-- }
            Btn(if (page == last) "Finish" else "Next", Modifier.weight(1f)) {
                if (page == last) {
                    vm.setLauncherIcon(!hideIcon)
                    vm.finishSetup()
                } else page++
            }
        }
    }
}
