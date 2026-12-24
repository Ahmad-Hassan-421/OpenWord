package com.openword.app.ui.screen

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.openword.app.core.audio.LocalSounds
import com.openword.app.core.audio.Sound
import com.openword.app.core.model.LeagueDto
import com.openword.app.core.model.LeagueMemberDto
import com.openword.app.core.model.LeagueResultDto
import com.openword.app.ui.art.AtlasMascot
import com.openword.app.ui.art.AtlasMood
import com.openword.app.ui.art.avatarImage
import com.openword.app.ui.components.AtlasMessage
import com.openword.app.ui.components.CelebrationConfettiOverlay
import com.openword.app.ui.components.FillBar
import com.openword.app.ui.components.LeagueBadge
import com.openword.app.ui.components.ListRowSkeleton
import com.openword.app.ui.components.MomentScreen
import com.openword.app.ui.components.OpenWordAvatar
import com.openword.app.ui.components.SoftCard
import com.openword.app.ui.components.SunRays
import com.openword.app.ui.components.TactileButton
import com.openword.app.ui.components.appear
import com.openword.app.ui.components.bouncyClick
import com.openword.app.ui.components.floating
import com.openword.app.ui.components.leagueColor
import com.openword.app.ui.theme.LocalOpenWordColors
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant

@Composable
fun LeagueScreen(
    league: LeagueDto?,
    errorMessage: String?,
    onLoad: () -> Unit,
    onOpenPlayer: (String) -> Unit,
    onShare: (LeagueDto) -> Unit,
    onStartLearning: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    LaunchedEffect(Unit) { onLoad() }
    if (league == null) {
        if (errorMessage != null) {
            AtlasMessage(AtlasMood.SAD, "The league didn't load", errorMessage, actionLabel = "Try again", onAction = onLoad)
        } else {
            Box(Modifier.padding(16.dp)) { ListRowSkeleton(count = 7) }
        }
        return
    }
    val me = league.members.find { it.isMe }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { LeagueHeader(league) }
        item { GoalCard(league, me, onShare = { onShare(league) }) }
        if (league.members.isEmpty()) {
            item {
                AtlasMessage(
                    mood = AtlasMood.WELCOME,
                    title = "Join this week's group",
                    text = "Finish one lesson and you compete with up to ${league.groupSize - 1} other learners.",
                    actionLabel = "Start a lesson",
                    onAction = onStartLearning,
                )
            }
        }
        itemsIndexed(league.members, key = { _, member -> member.username }) { index, member ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MemberRow(member, league.tier, Modifier.appear(index), onClick = { onOpenPlayer(member.username) })
                // The line between those who move up and those who fall back.
                if (member.rank == league.promotedPlaces) ZoneLine(league)
            }
        }
    }
}

@Composable
private fun LeagueHeader(league: LeagueDto) {
    val colors = LocalOpenWordColors.current
    val row = rememberLazyListState()
    LaunchedEffect(league.tier) { row.animateScrollToItem((league.tier - 1).coerceAtLeast(0)) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LazyRow(
            state = row,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            contentPadding = PaddingValues(horizontal = 8.dp),
        ) {
            items(league.leagues, key = { it.tier }) { item ->
                val isCurrent = item.tier == league.tier
                LeagueBadge(
                    tier = item.tier,
                    size = if (isCurrent) 104.dp else 60.dp,
                    isReached = item.tier <= maxOf(league.bestTier, league.tier),
                    modifier = if (isCurrent) Modifier.floating() else Modifier,
                )
            }
        }
        Text(
            text = "${league.name} League",
            style = MaterialTheme.typography.headlineMedium,
            color = leagueColor(league.tier),
            fontWeight = FontWeight.ExtraBold,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
            Text(timeLeft(league.endsAt), style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
        }
    }
}

@Composable
private fun timeLeft(endsAt: String): String {
    var text by remember(endsAt) { mutableStateOf("") }
    LaunchedEffect(endsAt) {
        val end = runCatching { Instant.parse(endsAt) }.getOrNull() ?: return@LaunchedEffect
        while (true) {
            val left = Duration.between(Instant.now(), end)
            text = when {
                left.isNegative -> "The results are being counted"
                left.toDays() > 0 -> "${count(left.toDays(), "day")} ${count(left.toHours() % 24, "hour")} left"
                left.toHours() > 0 -> "${count(left.toHours(), "hour")} ${count(left.toMinutes() % 60, "minute")} left"
                else -> "${count(left.toMinutes(), "minute")} left"
            }
            delay(30_000)
        }
    }
    return text
}

private fun count(number: Long, unit: String) = if (number == 1L) "1 $unit" else "$number ${unit}s"

@Composable
private fun GoalCard(league: LeagueDto, me: LeagueMemberDto?, onShare: () -> Unit) {
    val colors = LocalOpenWordColors.current
    val accent = leagueColor(league.tier)
    val xp = me?.xp ?: 0
    val isInTop = me != null && me.rank <= league.promotedPlaces
    val isEnough = xp >= league.minXp
    SoftCard(borderColor = accent.copy(alpha = 0.6f)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AtlasMascot(if (isInTop && isEnough) AtlasMood.CHEER else AtlasMood.HELLO, 84.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = when {
                        league.isTopLeague && isInTop && isEnough -> "You are among the very best. Hold your place!"
                        league.isTopLeague -> "This is the highest league. Stay in the top ${league.promotedPlaces} to keep it."
                        isInTop && isEnough -> "You move up if the week ends now!"
                        isInTop -> "You are in the top ${league.promotedPlaces}. ${league.minXp - xp} XP more and you move up."
                        else -> "Finish in the top ${league.promotedPlaces} with ${league.minXp} XP to move up."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FillBar(xp.toFloat() / league.minXp.coerceAtLeast(1), accent, Modifier.weight(1f), height = 14.dp)
                    Text("$xp/${league.minXp} XP", style = MaterialTheme.typography.labelLarge, color = accent)
                }
            }
        }
        league.leagues.find { it.tier == league.tier + 1 }?.let { next ->
            next.giftAvatarId?.let { avatarId ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Image(
                        painterResource(avatarImage(avatarId)),
                        contentDescription = null,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(2.dp, leagueColor(next.tier), RoundedCornerShape(14.dp)),
                    )
                    Text(
                        "Reach the ${next.name} League and this avatar is yours.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        TactileButton("Show off my league", onShare, color = colors.bgInteractive, contentColor = colors.textPrimary)
    }
}

@Composable
private fun ZoneLine(league: LeagueDto) {
    val colors = LocalOpenWordColors.current
    @Composable
    fun Label(icon: ImageVector, text: String, color: Color) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.ExtraBold)
    }
    Row(
        modifier = Modifier.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Label(Icons.Rounded.ArrowUpward, if (league.isTopLeague) "SAFE" else "MOVES UP", colors.emerald)
        HorizontalDivider(Modifier.weight(1f), color = colors.glassStroke)
        if (league.tier > 0) {
            Label(Icons.Rounded.ArrowDownward, "FALLS BACK", colors.coral)
        } else {
            Text("STAYS HERE", style = MaterialTheme.typography.labelSmall, color = colors.textMuted, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun MemberRow(member: LeagueMemberDto, tier: Int, modifier: Modifier, onClick: () -> Unit) {
    val colors = LocalOpenWordColors.current
    val medal = when (member.rank) {
        1 -> leagueColor(2)
        2 -> leagueColor(1)
        3 -> leagueColor(0)
        else -> null
    }
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .bouncyClick(label = "Open profile", onClick = onClick)
            .background(if (member.isMe) leagueColor(tier).copy(alpha = 0.2f) else colors.bgElevated, shape)
            .border(1.5.dp, if (member.isMe) leagueColor(tier) else colors.glassStroke, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .background(medal ?: Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "${member.rank}",
                style = MaterialTheme.typography.titleMedium,
                color = if (medal != null) colors.bgPrimary else colors.textSecondary,
                fontWeight = FontWeight.ExtraBold,
            )
        }
        OpenWordAvatar(member.avatarUrl, contentDescription = "", size = 46.dp, borderWidth = 0.dp)
        Column(Modifier.weight(1f)) {
            Text(
                text = if (member.isMe) "${member.username} (you)" else member.username,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (member.languageName != null) {
                Text(
                    "${member.languageName} · Level ${member.chapterNumber ?: 1}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            "${member.xp} XP",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.End,
            modifier = Modifier.width(76.dp),
        )
    }
}

/** How last week ended. */
@Composable
fun LeagueResultScreen(result: LeagueResultDto, onShare: () -> Unit, onContinue: () -> Unit) {
    val colors = LocalOpenWordColors.current
    val sounds = LocalSounds.current
    val isPromoted = result.toTier > result.fromTier
    val isDemoted = result.toTier < result.fromTier
    val accent = leagueColor(result.toTier)
    LaunchedEffect(result) { sounds?.play(if (isDemoted) Sound.WHOOSH else Sound.LEAGUE) }
    MomentScreen(accent, onContinue) {
        Text(
            text = when {
                isPromoted -> "Welcome to the ${result.toName} League!"
                isDemoted -> "Back to the ${result.toName} League"
                else -> "You stay in the ${result.toName} League"
            },
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.appear(),
        )
        Box(Modifier.size(230.dp), contentAlignment = Alignment.Center) {
            if (!isDemoted) SunRays(accent, Modifier.fillMaxSize())
            LeagueBadge(result.toTier, 150.dp, Modifier.floating())
        }
        Text(
            text = "You finished number ${result.rank} with ${result.xp} XP. " + when {
                isPromoted -> "Great week!"
                isDemoted -> "This is a new week. You can climb right back!"
                result.xp < result.minXp && result.rank <= 4 ->
                    "Moving up needs ${result.minXp} XP, but your top place saved you."
                else -> "Keep it up!"
            },
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        result.giftAvatarId?.let {
            Image(
                painterResource(avatarImage(it)),
                contentDescription = "New avatar",
                modifier = Modifier
                    .size(110.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(3.dp, accent, RoundedCornerShape(24.dp)),
            )
            Text("A new avatar for your collection", style = MaterialTheme.typography.labelLarge, color = accent)
        }
        AtlasMascot(if (isDemoted) AtlasMood.SAD else AtlasMood.CELEBRATE, 130.dp)
        TactileButton("Continue", onContinue, color = accent, contentColor = colors.bgPrimary)
        if (!isDemoted) TactileButton("Show it off", onShare, color = colors.bgInteractive, contentColor = colors.textPrimary)
    }
    CelebrationConfettiOverlay(triggerKey = result, visible = isPromoted)
}
