package com.openword.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.openword.app.core.audio.Sound
import com.openword.app.ui.theme.LocalOpenWordColors

enum class AnswerMark { IDLE, SELECTED, CORRECT, WRONG }

@Composable
private fun AnswerMark.accent(): Color {
    val colors = LocalOpenWordColors.current
    return when (this) {
        AnswerMark.IDLE -> colors.glassStroke
        AnswerMark.SELECTED -> colors.cyan
        AnswerMark.CORRECT -> colors.emerald
        AnswerMark.WRONG -> colors.coral
    }
}

/** A side-to-side shake that plays each time [active] becomes true. */
@Composable
private fun shakeOffset(active: Boolean): Animatable<Float, *> {
    val offset = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            for (target in listOf(-14f, 14f, -10f, 10f, -5f)) offset.animateTo(target, tween(45))
        }
        offset.animateTo(0f, tween(45))
    }
    return offset
}

@Composable
private fun AnswerTile(
    mark: AnswerMark,
    enabled: Boolean,
    onClick: () -> Unit,
    contentAlignment: Alignment,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val accent by animateColorAsState(mark.accent(), tween(160), label = "answer_accent")
    val tint = if (mark == AnswerMark.IDLE) 0f else 0.16f
    val shake = shakeOffset(mark == AnswerMark.WRONG)
    TactileSurface(
        onClick = onClick,
        enabled = enabled,
        color = accent.copy(alpha = tint).compositeOver(colors.bgElevated),
        edgeColor = accent.edge(),
        borderColor = accent,
        sound = Sound.TAP,
        contentAlignment = contentAlignment,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { translationX = shake.value },
        content = { content() },
    )
}

/** One choice of a multiple choice question. */
@Composable
fun OptionTile(
    text: String,
    mark: AnswerMark,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    AnswerTile(mark, enabled, onClick, Alignment.CenterStart) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = text,
                textAlign = if (isRightToLeft(text)) TextAlign.Right else TextAlign.Left,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            if (mark == AnswerMark.CORRECT || mark == AnswerMark.WRONG) {
                Icon(
                    imageVector = if (mark == AnswerMark.CORRECT) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                    contentDescription = if (mark == AnswerMark.CORRECT) "Correct answer" else "Wrong answer",
                    tint = mark.accent(),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/** One half of a pair in a matching question. A matched tile fades back. */
@Composable
fun MatchTile(
    text: String,
    mark: AnswerMark,
    onClick: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val isMatched = mark == AnswerMark.CORRECT
    AnswerTile(
        mark = mark,
        enabled = !isMatched,
        onClick = onClick,
        contentAlignment = Alignment.Center,
        modifier = Modifier.graphicsLayer { alpha = if (isMatched) 0.55f else 1f },
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = 52.dp)
                .padding(horizontal = 10.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isMatched) colors.emerald else colors.textPrimary,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** A word to build a sentence with. A used word leaves an empty slot, so the others stay in place. */
@Composable
fun WordChip(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    isUsed: Boolean = false,
    popIn: Boolean = false,
) {
    val colors = LocalOpenWordColors.current
    val scale = remember { Animatable(if (popIn) 0.8f else 1f) }
    LaunchedEffect(Unit) {
        scale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
    }
    TactileSurface(
        onClick = onClick,
        enabled = enabled && !isUsed,
        color = if (isUsed) colors.bgElevated else colors.bgInteractive,
        edgeColor = if (isUsed) colors.bgElevated else colors.glassStroke.edge(),
        borderColor = if (isUsed) Color.Transparent else colors.glassStroke,
        shape = RoundedCornerShape(12.dp),
        depth = 3.dp,
        sound = Sound.TAP,
        modifier = Modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        },
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (isUsed) Color.Transparent else colors.textPrimary,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

/** Whether [text] starts in a script that is read from right to left, whatever the course language is. */
internal fun isRightToLeft(text: String): Boolean {
    val first = text.firstOrNull { it.isLetter() } ?: return false
    val direction = Character.getDirectionality(first)
    return direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT || direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
}
