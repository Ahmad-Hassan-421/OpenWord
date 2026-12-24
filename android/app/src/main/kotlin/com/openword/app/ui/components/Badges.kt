package com.openword.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Hiking
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import com.openword.app.core.model.Rarity
import com.openword.app.ui.art.darker
import com.openword.app.ui.art.lighter
import com.openword.app.ui.theme.LocalOpenWordColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val Rarity.color: Color
    get() = when (this) {
        Rarity.COMMON -> Color(0xFF7FA3C7)
        Rarity.UNCOMMON -> Color(0xFF2CCB74)
        Rarity.RARE -> Color(0xFF3E9BFF)
        Rarity.EPIC -> Color(0xFFA66BFF)
        Rarity.LEGENDARY -> Color(0xFFFFB521)
    }

/** From Bronze to Diamond. */
private val LEAGUE_COLORS = listOf(
    Color(0xFFCD7F45),
    Color(0xFFB9C6D8),
    Color(0xFFFFC53D),
    Color(0xFF3B82F6),
    Color(0xFFE5395F),
    Color(0xFF10B981),
    Color(0xFF6FE3FF),
)

fun leagueColor(tier: Int): Color = LEAGUE_COLORS[tier.coerceIn(LEAGUE_COLORS.indices)]

private fun iconOf(code: String): ImageVector = when (code.substringBefore('_')) {
    "first" -> if (code == "first_post") Icons.Rounded.Campaign else Icons.Rounded.Hiking
    "lessons" -> Icons.Rounded.School
    "chapter" -> Icons.Rounded.Map
    "streak" -> Icons.Rounded.LocalFireDepartment
    "perfect" -> Icons.Rounded.Star
    "combo" -> Icons.Rounded.Bolt
    "avatars" -> Icons.Rounded.Extension
    "league" -> Icons.Rounded.EmojiEvents
    "languages" -> Icons.Rounded.Translate
    "likes" -> Icons.Rounded.Favorite
    else -> Icons.Rounded.AutoAwesome
}

private fun DrawScope.polygon(corners: Int, radius: Float, turn: Float = -90f) = Path().apply {
    repeat(corners) {
        val angle = (turn + it * 360f / corners) * PI.toFloat() / 180f
        val point = Offset(center.x + radius * cos(angle), center.y + radius * sin(angle))
        if (it == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
    }
    close()
}

/** The medal of an achievement. Its colour is the rarity, a locked one is grey, the rarest ones shine. */
@Composable
fun AchievementBadge(code: String, rarity: Rarity, size: Dp, modifier: Modifier = Modifier, isUnlocked: Boolean = true) {
    val colors = LocalOpenWordColors.current
    val base = if (isUnlocked) rarity.color else colors.bgInteractive.lighter(0.08f)
    Box(
        modifier = modifier
            .size(size)
            .shine(enabled = isUnlocked && rarity >= Rarity.RARE),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = this.size.minDimension / 2f
            val round = PathEffect.cornerPathEffect(radius * 0.3f)
            fun hexagon(scale: Float, brush: Brush) {
                drawPath(polygon(6, radius * scale), brush, style = Stroke(radius * 0.18f, pathEffect = round))
                drawPath(polygon(6, radius * scale), brush)
            }
            hexagon(0.86f, Brush.verticalGradient(listOf(base.darker(0.2f), base.darker(0.45f))))
            hexagon(0.72f, Brush.verticalGradient(listOf(base.lighter(0.25f), base)))
            drawCircle(Color.White.copy(alpha = 0.16f), radius * 0.5f)
        }
        Icon(
            imageVector = iconOf(code),
            contentDescription = null,
            tint = if (isUnlocked) Color.White else colors.textMuted,
            modifier = Modifier.size(size * 0.44f),
        )
    }
}

/** The shield of a league with its gem. */
@Composable
fun LeagueBadge(tier: Int, size: Dp, modifier: Modifier = Modifier, isReached: Boolean = true) {
    val colors = LocalOpenWordColors.current
    val base = if (isReached) leagueColor(tier) else colors.bgInteractive.lighter(0.08f)
    Canvas(modifier.size(size).shine(enabled = isReached && tier >= 2)) {
        val w = this.size.width
        val h = this.size.height
        val shield = Path().apply {
            moveTo(w * 0.5f, h * 0.04f)
            cubicTo(w * 0.64f, h * 0.14f, w * 0.8f, h * 0.16f, w * 0.92f, h * 0.16f)
            cubicTo(w * 0.96f, h * 0.56f, w * 0.84f, h * 0.84f, w * 0.5f, h * 0.97f)
            cubicTo(w * 0.16f, h * 0.84f, w * 0.04f, h * 0.56f, w * 0.08f, h * 0.16f)
            cubicTo(w * 0.2f, h * 0.16f, w * 0.36f, h * 0.14f, w * 0.5f, h * 0.04f)
            close()
        }
        drawPath(shield, Brush.verticalGradient(listOf(base.darker(0.15f), base.darker(0.5f))))
        scale(0.84f) { drawPath(shield, Brush.verticalGradient(listOf(base.lighter(0.35f), base, base.darker(0.18f)))) }
        // Higher leagues have a gem with more sides.
        val gem = polygon(tier.coerceIn(0, 6) + 4, w * 0.21f)
        drawPath(gem, Color.White.copy(alpha = if (isReached) 0.92f else 0.25f))
        scale(0.72f) { drawPath(gem, Brush.linearGradient(listOf(base.lighter(0.55f), base.darker(0.1f)))) }
        drawOval(Color.White.copy(alpha = 0.22f), Offset(w * 0.2f, h * 0.2f), Size(w * 0.22f, h * 0.12f))
    }
}
