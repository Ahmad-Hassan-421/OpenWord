package com.openword.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openword.app.core.audio.LocalSounds
import com.openword.app.core.audio.Sound
import com.openword.app.core.model.GiftDto
import com.openword.app.core.model.OpenedGiftDto
import com.openword.app.core.model.Rarity
import com.openword.app.ui.art.AtlasMascot
import com.openword.app.ui.art.AtlasMood
import com.openword.app.ui.art.avatarImage
import com.openword.app.ui.art.darker
import com.openword.app.ui.theme.LocalOpenWordColors
import com.openword.app.ui.viewmodel.Celebration
import kotlinx.coroutines.delay

@Composable
fun RarityChip(rarity: Rarity, modifier: Modifier = Modifier) {
    Text(
        text = rarity.label.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = rarity.color,
        fontWeight = FontWeight.ExtraBold,
        modifier = modifier
            .background(rarity.color.copy(alpha = 0.16f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

/** Light rays that turn slowly behind something special. */
@Composable
fun SunRays(color: Color, modifier: Modifier = Modifier) {
    val turn by rememberLoop(14_000)
    Canvas(modifier) {
        val brush = Brush.radialGradient(listOf(color.copy(alpha = 0.42f), color.copy(alpha = 0f)), center, size.minDimension / 2)
        rotate(turn * 360f) {
            repeat(12) { drawArc(brush, startAngle = it * 30f, sweepAngle = 15f, useCenter = true) }
        }
    }
}

/** Covers the screen for a big moment. What is below it cannot be touched. */
@Composable
fun MomentScreen(color: Color, onBack: () -> Unit, content: @Composable () -> Unit) {
    val colors = LocalOpenWordColors.current
    BackHandler(onBack = onBack)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(color.darker(0.72f), colors.bgPrimary)))
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .systemBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { content() }
    }
}

/** The big reveal of a new achievement or avatar, with a way to show it to the community. */
@Composable
fun CelebrationScreen(celebration: Celebration, onShare: () -> Unit, onContinue: () -> Unit) {
    val colors = LocalOpenWordColors.current
    val sounds = LocalSounds.current
    val rarity = when (celebration) {
        is Celebration.Achievement -> celebration.card.rarity
        is Celebration.Avatar -> celebration.card.rarity
    }
    val prize = remember(celebration) { Animatable(0f) }
    LaunchedEffect(celebration) {
        sounds?.play(if (celebration is Celebration.Avatar) Sound.UNLOCK else Sound.ACHIEVEMENT)
        prize.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 140f))
    }
    MomentScreen(rarity.color, onContinue) {
        Text(
            text = if (celebration is Celebration.Avatar) "New avatar!" else "Achievement unlocked!",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.appear(),
        )
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(270.dp)) {
            SunRays(rarity.color, Modifier.fillMaxSize())
            Box(
                Modifier.graphicsLayer {
                    scaleX = prize.value
                    scaleY = prize.value
                    rotationY = (1f - prize.value) * 300f
                },
            ) {
                when (celebration) {
                    is Celebration.Achievement -> AchievementBadge(celebration.card.code, rarity, 150.dp)
                    is Celebration.Avatar -> Image(
                        painter = painterResource(avatarImage(celebration.card.id)),
                        contentDescription = celebration.card.name,
                        modifier = Modifier
                            .size(170.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .border(4.dp, rarity.color, RoundedCornerShape(28.dp))
                            .shine(),
                    )
                }
            }
        }
        val (title, text) = when (celebration) {
            is Celebration.Achievement -> celebration.card.title to celebration.card.description
            is Celebration.Avatar -> celebration.card.name to "You can use it as your profile picture now."
        }
        Text(title, style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary, fontWeight = FontWeight.Bold)
        RarityChip(rarity)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary, textAlign = TextAlign.Center)
        AtlasMascot(AtlasMood.CELEBRATE, 130.dp, Modifier.padding(top = 14.dp))
        TactileButton("Continue", onContinue, color = rarity.color, contentColor = colors.bgPrimary)
        TactileButton("Show it off", onShare, color = colors.bgInteractive, contentColor = colors.textPrimary)
    }
    CelebrationConfettiOverlay(triggerKey = celebration, visible = true)
}

/** A wrapped present. [lid] lifts the lid from 0 to 1. */
@Composable
fun GiftBox(size: Dp, modifier: Modifier = Modifier, lid: Float = 0f) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val red = Color(0xFFE5395F)
        val gold = Color(0xFFFFC53D)
        val round = CornerRadius(w * 0.05f)
        drawRoundRect(red.darker(0.12f), Offset(w * 0.16f, w * 0.44f), Size(w * 0.68f, w * 0.48f), round)
        drawRect(gold, Offset(w * 0.44f, w * 0.44f), Size(w * 0.12f, w * 0.48f))
        translate(left = lid * w * 0.16f, top = -lid * w * 0.3f) {
            rotate(lid * 24f, Offset(w * 0.5f, w * 0.4f)) {
                drawRoundRect(red, Offset(w * 0.1f, w * 0.3f), Size(w * 0.8f, w * 0.17f), round)
                drawRect(gold, Offset(w * 0.44f, w * 0.3f), Size(w * 0.12f, w * 0.17f))
                rotate(-24f, Offset(w * 0.5f, w * 0.28f)) {
                    drawOval(gold, Offset(w * 0.26f, w * 0.15f), Size(w * 0.24f, w * 0.16f))
                    drawOval(red.darker(0.3f), Offset(w * 0.32f, w * 0.19f), Size(w * 0.11f, w * 0.08f))
                }
                rotate(24f, Offset(w * 0.5f, w * 0.28f)) {
                    drawOval(gold, Offset(w * 0.5f, w * 0.15f), Size(w * 0.24f, w * 0.16f))
                    drawOval(red.darker(0.3f), Offset(w * 0.57f, w * 0.19f), Size(w * 0.11f, w * 0.08f))
                }
                drawCircle(gold.darker(0.1f), w * 0.06f, Offset(w * 0.5f, w * 0.27f))
            }
        }
    }
}

/** A gift that shakes until it is tapped and then shows what was inside. */
@Composable
fun GiftScreen(gift: GiftDto, opened: OpenedGiftDto?, isOpening: Boolean, onOpen: () -> Unit, onClose: () -> Unit) {
    val colors = LocalOpenWordColors.current
    val sounds = LocalSounds.current
    val lid = remember { Animatable(0f) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(opened != null) {
        if (opened == null) {
            while (true) {
                for (angle in listOf(-7f, 7f, -5f, 5f, 0f)) shake.animateTo(angle, tween(85))
                delay(900)
            }
        }
        sounds?.play(Sound.GIFT)
        shake.snapTo(0f)
        lid.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 130f))
    }
    MomentScreen(colors.amber, onClose) {
        Text(gift.title, style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary, textAlign = TextAlign.Center)
        Text(gift.reason, style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary, textAlign = TextAlign.Center)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(260.dp)
                .bouncyClick(enabled = opened == null && !isOpening, sound = Sound.POP, label = "Open the gift", onClick = onOpen),
        ) {
            if (opened != null) SunRays(colors.amber, Modifier.fillMaxSize())
            GiftBox(190.dp, Modifier.graphicsLayer { rotationZ = shake.value }, lid.value)
        }
        AnimatedVisibility(
            visible = opened != null,
            enter = scaleIn(spring(0.5f, 200f), initialScale = 0.4f) + fadeIn(),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val prize = opened ?: return@Column
                Text(
                    text = if (prize.kind == "pieces") "+${prize.amount} puzzle pieces" else "+${prize.amount} XP",
                    style = MaterialTheme.typography.displayLarge,
                    color = colors.amber,
                    textAlign = TextAlign.Center,
                )
                prize.puzzle?.let {
                    PuzzleBoard(it.avatarId, it.pieces, Modifier.size(170.dp), piecesBefore = it.piecesBefore)
                    Text(it.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        TactileButton(
            text = if (opened == null) "Open it" else "Continue",
            onClick = if (opened == null) onOpen else onClose,
            isLoading = isOpening,
            color = colors.amber,
        )
    }
    CelebrationConfettiOverlay(triggerKey = opened, visible = opened != null)
}
