package com.hsr.isertoolkit.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hsr.isertoolkit.data.HSRTheme

data class DockTab(val id: String, val icon: ImageVector, val label: String)

@Composable
fun LiquidDock(
    tabs: List<DockTab>,
    active: String,
    theme: HSRTheme,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .shadow(24.dp, CircleShape, ambientColor = theme.accent.copy(alpha = 0.3f), spotColor = Color.Black)
            .clip(CircleShape)
            .background(w(0.07f))
            .border(1.dp, w(0.14f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEach { tab ->
            val isActive = tab.id == active
            val a by animateFloatAsState(if (isActive) 1f else 0f, tween(300), label = "dock")
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(theme.accent.copy(alpha = 0.15f * a))
                    .border(1.dp, theme.accent.copy(alpha = 0.3f * a), CircleShape)
                    .tap { onChange(tab.id) }
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .animateContentSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    tab.icon, contentDescription = tab.label,
                    tint = if (isActive) Color.White else w(0.28f),
                    modifier = Modifier.size(20.dp),
                )
                if (isActive) {
                    Spacer(Modifier.width(7.dp))
                    Text(tab.label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = theme.accent)
                }
            }
        }
    }
}
