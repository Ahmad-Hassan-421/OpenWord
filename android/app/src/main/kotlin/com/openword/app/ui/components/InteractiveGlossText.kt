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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.openword.app.core.model.PhraseGroupDto
import com.openword.app.core.model.SentenceGlossDto
import com.openword.app.core.model.WordGlossDto
import com.openword.app.core.util.ClipboardHelper
import com.openword.app.ui.theme.LocalOpenWordColors

private data class RenderGlossToken(
    val index: Int,
    val display: String,
    val gloss: WordGlossDto?,
    val group: PhraseGroupDto?,
)

@Composable
fun InteractiveGlossText(
    text: String,
    wordBreakdown: List<WordGlossDto>,
    layoutDirection: LayoutDirection = LayoutDirection.Ltr,
    onSpeakWord: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    InteractiveGlossSentence(
        text = text,
        promptGloss = null,
        wordBreakdown = wordBreakdown,
        phraseGroups = emptyList(),
        layoutDirection = layoutDirection,
        onSpeakWord = onSpeakWord,
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractiveGlossSentence(
    text: String,
    promptGloss: SentenceGlossDto? = null,
    wordBreakdown: List<WordGlossDto> = emptyList(),
    phraseGroups: List<PhraseGroupDto> = emptyList(),
    layoutDirection: LayoutDirection = LayoutDirection.Ltr,
    textStyle: TextStyle = MaterialTheme.typography.headlineSmall,
    onSpeakWord: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOpenWordColors.current
    val context = LocalContext.current
    val toast = LocalToastController.current

    val resolvedTokens = remember(promptGloss, wordBreakdown) {
        promptGloss?.tokens?.takeIf { it.isNotEmpty() } ?: wordBreakdown
    }
    val resolvedGroups = remember(promptGloss, phraseGroups) {
        promptGloss?.phraseGroups?.takeIf { it.isNotEmpty() } ?: phraseGroups
    }

    var selectedToken by remember(text) { mutableStateOf<RenderGlossToken?>(null) }

    val renderTokens = remember(text, resolvedTokens, resolvedGroups) {
        val whitespaceTokens = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }

        fun cleanToken(value: String): String {
            return value.trim().lowercase().replace(Regex("^[¿¡\"'().,!?;:۔،]+|[.,!?;:\"'()۔،]+$"), "")
        }

        fun findGloss(idx: Int, display: String): WordGlossDto? {
            val cleaned = cleanToken(display)
            val byIndex = resolvedTokens.firstOrNull { it.index == idx }
            if (byIndex != null) {
                val wbClean = cleanToken(byIndex.word)
                if (wbClean == cleaned || wbClean.contains(cleaned) || cleaned.contains(wbClean)) {
                    return byIndex
                }
            }
            return resolvedTokens.firstOrNull { wb ->
                val w = cleanToken(wb.word)
                w == cleaned || (cleaned.length >= 2 && w.contains(cleaned)) || (w.length >= 2 && cleaned.contains(w))
            }
        }

        fun findGroup(idx: Int, gloss: WordGlossDto?): PhraseGroupDto? {
            val groupId = gloss?.phraseGroupId
            if (!groupId.isNullOrBlank()) {
                resolvedGroups.firstOrNull { it.id == groupId }?.let { return it }
            }
            val tokenIndex = gloss?.index ?: idx
            return resolvedGroups.firstOrNull { tokenIndex in it.tokenIndices }
        }

        if (whitespaceTokens.size <= 1 && resolvedTokens.size > 1) {
            // Unspaced scripts (Japanese / Mandarin): render gloss tokens individually
            resolvedTokens.mapIndexed { idx, gloss ->
                RenderGlossToken(
                    index = idx,
                    display = gloss.word,
                    gloss = gloss,
                    group = findGroup(idx, gloss),
                )
            }
        } else if (whitespaceTokens.size <= 1 && resolvedTokens.size == 1) {
            val first = resolvedTokens.first()
            listOf(
                RenderGlossToken(
                    index = 0,
                    display = text,
                    gloss = first,
                    group = findGroup(0, first),
                ),
            )
        } else {
            whitespaceTokens.mapIndexed { idx, display ->
                val gloss = findGloss(idx, display)
                RenderGlossToken(
                    index = idx,
                    display = display,
                    gloss = gloss,
                    group = findGroup(idx, gloss),
                )
            }
        }
    }

    val activeSelection = selectedToken
    val activeGroup = activeSelection?.group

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
                renderTokens.forEach { tok ->
                    val isWordSelected = activeSelection?.index == tok.index
                    val isInActiveGroup = activeGroup != null && tok.group?.id == activeGroup.id
                    val isPartOfAnyPhraseGroup = tok.group != null
                    val hasGloss = tok.gloss != null || tok.group != null

                    WordGlossTokenChip(
                        display = tok.display,
                        hasGloss = hasGloss,
                        isSelected = isWordSelected || isInActiveGroup,
                        isPhraseHighlighted = isInActiveGroup,
                        hasPhraseGroupHint = isPartOfAnyPhraseGroup,
                        textStyle = textStyle,
                        onClick = {
                            if (hasGloss) {
                                selectedToken = if (isWordSelected) null else tok
                            }
                        },
                    )
                }
            }
        }

        if (resolvedTokens.isNotEmpty() && activeSelection == null) {
            Text(
                text = if (resolvedGroups.isNotEmpty()) {
                    "Tap any underlined word or glowing phrase for meaning & audio"
                } else {
                    "Tap any underlined word for meaning & audio"
                },
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted,
            )
        }

        AnimatedVisibility(
            visible = activeSelection != null && (activeSelection.gloss != null || activeGroup != null),
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            if (activeSelection != null) {
                val singleGloss = activeSelection.gloss
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.bgInteractive),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (activeGroup != null) colors.indigo.copy(alpha = 0.85f) else colors.cyan.copy(alpha = 0.65f),
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (activeGroup != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "PHRASE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.cyan,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(colors.cyan.copy(alpha = 0.16f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                        Text(
                                            text = activeGroup.phraseText,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = activeGroup.combinedMeaning,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.cyan,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (!activeGroup.literalNote.isNullOrBlank()) {
                                        Text(
                                            text = activeGroup.literalNote,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary,
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onSpeakWord(activeGroup.phraseText) },
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                            contentDescription = "Pronounce phrase",
                                            tint = colors.cyan,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            ClipboardHelper.copy(
                                                context = context,
                                                label = "OpenWord Phrase",
                                                text = "${activeGroup.phraseText} — ${activeGroup.combinedMeaning}",
                                                toastController = toast,
                                                feedbackMessage = "Phrase copied",
                                            )
                                        },
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "Copy phrase",
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { selectedToken = null },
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

                        if (activeGroup != null && singleGloss != null) {
                            HorizontalDivider(color = colors.glassStroke)
                        }

                        if (singleGloss != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = singleGloss.word,
                                            style = if (activeGroup != null) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                                            color = if (activeGroup != null) colors.textPrimary else colors.cyan,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (!singleGloss.partOfSpeech.isNullOrBlank()) {
                                            Text(
                                                text = singleGloss.partOfSpeech,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.amber,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(colors.amber.copy(alpha = 0.16f))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    if (!singleGloss.transliteration.isNullOrBlank()) {
                                        Text(
                                            text = singleGloss.transliteration,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary,
                                        )
                                    }
                                    Text(
                                        text = singleGloss.meaning,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textPrimary,
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onSpeakWord(singleGloss.word) },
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
                                                text = "${singleGloss.word} — ${singleGloss.meaning}",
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
                                    if (activeGroup == null) {
                                        IconButton(
                                            onClick = { selectedToken = null },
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
        }
    }
}

@Composable
private fun WordGlossTokenChip(
    display: String,
    hasGloss: Boolean,
    isSelected: Boolean,
    isPhraseHighlighted: Boolean,
    hasPhraseGroupHint: Boolean,
    textStyle: TextStyle,
    onClick: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val dashColor = when {
        isPhraseHighlighted -> colors.cyan
        isSelected -> colors.cyan
        hasPhraseGroupHint -> colors.indigo.copy(alpha = 0.9f)
        else -> colors.cyan.copy(alpha = 0.6f)
    }

    val backgroundModifier = when {
        isPhraseHighlighted -> Modifier
            .background(
                Brush.horizontalGradient(
                    listOf(colors.indigo.copy(alpha = 0.34f), colors.cyan.copy(alpha = 0.22f)),
                ),
            )
            .border(1.dp, colors.cyan.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
        isSelected -> Modifier
            .background(colors.cyan.copy(alpha = 0.18f))
            .border(1.dp, colors.cyan.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
        hasPhraseGroupHint -> Modifier.background(colors.indigo.copy(alpha = 0.10f))
        else -> Modifier.background(Color.Transparent)
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .then(backgroundModifier)
            .then(if (hasGloss) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .drawBehind {
                if (hasGloss && !isPhraseHighlighted) {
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
            style = textStyle,
            color = if (isSelected || isPhraseHighlighted) colors.cyan else colors.textPrimary,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
