package uz.gapir.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Line icons in the spirit of SF Symbols, drawn here to keep the app small. */
object AppIcons {
    val Mic by icon {
        fill { roundRect(8.5f, 2.5f, 7f, 12f, 3.5f) }
        stroke(1.8f) {
            moveTo(5.5f, 11f)
            curveTo(5.5f, 14.9f, 8.4f, 17.6f, 12f, 17.6f)
            curveTo(15.6f, 17.6f, 18.5f, 14.9f, 18.5f, 11f)
            moveTo(12f, 17.6f)
            lineTo(12f, 21f)
        }
    }
    val Stop by icon { fill { roundRect(5f, 5f, 14f, 14f, 3f) } }
    val Pause by icon {
        fill {
            roundRect(6f, 4.5f, 4f, 15f, 1.4f)
            roundRect(14f, 4.5f, 4f, 15f, 1.4f)
        }
    }
    val Play by icon {
        fill {
            moveTo(7.5f, 5.2f)
            curveTo(7.5f, 4.4f, 8.4f, 3.9f, 9.1f, 4.3f)
            lineTo(19.2f, 10.8f)
            curveTo(19.9f, 11.3f, 19.9f, 12.7f, 19.2f, 13.2f)
            lineTo(9.1f, 19.7f)
            curveTo(8.4f, 20.1f, 7.5f, 19.6f, 7.5f, 18.8f)
            close()
        }
    }
    val Back by icon { stroke(1.8f) { arrowArc(clockwise = false) } }
    val Forward by icon { stroke(1.8f) { arrowArc(clockwise = true) } }
    val Share by icon {
        stroke(1.7f) {
            moveTo(12f, 14f)
            lineTo(12f, 3f)
            moveTo(8.2f, 6.6f)
            lineTo(12f, 2.8f)
            lineTo(15.8f, 6.6f)
            moveTo(8.5f, 9.5f)
            lineTo(7f, 9.5f)
            curveTo(5.9f, 9.5f, 5f, 10.4f, 5f, 11.5f)
            lineTo(5f, 19f)
            curveTo(5f, 20.1f, 5.9f, 21f, 7f, 21f)
            lineTo(17f, 21f)
            curveTo(18.1f, 21f, 19f, 20.1f, 19f, 19f)
            lineTo(19f, 11.5f)
            curveTo(19f, 10.4f, 18.1f, 9.5f, 17f, 9.5f)
            lineTo(15.5f, 9.5f)
        }
    }
    val More by icon {
        stroke(1.6f) { circle(12f, 12f, 9.2f) }
        fill {
            circle(8f, 12f, 1.25f)
            circle(12f, 12f, 1.25f)
            circle(16f, 12f, 1.25f)
        }
    }
    val Settings by icon {
        stroke(1.6f) {
            val teeth = 8
            for (i in 0 until teeth * 4) {
                val angle = 2 * PI * i / (teeth * 4) - PI / 2
                val radius = if (i % 4 == 1 || i % 4 == 2) 9.4f else 7.4f
                val x = 12f + radius * cos(angle).toFloat()
                val y = 12f + radius * sin(angle).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
            circle(12f, 12f, 3f)
        }
    }
    val Globe by icon {
        stroke(1.5f) {
            circle(12f, 12f, 9f)
            moveTo(12f, 3f)
            curveTo(8.6f, 6f, 8.6f, 18f, 12f, 21f)
            moveTo(12f, 3f)
            curveTo(15.4f, 6f, 15.4f, 18f, 12f, 21f)
            moveTo(3f, 12f)
            lineTo(21f, 12f)
            moveTo(4.6f, 7.5f)
            lineTo(19.4f, 7.5f)
            moveTo(4.6f, 16.5f)
            lineTo(19.4f, 16.5f)
        }
    }
    val Folder by icon {
        stroke(1.6f) {
            moveTo(3f, 7f)
            curveTo(3f, 5.9f, 3.9f, 5f, 5f, 5f)
            lineTo(9.2f, 5f)
            lineTo(11.2f, 7f)
            lineTo(19f, 7f)
            curveTo(20.1f, 7f, 21f, 7.9f, 21f, 9f)
            lineTo(21f, 17f)
            curveTo(21f, 18.1f, 20.1f, 19f, 19f, 19f)
            lineTo(5f, 19f)
            curveTo(3.9f, 19f, 3f, 18.1f, 3f, 17f)
            close()
            moveTo(3f, 10f)
            lineTo(21f, 10f)
        }
    }
    val Search by icon {
        stroke(2f) {
            circle(10.5f, 10.5f, 6.5f)
            moveTo(15.3f, 15.3f)
            lineTo(20f, 20f)
        }
    }
    val ChevronRight by icon { stroke(2f) { polyline(9.5f, 5.5f, 16f, 12f, 9.5f, 18.5f) } }
    val ChevronLeft by icon { stroke(2.4f) { polyline(15f, 4.5f, 7.5f, 12f, 15f, 19.5f) } }
    val ChevronDown by icon { stroke(2.2f) { polyline(6.5f, 9.5f, 12f, 15f, 17.5f, 9.5f) } }
    val Check by icon { stroke(2.2f) { polyline(5f, 12.5f, 10f, 17.5f, 19f, 6.5f) } }
    val Close by icon {
        stroke(2f) {
            polyline(6.5f, 6.5f, 17.5f, 17.5f)
            polyline(17.5f, 6.5f, 6.5f, 17.5f)
        }
    }
    val Trash by icon {
        stroke(1.6f) {
            polyline(4f, 6.5f, 20f, 6.5f)
            moveTo(9f, 6.5f)
            lineTo(9f, 4.5f)
            curveTo(9f, 3.9f, 9.4f, 3.5f, 10f, 3.5f)
            lineTo(14f, 3.5f)
            curveTo(14.6f, 3.5f, 15f, 3.9f, 15f, 4.5f)
            lineTo(15f, 6.5f)
            moveTo(6f, 6.5f)
            lineTo(7f, 19f)
            curveTo(7.1f, 20f, 7.9f, 20.5f, 8.8f, 20.5f)
            lineTo(15.2f, 20.5f)
            curveTo(16.1f, 20.5f, 16.9f, 20f, 17f, 19f)
            lineTo(18f, 6.5f)
            polyline(10f, 10f, 10f, 17f)
            polyline(14f, 10f, 14f, 17f)
        }
    }
    val Pencil by icon {
        stroke(1.6f) {
            moveTo(15.5f, 4.5f)
            lineTo(19.5f, 8.5f)
            lineTo(8.5f, 19.5f)
            lineTo(4f, 20f)
            lineTo(4.5f, 15.5f)
            close()
            polyline(13f, 7f, 17f, 11f)
        }
    }
    val Copy by icon {
        stroke(1.6f) {
            roundRect(8f, 8f, 12f, 13f, 2.2f)
            moveTo(16f, 8f)
            lineTo(16f, 5.5f)
            curveTo(16f, 4.1f, 14.9f, 3f, 13.5f, 3f)
            lineTo(6.5f, 3f)
            curveTo(5.1f, 3f, 4f, 4.1f, 4f, 5.5f)
            lineTo(4f, 15.5f)
            curveTo(4f, 16.9f, 5.1f, 18f, 6.5f, 18f)
            lineTo(8f, 18f)
        }
    }
    val Offline by icon {
        stroke(1.7f) {
            moveTo(2.8f, 9.2f)
            curveTo(7.9f, 4.6f, 16.1f, 4.6f, 21.2f, 9.2f)
            moveTo(6f, 12.6f)
            curveTo(9.4f, 9.7f, 14.6f, 9.7f, 18f, 12.6f)
            moveTo(9.2f, 16f)
            curveTo(10.8f, 14.8f, 13.2f, 14.8f, 14.8f, 16f)
            polyline(4f, 3.5f, 20f, 20.5f)
        }
        fill { circle(12f, 19.2f, 1.3f) }
    }
    val Lock by icon {
        stroke(1.7f) {
            roundRect(5f, 10.5f, 14f, 10.5f, 2.5f)
            moveTo(8f, 10.5f)
            lineTo(8f, 7.5f)
            curveTo(8f, 5.3f, 9.8f, 3.5f, 12f, 3.5f)
            curveTo(14.2f, 3.5f, 16f, 5.3f, 16f, 7.5f)
            lineTo(16f, 10.5f)
        }
    }
    val Waveform by icon {
        stroke(1.8f) {
            val heights = listOf(4f, 9f, 15f, 7f, 12f, 17f, 10f, 5f)
            heights.forEachIndexed { i, h ->
                val x = 3.5f + i * 2.43f
                polyline(x, 12f - h / 2, x, 12f + h / 2)
            }
        }
    }
    val Sparkles by icon {
        fill {
            star(10f, 13f, 7.5f)
            star(18f, 5.5f, 3.5f)
        }
    }
}

private class IconScope {
    val paths = mutableListOf<Pair<Float?, PathBuilder.() -> Unit>>()
    fun fill(block: PathBuilder.() -> Unit) {
        paths += null to block
    }
    fun stroke(width: Float, block: PathBuilder.() -> Unit) {
        paths += width to block
    }
}

private fun icon(block: IconScope.() -> Unit) = lazy {
    val scope = IconScope().apply(block)
    val builder = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
    for ((width, pathBlock) in scope.paths) {
        if (width == null) {
            builder.path(fill = SolidColor(Color.Black), pathBuilder = pathBlock)
        } else {
            builder.path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = pathBlock,
            )
        }
    }
    builder.build()
}

private fun PathBuilder.polyline(vararg points: Float) {
    moveTo(points[0], points[1])
    for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
}

private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
    moveTo(cx - r, cy)
    arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = cx + r, y1 = cy)
    arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = cx - r, y1 = cy)
    close()
}

private fun PathBuilder.roundRect(x: Float, y: Float, w: Float, h: Float, r: Float) {
    moveTo(x + r, y)
    lineTo(x + w - r, y)
    arcTo(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = x + w, y1 = y + r)
    lineTo(x + w, y + h - r)
    arcTo(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = x + w - r, y1 = y + h)
    lineTo(x + r, y + h)
    arcTo(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = x, y1 = y + h - r)
    lineTo(x, y + r)
    arcTo(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = x + r, y1 = y)
    close()
}

private fun PathBuilder.arrowArc(clockwise: Boolean) {
    val s = if (clockwise) 1f else -1f
    fun x(v: Float) = 12f + s * (v - 12f)
    moveTo(x(12f), 3.5f)
    arcTo(8.5f, 8.5f, 0f, isMoreThanHalf = true, isPositiveArc = clockwise, x1 = x(3.6f), y1 = 10.6f)
    moveTo(x(12f), 3.5f)
    lineTo(x(9.4f), 1.2f)
    moveTo(x(12f), 3.5f)
    lineTo(x(9.4f), 5.8f)
}

private fun PathBuilder.star(cx: Float, cy: Float, r: Float) {
    val k = r * 0.22f
    moveTo(cx, cy - r)
    curveTo(cx + k, cy - k, cx + k, cy - k, cx + r, cy)
    curveTo(cx + k, cy + k, cx + k, cy + k, cx, cy + r)
    curveTo(cx - k, cy + k, cx - k, cy + k, cx - r, cy)
    curveTo(cx - k, cy - k, cx - k, cy - k, cx, cy - r)
    close()
}
