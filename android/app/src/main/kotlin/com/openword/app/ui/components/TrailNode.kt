package com.openword.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openword.app.ui.theme.LocalOpenWordColors

private val NODE_DEPTH = 7.dp

/** The room left under each stop for the path to the next one. */
val TRAIL_GAP = 40.dp

/**
 * Draws the path from this stop to the next one, across the gap and the list's own [spacing].
 * Positions are fractions of [maxShift] from the centre. The next row paints over the end of the path.
 */
fun Modifier.trailPath(
    curveX: Float,
    nextCurveX: Float?,
    maxShift: Dp,
    spacing: Dp,
    leadInColor: Color?,
    color: Color,
): Modifier = this
    .drawBehind {
        val shift = maxShift.toPx()
        val x = size.width / 2f + curveX * shift
        val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
        if (leadInColor != null) {
            drawLine(leadInColor, Offset(x, 0f), Offset(x, 44.dp.toPx()), stroke.width, StrokeCap.Round)
        }
        if (nextCurveX != null) {
            val nextX = size.width / 2f + nextCurveX * shift
            val top = size.height - TRAIL_GAP.toPx()
            val bottom = size.height + spacing.toPx()
            val middle = (top + bottom) / 2f
            val path = Path().apply {
                moveTo(x, top - 6.dp.toPx())
                cubicTo(x, middle, nextX, middle, nextX, bottom)
            }
            drawPath(path, color, style = stroke)
        }
    }
    .padding(bottom = if (nextCurveX != null) TRAIL_GAP else 12.dp)

/** A raised, coin-like stop on a learning trail. */
@Composable
fun TrailNode(
    onClick: () -> Unit,
    color: Color,
    size: Dp,
    isCurrent: Boolean,
    isLocked: Boolean,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val face = if (isLocked) colors.bgInteractive else color
    Box(modifier = modifier.size(size + 20.dp), contentAlignment = Alignment.Center) {
        if (isCurrent) PulseRing(color, shape)
        TactileSurface(
            onClick = onClick,
            color = face,
            edgeColor = face.edge(),
            shape = shape,
            depth = NODE_DEPTH,
            modifier = Modifier.size(width = size, height = size + NODE_DEPTH),
        ) {
            if (!isLocked) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawBehind {
                            // Light falling on the upper half.
                            drawOval(
                                color = Color.White.copy(alpha = 0.16f),
                                topLeft = Offset(this.size.width * 0.08f, -this.size.height * 0.42f),
                                size = Size(this.size.width * 0.84f, this.size.height * 0.84f),
                            )
                        },
                )
            }
            content()
        }
    }
}

@Composable
private fun PulseRing(color: Color, shape: Shape) {
    val progress by rememberInfiniteTransition(label = "pulse_ring").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
    )
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val scale = 0.96f + 0.12f * progress
                scaleX = scale
                scaleY = scale
                alpha = 0.75f - 0.35f * progress
            }
            .border(4.dp, color, shape),
    )
}

/** The bouncing label over the stop to play next. */
@Composable
fun TrailCallout(text: String, color: Color) {
    val colors = LocalOpenWordColors.current
    val lift by rememberInfiniteTransition(label = "callout").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(850, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "lift",
    )
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = colors.bgPrimary,
        fontWeight = FontWeight.ExtraBold,
        maxLines = 1,
        modifier = Modifier
            .graphicsLayer { translationY = -5.dp.toPx() * lift }
            .clip(RoundedCornerShape(10.dp))
            .background(color)
            .padding(horizontal = 14.dp, vertical = 5.dp),
    )
}
