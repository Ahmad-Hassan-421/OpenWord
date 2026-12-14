package com.openword.app.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.openword.app.core.model.UserMistakeDto
import com.openword.app.core.network.ApiErrorType
import com.openword.app.core.util.ClipboardHelper
import com.openword.app.ui.components.ListRowSkeleton
import com.openword.app.ui.components.LocalToastController
import com.openword.app.ui.components.OpenWordEmptyState
import com.openword.app.ui.components.OpenWordErrorView
import com.openword.app.ui.theme.LocalOpenWordColors

@Composable
fun MistakesScreen(
    mistakes: List<UserMistakeDto>,
    isLoading: Boolean,
    hasMore: Boolean,
    errorType: ApiErrorType?,
    errorMessage: String?,
    onRefresh: () -> Unit,
    onLoadNextPage: () -> Unit,
    onArchiveMistake: (id: String, onArchived: (undo: () -> Unit) -> Unit) -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val context = LocalContext.current
    val toast = LocalToastController.current
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        if (mistakes.isEmpty() && !isLoading) {
            onRefresh()
        }
    }

    val shouldLoadMore by remember(mistakes.size, hasMore, isLoading) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            hasMore && !isLoading && mistakes.isNotEmpty() && lastVisible >= mistakes.size - 3
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            onLoadNextPage()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .systemBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onBack)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.cyan)
                Text("Back", color = colors.cyan, style = MaterialTheme.typography.labelLarge)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Mistakes Log",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                )
                Text(
                    text = "Tap copy to save phrases or soft-archive reviewed items",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                )
            }
        }

        when {
            isLoading && mistakes.isEmpty() -> {
                ListRowSkeleton(count = 6)
            }

            errorMessage != null && mistakes.isEmpty() -> {
                OpenWordErrorView(
                    errorType = errorType ?: ApiErrorType.SERVER,
                    message = errorMessage,
                    onRetry = onRefresh,
                )
            }

            mistakes.isEmpty() -> {
                OpenWordEmptyState(
                    title = "Zero Active Mistakes",
                    subtitle = "Any exercises you miss in lessons appear here so you can review and master them.",
                    icon = Icons.Rounded.AutoStories,
                )
            }

            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(
                        items = mistakes,
                        key = { it.id },
                        contentType = { "mistake_row" },
                    ) { m ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
                            border = BorderStroke(1.dp, colors.glassStroke),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = m.languageName.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.cyan,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                ClipboardHelper.copy(
                                                    context = context,
                                                    label = "OpenWord Answer",
                                                    text = "${m.promptText} -> ${m.correctAnswer}",
                                                    toastController = toast,
                                                    feedbackMessage = "Copied phrase & answer",
                                                )
                                            },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = "Copy",
                                                tint = colors.textSecondary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                onArchiveMistake(m.id) { undo ->
                                                    toast.showInfo(
                                                        message = "Mistake archived",
                                                        actionLabel = "UNDO",
                                                        onAction = undo,
                                                    )
                                                }
                                            },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Archive,
                                                contentDescription = "Archive",
                                                tint = colors.amber,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = m.promptText,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = "Correct: ${m.correctAnswer}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.emerald,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (!m.grammarNote.isNullOrBlank()) {
                                    Text(
                                        text = m.grammarNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                    )
                                }
                            }
                        }
                    }

                    if (hasMore) {
                        item(key = "mistakes_loader", contentType = "loader") {
                            if (isLoading) {
                                ListRowSkeleton(count = 2)
                            } else {
                                OutlinedButton(
                                    onClick = onLoadNextPage,
                                    border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Load More Mistakes", color = colors.cyan)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
