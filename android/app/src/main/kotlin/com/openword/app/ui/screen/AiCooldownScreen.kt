package com.openword.app.ui.screen

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.openword.app.ui.theme.LocalOpenWordColors
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant

@Composable
fun AiCooldownScreen(
    retryAfterSeconds: Long,
    nextRefillAt: String?,
    onResume: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalOpenWordColors.current

    val initialSeconds = remember(retryAfterSeconds, nextRefillAt) {
        val parsedRemaining = nextRefillAt?.let { iso ->
            runCatching {
                Duration.between(Instant.now(), Instant.parse(iso)).seconds
            }.getOrNull()
        }
        (parsedRemaining ?: retryAfterSeconds).coerceAtLeast(1L)
    }

    var remainingSeconds by remember(initialSeconds) { mutableLongStateOf(initialSeconds) }

    LaunchedEffect(nextRefillAt, retryAfterSeconds) {
        while (remainingSeconds > 0L) {
            delay(1000L)
            val fromIso = nextRefillAt?.let { iso ->
                runCatching {
                    Duration.between(Instant.now(), Instant.parse(iso)).seconds.coerceAtLeast(0L)
                }.getOrNull()
            }
            remainingSeconds = fromIso ?: (remainingSeconds - 1L).coerceAtLeast(0L)
        }
    }

    val isReady = remainingSeconds <= 0L
    val progress = if (initialSeconds > 0L) {
        1f - (remainingSeconds.toFloat() / initialSeconds.toFloat()).coerceIn(0f, 1f)
    } else {
        1f
    }

    val pulse by rememberInfiniteTransition(label = "cooldown_pulse").animateFloat(
        initialValue = 0.95f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scale",
    )

    val formattedTime = remember(remainingSeconds) {
        val hrs = remainingSeconds / 3600L
        val mins = (remainingSeconds % 3600L) / 60L
        val secs = remainingSeconds % 60L
        if (hrs > 0) {
            "%02d:%02d:%02d".format(hrs, mins, secs)
        } else {
            "%02d:%02d".format(mins, secs)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .systemBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
            border = BorderStroke(1.2.dp, (if (isReady) colors.emerald else colors.amber).copy(alpha = 0.55f)),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(164.dp)
                        .graphicsLayer { scaleX = pulse; scaleY = pulse },
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawArc(
                            color = colors.bgInteractive,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round),
                        )
                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(colors.cyan, colors.emerald, colors.amber, colors.cyan),
                            ),
                            startAngle = -90f,
                            sweepAngle = 360f * progress.coerceAtLeast(0.04f),
                            useCenter = false,
                            style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = if (isReady) Icons.Rounded.AutoAwesome else Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = if (isReady) colors.emerald else colors.amber,
                            modifier = Modifier.size(28.dp),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formattedTime,
                            style = MaterialTheme.typography.headlineMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isReady) colors.emerald else colors.cyan,
                        )
                    }
                }

                Text(
                    text = if (isReady) "AI Tutor Recharged!" else "AI Tutor Recharging",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = if (isReady) {
                        "Our Gemini AI curriculum engine is ready to craft your next interactive lesson."
                    } else {
                        "You're on fire! You've learned so many lessons that our AI tutor needs a short recharge before crafting your next chapter."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )

                Button(
                    onClick = onResume,
                    enabled = isReady,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.emerald,
                        contentColor = colors.bgPrimary,
                        disabledContainerColor = colors.bgInteractive,
                        disabledContentColor = colors.textMuted,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isReady) "Resume Learning" else "Unlocking in $formattedTime",
                        fontWeight = FontWeight.Bold,
                    )
                }

                OutlinedButton(
                    onClick = onBack,
                    border = BorderStroke(1.dp, colors.glassStroke),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Back to Roadmap", color = colors.textSecondary)
                }
            }
        }
    }
}
