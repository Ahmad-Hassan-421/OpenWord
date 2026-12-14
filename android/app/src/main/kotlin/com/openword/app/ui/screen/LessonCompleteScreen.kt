package com.openword.app.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.openword.app.core.model.CompleteLessonResponseDto
import com.openword.app.ui.components.CelebrationConfettiOverlay
import com.openword.app.ui.theme.LocalOpenWordColors
import kotlinx.coroutines.delay

@Composable
fun LessonCompleteScreen(
    result: CompleteLessonResponseDto,
    chapterNumber: Int,
    lessonNumber: Int,
    languageName: String,
    onContinue: () -> Unit,
) {
    val colors = LocalOpenWordColors.current

    var revealStage by remember { mutableIntStateOf(0) }
    var xpAnimTarget by remember { mutableIntStateOf(0) }
    val efficiencyAnim = remember { Animatable(0f) }

    LaunchedEffect(result) {
        xpAnimTarget = result.xpEarned
        for (stage in 1..4) {
            delay(130L)
            revealStage = stage
        }
        efficiencyAnim.animateTo(
            targetValue = (result.chapterEfficiencyPercent.coerceIn(0, 100) / 100f),
            animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        )
    }

    val animatedXp by animateIntAsState(
        targetValue = xpAnimTarget,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "xp_counter",
    )

    val heroAccent = when {
        result.isPerfectLesson -> colors.emerald
        result.performanceTier == "SHARP" -> colors.cyan
        result.performanceTier == "SOLID" -> colors.indigo
        result.performanceTier == "SIDEWAYS" -> colors.amber
        else -> colors.coral
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .systemBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Hero Crest / Badge
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(heroAccent.copy(alpha = 0.28f), colors.bgElevated),
                        ),
                    )
                    .border(2.dp, heroAccent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (result.isPerfectLesson) Icons.Rounded.WorkspacePremium else Icons.Rounded.CheckCircle,
                    contentDescription = "Lesson Complete",
                    tint = heroAccent,
                    modifier = Modifier.size(54.dp),
                )
            }

            if (result.isPerfectLesson) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(listOf(colors.emerald, colors.cyan)),
                        )
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "★ PERFECT LESSON ★",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.bgPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        softWrap = false,
                        maxLines = 1,
                    )
                }
            }

            Text(
                text = "Lesson $lessonNumber Complete!",
                style = MaterialTheme.typography.displayMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Level $chapterNumber • $languageName • ${result.accuracyPercent}% first-try accuracy",
                style = MaterialTheme.typography.labelLarge,
                color = colors.cyan,
                textAlign = TextAlign.Center,
            )

            // Lively Performance Commentary Card (Hype or Playful Light Roast)
            Card(
                colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
                border = BorderStroke(1.2.dp, heroAccent.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = result.commentaryMessage,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(16.dp),
                )
            }

            // Card 1: XP Earned (Rolling Counter + Breakdown)
            StaggeredStatReveal(visible = revealStage >= 1) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
                    border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(colors.cyan.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.cyan)
                            }
                            Column {
                                Text("XP Earned", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                Text(
                                    text = "Base +${result.baseXp} • Streak +${result.streakBonusXp} • Bonus +${result.perfectBonusXp}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                )
                            }
                        }
                        Text(
                            text = "+$animatedXp XP",
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.cyan,
                            fontWeight = FontWeight.ExtraBold,
                            softWrap = false,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Card 2: Answer Streak & Perfect Lesson Streak
            StaggeredStatReveal(visible = revealStage >= 2) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
                    border = BorderStroke(1.dp, (if (result.isPerfectLesson) colors.emerald else colors.amber).copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp),
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = colors.amber)
                                Column {
                                    Text("Best Answer Streak", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                    Text(
                                        text = "All-time best: ${result.bestAnswerStreak} in a row",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary,
                                    )
                                }
                            }
                            Text(
                                text = "${result.maxAnswerStreakInLesson} in a row",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.amber,
                                fontWeight = FontWeight.ExtraBold,
                                softWrap = false,
                                maxLines = 1,
                            )
                        }
                        if (result.isPerfectLesson && result.currentPerfectStreak > 0) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.emerald.copy(alpha = 0.14f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = colors.emerald, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "${result.currentPerfectStreak} Perfect Lesson${if (result.currentPerfectStreak == 1) "" else "s"} in a row! (Best: ${result.bestPerfectStreak})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.emerald,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            // Card 3: Cumulative Chapter Efficiency Circular Ring
            StaggeredStatReveal(visible = revealStage >= 3) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
                    border = BorderStroke(1.dp, colors.emerald.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(72.dp),
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawArc(
                                    color = colors.bgInteractive,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round),
                                )
                                drawArc(
                                    brush = Brush.sweepGradient(listOf(colors.cyan, colors.emerald, colors.cyan)),
                                    startAngle = -90f,
                                    sweepAngle = 360f * efficiencyAnim.value,
                                    useCenter = false,
                                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round),
                                )
                            }
                            Text(
                                text = "${result.chapterEfficiencyPercent}%",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.emerald,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Level $chapterNumber Efficiency: ${result.chapterEfficiencyPercent}%",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Across all ${result.lessonsCompletedInChapter} lesson${if (result.lessonsCompletedInChapter == 1) "" else "s"} completed in Level $chapterNumber so far",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }
            }

            // Card 4: Daily Streak Status
            StaggeredStatReveal(visible = revealStage >= 4) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
                    border = BorderStroke(1.dp, colors.amber.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(colors.amber.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = colors.amber)
                            }
                            Column {
                                Text("Daily Streak", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                Text(
                                    text = "Longest daily streak: ${result.longestStreak}d • Total XP: ${result.totalXp}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                )
                            }
                        }
                        Text(
                            text = "${result.currentStreak}d",
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.amber,
                            fontWeight = FontWeight.ExtraBold,
                            softWrap = false,
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = onContinue,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.emerald,
                    contentColor = colors.bgPrimary,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            ) {
                Text(
                    text = if (result.chapterCompleted) "Celebrate Level $chapterNumber Mastery!" else "Continue Roadmap",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    softWrap = false,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        CelebrationConfettiOverlay(
            triggerKey = result,
            visible = result.isPerfectLesson || result.chapterCompleted,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun StaggeredStatReveal(
    visible: Boolean,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            initialOffsetY = { it / 3 },
            animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
        ) + scaleIn(initialScale = 0.94f) + fadeIn(),
    ) {
        content()
    }
}
