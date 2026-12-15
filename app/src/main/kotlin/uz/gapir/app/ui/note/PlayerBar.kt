package uz.gapir.app.ui.note

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.gapir.app.R
import uz.gapir.app.ui.AppIcons
import uz.gapir.app.ui.common.duration
import uz.gapir.app.ui.kit.IconAction
import uz.gapir.app.ui.kit.pressable
import uz.gapir.app.ui.theme.Gapir

@Composable
fun PlayerBar(player: NotePlayer, onCopy: () -> Unit, modifier: Modifier = Modifier) {
    val colors = Gapir.colors
    val separator = colors.separator
    Column(
        modifier
            .fillMaxWidth()
            .background(colors.bar)
            .drawBehind { drawLine(separator, Offset(0f, 0f), Offset(size.width, 0f), 0.5.dp.toPx()) }
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 10.dp),
    ) {
        Scrubber(player.position, player.duration) { player.seek(it) }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            val time = Gapir.type.caption.copy(fontFeatureSettings = "tnum")
            Text(duration(player.position.toLong()), style = time, color = colors.secondaryLabel, modifier = Modifier.weight(1f))
            Text("−" + duration((player.duration - player.position).toLong()), style = time, color = colors.secondaryLabel)
        }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                val speed = if (player.speed % 1f == 0f) player.speed.toInt().toString() else player.speed.toString()
                Box(
                    Modifier.clip(CircleShape).background(colors.fill).pressable(onClick = player::nextSpeed).padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text("$speed×", style = Gapir.type.subheadline, fontWeight = FontWeight.SemiBold)
                }
            }
            Skip(AppIcons.Back) { player.seek((player.position - 15_000).coerceAtLeast(0)) }
            Box(Modifier.padding(horizontal = 18.dp).size(56.dp).pressable(onClick = player::toggle), contentAlignment = Alignment.Center) {
                Icon(
                    if (player.playing) AppIcons.Pause else AppIcons.Play,
                    stringResource(if (player.playing) R.string.pause else R.string.play),
                    Modifier.size(38.dp),
                    tint = colors.label,
                )
            }
            Skip(AppIcons.Forward) { player.seek((player.position + 15_000).coerceAtMost(player.duration)) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                IconAction(AppIcons.Copy, stringResource(R.string.copy), onCopy, color = colors.label)
            }
        }
    }
}

@Composable
private fun Skip(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).pressable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(34.dp), tint = Gapir.colors.label)
        Text("15", style = Gapir.type.caption.copy(fontSize = 10.sp), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun Scrubber(position: Int, duration: Int, onSeek: (Int) -> Unit) {
    val colors = Gapir.colors
    val track = colors.fill
    val played = colors.label.copy(alpha = 0.7f)
    fun seek(x: Float, width: Int) = onSeek((x / width).coerceIn(0f, 1f).times(duration).toInt())
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(20.dp)
            .pointerInput(duration) { detectTapGestures { seek(it.x, size.width) } }
            .pointerInput(duration) { detectHorizontalDragGestures { change, _ -> seek(change.position.x, size.width) } },
    ) {
        val y = size.height / 2
        val stroke = 4.dp.toPx()
        val x = size.width * (position.toFloat() / duration).coerceIn(0f, 1f)
        drawLine(track, Offset(stroke / 2, y), Offset(size.width - stroke / 2, y), stroke, StrokeCap.Round)
        drawLine(played, Offset(stroke / 2, y), Offset(x.coerceAtLeast(stroke / 2), y), stroke, StrokeCap.Round)
        drawCircle(colors.label, 6.dp.toPx(), Offset(x, y))
    }
}
