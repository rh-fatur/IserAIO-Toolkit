package com.hsr.isertoolkit.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun w(alpha: Float): Color = Color.White.copy(alpha = alpha)

@Composable
fun Modifier.tap(enabled: Boolean = true, onClick: () -> Unit): Modifier =
    this.clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        enabled = enabled,
        onClick = onClick,
    )

/** Kartu dasar: latar tipis + border. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    fill: Color = w(0.03f),
    border: Color = w(0.06f),
    shape: Shape = RoundedCornerShape(14.dp),
    padding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .clip(shape)
            .background(fill, shape)
            .border(1.dp, border, shape)
            .padding(padding),
        content = content,
    )
}

@Composable
fun ScreenTitle(text: String) {
    Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
}

@Composable
fun SectionHeader(title: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(3.dp).height(14.dp).background(color, RoundedCornerShape(99.dp)))
        Spacer(Modifier.width(8.dp))
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
fun Badge(text: String, color: Color) {
    Box(
        Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 6.dp, vertical = 1.dp)
    ) {
        Text(text, fontSize = 9.sp, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun HSwitch(checked: Boolean, color: Color, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val track by animateColorAsState(if (checked) color else w(0.1f), tween(250), label = "track")
    val x by animateDpAsState(
        if (checked) 20.dp else 2.dp,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "thumb",
    )
    Box(
        Modifier
            .width(42.dp)
            .height(24.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(RoundedCornerShape(99.dp))
            .background(track)
            .tap(enabled) { onChange(!checked) }
    ) {
        Box(Modifier.offset(x, 3.dp).size(18.dp).background(Color.White, CircleShape))
    }
}

@Composable
fun ToggleCard(
    label: String,
    sub: String,
    checked: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    needsRestart: Boolean = false,
    devOnly: Boolean = false,
    busy: Boolean = false,
    onChange: (Boolean) -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val bg by animateColorAsState(if (checked) color.copy(alpha = 0.08f) else w(0.03f), tween(250), label = "bg")
    val bd by animateColorAsState(if (checked) color.copy(alpha = 0.35f) else w(0.06f), tween(250), label = "bd")
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, bd, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.8f), modifier = Modifier.weight(1f, fill = false),
                )
                if (needsRestart) { Spacer(Modifier.width(6.dp)); Badge("Restart", Color(0xFFFF8C00)) }
                if (devOnly) { Spacer(Modifier.width(6.dp)); Badge("DEV", Color(0xFFFF4D4D)) }
            }
            Spacer(Modifier.height(2.dp))
            Text(sub, fontSize = 10.sp, color = w(0.3f))
        }
        Spacer(Modifier.width(12.dp))
        HSwitch(checked, color, enabled = !busy, onChange = onChange)
    }
}

@Composable
fun StatBar(value: Float, max: Float, color: Color, modifier: Modifier = Modifier) {
    val target = if (max > 0f) (value / max).coerceIn(0f, 1f) else 0f
    val frac by animateFloatAsState(target, tween(700, easing = CubicBezierEasing(0.215f, 0.61f, 0.355f, 1f)), label = "stat")
    Box(modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(99.dp)).background(w(0.07f))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(frac).background(color, RoundedCornerShape(99.dp)))
    }
}

@Composable
fun StatRow(label: String, value: Float?, max: Float, text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 10.sp, color = w(0.35f), letterSpacing = 1.sp, modifier = Modifier.width(30.dp))
        Box(Modifier.weight(1f)) { StatBar(value ?: 0f, max, color) }
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 10.sp, color = color)
    }
}

/** Tombol bergaya tint (dipakai Apply, Sync, dll). */
@Composable
fun TintButton(text: String, color: Color, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
            .clip(shape)
            .background(color.copy(alpha = 0.15f), shape)
            .border(1.dp, color.copy(alpha = 0.35f), shape)
            .tap(enabled, onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = 12.sp, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun KeyValueSection(title: String, rows: List<Pair<String, String>>) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(w(0.03f))
            .border(1.dp, w(0.06f), RoundedCornerShape(14.dp))
    ) {
        Text(
            title.uppercase(), fontSize = 10.sp, color = w(0.3f), fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
        rows.forEach { (k, v) ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(k, fontSize = 12.sp, color = w(0.4f))
                Spacer(Modifier.width(12.dp))
                Text(
                    v, fontSize = 12.sp, color = Color.White.copy(alpha = 0.75f), fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Default,
                )
            }
        }
    }
}

/** Ikon aplikasi terpasang, dimuat asinkron. */
@Composable
fun AppIcon(pkg: String, size: Dp = 36.dp) {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null, pkg) {
        value = withContext(Dispatchers.IO) {
            try {
                ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap()
            } catch (e: Exception) { null }
        }
    }
    val b = bmp
    if (b != null) {
        Image(b, contentDescription = null, modifier = Modifier.size(size).clip(RoundedCornerShape(8.dp)))
    } else {
        Box(Modifier.size(size).clip(RoundedCornerShape(8.dp)).background(w(0.08f)))
    }
}
