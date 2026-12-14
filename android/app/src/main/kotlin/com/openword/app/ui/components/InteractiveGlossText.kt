package com.openword.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.openword.app.core.model.WordGlossDto
import com.openword.app.core.util.ClipboardHelper
import com.openword.app.ui.theme.LocalOpenWordColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractiveGlossText(
    text: String,
    wordBreakdown: List<WordGlossDto>,
    layoutDirection: LayoutDirection = LayoutDirection.Ltr,
    onSpeakWord: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOpenWordColors.current
    val context = LocalContext.current
    val toast = LocalToastController.current
    var selectedGloss by remember(text) { mutableStateOf<WordGlossDto?>(null) }

    val tokens = remember(text) {
        text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    }

    fun findGlossForToken(token: String): WordGlossDto? {
        val cleaned = token.trim().lowercase().replace(Regex("^[¿¡\"'().,!?;:]+|[.,!?;:\"'()]+$"), "")
        return wordBreakdown.firstOrNull { wb ->
            val w = wb.word.trim().lowercase().replace(Regex("^[¿¡\"'().,!?;:]+|[.,!?;:\"'()]+$"), "")
            w == cleaned || w.contains(cleaned) && cleaned.length >= 2 || cleaned.contains(w) && w.length >= 2
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (tokens.size <= 1 && wordBreakdown.isNotEmpty()) {
                    // Single unspaced token (e.g. Japanese/Chinese phrase or single word)
                    val first = wordBreakdown.first()
                    val isSelected = selectedGloss?.word == first.word
                    WordGlossTokenChip(
                        display = text,
                        hasGloss = true,
                        isSelected = isSelected,
                        onClick = {
                            selectedGloss = if (isSelected) null else first
                        },
                    )
                } else {
                    tokens.forEach { token ->
                        val gloss = findGlossForToken(token)
                        val isSelected = gloss != null && selectedGloss?.word == gloss.word
                        WordGlossTokenChip(
                            display = token,
                            hasGloss = gloss != null,
                            isSelected = isSelected,
                            onClick = {
                                if (gloss != null) {
                                    selectedGloss = if (isSelected) null else gloss
                                }
                            },
                        )
                    }
                }
            }
        }

        if (wordBreakdown.isNotEmpty() && selectedGloss == null) {
            Text(
                text = "Tap any underlined word for meaning & audio",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted,
            )
        }

        AnimatedVisibility(
            visible = selectedGloss != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            val active = selectedGloss
            if (active != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.bgInteractive),
                    border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = active.word,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.cyan,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (!active.partOfSpeech.isNullOrBlank()) {
                                    Text(
                                        text = active.partOfSpeech,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.amber,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(colors.amber.copy(alpha = 0.16f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            if (!active.transliteration.isNullOrBlank()) {
                                Text(
                                    text = active.transliteration,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                )
                            }
                            Text(
                                text = active.meaning,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onSpeakWord(active.word) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "Pronounce word",
                                    tint = colors.cyan,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(
                                onClick = {
                                    ClipboardHelper.copy(
                                        context = context,
                                        label = "OpenWord Vocabulary",
                                        text = "${active.word} — ${active.meaning}",
                                        toastController = toast,
                                        feedbackMessage = "Word copied",
                                    )
                                },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy word",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            IconButton(
                                onClick = { selectedGloss = null },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close meaning",
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WordGlossTokenChip(
    display: String,
    hasGloss: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val dashColor = if (isSelected) colors.cyan else colors.cyan.copy(alpha = 0.6f)

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .then(
                if (isSelected) Modifier.background(colors.cyan.copy(alpha = 0.16f)) else Modifier,
            )
            .then(
                if (hasGloss) Modifier.clickable(onClick = onClick) else Modifier,
            )
            .padding(horizontal = 3.dp, vertical = 2.dp)
            .drawBehind {
                if (hasGloss) {
                    val y = size.height
                    drawLine(
                        color = dashColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.6.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 6f), 0f),
                    )
                }
            },
    ) {
        Text(
            text = display,
            style = MaterialTheme.typography.headlineSmall,
            color = if (isSelected) colors.cyan else colors.textPrimary,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
