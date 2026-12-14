package com.openword.app.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.openword.app.R
import com.openword.app.ui.theme.LocalOpenWordColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class ConfettiParticle(
    val xFraction: Float,
    val startY: Float,
    val vx: Float,
    val vy: Float,
    val sizePx: Float,
    val spinSpeed: Float,
    val color: Color,
)

@Composable
fun CelebrationConfettiOverlay(
    triggerKey: Any?,
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!visible) return
    val colors = LocalOpenWordColors.current
    val palette = remember(colors) {
        listOf(colors.indigo, colors.cyan, colors.coral, colors.amber, colors.emerald, colors.violet)
    }

    val particles = remember(triggerKey, palette) {
        val rng = Random(System.currentTimeMillis())
        List(72) { idx ->
            ConfettiParticle(
                xFraction = rng.nextFloat(),
                startY = -0.08f - rng.nextFloat() * 0.25f,
                vx = (rng.nextFloat() - 0.5f) * 0.24f,
                vy = 0.65f + rng.nextFloat() * 0.75f,
                sizePx = 10f + rng.nextFloat() * 14f,
                spinSpeed = (rng.nextFloat() - 0.5f) * 720f,
                color = palette[idx % palette.size],
            )
        }
    }

    val progress = remember(triggerKey) { Animatable(0f) }
    LaunchedEffect(triggerKey) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
        )
    }

    val t = progress.value
    if (t >= 1f) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val alpha = (1f - (t * 0.85f)).coerceIn(0f, 1f)
        particles.forEach { p ->
            val px = size.width * (p.xFraction + p.vx * t)
            val py = size.height * (p.startY + p.vy * t + 0.18f * t * t)
            if (py in -30f..(size.height + 30f)) {
                rotate(degrees = p.spinSpeed * t, pivot = Offset(px, py)) {
                    drawRoundRect(
                        color = p.color.copy(alpha = alpha),
                        topLeft = Offset(px - p.sizePx / 2f, py - p.sizePx * 0.35f),
                        size = Size(p.sizePx, p.sizePx * 0.65f),
                        cornerRadius = CornerRadius(4f, 4f),
                    )
                }
            }
        }
    }
}

@Composable
fun AnimatedLessonProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOpenWordColors.current
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "lesson_progress",
    )

    val shimmerShift by rememberInfiniteTransition(label = "prog_shimmer").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shift",
    )

    Canvas(
        modifier = modifier
            .height(12.dp)
            .clip(RoundedCornerShape(999.dp)),
    ) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = colors.bgInteractive,
            cornerRadius = CornerRadius(h / 2f, h / 2f),
        )
        val fillW = (w * animatedProgress).coerceAtLeast(if (animatedProgress > 0f) h else 0f)
        if (fillW > 0f) {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(colors.indigo, colors.cyan, colors.emerald),
                    endX = fillW.coerceAtLeast(1f),
                ),
                size = Size(fillW, h),
                cornerRadius = CornerRadius(h / 2f, h / 2f),
            )
            // Luminous shimmer sweep + spark tip
            val gleamX = fillW * shimmerShift
            drawCircle(
                color = Color.White.copy(alpha = 0.45f),
                radius = h * 0.65f,
                center = Offset(gleamX, h / 2f),
            )
            drawCircle(
                color = colors.amber.copy(alpha = 0.85f),
                radius = h * 0.42f,
                center = Offset(fillW - h * 0.25f, h / 2f),
            )
        }
    }
}

@Composable
fun ComboStreakBurstOverlay(
    comboCount: Int,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOpenWordColors.current
    val visible = comboCount in setOf(3, 5, 8, 10) || (comboCount > 10 && comboCount % 5 == 0)

    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        ) + fadeIn(),
        exit = scaleOut() + fadeOut(),
        modifier = modifier,
    ) {
        val ringPulse by rememberInfiniteTransition(label = "combo_ring").animateFloat(
            initialValue = 0.9f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "scale",
        )
        Box(contentAlignment = Alignment.Center) {
            Canvas(
                modifier = Modifier
                    .size(160.dp, 54.dp)
                    .graphicsLayer { scaleX = ringPulse; scaleY = ringPulse },
            ) {
                for (i in 0 until 8) {
                    val angle = (2.0 * PI * i) / 8.0
                    val rx = (size.width / 2f) + cos(angle).toFloat() * (size.width * 0.42f)
                    val ry = (size.height / 2f) + sin(angle).toFloat() * (size.height * 0.48f)
                    drawCircle(
                        color = colors.amber.copy(alpha = 0.7f),
                        radius = 3.dp.toPx(),
                        center = Offset(rx, ry),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.horizontalGradient(listOf(colors.amber, colors.coral)),
                    )
                    .border(1.5.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "$comboCount IN A ROW!",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

@Composable
fun SnailAudioControlsRow(
    isSpeakingNormal: Boolean,
    isSpeakingSnail: Boolean,
    onPlayNormal: () -> Unit,
    onPlaySnail: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AudioRippleChip(
            isPlaying = isSpeakingNormal,
            accent = colors.cyan,
            label = "Listen",
            onClick = onPlayNormal,
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "Listen Normal Speed",
                    tint = colors.cyan,
                    modifier = Modifier.size(18.dp),
                )
            },
        )
        AudioRippleChip(
            isPlaying = isSpeakingSnail,
            accent = colors.amber,
            label = null, // Snail button has ic_snail with NO "0.65x" text
            onClick = onPlaySnail,
            icon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_snail),
                    contentDescription = "Slow Pronunciation",
                    tint = colors.amber,
                    modifier = Modifier.size(20.dp),
                )
            },
        )
    }
}

@Composable
private fun AudioRippleChip(
    isPlaying: Boolean,
    accent: Color,
    label: String?,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val rippleTransition = rememberInfiniteTransition(label = "audio_ripple")
    val ripplePhase by rippleTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )

    Box(contentAlignment = Alignment.Center) {
        if (isPlaying) {
            Canvas(
                modifier = Modifier
                    .height(42.dp)
                    .width(if (label != null) 114.dp else 56.dp),
            ) {
                drawRoundRect(
                    color = accent.copy(alpha = (1f - ripplePhase) * 0.45f),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                    topLeft = Offset(-ripplePhase * 6.dp.toPx(), -ripplePhase * 4.dp.toPx()),
                    size = Size(
                        size.width + ripplePhase * 12.dp.toPx(),
                        size.height + ripplePhase * 8.dp.toPx(),
                    ),
                )
            }
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(if (isPlaying) accent.copy(alpha = 0.2f) else colors.bgInteractive)
                .border(1.2.dp, accent.copy(alpha = if (isPlaying) 0.95f else 0.55f), RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            icon()
            if (label != null) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelLarge, color = accent, fontWeight = FontWeight.Bold)
            }
        }
    }
}
