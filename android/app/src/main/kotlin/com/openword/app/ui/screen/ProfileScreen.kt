package com.openword.app.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.LocalFireDepartment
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.openword.app.core.model.AchievementCardDto
import com.openword.app.core.model.AchievementDto
import com.openword.app.core.model.AvatarCollectionDto
import com.openword.app.core.model.EnrollmentDto
import com.openword.app.core.model.LeagueDto
import com.openword.app.core.model.UserSummary
import com.openword.app.core.util.ClipboardHelper
import com.openword.app.ui.components.FillBar
import com.openword.app.ui.components.LeagueBadge
import com.openword.app.ui.components.LocalToastController
import com.openword.app.ui.components.OpenWordAlertDialog
import com.openword.app.ui.components.OpenWordAvatar
import com.openword.app.ui.components.OpenWordTextField
import com.openword.app.ui.components.PUZZLE_PIECES
import com.openword.app.ui.components.ProfileSkeleton
import com.openword.app.ui.components.PuzzleBoard
import com.openword.app.ui.components.SectionHeading
import com.openword.app.ui.components.SoftCard
import com.openword.app.ui.components.TactileButton
import com.openword.app.ui.components.appear
import com.openword.app.ui.components.bouncyClick
import com.openword.app.ui.components.floating
import com.openword.app.ui.components.leagueColor
import com.openword.app.ui.theme.LocalOpenWordColors

/** Passes what the account actions report to a toast, once. */
@Composable
internal fun AccountToasts(message: String?, error: String?, onShown: () -> Unit) {
    val toast = LocalToastController.current
    LaunchedEffect(message, error) {
        if (message.isNullOrBlank() && error.isNullOrBlank()) return@LaunchedEffect
        if (!error.isNullOrBlank()) toast.showError(error) else toast.showSuccess(message.orEmpty())
        onShown()
    }
}

@Composable
fun ProfileScreen(
    user: UserSummary,
    enrollments: List<EnrollmentDto>,
    league: LeagueDto?,
    achievements: List<AchievementDto>?,
    collection: AvatarCollectionDto?,
    accountMessage: String?,
    accountError: String?,
    onLoad: () -> Unit,
    onClearMessages: () -> Unit,
    onRename: (String) -> Unit,
    onEditAvatar: () -> Unit,
    onOpenAvatars: () -> Unit,
    onOpenAchievements: () -> Unit,
    onOpenLeague: () -> Unit,
    onSwitchLanguage: (EnrollmentDto) -> Unit,
) {
    val colors = LocalOpenWordColors.current
    if (user.id.isBlank()) {
        ProfileSkeleton(modifier = Modifier.background(colors.bgPrimary))
        return
    }
    LaunchedEffect(Unit) { onLoad() }
    AccountToasts(accountMessage, accountError, onClearMessages)
    var isRenaming by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ProfileHeader(user, leagueColor(league?.tier ?: 0), onOpenAvatars, onRename = { isRenaming = true })

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.appear(1), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TactileButton("Edit avatar", onEditAvatar, Modifier.weight(1f), icon = Icons.Rounded.Face)
                TactileButton(
                    text = "Collection",
                    onClick = onOpenAvatars,
                    color = colors.violet,
                    contentColor = Color.White,
                    icon = Icons.Rounded.Extension,
                    modifier = Modifier.weight(1f),
                )
            }

            Column(Modifier.appear(2), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        Icons.Rounded.LocalFireDepartment,
                        "${user.currentStreak}",
                        "Day streak (best ${user.longestStreak})",
                        colors.amber,
                    )
                    StatTile(Icons.Rounded.AutoAwesome, "${user.totalXp}", "Total XP", colors.cyan)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        Icons.Rounded.EmojiEvents,
                        "${user.currentPerfectStreak}",
                        "Perfect in a row (best ${user.bestPerfectStreak})",
                        colors.emerald,
                    )
                    StatTile(Icons.Rounded.Bolt, "${user.bestAnswerStreak}", "Best answer run", colors.coral)
                }
            }

            if (league != null) LeagueCard(league, onOpenLeague)
            PuzzleCard(collection, onOpenAvatars)
            AchievementsCard(achievements, onOpenAchievements)

            SectionHeading("Languages")
            enrollments.forEachIndexed { index, enrollment ->
                LanguageCard(enrollment, Modifier.appear(index)) { onSwitchLanguage(enrollment) }
            }
        }
    }

    if (isRenaming) {
        var name by remember { mutableStateOf(user.displayName) }
        OpenWordAlertDialog(
            title = "Your name",
            confirmText = "Save",
            dismissText = "Cancel",
            icon = Icons.Rounded.Edit,
            confirmEnabled = name.trim().length >= 2,
            onConfirm = {
                isRenaming = false
                onRename(name)
            },
            onDismiss = { isRenaming = false },
            extraContent = {
                OpenWordTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = "Name",
                    supportingText = "At least 2 letters. Everyone can see it.",
                )
            },
        )
    }
}

@Composable
private fun ProfileHeader(user: UserSummary, color: Color, onOpenAvatars: () -> Unit, onRename: () -> Unit) {
    val colors = LocalOpenWordColors.current
    val context = LocalContext.current
    val toast = LocalToastController.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(color.copy(alpha = 0.32f), colors.bgPrimary)))
            .padding(horizontal = 16.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .floating(4f)
                .bouncyClick(label = "Change profile picture", onClick = onOpenAvatars),
        ) {
            OpenWordAvatar(
                avatarUrl = user.avatarUrl,
                contentDescription = "Your profile picture",
                size = 118.dp,
                borderWidth = 4.dp,
                borderColor = color,
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(36.dp)
                    .background(colors.cyan, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Edit, contentDescription = null, tint = colors.bgPrimary, modifier = Modifier.size(20.dp)) }
        }
        Row(
            modifier = Modifier
                .bouncyClick(label = "Change your name", onClick = onRename)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = user.displayName,
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(Icons.Rounded.Edit, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(18.dp))
        }
        Row(
            modifier = Modifier
                .bouncyClick(label = "Copy username") {
                    ClipboardHelper.copy(
                        context = context,
                        label = "OpenWord username",
                        text = "@${user.username}",
                        toastController = toast,
                        feedbackMessage = "Copied @${user.username}",
                    )
                }
                .background(colors.bgInteractive, CircleShape)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("@${user.username}", style = MaterialTheme.typography.labelLarge, color = colors.cyan, fontWeight = FontWeight.Bold)
            Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
private fun LeagueCard(league: LeagueDto, onClick: () -> Unit) {
    val colors = LocalOpenWordColors.current
    val me = league.members.find { it.isMe }
    SoftCard(Modifier.appear(3), borderColor = leagueColor(league.tier).copy(alpha = 0.6f), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LeagueBadge(league.tier, 62.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    text = "${league.name} League",
                    style = MaterialTheme.typography.titleLarge,
                    color = leagueColor(league.tier),
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = if (me == null) "Finish a lesson to join this week's group." else "Place ${me.rank} with ${me.xp} XP this week",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun PuzzleCard(collection: AvatarCollectionDto?, onClick: () -> Unit) {
    val colors = LocalOpenWordColors.current
    val puzzle = collection?.avatars?.find { it.id == collection.currentPuzzleId } ?: return
    SoftCard(Modifier.appear(4), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            PuzzleBoard(puzzle.id, puzzle.pieces, Modifier.size(84.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Your puzzle", style = MaterialTheme.typography.labelLarge, color = colors.violet, fontWeight = FontWeight.Bold)
                Text(puzzle.name, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary, fontWeight = FontWeight.ExtraBold)
                FillBar(puzzle.pieces.toFloat() / PUZZLE_PIECES, colors.violet, Modifier.fillMaxWidth())
                Text(
                    text = "${puzzle.pieces} of $PUZZLE_PIECES pieces. Every new lesson brings one.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun AchievementsCard(achievements: List<AchievementDto>?, onOpen: () -> Unit) {
    val colors = LocalOpenWordColors.current
    val all = achievements ?: return
    val earned = all.filter { it.isUnlocked }.sortedByDescending { it.rarity }
    Column(Modifier.appear(5), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeading("Achievements ${earned.size}/${all.size}", linkText = "See all", onLink = onOpen)
        SoftCard(onClick = onOpen) {
            if (earned.isEmpty()) {
                Text(
                    text = "Nothing yet. Your first lesson earns the first one!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            } else {
                AchievementStrip(earned.take(8).map { AchievementCardDto(it.code, it.title, it.description, it.rarity) })
            }
        }
    }
}

@Composable
private fun LanguageCard(enrollment: EnrollmentDto, modifier: Modifier, onClick: () -> Unit) {
    val colors = LocalOpenWordColors.current
    val accent = if (enrollment.isActive) colors.cyan else colors.glassStroke
    SoftCard(modifier, borderColor = accent, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = enrollment.languageName,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${enrollment.difficulty.replaceFirstChar { it.uppercase() }} • ${enrollment.languageXp} XP",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
            Text(
                text = "Level ${enrollment.currentChapterNumber}",
                style = MaterialTheme.typography.titleMedium,
                color = colors.cyan,
                fontWeight = FontWeight.ExtraBold,
            )
        }
        FillBar(
            enrollment.currentChapterNumber.toFloat() / enrollment.totalChaptersUnlocked.coerceAtLeast(1),
            colors.cyan,
            Modifier.fillMaxWidth(),
        )
    }
}
