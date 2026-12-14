package com.openword.app.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
        category = "Streaks & Habit",
        question = "How does the OpenWord daily streak work?",
        answer = "Complete at least 1 lesson every calendar day (evaluated in your chosen timezone) to grow your streak. Missing a full calendar day strictly resets your daily streak to 0 until you complete a new lesson.",
    ),
    FaqItem(
        id = "hearts_1",
        category = "Unlimited Learning",
        question = "Why is there no health bar or hearts limit?",
        answer = "OpenWord gives every learner unlimited tries on every lesson! Mistakes are automatically queued at the end of the lesson so you learn through practice instead of being locked out.",
    ),
    FaqItem(
        id = "grammar_1",
        category = "Curriculum & 5+1 Loop",
        question = "What is the 5+1 Grammar Mastery loop?",
        answer = "Across all 500+ Levels, every 5 standard communication levels are followed by 1 dedicated Grammar Mastery level (Levels 6, 12, 18, 24, ...) focusing deeply on syntax, verb conjugation, particles, and sentence structure.",
    ),
    FaqItem(
        id = "extend_1",
        category = "Curriculum & 5+1 Loop",
        question = "What happens after I complete Level 500?",
        answer = "OpenWord asks whether you want Gemini AI to generate 100 more escalating levels (501–600, 601–700, infinitely) or start a brand-new language from the Top 10 lineup.",
    ),
    FaqItem(
        id = "diff_1",
        category = "Difficulty Requests",
        question = "How do I change my difficulty tier?",
        answer = "Open Settings -> Request Difficulty Change, pick the language and target tier (Beginner, Intermediate, Advanced, or Fluent Speaker), and submit. Once approved by an admin, completed levels remain untouched and upcoming levels regenerate from your current level forward.",
    ),
    FaqItem(
        id = "ai_1",
        category = "AI & Cooldowns",
        question = "Why might I see an AI recharge cooldown timer?",
        answer = "Cached lessons load instantaneously with zero quota usage. Only if you rapidly unlock brand-new uncached lessons and Google Gemini's rate limit is reached, OpenWord shows a live countdown until the next quota window opens.",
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
                    text = "Frequently Asked Questions",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                )
            }
        }

        item(key = "faq_search", contentType = "search") {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search streaks, grammar, AI limits...", color = colors.textMuted) },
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
