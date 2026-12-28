package com.openword.app.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.openword.app.core.model.AchievementDto
import com.openword.app.core.model.Rarity
import com.openword.app.core.util.Formatters
import com.openword.app.ui.art.AtlasMood
import com.openword.app.ui.components.AchievementBadge
import com.openword.app.ui.components.AtlasSays
import com.openword.app.ui.components.BackBar
import com.openword.app.ui.components.ChoiceChip
import com.openword.app.ui.components.FillBar
import com.openword.app.ui.components.ListRowSkeleton
import com.openword.app.ui.components.RarityChip
import com.openword.app.ui.components.SoftCard
import com.openword.app.ui.components.TactileButton
import com.openword.app.ui.components.appear
import com.openword.app.ui.components.color
import com.openword.app.ui.theme.LocalOpenWordColors

@Composable
fun AchievementsScreen(
    achievements: List<AchievementDto>?,
    onLoad: () -> Unit,
    onShare: (AchievementDto) -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    var rarity by remember { mutableStateOf<Rarity?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { onLoad() }
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.bgPrimary),
    ) {
        BackBar("Achievements", onBack)
        val all = achievements
        if (all == null) {
            Column(Modifier.padding(16.dp)) { ListRowSkeleton(count = 7) }
            return
        }
        val shown = all
            .filter { (rarity == null || it.rarity == rarity) && Formatters.fuzzyMatches(searchQuery, it.title, it.description) }
            .sortedWith(compareByDescending<AchievementDto> { it.isUnlocked }.thenByDescending { it.progress.toFloat() / it.goal })
        val unlocked = all.count { it.isUnlocked }
        LazyColumn(
            modifier = Modifier.navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "atlas") {
                AtlasSays(
                    mood = if (unlocked > 0) AtlasMood.CHEER else AtlasMood.HELLO,
                    text = if (unlocked == 0) {
                        "Your first achievement is one lesson away!"
                    } else {
                        "You have $unlocked of ${all.size}. Legendary ones are really hard to get!"
                    },
                )
            }
            item(key = "search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search achievements...", color = colors.textMuted) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.cyan,
                        unfocusedBorderColor = colors.glassStroke,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedContainerColor = colors.bgElevated,
                        unfocusedContainerColor = colors.bgElevated,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item(key = "filter") {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip("All", rarity == null, colors.cyan) { rarity = null }
                    Rarity.entries.forEach { ChoiceChip(it.label, rarity == it, it.color) { rarity = it } }
                }
            }
            itemsIndexed(shown, key = { _, item -> item.code }) { index, item ->
                AchievementCard(item, Modifier.animateItem().appear(index), onShare = { onShare(item) })
            }
        }
    }
}

@Composable
private fun AchievementCard(item: AchievementDto, modifier: Modifier, onShare: () -> Unit) {
    val colors = LocalOpenWordColors.current
    SoftCard(modifier, borderColor = if (item.isUnlocked) item.rarity.color.copy(alpha = 0.7f) else colors.glassStroke) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            AchievementBadge(item.code, item.rarity, 68.dp, isUnlocked = item.isUnlocked)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (item.isUnlocked) colors.textPrimary else colors.textSecondary,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(item.description, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RarityChip(item.rarity)
                    Text(
                        "${"%.1f".format(item.ownedByPercent).removeSuffix(".0")}% have it",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                    )
                }
            }
        }
        if (item.isUnlocked) {
            TactileButton("Show it off", onShare, color = colors.bgInteractive, contentColor = item.rarity.color)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FillBar(item.progress.toFloat() / item.goal, item.rarity.color, Modifier.fillMaxWidth().weight(1f), height = 12.dp)
                Text("${item.progress}/${item.goal}", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            }
        }
    }
}
