package com.openword.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.openword.app.core.model.EnrollmentDto
import com.openword.app.core.model.UserSummary
import com.openword.app.ui.navigation.MainTab
import com.openword.app.ui.theme.LocalOpenWordColors
import kotlin.math.abs
import kotlin.math.roundToInt

/** Language, animated streak flame, sparkling XP counter, and gifts, on top of the main screens. */
@Composable
fun StatsBar(
    user: UserSummary,
    enrollments: List<EnrollmentDto>,
    activeEnrollment: EnrollmentDto?,
    giftCount: Int,
    onSwitchLanguage: (EnrollmentDto) -> Unit,
    onAddLanguage: () -> Unit,
    onOpenGift: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    var isMenuOpen by remember { mutableStateOf(false) }
    val pulse = rememberInfiniteTransition(label = "stats_pulse")
    val flameBreath by pulse.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(tween(950, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "flame_breath",
    )
    val xpSparkle by pulse.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "xp_sparkle",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.bgElevated.copy(alpha = 0.96f))
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Box {
            Row(
                modifier = Modifier
                    .bouncyClick(label = "Switch language") { isMenuOpen = true }
                    .background(colors.bgInteractive, CircleShape)
                    .border(1.dp, colors.cyan.copy(alpha = 0.35f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = activeEnrollment?.languageName ?: "Language",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.cyan,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(isMenuOpen, onDismissRequest = { isMenuOpen = false }, containerColor = colors.bgElevated) {
                enrollments.forEach { enrollment ->
                    val isCurrent = enrollment.id == activeEnrollment?.id
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "${enrollment.languageName} · Level ${enrollment.currentChapterNumber}",
                                color = if (isCurrent) colors.cyan else colors.textPrimary,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                        onClick = {
                            isMenuOpen = false
                            onSwitchLanguage(enrollment)
                        },
                    )
                }
                HorizontalDivider(color = colors.glassStroke)
                DropdownMenuItem(
                    text = { Text("+ Learn another language", color = colors.amber, fontWeight = FontWeight.SemiBold) },
                    onClick = {
                        isMenuOpen = false
                        onAddLanguage()
                    },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val hasStreak = user.currentStreak > 0
            AnimatedStatPill(
                icon = Icons.Rounded.LocalFireDepartment,
                value = user.currentStreak,
                color = if (hasStreak) colors.amber else colors.textMuted,
                description = "day streak",
                ambientScale = if (hasStreak) flameBreath else 1f,
                glowAlpha = if (hasStreak) 0.16f else 0.0f,
                tiltDeg = if (hasStreak) (flameBreath - 1f) * 60f else 0f,
            )
            AnimatedStatPill(
                icon = Icons.Rounded.AutoAwesome,
                value = user.totalXp,
                color = colors.cyan,
                description = "XP",
                ambientScale = 1f + 0.04f * xpSparkle,
                glowAlpha = 0.11f + 0.06f * xpSparkle,
                tiltDeg = xpSparkle * 12f - 6f,
            )
            if (giftCount > 0) {
                Box(Modifier.bouncyClick(label = "Open a gift", onClick = onOpenGift)) {
                    GiftBox(36.dp, Modifier.pulsing(0.12f))
                    Text(
                        text = "$giftCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .background(colors.coral, CircleShape)
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
}

/** Animated pill counter that breathes subtly and pops + counts up whenever its value grows (Item 7). */
@Composable
private fun AnimatedStatPill(
    icon: ImageVector,
    value: Int,
    color: Color,
    description: String,
    ambientScale: Float,
    glowAlpha: Float,
    tiltDeg: Float,
) {
    val shown by animateIntAsState(value, tween(850, easing = FastOutSlowInEasing), label = "stat_count")
    val hop = remember { Animatable(1f) }
    var before by remember { mutableStateOf(value) }
    LaunchedEffect(value) {
        if (value > before) {
            hop.snapTo(1.42f)
            hop.animateTo(1f, spring(dampingRatio = 0.36f, stiffness = 280f))
        }
        before = value
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = glowAlpha))
            .border(1.dp, color.copy(alpha = (glowAlpha * 2.2f).coerceAtMost(0.45f)), CircleShape)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = color,
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer {
                    val s = ambientScale * hop.value
                    scaleX = s
                    scaleY = s
                    rotationZ = tiltDeg
                },
        )
        Text(
            text = "$shown",
            style = MaterialTheme.typography.titleSmall,
            color = color,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
    }
}

private val MainTab.icon: ImageVector
    get() = when (this) {
        MainTab.LEARN -> Icons.Rounded.School
        MainTab.LEAGUE -> Icons.Rounded.EmojiEvents
        MainTab.COMMUNITY -> Icons.Rounded.Forum
        MainTab.PROFILE -> Icons.Rounded.Person
        MainTab.SETTINGS -> Icons.Rounded.Settings
    }

@Composable
private fun tabColor(tab: MainTab): Color {
    val colors = LocalOpenWordColors.current
    return when (tab) {
        MainTab.LEARN -> colors.cyan
        MainTab.LEAGUE -> colors.amber
        MainTab.COMMUNITY -> colors.emerald
        MainTab.PROFILE -> colors.indigoBright
        MainTab.SETTINGS -> colors.coral
    }
}

/**
 * Liquid Glass Sliding Lens Navigation Bar (Item 11).
 * A translucent frosted-glass capsule glides smoothly across a floating dark dock,
 * stretching subtly with velocity and catching a crisp specular rim highlight while
 * magnifying (1.0f -> 1.15f) and brightening the settled icon.
 */
@Composable
fun MainTabBar(active: MainTab, onSelect: (MainTab) -> Unit) {
    val colors = LocalOpenWordColors.current
    val density = LocalDensity.current
    val tabBounds = remember { mutableStateMapOf<MainTab, Pair<Float, Float>>() } // startX to width

    val targetBounds = tabBounds[active]
    val targetX = targetBounds?.first ?: 0f
    val targetW = targetBounds?.second ?: 0f

    val lensX by animateFloatAsState(
        targetValue = targetX,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "glass_lens_x",
    )
    val lensW by animateFloatAsState(
        targetValue = targetW,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "glass_lens_w",
    )

    // Velocity-proportional horizontal stretch while gliding
    val distance = abs(targetX - lensX)
    val velocityStretch = (distance / 260f).coerceIn(0f, 0.22f)
    val previousX = remember { mutableFloatStateOf(targetX) }
    val scaleX = 1f + velocityStretch
    val scaleY = 1f - velocityStretch * 0.18f
    LaunchedEffect(targetX) { previousX.floatValue = targetX }

    val activeAccent = tabColor(active)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(16.dp, RoundedCornerShape(32.dp), ambientColor = Color.Black, spotColor = activeAccent.copy(alpha = 0.3f))
                .clip(RoundedCornerShape(32.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xE61C243D),
                            Color(0xF2121829),
                        ),
                    ),
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.22f),
                            Color.White.copy(alpha = 0.04f),
                        ),
                    ),
                    shape = RoundedCornerShape(32.dp),
                )
                .padding(horizontal = 6.dp, vertical = 6.dp),
        ) {
            // Sliding frosted-glass capsule lens
            if (lensW > 0f) {
                val widthDp = with(density) { lensW.toDp() }
                Box(
                    modifier = Modifier
                        .offset { IntOffset(lensX.roundToInt(), 0) }
                        .width(widthDp)
                        .height(54.dp)
                        .graphicsLayer {
                            this.scaleX = scaleX
                            this.scaleY = scaleY
                        }
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.16f),
                                    activeAccent.copy(alpha = 0.12f),
                                    Color.White.copy(alpha = 0.06f),
                                ),
                            ),
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.65f),
                                    activeAccent.copy(alpha = 0.55f),
                                    Color.White.copy(alpha = 0.08f),
                                ),
                            ),
                            shape = RoundedCornerShape(26.dp),
                        ),
                )
            }

            // Existing 5 navigation tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MainTab.entries.forEach { tab ->
                    LiquidGlassTabItem(
                        tab = tab,
                        isActive = tab == active,
                        modifier = Modifier
                            .weight(1f)
                            .onGloballyPositioned { coords ->
                                tabBounds[tab] = coords.positionInParent().x to coords.size.width.toFloat()
                            },
                        onClick = { onSelect(tab) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassTabItem(
    tab: MainTab,
    isActive: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val accent = tabColor(tab)
    val tint by animateColorAsState(
        targetValue = if (isActive) accent else colors.textMuted,
        animationSpec = tween(220),
        label = "glass_tab_tint",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isActive) 1.15f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "glass_icon_scale",
    )
    val interactions = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .clickable(
                interactionSource = interactions,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics { selected = isActive },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = tab.label,
            tint = tint,
            modifier = Modifier
                .size(24.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
        )
        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}
