package com.openword.app.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.openword.app.ui.components.OpenWordEmptyState
import com.openword.app.ui.theme.LocalOpenWordColors


private data class FaqItem(
    val id: String,
    val category: String,
    val question: String,
    val answer: String,
)

private sealed interface FaqRow {
    data class CategoryHeader(val id: String, val category: String) : FaqRow
    data class Entry(val item: FaqItem) : FaqRow
}

private val faqItems = listOf(
    FaqItem(
        id = "streak_1",
        category = "Streaks",
        question = "How does the daily streak work?",
        answer = "Finish at least one lesson every day, in your own time zone. If you miss a whole day, the streak starts again from zero.",
    ),
    FaqItem(
        id = "hearts_1",
        category = "Lessons",
        question = "Is there a limit on lessons or mistakes?",
        answer = "No. Learn as much as you like. A question you got wrong comes back at the end of the lesson, so you can get it right.",
    ),
    FaqItem(
        id = "plan_1",
        category = "Lessons",
        question = "How is a level built?",
        answer = "Each level has 10 lessons. You meet a few new words, use them in full sentences and see the grammar behind them. Then you listen, read, speak, review older words and finish with a checkpoint.",
    ),
    FaqItem(
        id = "end_1",
        category = "Lessons",
        question = "What happens at the end of the course?",
        answer = "You can repeat any lesson or start another language. The number of levels differs between languages.",
    ),
    FaqItem(
        id = "diff_1",
        category = "Lessons",
        question = "How do I change the difficulty?",
        answer = "Open Settings, then Change difficulty, and choose the language and the level you want. After an admin approves it, the levels you finished stay and the ones after them change.",
    ),
    FaqItem(
        id = "puzzle_1",
        category = "Rewards",
        question = "How do I get avatars?",
        answer = "Every new lesson brings a puzzle piece, and 9 pieces make an avatar you can use as your picture. Some avatars are gifts for long streaks or for reaching a new league. You can also build your own in the avatar editor.",
    ),
    FaqItem(
        id = "gift_1",
        category = "Rewards",
        question = "What is in a gift box?",
        answer = "Extra puzzle pieces or XP. You get one for finishing a level and for some streaks.",
    ),
    FaqItem(
        id = "league_1",
        category = "Leagues",
        question = "How do leagues work?",
        answer = "Every week you compete with up to 14 other learners. The first 4 move up, if they also earned the XP that the league asks for. With too little XP, a top place keeps you in your league. From place 5 on you move down one league, but never below Bronze. A new week starts on Monday.",
    ),
    FaqItem(
        id = "community_1",
        category = "Community",
        question = "Who can see my posts?",
        answer = "Everyone who uses OpenWord. You can report a post that breaks the rules and hide a learner you don't want to see.",
    ),
)

@Composable
fun FaqScreen(
    onBack: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    var query by remember { mutableStateOf("") }
    var expandedId by remember { mutableStateOf<String?>(faqItems.first().id) }

    val filtered = remember(query) {
        val q = query.trim().lowercase()
        if (q.isBlank()) faqItems else faqItems.filter {
            it.question.lowercase().contains(q) ||
                it.answer.lowercase().contains(q) ||
                it.category.lowercase().contains(q)
        }
    }

    val flatRows = remember(filtered) {
        buildList {
            filtered.groupBy { it.category }.forEach { (category, items) ->
                add(FaqRow.CategoryHeader(id = "hdr_$category", category = category))
                items.forEach { add(FaqRow.Entry(it)) }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .systemBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "faq_top_bar", contentType = "nav") {
            Row(
                modifier = Modifier.clickable(onClick = onBack),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.cyan)
                Text("Back", color = colors.cyan, style = MaterialTheme.typography.labelLarge)
            }
        }

        item(key = "faq_title", contentType = "title") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.HelpOutline, contentDescription = null, tint = colors.amber)
                Text(
                    text = "Questions and answers",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                )
            }
        }

        item(key = "faq_search", contentType = "search") {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search", color = colors.textMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.cyan) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.bgElevated,
                    unfocusedContainerColor = colors.bgElevated,
                    focusedBorderColor = colors.cyan,
                    unfocusedBorderColor = colors.glassStroke,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (flatRows.isEmpty()) {
            item(key = "faq_empty", contentType = "empty") {
                OpenWordEmptyState(
                    title = "No Matches Found",
                    subtitle = "No FAQ entries matched \"$query\".",
                    icon = Icons.Rounded.HelpOutline,
                )
            }
        } else {
            items(
                items = flatRows,
                key = { row ->
                    when (row) {
                        is FaqRow.CategoryHeader -> row.id
                        is FaqRow.Entry -> row.item.id
                    }
                },
                contentType = { row ->
                    when (row) {
                        is FaqRow.CategoryHeader -> "category_header"
                        is FaqRow.Entry -> "faq_entry"
                    }
                },
            ) { row ->
                when (row) {
                    is FaqRow.CategoryHeader -> {
                        Text(
                            text = row.category.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.amber,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    is FaqRow.Entry -> {
                        val item = row.item
                        val expanded = expandedId == item.id
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedId = if (expanded) null else item.id },
                            colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
                            border = BorderStroke(1.dp, if (expanded) colors.cyan else colors.glassStroke),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = item.question,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                    )
                                }
                                AnimatedVisibility(visible = expanded) {
                                    Text(
                                        text = item.answer,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary,
                                        modifier = Modifier.padding(top = 10.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
