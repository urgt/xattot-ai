package uz.gapir.app.ui.home

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.StateFlow
import uz.gapir.app.R
import uz.gapir.app.ui.kit.pressable
import uz.gapir.app.ui.theme.Gapir
import uz.gapir.core.Meter

/** The Voice Memos button: a red circle in a ring that turns into a rounded square while recording. */
@Composable
fun RecordButton(recording: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = Gapir.colors
    val spring = spring<androidx.compose.ui.unit.Dp>(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)
    val inner by animateDpAsState(if (recording) 30.dp else 58.dp, spring, label = "inner")
    val corner by animateDpAsState(if (recording) 7.dp else 29.dp, spring, label = "corner")
    val description = stringResource(if (recording) R.string.stop else R.string.record)
    Box(
        modifier
            .size(72.dp)
            .border(4.dp, if (colors.dark) colors.label.copy(alpha = 0.9f) else colors.tertiaryLabel, CircleShape)
            .pressable(enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(inner).clip(RoundedCornerShape(corner)).background(colors.red))
    }
}

private const val BARS = 70

/** Voice Memos waveform: bars run up to a red playhead in the middle. */
@Composable
fun LiveWaveform(meter: StateFlow<Meter>, paused: Boolean, modifier: Modifier = Modifier) {
    val levels = remember { mutableStateListOf<Float>() }
    LaunchedEffect(meter) {
        meter.collect {
            levels.add(it.level)
            if (levels.size > BARS) levels.removeAt(0)
        }
    }
    val colors = Gapir.colors
    val bar = if (paused) colors.tertiaryLabel else colors.label.copy(alpha = 0.75f)
    val dots = colors.tertiaryLabel
    val red = colors.red
    Canvas(modifier.fillMaxWidth()) {
        val center = size.width / 2
        val step = center / BARS
        val width = step * 0.5f
        val mid = size.height / 2
        for (i in 0 until BARS) {
            val level = levels.getOrElse(levels.size - BARS + i) { 0f }
            val x = center - (BARS - i) * step + step / 2
            val half = maxOf(width / 2, level * (size.height * 0.42f))
            drawLine(bar, Offset(x, mid - half), Offset(x, mid + half), width, StrokeCap.Round)
        }
        var x = center + step
        while (x < size.width) {
            drawCircle(dots, width * 0.45f, Offset(x, mid))
            x += step * 2
        }
        val line = 1.5.dp.toPx()
        drawLine(red, Offset(center, 4.dp.toPx()), Offset(center, size.height - 4.dp.toPx()), line)
        drawCircle(red, 3.5.dp.toPx(), Offset(center, 4.dp.toPx()))
        drawCircle(red, 3.5.dp.toPx(), Offset(center, size.height - 4.dp.toPx()))
    }
}
