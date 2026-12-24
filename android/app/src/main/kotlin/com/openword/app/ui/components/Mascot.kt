package com.openword.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openword.app.ui.art.AtlasMascot
import com.openword.app.ui.art.AtlasMood
import com.openword.app.ui.theme.LocalOpenWordColors

/** A bubble whose tail points left, at Atlas standing beside it. */
private val BubbleShape = GenericShape { size, _ ->
    val tail = size.height.coerceAtMost(60f) * 0.32f
    addRoundRect(RoundRect(tail, 0f, size.width, size.height, CornerRadius(size.height.coerceAtMost(110f) * 0.36f)))
    val middle = size.height * 0.55f
    moveTo(tail + 1f, middle - tail)
    lineTo(0f, middle)
    lineTo(tail + 1f, middle + tail * 0.8f)
    close()
}

@Composable
fun SpeechBubble(text: String, modifier: Modifier = Modifier) {
    val colors = LocalOpenWordColors.current
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (scaleIn(spring(0.55f, 420f), initialScale = 0.8f) + fadeIn()) togetherWith fadeOut()
        },
        label = "bubble",
        modifier = modifier,
    ) { shown ->
        Box(Modifier.background(colors.bgInteractive, BubbleShape)) {
            Text(
                text = shown,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            )
        }
    }
}

/** Atlas on the left with a bubble that can hold anything, such as the sentence of a question. */
@Composable
fun AtlasAsks(mood: AtlasMood, modifier: Modifier = Modifier, height: Dp = 116.dp, content: @Composable () -> Unit) {
    val colors = LocalOpenWordColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        AtlasMascot(mood, height)
        Column(
            modifier = Modifier
                .weight(1f)
                .background(colors.bgInteractive, BubbleShape)
                .padding(start = 26.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) { content() }
    }
}

/** Atlas on the left saying [text]. */
@Composable
fun AtlasSays(mood: AtlasMood, text: String, modifier: Modifier = Modifier, height: Dp = 120.dp) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AtlasMascot(mood, height)
        SpeechBubble(text, Modifier.weight(1f))
    }
}

/** Fills an empty place or explains a problem, with Atlas and an optional button. */
@Composable
fun AtlasMessage(
    mood: AtlasMood,
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    val colors = LocalOpenWordColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AtlasMascot(mood, 170.dp)
        Text(title, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary, textAlign = TextAlign.Center)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary, textAlign = TextAlign.Center)
        if (actionLabel != null) TactileButton(actionLabel, onAction, Modifier.padding(top = 8.dp))
    }
}
