package com.openword.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.openword.app.core.model.EnrollmentDto
import com.openword.app.core.model.UserSummary
import com.openword.app.ui.navigation.MainTab
import com.openword.app.ui.theme.LocalOpenWordColors

/** Language, streak, XP and gifts, on top of the main screens. */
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.bgElevated)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Box {
            Row(
                modifier = Modifier
                    .bouncyClick(label = "Switch language") { isMenuOpen = true }
                    .background(colors.bgInteractive, CircleShape)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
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
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            val hasStreak = user.currentStreak > 0
            Counter(Icons.Rounded.LocalFireDepartment, user.currentStreak, if (hasStreak) colors.amber else colors.textMuted, "day streak")
            Counter(Icons.Rounded.AutoAwesome, user.totalXp, colors.cyan, "XP")
            if (giftCount > 0) {
                Box(Modifier.bouncyClick(label = "Open a gift", onClick = onOpenGift)) {
                    GiftBox(38.dp, Modifier.pulsing(0.12f))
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

/** A number that counts up and hops when it grows. */
@Composable
private fun Counter(icon: ImageVector, value: Int, color: Color, description: String) {
    val shown by animateIntAsState(value, tween(900), label = "counter")
    val hop = remember { Animatable(1f) }
    var before by remember { mutableStateOf(value) }
    LaunchedEffect(value) {
        if (value > before) {
            hop.snapTo(1.45f)
            hop.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 300f))
        }
        before = value
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.semantics(mergeDescendants = true) {},
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = color,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    scaleX = hop.value
                    scaleY = hop.value
                },
        )
        Text("$shown", style = MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.ExtraBold, maxLines = 1)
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

@Composable
fun MainTabBar(active: MainTab, onSelect: (MainTab) -> Unit) {
    val colors = LocalOpenWordColors.current
    Column(Modifier.background(colors.bgElevated)) {
        HorizontalDivider(color = colors.glassStroke)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .selectableGroup(),
        ) {
            MainTab.entries.forEach { tab ->
                TabItem(tab, tab == active, Modifier.weight(1f)) { onSelect(tab) }
            }
        }
    }
}

@Composable
private fun TabItem(tab: MainTab, isActive: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = LocalOpenWordColors.current
    val accent = tabColor(tab)
    val tint by animateColorAsState(if (isActive) accent else colors.textMuted, label = "tab")
    val hop = remember { Animatable(0f) }
    LaunchedEffect(isActive) {
        if (!isActive) return@LaunchedEffect
        hop.snapTo(1f)
        hop.animateTo(0f, spring(dampingRatio = 0.32f, stiffness = 260f))
    }
    Column(
        modifier = modifier
            .bouncyClick(role = Role.Tab, onClick = onClick)
            .semantics { selected = isActive },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            modifier = Modifier
                .background(if (isActive) accent.copy(alpha = 0.18f) else Color.Transparent, RoundedCornerShape(14.dp))
                .padding(horizontal = 16.dp, vertical = 5.dp),
        ) {
            Icon(
                tab.icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier
                    .size(26.dp)
                    .graphicsLayer {
                        translationY = -hop.value * 7.dp.toPx()
                        rotationZ = hop.value * -14f
                    },
            )
        }
        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
