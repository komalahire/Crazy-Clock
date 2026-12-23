package com.skdevstudio.crazyclock.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.skdevstudio.crazyclock.ui.theme.Brand
import com.skdevstudio.crazyclock.ui.theme.Space

/**
 * Standard screen layout: a sticky [header], a scrolling middle and a sticky [footer].
 * Content is width-limited so it also looks right on large phones and tablets.
 */
@Composable
fun ScreenScaffold(
    header: (@Composable ColumnScope.() -> Unit)? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    background: Color = Brand.Background,
    /** A plain footer blends into the page (no divider, same background). */
    plainFooter: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val onBrand = background == Brand.Primary || plainFooter
    Box(Modifier.fillMaxSize().background(background), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.fillMaxSize().widthIn(max = 560.dp)) {
            if (header != null) {
                Column(Modifier.fillMaxWidth().statusBarsPadding(), content = header)
            } else {
                Box(Modifier.statusBarsPadding())
            }
            Column(Modifier.weight(1f).fillMaxWidth(), content = content)
            if (footer != null) {
                if (!onBrand) HorizontalDivider(color = Brand.Border)
                Column(
                    Modifier.fillMaxWidth().background(if (onBrand) background else Brand.Surface)
                        .navigationBarsPadding().padding(horizontal = Space.page, vertical = Space.m),
                    content = footer,
                )
            } else {
                Box(Modifier.navigationBarsPadding())
            }
        }
    }
}

/** A simple top bar row: optional leading action, title, optional trailing actions. */
@Composable
fun TopBar(
    title: String,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().height(56.dp).padding(horizontal = if (leading == null) 20.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Text(
            title,
            modifier = Modifier.weight(1f).padding(start = if (leading == null) 0.dp else 4.dp),
            style = MaterialTheme.typography.titleLarge,
            color = Brand.Text,
            maxLines = 1,
        )
        trailing?.invoke(this)
    }
}

@Composable
fun BrandCard(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    shape: Shape = RoundedCornerShape(20.dp),
    contentPadding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.985f else 1f, spring(stiffness = 700f), label = "press")
    val border by animateColorAsState(if (selected) Brand.Primary else Color.Transparent, label = "border")
    Column(
        modifier
            .scale(scale)
            .clip(shape)
            .background(if (selected) Brand.PrimarySoft else Brand.Surface)
            .border(1.5.dp, border, shape)
            .then(if (onClick != null) Modifier.clickable(interaction, indication = null, onClick = onClick) else Modifier)
            .padding(contentPadding),
        content = content,
    )
}

/** Main button: white in dark mode, black in light mode. Set [inverted] on orange screens for a white button with orange text. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    inverted: Boolean = false,
    /** Orange call-to-action, for key moments like onboarding. */
    accent: Boolean = false,
) {
    val bg = when {
        !enabled -> Brand.SurfaceDim
        inverted -> Color.White
        accent -> Brand.Primary
        else -> Brand.Button
    }
    val fg = when {
        !enabled -> Brand.TextMuted
        inverted -> Color(0xFFD4501C) // deep orange on a white button over the orange screen
        accent -> Color.White
        else -> Brand.OnButton
    }
    PillButton(text, onClick, modifier, enabled, icon, bg, fg, border = null)
}

@Composable
private fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    icon: ImageVector?,
    bg: Color,
    fg: Color,
    border: Color?,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, spring(stiffness = 600f), label = "press")
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .fillMaxWidth()
            .height(54.dp)
            .scale(scale)
            .clip(shape)
            .background(bg)
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
            .clickable(interaction, indication = null, enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.padding(end = 8.dp).size(20.dp))
        Text(text, color = fg, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier.padding(start = Space.xs, bottom = Space.m),
        color = Brand.TextMuted,
        style = MaterialTheme.typography.labelMedium,
    )
}

/** Rounded icon tile used in lists. */
@Composable
fun IconTile(icon: ImageVector, modifier: Modifier = Modifier, highlighted: Boolean = false, size: Dp = 44.dp) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size / 3))
            .background(if (highlighted) Brand.Primary else Brand.PrimarySoft),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (highlighted) Brand.OnPrimary else Brand.Primary, modifier = Modifier.size(size / 2))
    }
}

/** A radio dot that fills with orange when selected. */
@Composable
fun SelectDot(selected: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(22.dp)
            .clip(CircleShape)
            .border(2.dp, if (selected) Brand.Primary else Brand.Border, CircleShape)
            .padding(5.dp)
            .clip(CircleShape)
            .background(if (selected) Brand.Primary else Color.Transparent),
    )
}

/** Settings-style row: icon, title, current value and a chevron (like Samsung Clock). */
@Composable
fun SettingRow(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, size = 36.dp)
        Text(title, modifier = Modifier.padding(start = 14.dp), style = MaterialTheme.typography.titleMedium, color = Brand.Text)
        Text(
            value,
            modifier = Modifier.weight(1f).padding(start = 12.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = Brand.PrimaryDeep,
            textAlign = TextAlign.End,
            maxLines = 1,
        )
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Brand.TextMuted)
    }
}

/**
 * The Crazy Clock logo: an alarm clock whose bells wobble when [animated] — the "crazy" in
 * Crazy Clock. [onBrand] draws the white version for orange screens.
 */
@Composable
fun BrandLogo(modifier: Modifier = Modifier, size: Dp = 64.dp, animated: Boolean = true, onBrand: Boolean = false) {
    val wobble by rememberInfiniteTransition(label = "logo").animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(140, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "wobble",
    )
    val tilt = if (animated) wobble * 6f else 0f
    val line = if (onBrand) Color.White else Brand.Primary
    val face = if (onBrand) Brand.Primary else Brand.Surface
    val accent = if (onBrand) Color.White else Brand.Primary
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val c = Offset(w / 2, w * 0.56f)
        val r = w * 0.36f
        val stroke = w * 0.075f
        rotate(tilt, c) {
            // Dome-shaped bells, tilted outwards.
            listOf(-1f, 1f).forEach { side ->
                val bell = Offset(c.x + side * r * 0.72f, c.y - r * 0.9f)
                val br = w * 0.14f
                drawArc(
                    accent,
                    startAngle = if (side < 0) 135f else -135f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(bell.x - br, bell.y - br),
                    size = androidx.compose.ui.geometry.Size(br * 2, br * 2),
                )
            }
            drawLine(line, Offset(c.x - r * 0.6f, c.y + r * 0.8f), Offset(c.x - r * 0.85f, c.y + r * 1.15f), stroke, StrokeCap.Round)
            drawLine(line, Offset(c.x + r * 0.6f, c.y + r * 0.8f), Offset(c.x + r * 0.85f, c.y + r * 1.15f), stroke, StrokeCap.Round)
            drawCircle(face, radius = r, center = c)
            drawCircle(line, radius = r, center = c, style = Stroke(stroke))
            drawLine(accent, c, Offset(c.x - r * 0.42f, c.y - r * 0.3f), stroke * 0.9f, StrokeCap.Round)
            drawLine(accent, c, Offset(c.x + r * 0.5f, c.y - r * 0.42f), stroke * 0.9f, StrokeCap.Round)
            drawCircle(line, radius = stroke * 0.7f, center = c)
        }
    }
}

/** Logo + wordmark, used in headers. */
@Composable
fun BrandMark(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        BrandLogo(size = 30.dp, animated = false)
        Text(
            "Crazy Clock",
            modifier = Modifier.padding(start = 8.dp),
            style = MaterialTheme.typography.titleLarge,
            color = Brand.Text,
        )
    }
}
