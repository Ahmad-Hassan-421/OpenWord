package com.openword.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.openword.app.R
import com.openword.app.core.model.EnrollmentDto
import com.openword.app.core.model.UserSummary
import com.openword.app.ui.navigation.TopNavTab
import com.openword.app.ui.theme.LocalOpenWordColors

@Composable
fun OpenWordTopBar(
    user: UserSummary,
    activeTab: TopNavTab?,
    enrollments: List<EnrollmentDto>,
    activeEnrollment: EnrollmentDto?,
    onProfileClick: () -> Unit,
    onTabSelected: (TopNavTab) -> Unit,
    onSwitchLanguage: (EnrollmentDto) -> Unit,
    onAddLanguageClick: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    var showLanguageMenu by remember { mutableStateOf(false) }

    Surface(
        color = colors.bgElevated.copy(alpha = 0.96f),
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding(),
        ) {
            // Top Row: Top-Left Profile Trigger + Top-Right Status Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Top-Left Corner (Required): Circular Avatar + Display Name
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.bgInteractive)
                        .border(1.dp, colors.glassStroke, RoundedCornerShape(999.dp))
                        .clickable(onClick = onProfileClick)
                        .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!user.avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = user.avatarUrl,
                            contentDescription = "Profile Avatar",
                            placeholder = painterResource(id = R.drawable.ic_default_avatar),
                            error = painterResource(id = R.drawable.ic_default_avatar),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape),
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.ic_default_avatar),
                            contentDescription = "Default Profile Avatar",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape),
                        )
                    }

                    Text(
                        text = user.displayName.ifBlank { "Learner" },
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(82.dp),
                    )
                }

                // Top-Right Compact Status Bar: Language Switcher + Streak + XP + Hearts
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Active Language Pill Switcher
                    Box {
                        Surface(
                            color = colors.bgInteractive,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.45f)),
                            modifier = Modifier.clickable { showLanguageMenu = true },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = (activeEnrollment?.languageCode ?: "en").uppercase(),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.cyan,
                                    fontWeight = FontWeight.Bold,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Switch Language",
                                    tint = colors.cyan,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showLanguageMenu,
                            onDismissRequest = { showLanguageMenu = false },
                            containerColor = colors.bgElevated,
                        ) {
                            enrollments.forEach { enrollment ->
                                val isCurrent = enrollment.id == activeEnrollment?.id
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = enrollment.languageName,
                                                color = if (isCurrent) colors.cyan else colors.textPrimary,
                                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                            )
                                            Text(
                                                text = "Lvl ${enrollment.currentChapterNumber}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.textSecondary,
                                            )
                                        }
                                    },
                                    onClick = {
                                        showLanguageMenu = false
                                        onSwitchLanguage(enrollment)
                                    },
                                )
                            }
                            HorizontalDivider(color = colors.glassStroke)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "+ Learn Another Language",
                                        color = colors.amber,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                },
                                onClick = {
                                    showLanguageMenu = false
                                    onAddLanguageClick()
                                },
                            )
                        }
                    }

                    // Streak Flame Pill
                    StatusCounterPill(
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = "Streak",
                                tint = if (user.currentStreak > 0) colors.amber else colors.textMuted,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        value = user.currentStreak.toString(),
                        accent = if (user.currentStreak > 0) colors.amber else colors.textMuted,
                    )

                    // XP Pill
                    StatusCounterPill(
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "XP",
                                tint = colors.cyan,
                                modifier = Modifier.size(15.dp),
                            )
                        },
                        value = user.totalXp.toString(),
                        accent = colors.cyan,
                    )

                    // Hearts Pill
                    StatusCounterPill(
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = "Hearts",
                                tint = colors.coral,
                                modifier = Modifier.size(15.dp),
                            )
                        },
                        value = user.hearts.toString(),
                        accent = colors.coral,
                    )
                }
            }

            // Adaptive Scrollable Top Tab Strip: Learn | Friends | Settings | (Admin)
            val tabs = buildList {
                add(TopNavTab.LEARN)
                add(TopNavTab.FRIENDS)
                add(TopNavTab.SETTINGS)
                if (user.isAdmin) add(TopNavTab.ADMIN)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { tab ->
                    val selected = tab == activeTab
                    val tabIcon = when (tab) {
                        TopNavTab.LEARN -> Icons.Rounded.School
                        TopNavTab.FRIENDS -> Icons.Rounded.GroupAdd
                        TopNavTab.SETTINGS -> Icons.Rounded.Settings
                        TopNavTab.ADMIN -> Icons.Rounded.AdminPanelSettings
                    }
                    val pillBrush = if (selected) {
                        Brush.horizontalGradient(listOf(colors.indigo, colors.cyan.copy(alpha = 0.85f)))
                    } else {
                        Brush.horizontalGradient(listOf(colors.bgInteractive, colors.bgInteractive))
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(pillBrush)
                            .border(
                                width = 1.dp,
                                color = if (selected) colors.cyan.copy(alpha = 0.7f) else colors.glassStroke,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable { onTabSelected(tab) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = tabIcon,
                                contentDescription = tab.label,
                                tint = if (selected) Color.White else colors.textSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) Color.White else colors.textSecondary,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.glassStroke.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun StatusCounterPill(
    icon: @Composable () -> Unit,
    value: String,
    accent: Color,
) {
    val colors = LocalOpenWordColors.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(colors.bgInteractive)
            .border(1.dp, colors.glassStroke, RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        icon()
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = accent,
            fontWeight = FontWeight.Bold,
        )
    }
}
