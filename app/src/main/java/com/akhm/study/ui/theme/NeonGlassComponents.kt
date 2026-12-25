package com.akhm.study.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class PillTone {
    NEUTRAL,
    LIVE,
    WARN,
    INFO
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val scale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
        scale == 0f
    }
}

@Composable
fun NeonGlassBackdrop(modifier: Modifier = Modifier) {
    val colors = LocalAkhmColors.current
    val reducedMotion = rememberReducedMotion()

    val drift1: Float
    val drift2: Float
    if (reducedMotion) {
        drift1 = 0f
        drift2 = 0f
    } else {
        val transition = rememberInfiniteTransition(label = "orbDrift")
        val a1 by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 22_000, easing = LinearOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orb1"
        )
        val a2 by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 24_000, easing = LinearOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orb2"
        )
        drift1 = a1
        drift2 = a2
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        val w = size.width
        val h = size.height

        val r1 = maxOf(w * 0.46f, 300.dp.toPx())
        val c1 = Offset(-0.10f * w + drift1 * 0.08f * w, -0.08f * h + drift1 * 0.06f * h)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors.orbCyan.copy(alpha = 0.34f), Color.Transparent),
                center = c1,
                radius = r1
            ),
            radius = r1,
            center = c1
        )

        val r2 = maxOf(w * 0.50f, 320.dp.toPx())
        val c2 = Offset(1.08f * w - drift2 * 0.08f * w, 1.06f * h - drift2 * 0.06f * h)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors.orbViolet.copy(alpha = 0.32f), Color.Transparent),
                center = c2,
                radius = r2
            ),
            radius = r2,
            center = c2
        )

        val step = 38.dp.toPx()
        val stroke = 1.dp.toPx()
        var x = 0f
        while (x <= w) {
            drawLine(colors.matrixLine, Offset(x, 0f), Offset(x, h * 0.90f), strokeWidth = stroke)
            x += step
        }
        var y = 0f
        while (y <= h * 0.90f) {
            val fade = (1f - (y / (h * 0.90f))).coerceIn(0f, 1f)
            drawLine(
                colors.matrixLine.copy(alpha = colors.matrixLine.alpha * fade),
                Offset(0f, y),
                Offset(w, y),
                strokeWidth = stroke
            )
            y += step
        }
    }
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    elevated: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalAkhmColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val highlightBrush = remember(colors.line2, colors.violet) {
        Brush.horizontalGradient(
            listOf(Color.Transparent, colors.line2, colors.violet.copy(alpha = 0.32f), Color.Transparent)
        )
    }

    Surface(
        modifier = modifier
            .clip(shape)
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = highlightBrush,
                    topLeft = Offset.Zero,
                    size = Size(size.width, 1.dp.toPx())
                )
            },
        shape = shape,
        color = if (elevated) colors.glass2 else colors.glass,
        border = BorderStroke(1.dp, colors.line),
        shadowElevation = if (colors.isDark) 0.dp else 6.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun NeonPill(
    text: String,
    modifier: Modifier = Modifier,
    tone: PillTone = PillTone.NEUTRAL,
    showPulseDot: Boolean = false
) {
    val colors = LocalAkhmColors.current
    val bg: Color
    val border: Color
    val ink: Color
    val dotColor: Color
    when (tone) {
        PillTone.LIVE -> {
            bg = colors.mint.copy(alpha = 0.08f)
            border = colors.mint.copy(alpha = 0.34f)
            ink = colors.mint
            dotColor = colors.mint
        }
        PillTone.WARN -> {
            bg = colors.amber.copy(alpha = 0.08f)
            border = colors.amber.copy(alpha = 0.32f)
            ink = colors.amber
            dotColor = colors.amber
        }
        PillTone.INFO -> {
            bg = colors.cyan.copy(alpha = 0.09f)
            border = colors.line2
            ink = colors.cyan
            dotColor = colors.cyan
        }
        PillTone.NEUTRAL -> {
            bg = colors.ink.copy(alpha = 0.04f)
            border = colors.line
            ink = colors.muted
            dotColor = colors.mint
        }
    }

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showPulseDot) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(7.dp))
        }
        Text(
            text = text,
            color = ink,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PrimaryGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(14.dp)
    val gradient = remember {
        Brush.horizontalGradient(
            listOf(Color(0xFF147D9E), Color(0xFF475FBD), Color(0xFF8652B7))
        )
    }
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 140.dp, minHeight = 48.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(gradient)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SoftActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = LocalAkhmColors.current
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 120.dp, minHeight = 48.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(colors.cyan.copy(alpha = 0.08f))
            .border(1.dp, colors.cyan.copy(alpha = 0.26f), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = colors.cyan,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun GhostActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = LocalAkhmColors.current
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 120.dp, minHeight = 48.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(colors.ink.copy(alpha = 0.04f))
            .border(1.dp, colors.line, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = colors.ink,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun DangerActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = LocalAkhmColors.current
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 120.dp, minHeight = 48.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(colors.red.copy(alpha = 0.10f))
            .border(1.dp, colors.red.copy(alpha = 0.30f), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = colors.red,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun IconGlassButton(
    symbol: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAkhmColors.current
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(shape)
            .background(colors.ink.copy(alpha = 0.04f))
            .border(1.dp, colors.line, shape)
            .clickable(role = Role.Button, onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            color = colors.ink,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun MetricGlassCard(
    label: String,
    value: String,
    description: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalAkhmColors.current
    GlassPanel(
        modifier = modifier.defaultMinSize(minHeight = 114.dp),
        contentPadding = PaddingValues(18.dp)
    ) {
        Text(
            text = label,
            color = colors.muted,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            letterSpacing = 1.4.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            color = colors.cyan,
            style = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp,
                fontFeatureSettings = "tnum"
            ),
            modifier = Modifier.padding(top = 10.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = description,
            color = colors.muted,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    maxLength: Int = 80
) {
    val colors = LocalAkhmColors.current
    Column(modifier = modifier) {
        Text(
            text = label,
            color = colors.muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        OutlinedTextField(
            value = value,
            onValueChange = { onValueChange(it.take(maxLength)) },
            placeholder = { Text(placeholder, color = colors.muted.copy(alpha = 0.7f)) },
            singleLine = true,
            shape = RoundedCornerShape(13.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.inputBg,
                unfocusedContainerColor = colors.inputBg,
                focusedBorderColor = colors.line2,
                unfocusedBorderColor = colors.line,
                focusedTextColor = colors.ink,
                unfocusedTextColor = colors.ink,
                cursorColor = colors.cyan
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun KeyValueRow(
    keyText: String,
    valueText: String,
    showDivider: Boolean
) {
    val colors = LocalAkhmColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = keyText,
                color = colors.muted,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f).padding(end = 12.dp)
            )
            Text(
                text = valueText,
                color = colors.ink,
                style = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum"
                )
            )
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.line)
                    .size(height = 1.dp, width = Dp.Unspecified)
            )
        }
    }
}
