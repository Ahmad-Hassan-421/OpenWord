package com.openword.app.ui.components

import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.openword.app.core.audio.LocalSounds
import com.openword.app.core.audio.Sound
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.openword.app.ui.theme.LocalOpenWordColors

/** The darker side of a raised control in [color]. */
fun Color.edge(): Color = lerp(this, Color.Black, 0.36f)

/** A raised surface that sinks onto its own edge while it is pressed. */
@Composable
fun TactileSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color,
    edgeColor: Color,
    borderColor: Color = Color.Transparent,
    borderWidth: Dp = 1.5.dp,
    shape: Shape = RoundedCornerShape(16.dp),
    depth: Dp = 4.dp,
    role: Role = Role.Button,
    contentAlignment: Alignment = Alignment.Center,
    sound: Sound? = Sound.TAP,
    content: @Composable BoxScope.() -> Unit,
) {
    val sounds = LocalSounds.current
    val haptics = LocalHapticFeedback.current
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val sink by animateDpAsState(
        targetValue = if (pressed) depth else 0.dp,
        animationSpec = if (pressed) snap() else spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "sink",
    )
    Box(
        modifier = modifier
            .clickable(
                interactionSource = interactions,
                indication = null,
                enabled = enabled,
                role = role,
                onClick = {
                    sound?.let { sounds?.play(it) }
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .drawBehind {
                val drop = depth.toPx()
                val face = Size(size.width, size.height - drop)
                translate(top = drop) {
                    drawOutline(shape.createOutline(face, layoutDirection, this), edgeColor)
                }
            }
            .padding(bottom = depth),
        propagateMinConstraints = true,
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(0, sink.coerceIn(0.dp, depth).roundToPx()) }
                .clip(shape)
                .background(color)
                .border(borderWidth, borderColor, shape),
            contentAlignment = contentAlignment,
            content = content,
        )
    }
}

/** The main action of a screen. */
@Composable
fun TactileButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    color: Color = LocalOpenWordColors.current.cyan,
    contentColor: Color = LocalOpenWordColors.current.bgPrimary,
    icon: ImageVector? = null,
    sound: Sound? = Sound.TAP,
) {
    val colors = LocalOpenWordColors.current
    val isActive = enabled || isLoading
    val face = if (isActive) color else colors.bgInteractive
    val ink = if (isActive) contentColor else colors.textMuted
    TactileSurface(
        onClick = onClick,
        enabled = enabled && !isLoading,
        color = face,
        edgeColor = face.edge(),
        sound = sound,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ink, strokeWidth = 2.dp)
            } else if (icon != null) {
                Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                color = ink,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
