package com.openword.app.ui.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openword.app.R
import com.openword.app.ui.theme.LocalOpenWordColors
import com.openword.app.ui.theme.OpenWordPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class FloatingParticle(
    val xFraction: Float,
    val yFraction: Float,
    val radiusDp: Float,
    val speedFactor: Float,
    val phaseOffset: Float,
    val color: Color,
)

@Composable
fun SplashScreen(
    isAppReady: Boolean = true,
    onFinished: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val density = LocalDensity.current.density
    val latestIsAppReady by rememberUpdatedState(isAppReady)
    val latestOnFinished by rememberUpdatedState(onFinished)

    // Choreographed animation states
    val emblemScale = remember { Animatable(0.35f) }
    val emblemAlpha = remember { Animatable(0f) }
    val tiltY = remember { Animatable(-28f) }
    val tiltX = remember { Animatable(18f) }
    val wordmarkAlpha = remember { Animatable(0f) }
    val wordmarkOffsetY = remember { Animatable(24f) }
    val progressValue = remember { Animatable(0f) }
    val sheenOffset = remember { Animatable(-0.6f) }
    val exitScale = remember { Animatable(1f) }
    val exitAlpha = remember { Animatable(1f) }

    val infiniteTransition = rememberInfiniteTransition(label = "splash_ambient")
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbitAngle",
    )
    val pulseGlow by infiniteTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseGlow",
    )
    val particlePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "particlePhase",
    )

    val spectrumColors = remember {
        listOf(
            OpenWordPalette.Cyan,
            OpenWordPalette.Coral,
            OpenWordPalette.Amber,
            OpenWordPalette.Emerald,
            OpenWordPalette.Indigo,
            OpenWordPalette.Violet,
        )
    }

    val particles = remember {
        List(26) { index ->
            val seed = index * 137.5f
            FloatingParticle(
                xFraction = ((seed * 0.618f) % 1f).let { if (it < 0) it + 1f else it },
                yFraction = (((index * 0.37f) + 0.11f) % 1f),
                radiusDp = 2.0f + (index % 4) * 1.15f,
                speedFactor = 0.6f + (index % 5) * 0.22f,
                phaseOffset = index * 0.75f,
                color = spectrumColors[index % spectrumColors.size],
            )
        }
    }

    LaunchedEffect(Unit) {
        launch {
            emblemAlpha.animateTo(1f, animationSpec = tween(420))
        }
        launch {
            emblemScale.animateTo(
                1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow,
                ),
            )
        }
        launch {
            tiltY.animateTo(10f, animationSpec = tween(750, easing = FastOutSlowInEasing))
            tiltY.animateTo(-4f, animationSpec = tween(550, easing = FastOutSlowInEasing))
            tiltY.animateTo(0f, animationSpec = tween(420, easing = FastOutSlowInEasing))
        }
        launch {
            tiltX.animateTo(-6f, animationSpec = tween(700, easing = FastOutSlowInEasing))
            tiltX.animateTo(0f, animationSpec = tween(600, easing = FastOutSlowInEasing))
        }
        launch {
            delay(280)
            wordmarkAlpha.animateTo(1f, animationSpec = tween(480))
        }
        launch {
            delay(280)
            wordmarkOffsetY.animateTo(0f, animationSpec = tween(520, easing = FastOutSlowInEasing))
        }
        launch {
            delay(450)
            sheenOffset.animateTo(1.6f, animationSpec = tween(950, easing = FastOutSlowInEasing))
        }
        launch {
            progressValue.animateTo(1f, animationSpec = tween(1900, easing = FastOutSlowInEasing))
        }
        delay(2200)
        var waitedMs = 0
        while (!latestIsAppReady && waitedMs < 6000) {
            delay(100)
            waitedMs += 100
        }
        launch {
            exitScale.animateTo(1.12f, animationSpec = tween(320, easing = FastOutSlowInEasing))
        }
        exitAlpha.animateTo(0f, animationSpec = tween(300))
        latestOnFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF161E42),
                        colors.bgPrimary,
                        Color(0xFF060811),
                    ),
                ),
            )
            .graphicsLayer {
                scaleX = exitScale.value
                scaleY = exitScale.value
                alpha = exitAlpha.value
            },
        contentAlignment = Alignment.Center,
    ) {
        // Floating luminous spectrum particles
        Canvas(modifier = Modifier.fillMaxSize()) {
            particles.forEach { p ->
                val driftY = sin(particlePhase * p.speedFactor + p.phaseOffset) * 28f
                val driftX = cos(particlePhase * 0.7f + p.phaseOffset) * 18f
                val center = Offset(
                    x = size.width * p.xFraction + driftX,
                    y = size.height * p.yFraction + driftY,
                )
                val r = p.radiusDp * density
                drawCircle(
                    color = p.color.copy(alpha = 0.22f),
                    radius = r * 2.4f,
                    center = center,
                )
                drawCircle(
                    color = p.color.copy(alpha = 0.72f),
                    radius = r,
                    center = center,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // 3D Perspective Stage with orbiting rings + uncropped OpenWord emblem
            Box(
                modifier = Modifier.size(280.dp),
                contentAlignment = Alignment.Center,
            ) {
                // Orbiting 3D-tilted translucent rings symbolizing 10 world languages
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(emblemAlpha.value),
                ) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f

                    // Dynamic glowing halo behind emblem
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                OpenWordPalette.Cyan.copy(alpha = 0.24f * pulseGlow),
                                OpenWordPalette.Indigo.copy(alpha = 0.16f * pulseGlow),
                                Color.Transparent,
                            ),
                            center = Offset(cx, cy),
                            radius = size.minDimension * 0.50f * pulseGlow,
                        ),
                        radius = size.minDimension * 0.50f * pulseGlow,
                        center = Offset(cx, cy),
                    )

                    // Outer tilted orbit ring 1
                    rotate(degrees = 24f + orbitAngle * 0.15f, pivot = Offset(cx, cy)) {
                        drawOval(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    OpenWordPalette.Cyan.copy(alpha = 0.75f),
                                    OpenWordPalette.Indigo.copy(alpha = 0.20f),
                                    OpenWordPalette.Amber.copy(alpha = 0.65f),
                                    OpenWordPalette.Coral.copy(alpha = 0.30f),
                                    OpenWordPalette.Cyan.copy(alpha = 0.75f),
                                ),
                            ),
                            topLeft = Offset(cx - size.width * 0.46f, cy - size.height * 0.22f),
                            size = Size(size.width * 0.92f, size.height * 0.44f),
                            style = Stroke(width = 2.5f * density),
                        )
                    }

                    // Counter-tilted dashed orbit ring 2
                    rotate(degrees = -26f - orbitAngle * 0.18f, pivot = Offset(cx, cy)) {
                        drawOval(
                            color = OpenWordPalette.Cyan.copy(alpha = 0.35f),
                            topLeft = Offset(cx - size.width * 0.43f, cy - size.height * 0.20f),
                            size = Size(size.width * 0.86f, size.height * 0.40f),
                            style = Stroke(
                                width = 1.8f * density,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f),
                            ),
                        )
                    }

                    // 10 language orbital dots along perimeter
                    repeat(10) { idx ->
                        val angleRad = Math.toRadians((orbitAngle + idx * 36.0))
                        val rx = size.width * 0.42f
                        val ry = size.height * 0.29f
                        val dotX = cx + (cos(angleRad) * rx).toFloat()
                        val dotY = cy + (sin(angleRad) * ry).toFloat()
                        val dotColor = spectrumColors[idx % spectrumColors.size]
                        drawCircle(
                            color = dotColor.copy(alpha = 0.85f),
                            radius = 3.5f * density,
                            center = Offset(dotX, dotY),
                        )
                    }
                }

                // 3D Perspective Emblem (exact uncropped OpenWord logo + diagonal sheen sweep)
                Box(
                    modifier = Modifier
                        .size(164.dp)
                        .graphicsLayer {
                            cameraDistance = 16f * density
                            scaleX = emblemScale.value
                            scaleY = emblemScale.value
                            rotationY = tiltY.value
                            rotationX = tiltX.value
                            alpha = emblemAlpha.value
                        }
                        .clip(RoundedCornerShape(32.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.openword_logo),
                        contentDescription = "OpenWord Emblem",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )

                    // Diagonal metallic light-sheen sweep
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val pos = sheenOffset.value
                        if (pos in -0.5f..1.5f) {
                            val startX = size.width * pos - size.width * 0.35f
                            val endX = size.width * pos + size.width * 0.35f
                            drawRoundRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.28f),
                                        Color.Transparent,
                                    ),
                                    start = Offset(startX, 0f),
                                    end = Offset(endX, size.height),
                                ),
                                cornerRadius = CornerRadius(32f * density, 32f * density),
                                blendMode = BlendMode.Screen,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Kinetic Wordmark Reveal
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = wordmarkAlpha.value
                    translationY = wordmarkOffsetY.value
                },
            ) {
                Text(
                    text = "OpenWord",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 38.sp,
                        letterSpacing = 0.6.sp,
                    ),
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "10 Languages • 500+ Levels • AI Fluency",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.cyan,
                    fontWeight = FontWeight.Medium,
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Glowing gradient progress line
            Box(
                modifier = Modifier
                    .width(180.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.bgInteractive),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressValue.value)
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    colors.indigo,
                                    colors.cyan,
                                    colors.amber,
                                    colors.coral,
                                ),
                            ),
                        ),
                )
            }
        }
    }
}
