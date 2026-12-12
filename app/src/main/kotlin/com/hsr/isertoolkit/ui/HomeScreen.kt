package com.hsr.isertoolkit.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hsr.isertoolkit.MainViewModel
import com.hsr.isertoolkit.UiState
import com.hsr.isertoolkit.data.Profiles
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun HomeScreen(state: UiState, vm: MainViewModel, scroll: ScrollState) {
    val p = LocalPal.current
    val s = state.stats
    val caps = capsOf(state)
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greet = when { hour < 11 -> "Good morning"; hour < 15 -> "Good afternoon"; hour < 19 -> "Good evening"; else -> "Good night" }
    val dev = state.device
    val rail = Profiles.reversed()
    val profile = rail.firstOrNull { it.id == state.activeProfile } ?: rail[3]
    val idx = rail.indexOf(profile)

    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(20.dp, 10.dp, 20.dp, 110.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text("$greet, ${state.displayName}", fontFamily = Condensed, fontSize = 30.sp, lineHeight = 32.sp)
                Spacer(Modifier.height(3.dp))
                Text(
                    if (dev == null) "Reading device" else "${dev.deviceName} on ${state.rom.label}, Android ${dev.androidVer}",
                    fontSize = 12.5.sp, color = ink(0.58f),
                )
            }
            IconBtn(Icons.Rounded.Settings, "Open settings") { vm.push("settings") }
        }

        Panel(padding = 12.dp) {
            Dial(s?.cpuPercent, s?.gpuPercent)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(36.dp, Alignment.CenterHorizontally)) {
                Readout("CPU", s?.cpuPercent, p.ink, hot = (s?.cpuPercent ?: 0f) > 80f)
                Readout("GPU", s?.gpuPercent, p.acc)
            }
        }

        Row(Modifier.fillMaxWidth().drawBehind {
            drawLine(p.ink.copy(alpha = 0.16f), Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
            drawLine(p.ink.copy(alpha = 0.16f), Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        }) {
            Stat("Memory", s?.let { "%.1f".format(it.ramUsedGb) } ?: "--", s?.let { " of %.0f GB".format(it.ramTotalGb) } ?: "", Modifier.weight(1f))
            Stat("Battery", s?.batteryPercent?.toString() ?: "--", if (s?.charging == true) "% charging" else "%", Modifier.weight(1f))
            Stat("Temperature", s?.cpuTemp?.roundToInt()?.toString() ?: s?.batteryTemp?.roundToInt()?.toString() ?: "--", " °C", Modifier.weight(1f))
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Performance profile", profile.label)
            Box(
                Modifier.fillMaxWidth().drawBehind {
                    val l = size.width / 12f
                    val y = 19.dp.toPx()
                    drawLine(p.ink.copy(alpha = 0.16f), Offset(l, y), Offset(size.width - l, y), 3.dp.toPx(), StrokeCap.Round)
                    drawLine(p.acc, Offset(l, y), Offset(l + (size.width - 2 * l) * idx / 5f, y), 3.dp.toPx(), StrokeCap.Round)
                }
            ) {
                Row(Modifier.fillMaxWidth()) {
                    rail.forEachIndexed { i, pr ->
                        val on = i == idx
                        val dot by animateColorAsState(if (on) p.acc else p.bg, tween(220), label = "dot")
                        val scale by animateFloatAsState(if (on) 1.14f else 1f, spring(dampingRatio = 0.55f), label = "sc")
                        Column(
                            Modifier.weight(1f).semantics { contentDescription = pr.label }.tap(role = Role.RadioButton) { vm.setProfile(pr.id) },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                Modifier.size(38.dp).graphicsScale(scale).clip(CircleShape).background(dot)
                                    .border(1.5.dp, if (i <= idx) p.acc else p.ink.copy(alpha = 0.3f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { Icon(profileIcon(pr.icon), null, tint = if (on) p.accInk else if (i < idx) p.acc else p.ink, modifier = Modifier.size(18.dp)) }
                            Text(pr.label, fontSize = 10.5.sp, lineHeight = 12.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                                color = if (on) p.ink else ink(0.62f), maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                }
            }
            Panel {
                Text(profileText(profile.id), fontSize = 14.sp, lineHeight = 19.sp)
                val remain = state.cooldownRemaining
                if (profile.id == "cooldown" && remain != null) {
                    Spacer(Modifier.height(10.dp))
                    Text("Returns to Balanced in %d:%02d".format(remain / 60, remain % 60), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(ink(0.14f))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(remain / 120f).background(p.acc))
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Quick actions")
            Group {
                item {
                    ItemRow("Flashlight", if (state.flashMode.isEmpty()) "Off" else if (state.flashMode == "front") "Front flash on" else "Front and back on",
                        icon = Icons.Rounded.FlashlightOn,
                        below = state.flashNote?.let { n -> { Text(n, fontSize = 11.5.sp, color = ink(0.5f)) } },
                        trailing = {
                            Seg(listOf("front" to "Front", "both" to "Both"), state.flashMode, Modifier.width(132.dp)) { vm.toggleFlash(it) }
                        })
                }
                item {
                    ItemRow("Blur effects", icon = Icons.Rounded.WaterDrop, below = { Route(tweakVia("blur"), caps) }, trailing = {
                        Rocker(state.toggles["blur"] ?: true, "Blur effects", routeLocked("blur", caps), "tw_blur" in state.busy) { vm.setToggle("blur", it) }
                    })
                }
                item {
                    ItemRow("Ad block", icon = Icons.Rounded.Shield, below = { Route(tweakVia("adblock"), caps) }, trailing = {
                        Rocker(state.toggles["adblock"] ?: false, "Ad block", routeLocked("adblock", caps), "tw_adblock" in state.busy) { vm.setToggle("adblock", it) }
                    })
                }
                item {
                    ItemRow("Clear background apps", "Frees memory held by idle apps", icon = Icons.Rounded.CleaningServices, trailing = {
                        Btn(if ("clean" in state.busy) "Clearing" else "Clear now", enabled = "clean" !in state.busy) { vm.cleanRam() }
                    })
                }
            }
        }
    }
}

private fun Modifier.graphicsScale(s: Float): Modifier = this.then(Modifier.graphicsLayer(scaleX = s, scaleY = s))

private fun profileText(id: String): String = when (id) {
    "cooldown" -> "Drops to power saving for two minutes, then returns to Balanced."
    "battery" -> "Lowest clocks and system blur off. Best for long idle hours."
    "daily" -> "Normal clocks with deep sleep and Google services dozing."
    "balanced" -> "The kernel default. A good place to return to."
    "performance" -> "High clocks held steady. Thermal throttling is switched off."
    else -> "Maximum clocks, throttling off, and background apps cleared first."
}

@Composable
private fun Readout(label: String, value: Float?, swatch: Color, hot: Boolean = false) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.padding(bottom = 12.dp).size(10.dp).clip(RoundedCornerShape(3.dp)).background(swatch))
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ink(0.65f), modifier = Modifier.padding(bottom = 6.dp))
        Text(value?.roundToInt()?.toString() ?: "--", fontFamily = Condensed, fontSize = 42.sp, color = if (hot) Warn else LocalPal.current.ink)
        Text("%", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
    }
}

@Composable
private fun Stat(label: String, value: String, unit: String, modifier: Modifier) {
    Column(modifier.padding(horizontal = 4.dp, vertical = 12.dp)) {
        Text(label, fontSize = 12.sp, color = ink(0.58f))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, fontFamily = Condensed, fontSize = 27.sp)
            Text(unit, fontSize = 11.sp, color = ink(0.58f), modifier = Modifier.padding(bottom = 4.dp, start = 1.dp), maxLines = 1)
        }
    }
}

/** Gauge dua jarum: jarum tebal = CPU, jarum tipis beraksen = GPU. Zona merah 80-100. */
@Composable
fun Dial(cpu: Float?, gpu: Float?) {
    val p = LocalPal.current
    var live by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(120); live = true }
    val spec = spring<Float>(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow)
    val cpuA by animateFloatAsState(if (live) (cpu ?: 0f).coerceIn(0f, 100f) else 0f, spec, label = "cpu")
    val gpuA by animateFloatAsState(if (live) (gpu ?: 0f).coerceIn(0f, 100f) else 0f, spec, label = "gpu")
    val desc = "CPU ${cpu?.roundToInt() ?: "unknown"} percent, GPU ${gpu?.roundToInt() ?: "unknown"} percent"

    Canvas(Modifier.fillMaxWidth().aspectRatio(320f / 214f).semantics { contentDescription = desc }) {
        val k = size.width / 320f
        val cx = 160f * k; val cy = 150f * k; val r = 122f * k
        fun ang(v: Float) = -120f + v * 2.4f
        fun pt(rad: Float, a: Float): Offset {
            val t = a * PI.toFloat() / 180f
            return Offset(cx + rad * sin(t), cy - rad * cos(t))
        }
        // zona merah
        drawArc(Warn, ang(80f) - 90f, 48f, false, Offset(cx - (r + 6 * k), cy - (r + 6 * k)), Size((r + 6 * k) * 2, (r + 6 * k) * 2), style = Stroke(4 * k))
        // tik
        for (i in 0..50) {
            val a = -120f + i * 4.8f
            val major = i % 5 == 0
            drawLine(p.ink.copy(alpha = if (major) 0.85f else 0.35f), pt(r - (if (major) 14 else 8) * k, a), pt(r, a), (if (major) 1.8f else 1f) * k)
        }
        // angka
        val paint = android.graphics.Paint().apply {
            isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER; textSize = 12f * k
            typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
            color = p.ink.copy(alpha = 0.7f).toArgb()
        }
        drawIntoCanvas { c -> for (i in listOf(0, 10, 20, 30, 40, 50)) { val o = pt(r - 28 * k, -120f + i * 4.8f); c.nativeCanvas.drawText("${i * 2}", o.x, o.y + 4 * k, paint) } }
        // jarum GPU
        rotate(ang(gpuA), Offset(cx, cy)) {
            val path = Path().apply { moveTo(cx - 1.8f * k, cy); lineTo(cx, cy - 72 * k); lineTo(cx + 1.8f * k, cy); close() }
            drawPath(path, p.acc)
        }
        // jarum CPU
        rotate(ang(cpuA), Offset(cx, cy)) {
            val path = Path().apply {
                moveTo(cx, cy + 16 * k); lineTo(cx - 4 * k, cy); lineTo(cx - 2 * k, cy - 96 * k); lineTo(cx, cy - 104 * k)
                lineTo(cx + 2 * k, cy - 96 * k); lineTo(cx + 4 * k, cy); close()
            }
            drawPath(path, p.ink)
        }
        drawCircle(p.panel, 9 * k, Offset(cx, cy)); drawCircle(p.ink, 9 * k, Offset(cx, cy), style = Stroke(2.5f * k))
        drawCircle(p.acc, 3 * k, Offset(cx, cy))
    }
}
