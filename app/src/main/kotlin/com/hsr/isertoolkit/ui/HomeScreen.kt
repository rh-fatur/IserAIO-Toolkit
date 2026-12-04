package com.hsr.isertoolkit.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hsr.isertoolkit.MainViewModel
import com.hsr.isertoolkit.UiState
import com.hsr.isertoolkit.data.HSRTheme
import com.hsr.isertoolkit.data.Profiles
import java.util.Calendar
import kotlin.math.roundToInt

private val Gold = Color(0xFFFFD700)

private fun pctText(percent: Float?, temp: Float?, extra: String = ""): String =
    if (percent == null) "--" else "${percent.roundToInt()}%$extra" + (temp?.let { " · ${it.roundToInt()}C" } ?: "")

@Composable
fun HomeScreen(state: UiState, theme: HSRTheme, vm: MainViewModel, scroll: ScrollState) {
    val s = state.stats
    val dev = state.device
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greet = when {
        hour < 11 -> "Good morning"
        hour < 15 -> "Good afternoon"
        hour < 19 -> "Good evening"
        else -> "Good night"
    }
    val emoji = if (hour in 5..18) "👋" else "🌙"

    Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
        BannerCard(
            theme = theme,
            title = "$emoji $greet, ${state.displayName}!",
            subtitle = if (dev == null) "Reading device…" else "${dev.deviceName} · ${dev.chipset}",
            chips = listOf(
                state.rom.label to theme.accent,
                ("Android " + (dev?.androidVer ?: "…")) to w(0.6f),
                (dev?.kernelVer ?: "…") to w(0.4f),
            ),
        )
        Column(Modifier.padding(14.dp)) {
            Panel(Modifier.fillMaxWidth(), border = theme.accentBorder, shape = RoundedCornerShape(16.dp)) {
                StatRow(
                    "CPU", s?.cpuPercent, 100f,
                    pctText(s?.cpuPercent, s?.cpuTemp),
                    Color(0xFFFF8C00),
                )
                Spacer(Modifier.height(10.dp))
                StatRow(
                    "GPU", s?.gpuPercent, 100f,
                    pctText(s?.gpuPercent, s?.gpuTemp),
                    theme.accent,
                )
                Spacer(Modifier.height(10.dp))
                StatRow(
                    "RAM", s?.ramUsedGb, s?.ramTotalGb ?: (dev?.ramTotalGb ?: 1f),
                    if (s == null) "--" else "%.1f/%.1fGB".format(s.ramUsedGb, s.ramTotalGb),
                    Color(0xFFA78BFA),
                )
                Spacer(Modifier.height(10.dp))
                StatRow(
                    "BAT", s?.batteryPercent?.toFloat(), 100f,
                    pctText(s?.batteryPercent?.toFloat(), s?.batteryTemp, if (s?.charging == true) "⚡" else ""),
                    Color(0xFF00E5A0),
                )
            }
            Spacer(Modifier.height(14.dp))
            ProfileSelector(state, vm)
            Spacer(Modifier.height(14.dp))
            Text("Quick Toggles", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = w(0.5f))
            Spacer(Modifier.height(8.dp))
            FlashCard(state, vm)
            Spacer(Modifier.height(8.dp))
            ToggleCard(
                "Blur Effects", "System-wide blur toggle",
                state.toggles["blur"] ?: true, theme.accent,
                busy = "tw_blur" in state.busy,
            ) { vm.setToggle("blur", it) }
            Spacer(Modifier.height(8.dp))
            ToggleCard(
                "Ad Block", "DNS-based ad blocking",
                state.toggles["adblock"] ?: false, Color(0xFF00E5A0),
                busy = "tw_adblock" in state.busy,
            ) { vm.setToggle("adblock", it) }
            Spacer(Modifier.height(8.dp))
            CleanRamCard(busy = "clean" in state.busy) { vm.cleanRam() }
            Spacer(Modifier.height(90.dp))
        }
    }
}

@Composable
private fun BannerCard(theme: HSRTheme, title: String, subtitle: String, chips: List<Pair<String, Color>>) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(190.dp)
            .clipToBounds()
            .background(Brush.linearGradient(listOf(theme.bannerStart, theme.bannerEnd)))
    ) {
        Box(
            Modifier.align(Alignment.BottomStart).offset((-30).dp, 30.dp).size(180.dp)
                .background(Brush.radialGradient(listOf(theme.accent.copy(alpha = 0.25f), Color.Transparent)), CircleShape)
        )
        Box(
            Modifier.align(Alignment.TopEnd).offset(20.dp, (-20).dp).size(140.dp)
                .background(Brush.radialGradient(listOf(theme.accent.copy(alpha = 0.15f), Color.Transparent)), CircleShape)
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0.4f to Color.Transparent, 1f to theme.bg)
            )
        )
        Column(
            Modifier.fillMaxSize().padding(18.dp, 18.dp, 18.dp, 16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text(title, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Spacer(Modifier.height(5.dp))
                    Text(subtitle, fontSize = 12.sp, color = w(0.55f))
                }
                Box(
                    Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.25f))
                        .border(1.dp, w(0.1f), CircleShape).padding(horizontal = 8.dp, vertical = 3.dp)
                ) { Text("V2.0", fontSize = 10.sp, color = Color.White.copy(alpha = 0.38f), fontWeight = FontWeight.SemiBold) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                chips.forEach { (label, color) ->
                    Box(
                        Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.25f))
                            .border(1.dp, color.copy(alpha = 0.4f), CircleShape).padding(horizontal = 10.dp, vertical = 3.dp)
                    ) { Text(label, fontSize = 10.sp, color = color, fontWeight = FontWeight.SemiBold, maxLines = 1) }
                }
            }
        }
    }
}

@Composable
private fun ProfileSelector(state: UiState, vm: MainViewModel) {
    val current = Profiles.firstOrNull { it.id == state.activeProfile } ?: Profiles[2]
    val busy = "profile" in state.busy
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Performance Mode", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = w(0.5f))
            Text("${current.icon} ${current.label}", fontSize = 11.sp, color = current.color, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Profiles.forEach { p ->
                val active = p.id == current.id
                val bg by animateColorAsState(if (active) p.color.copy(alpha = 0.18f) else w(0.03f), tween(200), label = "pbg")
                val bd by animateColorAsState(if (active) p.color.copy(alpha = 0.7f) else w(0.06f), tween(200), label = "pbd")
                Column(
                    Modifier.weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .border(1.5.dp, bd, RoundedCornerShape(12.dp))
                        .tap(!busy) { vm.setProfile(p.id) }
                        .padding(vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(p.icon, fontSize = 15.sp)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        p.label, fontSize = 8.sp, maxLines = 1,
                        color = if (active) p.color else w(0.3f),
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        val shape = RoundedCornerShape(10.dp)
        Row(
            Modifier.fillMaxWidth().clip(shape).background(current.color.copy(alpha = 0.1f))
                .border(1.dp, current.color.copy(alpha = 0.28f), shape).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(5.dp).background(current.color, CircleShape))
            Spacer(Modifier.width(8.dp))
            val remain = state.cooldownRemaining
            val desc = if (current.id == "cooldown" && remain != null) {
                "Powersave → Balanced in %d:%02d".format(remain / 60, remain % 60)
            } else current.desc
            Text(desc, fontSize = 10.sp, color = w(0.4f), modifier = Modifier.weight(1f))
            Badge(if (busy) "APPLYING…" else "ACTIVE", current.color)
        }
    }
}

@Composable
private fun FlashCard(state: UiState, vm: MainViewModel) {
    val on = state.flashMode.isNotEmpty()
    val shape = RoundedCornerShape(14.dp)
    val bg by animateColorAsState(if (on) Gold.copy(alpha = 0.08f) else w(0.03f), tween(250), label = "fbg")
    val bd by animateColorAsState(if (on) Gold.copy(alpha = 0.35f) else w(0.06f), tween(250), label = "fbd")
    Column(
        Modifier.fillMaxWidth().clip(shape).background(bg).border(1.dp, bd, shape).padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.FlashOn, null, tint = Gold, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Flashlight", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = w(0.8f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FlashButton("Front Only", state.flashMode == "front", Modifier.weight(1f)) { vm.toggleFlash("front") }
            FlashButton("Front + Back", state.flashMode == "both", Modifier.weight(1f)) { vm.toggleFlash("both") }
        }
        state.flashNote?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, fontSize = 10.sp, color = Gold.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun FlashButton(label: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    val bg by animateColorAsState(if (active) Gold.copy(alpha = 0.18f) else w(0.04f), tween(200), label = "fb")
    val bd by animateColorAsState(if (active) Gold.copy(alpha = 0.45f) else w(0.08f), tween(200), label = "fd")
    Box(
        modifier.clip(shape).background(bg).border(1.dp, bd, shape).tap(onClick = onClick).padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, fontSize = 11.sp,
            color = if (active) Gold else w(0.4f),
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
private fun CleanRamCard(busy: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(w(0.03f)).border(1.dp, w(0.06f), shape)
            .tap(!busy, onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.CleaningServices, null, tint = Color(0xFFA78BFA), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Clean RAM", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = w(0.8f))
            Text("Kill background processes of installed apps", fontSize = 10.sp, color = w(0.3f))
        }
        Text(if (busy) "…" else "RUN", fontSize = 11.sp, color = Color(0xFFA78BFA), fontWeight = FontWeight.Bold)
    }
}
