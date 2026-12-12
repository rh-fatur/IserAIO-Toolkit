package com.hsr.isertoolkit.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Teks dengan terjemahan otomatis (Tr) dan warna default = tinta tema. */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    val c = if (color == Color.Unspecified) LocalPal.current.ink else color
    androidx.compose.material3.Text(
        text = Tr.t(text), modifier = modifier, color = c, fontSize = fontSize, fontWeight = fontWeight,
        fontFamily = fontFamily, letterSpacing = letterSpacing, textAlign = textAlign,
        lineHeight = lineHeight, maxLines = maxLines, overflow = overflow,
    )
}

@Composable
fun ink(alpha: Float): Color = LocalPal.current.ink.copy(alpha = alpha)

@Composable
fun Modifier.tap(enabled: Boolean = true, role: Role? = null, onClick: () -> Unit): Modifier =
    this.clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null, enabled = enabled, role = role, onClick = onClick,
    )

fun profileIcon(name: String): ImageVector = when (name) {
    "bolt" -> Icons.Rounded.Bolt
    "flame" -> Icons.Rounded.LocalFireDepartment
    "scale" -> Icons.Rounded.Balance
    "sun" -> Icons.Rounded.WbSunny
    "battery" -> Icons.Rounded.BatteryStd
    else -> Icons.Rounded.AcUnit
}

// ------------------------------------------------------------------ struktur

@Composable
fun Panel(modifier: Modifier = Modifier, padding: Dp = 14.dp, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPal.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier.fillMaxWidth().clip(shape).background(p.panel).border(1.dp, p.ink.copy(alpha = 0.10f), shape).padding(padding),
        content = content,
    )
}

@Composable
fun Hairline() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(ink(0.10f)))
}

class GroupScope {
    val items = mutableListOf<@Composable () -> Unit>()
    fun item(c: @Composable () -> Unit) { items += c }
}

/** Daftar baris dalam satu panel dengan garis pemisah. */
@Composable
fun Group(modifier: Modifier = Modifier, build: GroupScope.() -> Unit) {
    val p = LocalPal.current
    val shape = RoundedCornerShape(14.dp)
    val s = GroupScope().apply(build)
    Column(modifier.fillMaxWidth().clip(shape).background(p.panel).border(1.dp, p.ink.copy(alpha = 0.10f), shape)) {
        s.items.forEachIndexed { i, c -> if (i > 0) Hairline(); c() }
    }
}

@Composable
fun SectionTitle(text: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        Text(text, fontFamily = Condensed, fontSize = 20.sp)
        if (trailing != null) Text(trailing, fontSize = 12.5.sp, color = ink(0.58f))
    }
}

@Composable
fun Note(text: String, warn: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(if (warn) Icons.Rounded.WarningAmber else Icons.Rounded.Info, null,
            tint = if (warn) Warn else ink(0.55f), modifier = Modifier.size(16.dp).padding(top = 1.dp))
        Text(text, fontSize = 12.5.sp, lineHeight = 17.sp, color = ink(0.7f))
    }
}

@Composable
fun Tag(text: String, warn: Boolean = false, accent: Boolean = false) {
    val p = LocalPal.current
    val fg = if (warn) Warn else if (accent) p.acc else p.ink.copy(alpha = 0.7f)
    Box(Modifier.clip(RoundedCornerShape(5.dp)).background(fg.copy(alpha = 0.13f)).padding(horizontal = 7.dp, vertical = 1.dp)) {
        Text(text, fontSize = 10.5.sp, color = fg, fontWeight = FontWeight.SemiBold)
    }
}

// ------------------------------------------------------------------ baris

@Composable
fun ItemRow(
    title: String,
    sub: String? = null,
    icon: ImageVector? = null,
    tags: List<Pair<String, Boolean>> = emptyList(),
    locked: Boolean = false,
    onClick: (() -> Unit)? = null,
    below: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val p = LocalPal.current
    Row(
        Modifier.fillMaxWidth().let { if (onClick != null) it.tap(onClick = onClick) else it }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(p.acc.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = p.acc, modifier = Modifier.size(19.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(title, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold,
                    color = if (locked) ink(0.6f) else p.ink, modifier = Modifier.weight(1f, fill = false))
                tags.forEach { (t, w) -> Tag(t, warn = w) }
            }
            if (sub != null) Text(sub, fontSize = 12.5.sp, lineHeight = 16.sp, color = ink(0.58f))
            below?.invoke()
        }
        trailing?.invoke()
    }
}

@Composable
fun Chevron() = Icon(Icons.Rounded.ChevronRight, null, tint = ink(0.4f), modifier = Modifier.size(20.dp))

// ------------------------------------------------------------------ kontrol

@Composable
fun Rocker(on: Boolean, label: String, locked: Boolean = false, busy: Boolean = false, onChange: (Boolean) -> Unit) {
    val p = LocalPal.current
    val track by animateColorAsState(if (on) p.acc else p.ink.copy(alpha = 0.14f), tween(200), label = "track")
    val x by animateDpAsState(if (on) 20.dp else 2.dp, spring(dampingRatio = 0.6f), label = "knob")
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.size(46.dp, 28.dp).alpha(if (locked || busy) 0.55f else 1f).clip(shape).background(track)
            .border(1.dp, if (on) p.acc else p.ink.copy(alpha = 0.22f), shape)
            .semantics { contentDescription = label }
            .tap(!busy, Role.Switch) { onChange(!on) }
    ) {
        Box(
            Modifier.offset(x, 2.dp).size(22.dp).clip(RoundedCornerShape(6.dp)).background(if (on) p.accInk else p.panel),
            contentAlignment = Alignment.Center,
        ) {
            if (locked) Icon(Icons.Rounded.Lock, null, tint = ink(0.6f), modifier = Modifier.size(12.dp))
            else if (on) Icon(Icons.Rounded.Check, null, tint = p.acc, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
fun Seg(options: List<Pair<String, String>>, selected: String, modifier: Modifier = Modifier, onSelect: (String) -> Unit) {
    val p = LocalPal.current
    val shape = RoundedCornerShape(9.dp)
    Row(modifier.clip(shape).border(1.dp, p.ink.copy(alpha = 0.24f), shape)) {
        options.forEachIndexed { i, (id, label) ->
            val on = id == selected
            Box(
                Modifier.weight(1f).background(if (on) p.acc else Color.Transparent).tap(role = Role.RadioButton) { onSelect(id) }
                    .padding(vertical = 9.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) { Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = if (on) p.accInk else p.ink, maxLines = 1) }
            if (i < options.lastIndex) Box(Modifier.width(1.dp).height(36.dp).background(p.ink.copy(alpha = 0.24f)))
        }
    }
}

@Composable
fun Chips(options: List<String>, selected: String?, onSelect: (String) -> Unit) {
    val p = LocalPal.current
    // Susunan pembungkus sederhana: baris demi baris, 3 per baris.
    options.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            row.forEach { o ->
                val on = o == selected
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(9.dp))
                        .background(if (on) p.acc.copy(alpha = 0.15f) else Color.Transparent)
                        .border(1.dp, if (on) p.acc else p.ink.copy(alpha = 0.22f), RoundedCornerShape(9.dp))
                        .tap(role = Role.RadioButton) { onSelect(o) }.padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(o, fontSize = 12.5.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, color = if (on) p.acc else p.ink, maxLines = 1) }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
fun Btn(text: String, modifier: Modifier = Modifier, ghost: Boolean = false, danger: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val p = LocalPal.current
    val shape = RoundedCornerShape(10.dp)
    val bg = when { ghost -> Color.Transparent; danger -> Warn; else -> p.ink }
    val fg = when { ghost -> p.ink; danger -> Color.White; else -> p.bg }
    Box(
        modifier.alpha(if (enabled) 1f else 0.5f).clip(shape).background(bg)
            .let { if (ghost) it.border(1.dp, p.ink.copy(alpha = 0.3f), shape) else it }
            .tap(enabled, Role.Button, onClick).padding(horizontal = 16.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1) }
}

@Composable
fun IconBtn(icon: ImageVector, desc: String, onClick: () -> Unit) {
    val p = LocalPal.current
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(p.panel)
            .border(1.dp, p.ink.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
            .semantics { contentDescription = desc }.tap(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = p.ink, modifier = Modifier.size(20.dp)) }
}

/** Slider dengan nilai lokal; onDone dipanggil saat jari dilepas. */
@Composable
fun SliderRow(
    label: String, valueText: (Float) -> String, value: Float, range: ClosedFloatingPointRange<Float>,
    steps: Int = 0, enabled: Boolean = true, onChange: (Float) -> Unit = {}, onDone: (Float) -> Unit,
) {
    val p = LocalPal.current
    var local by remember(value) { mutableFloatStateOf(value) }
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            Text(valueText(local), fontSize = 13.5.sp, color = p.acc, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = local, onValueChange = { local = it; onChange(it) }, onValueChangeFinished = { onDone(local) },
            valueRange = range, steps = steps, enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = p.acc, activeTrackColor = p.acc, inactiveTrackColor = p.ink.copy(alpha = 0.14f),
                activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent,
            ),
        )
    }
}

/** Pilihan bertingkat 1..max (tombol bernomor). */
@Composable
fun Detent(value: Int, max: Int, label: String, onChange: (Int) -> Unit) {
    val p = LocalPal.current
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.semantics { contentDescription = label }) {
        for (n in 1..max) {
            val on = n == value
            Box(
                Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(if (on) p.acc else Color.Transparent)
                    .border(1.dp, if (on) p.acc else p.ink.copy(alpha = 0.26f), RoundedCornerShape(8.dp))
                    .tap(role = Role.RadioButton) { onChange(n) },
                contentAlignment = Alignment.Center,
            ) { Text("$n", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = if (on) p.accInk else p.ink) }
        }
    }
}

// ------------------------------------------------------------------ rute eksekusi

val ViaOrder = listOf("init", "perm", "root", "daemon")
val ViaLong = mapOf("init" to "init.rc", "perm" to "privileged permission", "root" to "root", "daemon" to "vendor daemon")
val ViaShort = mapOf("init" to "init", "perm" to "permission", "root" to "root", "daemon" to "daemon")

/** Glyph empat simpul: simpul terisi = jalur yang dipakai; merah = jalur itu offline. */
@Composable
fun Route(via: String, caps: Map<String, Boolean>) {
    val p = LocalPal.current
    val online = caps[via] == true
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.size(46.dp, 12.dp)) {
            val k = size.width / 46f
            drawLine(p.ink.copy(alpha = 0.28f), Offset(4f * k, 6f * k), Offset(42f * k, 6f * k), 1f * k)
            ViaOrder.forEachIndexed { i, v ->
                val cx = (4f + i * 12.67f) * k
                val used = v == via
                val s = (if (used) 7f else 6f) * k
                val tl = Offset(cx - s / 2, 6f * k - s / 2)
                if (used) drawRoundRect(if (online) p.acc else Warn, tl, androidx.compose.ui.geometry.Size(s, s), androidx.compose.ui.geometry.CornerRadius(1.5f * k))
                else {
                    drawRoundRect(p.ink.copy(alpha = 0.4f), tl, androidx.compose.ui.geometry.Size(s, s), androidx.compose.ui.geometry.CornerRadius(1.5f * k), style = Stroke(1f * k))
                    if (caps[v] != true) drawLine(p.ink.copy(alpha = 0.5f), Offset(cx - 2.5f * k, 9.5f * k), Offset(cx + 2.5f * k, 2.5f * k), 1f * k)
                }
            }
        }
        Text(ViaShort[via] ?: via, fontSize = 11.5.sp, color = ink(0.6f))
    }
}

// ------------------------------------------------------------------ dialog

@Composable
fun InfoDialog(title: String, text: String, onClose: () -> Unit) {
    val p = LocalPal.current
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.clip(RoundedCornerShape(20.dp)).background(p.bg).border(1.dp, p.ink.copy(alpha = 0.14f), RoundedCornerShape(20.dp)).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, fontFamily = Condensed, fontSize = 22.sp)
            Text(text, fontSize = 14.sp, lineHeight = 20.sp, color = ink(0.8f))
            Btn("OK", Modifier.fillMaxWidth(), onClick = onClose)
        }
    }
}

@Composable
fun ConfirmDialog(c: com.hsr.isertoolkit.core.Confirm, onDismiss: () -> Unit) {
    val p = LocalPal.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.clip(RoundedCornerShape(20.dp)).background(p.bg).border(1.dp, p.ink.copy(alpha = 0.14f), RoundedCornerShape(20.dp)).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.WarningAmber, null, tint = if (c.danger) Warn else p.acc, modifier = Modifier.size(28.dp))
            Text(c.title, fontFamily = Condensed, fontSize = 22.sp)
            Text(c.message, fontSize = 14.sp, lineHeight = 20.sp, color = ink(0.8f))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                Btn("Cancel", Modifier.weight(1f), ghost = true, onClick = onDismiss)
                Btn(c.okLabel, Modifier.weight(1f), danger = c.danger, onClick = { onDismiss(); c.onOk() })
            }
        }
    }
}

// ------------------------------------------------------------------ scaffold layar detail

@Composable
fun Detail(title: String, onBack: () -> Unit, info: String? = null, content: @Composable ColumnScope.() -> Unit) {
    var showInfo by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 6.dp, 16.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(Icons.Rounded.ArrowBack, "Back", onBack)
            Text(title, fontFamily = Condensed, fontSize = 26.sp, modifier = Modifier.weight(1f).padding(horizontal = 12.dp), maxLines = 1)
            if (info != null) IconBtn(Icons.Rounded.Info, "About this screen") { showInfo = true }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp, 10.dp, 20.dp, 36.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp), content = content,
        )
    }
    if (showInfo && info != null) InfoDialog(title, info) { showInfo = false }
}

@Composable
fun AppIcon(pkg: String, size: Dp = 36.dp) {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null, pkg) {
        value = withContext(Dispatchers.IO) {
            try { ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() } catch (e: Exception) { null }
        }
    }
    val b = bmp
    if (b != null) Image(b, null, Modifier.size(size).clip(RoundedCornerShape(10.dp)))
    else Box(Modifier.size(size).clip(RoundedCornerShape(10.dp)).background(ink(0.1f)))
}

fun fmtMhz(khz: Int): String = if (khz >= 1_000_000) "%.2f GHz".format(khz / 1_000_000f) else "${(khz / 1000f).roundToInt()} MHz"

@Composable
fun Field(
    value: String, onChange: (String) -> Unit, placeholder: String,
    modifier: Modifier = Modifier, mono: Boolean = false, leading: ImageVector? = null,
) {
    val p = LocalPal.current
    OutlinedTextField(
        value = value, onValueChange = onChange, singleLine = true,
        textStyle = TextStyle(fontSize = 14.sp, color = p.ink, fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default),
        placeholder = { Text(placeholder, fontSize = 14.sp, color = ink(0.35f)) },
        leadingIcon = if (leading != null) {
            { Icon(leading, null, tint = ink(0.5f), modifier = Modifier.size(18.dp)) }
        } else null,
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = p.ink, unfocusedTextColor = p.ink,
            focusedBorderColor = p.acc, unfocusedBorderColor = p.ink.copy(alpha = 0.24f), cursorColor = p.acc,
            focusedContainerColor = p.bg, unfocusedContainerColor = p.bg,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}
