package com.openword.app.ui.screen

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.openword.app.core.model.AchievementCardDto
import com.openword.app.core.model.PlayerDto
import com.openword.app.ui.art.avatarImage
import com.openword.app.ui.components.AchievementBadge
import com.openword.app.ui.components.LeagueBadge
import com.openword.app.ui.components.OpenWordAvatar
import com.openword.app.ui.components.SectionHeading
import com.openword.app.ui.components.appear
import com.openword.app.ui.components.leagueColor
import com.openword.app.ui.theme.LocalOpenWordColors

/** What everyone can see of a learner. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSheet(player: PlayerDto, onDismiss: () -> Unit) {
    val colors = LocalOpenWordColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.bgElevated,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OpenWordAvatar(
                player.avatarUrl,
                contentDescription = "",
                size = 112.dp,
                borderWidth = 4.dp,
                borderColor = leagueColor(player.leagueTier),
                modifier = Modifier.appear(),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(player.displayName, style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary, fontWeight = FontWeight.ExtraBold)
                Text("@${player.username}", style = MaterialTheme.typography.bodyMedium, color = colors.cyan)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LeagueBadge(player.leagueTier, 36.dp)
                Text("${player.leagueName} League", style = MaterialTheme.typography.titleMedium, color = leagueColor(player.leagueTier))
            }
            Row(Modifier.appear(1), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(Icons.Rounded.LocalFireDepartment, "${player.currentStreak}", "Day streak", colors.amber)
                StatTile(Icons.Rounded.AutoAwesome, "${player.totalXp}", "XP", colors.cyan)
                StatTile(Icons.Rounded.School, "${player.lessonsCompleted}", "Lessons", colors.emerald)
            }
            if (player.languages.isNotEmpty()) {
                SectionHeading("Languages")
                player.languages.forEach { language ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(language.name, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary, modifier = Modifier.weight(1f))
                        Text(
                            "Level ${language.chapterNumber} · ${language.xp} XP",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                }
            }
            if (player.achievements.isNotEmpty()) {
                SectionHeading("Achievements (${player.achievements.size})")
                AchievementStrip(player.achievements)
            }
            if (player.avatarIds.isNotEmpty()) {
                SectionHeading("Avatars (${player.avatarIds.size})")
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    player.avatarIds.forEach {
                        Image(
                            painterResource(avatarImage(it)),
                            contentDescription = null,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(16.dp)),
                        )
                    }
                }
            }
        }
    }
}

/** Unlocked achievements side by side, the rarest first. */
@Composable
fun AchievementStrip(achievements: List<AchievementCardDto>) {
    val colors = LocalOpenWordColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        achievements.sortedByDescending { it.rarity }.forEachIndexed { index, item ->
            Column(
                Modifier
                    .width(84.dp)
                    .appear(index),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AchievementBadge(item.code, item.rarity, 68.dp)
                Text(
                    item.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
        }
    }
}

@Composable
fun RowScope.StatTile(icon: ImageVector, value: String, label: String, color: Color) {
    val colors = LocalOpenWordColors.current
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .weight(1f)
            .background(color.copy(alpha = 0.12f), shape)
            .border(1.5.dp, color.copy(alpha = 0.4f), shape)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(26.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary, maxLines = 1)
    }
}
