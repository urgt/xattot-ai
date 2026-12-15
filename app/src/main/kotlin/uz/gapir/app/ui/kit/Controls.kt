package uz.gapir.app.ui.kit

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import uz.gapir.app.ui.AppIcons
import uz.gapir.app.ui.theme.Gapir

/** Tap with the iOS feedback: the content dims while pressed, no ripple. */
@Composable
fun Modifier.pressable(enabled: Boolean = true, role: Role = Role.Button, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val alpha by animateFloatAsState(if (pressed) 0.4f else 1f, label = "press")
    return this
        .graphicsLayer { this.alpha = if (enabled) alpha else 0.35f }
        .clickable(source, indication = null, enabled = enabled, role = role, onClick = onClick)
}

/** Tap for list rows: the row turns grey while pressed. */
@Composable
fun Modifier.highlightable(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val fill = Gapir.colors.fill
    return this
        .background(if (pressed) fill else Color.Transparent)
        .clickable(source, indication = null, enabled = enabled, onClick = onClick)
}

@Composable
fun TextAction(text: String, onClick: () -> Unit, bold: Boolean = false, color: Color = Gapir.colors.tint, enabled: Boolean = true) {
    Text(
        text,
        style = Gapir.type.body,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        color = color,
        modifier = Modifier.pressable(enabled, onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp),
    )
}

@Composable
fun IconAction(icon: ImageVector, description: String, onClick: () -> Unit, color: Color = Gapir.colors.tint, size: Dp = 24.dp) {
    Box(Modifier.size(44.dp).pressable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, description, Modifier.size(size), tint = color)
    }
}

/** Filled capsule, the main action of a screen. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Gapir.colors.tint) {
    Box(
        modifier.height(52.dp).clip(CircleShape).background(color).pressable(onClick = onClick).padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = Gapir.type.headline, color = Color.White)
    }
}

/** The App Store "Get" button. */
@Composable
fun PillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.height(30.dp).clip(CircleShape).background(Gapir.colors.fill).pressable(onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = Gapir.type.subheadline, fontWeight = FontWeight.Bold, color = Gapir.colors.tint)
    }
}

/** App Store style download progress: a ring with a stop square; tap cancels. */
@Composable
fun DownloadRing(progress: Float?, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val tint = Gapir.colors.tint
    val track = Gapir.colors.fill
    val shown by animateFloatAsState(progress ?: 0f, label = "download")
    Box(modifier.size(30.dp).pressable(onClick = onCancel), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(28.dp)) {
            val stroke = 2.5.dp.toPx()
            drawCircle(track, radius = size.minDimension / 2 - stroke / 2, style = Stroke(stroke))
            drawArc(tint, -90f, 360f * shown, false, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Box(Modifier.size(9.dp).clip(RoundedCornerShape(2.dp)).background(tint))
    }
}

@Composable
fun IosSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = Gapir.colors
    val track by animateColorAsState(if (checked) colors.green else colors.fill.copy(alpha = 0.16f + colors.fill.alpha), label = "track")
    val knob by animateDpAsState(
        if (checked) 22.dp else 2.dp,
        spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "knob",
    )
    Box(
        Modifier
            .size(51.dp, 31.dp)
            .clip(CircleShape)
            .background(track)
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Switch) { onChange(!checked) },
    ) {
        Box(
            Modifier
                .offset(x = knob, y = 2.dp)
                .size(27.dp)
                .shadow(3.dp, CircleShape)
                .background(Color.White, CircleShape),
        )
    }
}

@Composable
fun SegmentedControl(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = Gapir.colors
    BoxWithConstraints(
        modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(9.dp)).background(colors.fill).padding(2.dp),
    ) {
        val width = maxWidth / options.size
        val x by animateDpAsState(width * selected, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow), label = "segment")
        Box(
            Modifier
                .offset(x = x)
                .width(width)
                .fillMaxHeight()
                .shadow(2.dp, RoundedCornerShape(7.dp))
                .background(if (colors.dark) Color(0xFF636366) else Color.White, RoundedCornerShape(7.dp)),
        )
        Row(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, option ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) { onSelect(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        option,
                        style = Gapir.type.footnote,
                        fontWeight = if (i == selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    val colors = Gapir.colors
    Row(
        modifier.fillMaxWidth().height(38.dp).clip(RoundedCornerShape(11.dp)).background(colors.fill).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(AppIcons.Search, null, Modifier.size(17.dp), tint = colors.secondaryLabel)
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, style = Gapir.type.body, color = colors.secondaryLabel, maxLines = 1)
            BasicTextField(
                value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = Gapir.type.body,
                cursorBrush = SolidColor(colors.tint),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            Box(
                Modifier.size(18.dp).clip(CircleShape).background(colors.secondaryLabel.copy(alpha = 0.45f)).pressable { onChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(AppIcons.Close, null, Modifier.size(11.dp), tint = if (colors.dark) Color.Black else Color.White)
            }
        }
    }
}

/** Settings-style icon: a white glyph on a coloured rounded square. */
@Composable
fun IconBadge(icon: ImageVector, color: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(color), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(19.dp), tint = Color.White)
    }
}

/** A thin progress bar. */
@Composable
fun ProgressLine(progress: Float?, modifier: Modifier = Modifier, color: Color = Gapir.colors.tint) {
    val shown by animateFloatAsState(progress ?: 0f, label = "progress")
    val track = Gapir.colors.fill
    Canvas(modifier.fillMaxWidth().height(4.dp)) {
        val y = size.height / 2
        drawLine(track, Offset(y, y), Offset(size.width - y, y), size.height, StrokeCap.Round)
        if (progress != null) {
            drawLine(color, Offset(y, y), Offset(y + (size.width - 2 * y) * shown, y), size.height, StrokeCap.Round)
        }
    }
}

@Composable
fun Dimmed(dim: Boolean, content: @Composable () -> Unit) {
    Box(Modifier.alpha(if (dim) 0.4f else 1f)) { content() }
}
