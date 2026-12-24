package com.openword.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import com.openword.app.core.audio.LocalSounds
import com.openword.app.core.audio.Sound
import kotlinx.coroutines.delay
import kotlin.math.sin

/** A click that squeezes the element, lets it spring back and plays a sound. */
fun Modifier.bouncyClick(
    enabled: Boolean = true,
    sound: Sound? = Sound.TAP,
    role: Role = Role.Button,
    label: String? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium),
        label = "squeeze",
    )
    val sounds = LocalSounds.current
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }.clickable(interactions, indication = null, enabled = enabled, onClickLabel = label, role = role) {
        sound?.let { sounds?.play(it) }
        onClick()
    }
}

/** Lets the element rise and grow into place. A higher [index] starts later, so a list builds up in order. */
fun Modifier.appear(index: Int = 0): Modifier = composed {
    var hasAppeared by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (hasAppeared) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (hasAppeared) return@LaunchedEffect
        hasAppeared = true
        delay(index.coerceAtMost(8) * 55L)
        progress.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 320f))
    }
    graphicsLayer {
        val shown = progress.value
        alpha = shown.coerceIn(0f, 1f)
        translationY = (1f - shown) * size.height.coerceAtMost(120f)
        scaleX = 0.94f + 0.06f * shown
        scaleY = 0.94f + 0.06f * shown
    }
}

/** Swings slowly up and down for ever. */
fun Modifier.floating(amount: Float = 6f, periodMs: Int = 2200): Modifier = composed {
    val phase by rememberLoop(periodMs)
    graphicsLayer { translationY = sin(phase * 2 * Math.PI).toFloat() * amount * density }
}

/** Grows and shrinks a little for ever, to draw attention. */
fun Modifier.pulsing(amount: Float = 0.04f, periodMs: Int = 700, enabled: Boolean = true): Modifier =
    if (!enabled) this else composed {
        val scale by rememberInfiniteTransition(label = "pulse").animateFloat(
            initialValue = 1f,
            targetValue = 1f + amount,
            animationSpec = infiniteRepeatable(tween(periodMs, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "pulse",
        )
        graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    }

/** A band of light that runs over the element now and then. */
fun Modifier.shine(enabled: Boolean = true, periodMs: Int = 2800): Modifier =
    if (!enabled) this else composed {
        val phase by rememberLoop(periodMs)
        drawWithContent {
            // An own layer, so that the light only falls on what the element itself painted.
            drawContext.canvas.saveLayer(Rect(Offset.Zero, size), Paint())
            drawContent()
            val x = size.width * (phase * 3.4f - 1.2f)
            drawRect(
                brush = Brush.linearGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = 0.5f), Color.Transparent),
                    start = Offset(x, 0f),
                    end = Offset(x + size.width * 0.5f, size.height * 0.6f),
                ),
                blendMode = BlendMode.SrcAtop,
            )
            drawContext.canvas.restore()
        }
    }

/** Runs from 0 to 1 again and again. */
@Composable
fun rememberLoop(periodMs: Int): State<Float> = rememberInfiniteTransition(label = "loop").animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(periodMs, easing = LinearEasing)),
    label = "loop",
)
