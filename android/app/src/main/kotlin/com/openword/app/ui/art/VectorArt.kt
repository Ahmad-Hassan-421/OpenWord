package com.openword.app.ui.art

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser

private val parsedPaths = HashMap<String, Path>()

/** Shapes are written as SVG path data and parsed once. Drawing only ever happens on the main thread. */
private fun pathOf(data: String): Path =
    parsedPaths.getOrPut(data) { PathParser().parsePathString(data).toPath() }

/** Small drawing vocabulary for the mascot and the avatars. [axis] is the line that [both] mirrors at. */
abstract class VectorArt(protected val scope: DrawScope, private val axis: Float) {

    protected fun fill(data: String, color: Color) = scope.drawPath(pathOf(data), color)

    protected fun line(data: String, color: Color, width: Float) =
        scope.drawPath(pathOf(data), color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))

    protected fun shade(data: String, from: Color, to: Color, top: Float, bottom: Float) =
        scope.drawPath(pathOf(data), Brush.verticalGradient(listOf(from, to), startY = top, endY = bottom))

    protected fun oval(x: Float, y: Float, radiusX: Float, radiusY: Float, color: Color) =
        scope.drawOval(color, Offset(x - radiusX, y - radiusY), Size(radiusX * 2, radiusY * 2))

    protected fun glow(x: Float, y: Float, radius: Float, color: Color) = scope.drawCircle(
        brush = Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center = Offset(x, y), radius = radius),
        radius = radius,
        center = Offset(x, y),
    )

    /** Draws [content] turned by [degrees] and scaled around the point ([x], [y]). */
    protected inline fun group(
        x: Float,
        y: Float,
        degrees: Float,
        scaleX: Float,
        scaleY: Float,
        crossinline content: () -> Unit,
    ) = scope.withTransform({
        translate(x, y)
        rotate(degrees, Offset.Zero)
        scale(scaleX, scaleY, Offset.Zero)
        translate(-x, -y)
    }) { content() }

    protected inline fun move(x: Float, y: Float, crossinline content: () -> Unit) =
        scope.withTransform({ translate(x, y) }) { content() }

    protected fun clip(data: String, content: () -> Unit) = scope.clipPath(pathOf(data)) { content() }

    protected fun mirrored(content: () -> Unit) = group(axis, 0f, 0f, -1f, 1f, content)

    /** Draws [content] as it is and once more mirrored. It is given 1 and -1. */
    protected fun both(content: (Float) -> Unit) {
        content(1f)
        mirrored { content(-1f) }
    }
}

fun Color.darker(amount: Float) = androidx.compose.ui.graphics.lerp(this, Color.Black, amount)

fun Color.lighter(amount: Float) = androidx.compose.ui.graphics.lerp(this, Color.White, amount)
