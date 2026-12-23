package com.openword.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openword.app.core.progress.DailyQuest
import com.openword.app.ui.theme.LocalOpenWordColors

/** A rounded bar that fills to [fraction]. */
@Composable
fun FillBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 10.dp) {
    val colors = LocalOpenWordColors.current
    var target by rememberSaveable { mutableStateOf(0f) }
    LaunchedEffect(fraction) { target = fraction.coerceIn(0f, 1f) }
    val shown by animateFloatAsState(target, tween(700), label = "fill")
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(colors.bgInteractive),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(shown)
                .clip(RoundedCornerShape(50))
                .background(color),
        )
    }
}

/** Today's quests. The first one is the daily XP goal. */
@Composable
fun DailyQuestsCard(quests: List<DailyQuest>, modifier: Modifier = Modifier) {
    val colors = LocalOpenWordColors.current
    val done = quests.count { it.isDone }
    val allDone = done == quests.size
    Card(
        colors = CardDefaults.cardColors(containerColor = colors.bgElevated.copy(alpha = 0.92f)),
        border = BorderStroke(1.dp, if (allDone) colors.emerald.copy(alpha = 0.6f) else colors.glassStroke),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (allDone) "All daily quests done!" else "Daily quests",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "$done/${quests.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (allDone) colors.emerald else colors.textSecondary,
                )
            }
            quests.forEach { quest ->
                val accent = if (quest.isDone) colors.emerald else colors.amber
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = if (quest.isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (quest.isDone) "Done" else "Not done yet",
                        tint = accent,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row {
                            Text(
                                text = quest.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${quest.progress.coerceAtMost(quest.target)}/${quest.target}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary,
                            )
                        }
                        FillBar(quest.fraction, accent, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}
