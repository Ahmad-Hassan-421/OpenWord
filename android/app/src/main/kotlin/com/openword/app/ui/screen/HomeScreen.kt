package com.openword.app.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.openword.app.core.model.ChapterDetailDto
import com.openword.app.core.model.ChapterGuidebookDto
import com.openword.app.core.model.ChapterSummaryDto
import com.openword.app.core.model.ChaptersPageDto
import com.openword.app.core.model.EnrollmentDto
import com.openword.app.core.model.UserSummary
import com.openword.app.core.network.ApiErrorType
import com.openword.app.core.progress.DailyProgress
import com.openword.app.core.progress.learnerToday
import com.openword.app.core.util.MarkdownFormatter
import com.openword.app.ui.art.AtlasMascot
import com.openword.app.ui.art.AtlasMood
import com.openword.app.ui.components.AtlasSays
import com.openword.app.ui.components.DailyQuestsCard
import com.openword.app.ui.components.FillBar
import com.openword.app.ui.components.HomePathSkeleton
import com.openword.app.ui.components.ListRowSkeleton
import com.openword.app.ui.components.LocalToastController
import com.openword.app.ui.components.OpenWordErrorView
import com.openword.app.ui.components.TrailCallout
import com.openword.app.ui.components.TrailNode
import com.openword.app.ui.components.appear
import com.openword.app.ui.components.edge
import com.openword.app.ui.components.trailPath
import com.openword.app.ui.theme.LocalOpenWordColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

private val HexagonShape = GenericShape { size, _ ->
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = minOf(cx, cy)
    for (i in 0 until 6) {
        val angle = (PI / 3.0) * i - PI / 2.0
        val x = cx + (r * cos(angle)).toFloat()
        val y = cy + (r * sin(angle)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

private val MAX_NODE_SHIFT = 78.dp
private val TRAIL_SPACING = 10.dp
private const val LESSONS_PER_LEVEL = 10

private sealed interface HomePathRow {
    data class CompanionHeader(val id: String) : HomePathRow
    data object DailyQuests : HomePathRow
    data object LoadEarlierButton : HomePathRow
    data class UnitBanner(
        val unitNumber: Int,
        val startLevel: Int,
        val endLevel: Int,
        val title: String,
        val completedCount: Int,
        val totalCount: Int,
        val representativeChapter: Int,
        val accent: Color,
    ) : HomePathRow

    data class LevelNode(
        val chapter: ChapterSummaryDto,
        val curveX: Float,
        val nextCurveX: Float?,
        val isPreviousCompleted: Boolean?,
        val unitAccent: Color,
    ) : HomePathRow
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    user: UserSummary = UserSummary(),
    activeEnrollment: EnrollmentDto?,
    chaptersPage: ChaptersPageDto?,
    expandedChapterNumber: Int?,
    expandedChapterDetail: ChapterDetailDto?,
    isLoading: Boolean,
    isLoadingMore: Boolean = false,
    loadMoreError: String? = null,
    dailyProgress: DailyProgress = DailyProgress(),
    errorMessage: String?,
    errorType: ApiErrorType? = null,
    onRefreshRoadmap: (EnrollmentDto, Int?) -> Unit,
    onLoadNext10: () -> Unit = {},
    onLoadPrevious10: () -> Unit = {},
    onOpenChapterSheet: (String, Int) -> Unit,
    onOpenChapterTrail: (String, Int) -> Unit = onOpenChapterSheet,
) {
    val colors = LocalOpenWordColors.current
    val toast = LocalToastController.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var guidebookToShow by remember { mutableStateOf<ChapterGuidebookDto?>(null) }
    var pendingGuidebookChapter by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(activeEnrollment?.id) {
        if (activeEnrollment != null && chaptersPage?.enrollmentId != activeEnrollment.id) {
            onRefreshRoadmap(activeEnrollment, null)
        }
    }

    LaunchedEffect(expandedChapterDetail, pendingGuidebookChapter) {
        val target = pendingGuidebookChapter
        if (target != null && expandedChapterDetail?.chapter?.chapterNumber == target) {
            guidebookToShow = expandedChapterDetail.guidebook
            pendingGuidebookChapter = null
        }
    }

    if (activeEnrollment == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bgPrimary),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Select or add a language in Settings to start learning.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary,
            )
        }
        return
    }

    val unitPalette = listOf(
        colors.indigoBright,
        colors.cyan,
        colors.emerald,
        colors.amber,
        colors.violet,
    )

    val chapters = chaptersPage?.chapters.orEmpty()

    // Compute curve X fraction [-1f .. +1f] per chapter and flatten into 10-chapter Units (zero tabs!)
    val flatRows = remember(chapters, activeEnrollment.currentChapterNumber) {
        buildList {
            add(HomePathRow.CompanionHeader("companion_hdr"))
            add(HomePathRow.DailyQuests)
            if (chapters.isNotEmpty() && chapters.first().chapterNumber > 1) {
                add(HomePathRow.LoadEarlierButton)
            }
            val groupedUnits = chapters.groupBy { ((it.chapterNumber - 1) / 10) + 1 }
            groupedUnits.forEach { (unitNum, unitChapters) ->
                val accent = unitPalette[(unitNum - 1) % unitPalette.size]
                val startLvl = unitChapters.first().chapterNumber
                val endLvl = unitChapters.last().chapterNumber
                val themeTitle = unitChapters.firstOrNull { !it.isCompleted }?.title
                    ?: unitChapters.first().title
                add(
                    HomePathRow.UnitBanner(
                        unitNumber = unitNum,
                        startLevel = startLvl,
                        endLevel = endLvl,
                        title = themeTitle,
                        completedCount = unitChapters.count { it.isCompleted },
                        totalCount = unitChapters.size,
                        representativeChapter = unitChapters.firstOrNull { it.isUnlocked }?.chapterNumber ?: startLvl,
                        accent = accent,
                    ),
                )
                unitChapters.forEachIndexed { idx, ch ->
                    val curveX = sin(idx * 0.95).toFloat()
                    val nextCurveX = if (idx < unitChapters.lastIndex) sin((idx + 1) * 0.95).toFloat() else null
                    add(
                        HomePathRow.LevelNode(
                            chapter = ch,
                            curveX = curveX,
                            nextCurveX = nextCurveX,
                            isPreviousCompleted = unitChapters.getOrNull(idx - 1)?.isCompleted,
                            unitAccent = accent,
                        ),
                    )
                }
            }
        }
    }

    // Active Unit accent for the animated aurora backdrop
    val visibleUnitAccent by remember(flatRows, colors) {
        derivedStateOf {
            val firstIdx = listState.firstVisibleItemIndex.coerceIn(0, (flatRows.size - 1).coerceAtLeast(0))
            when (val row = flatRows.getOrNull(firstIdx)) {
                is HomePathRow.UnitBanner -> row.accent
                is HomePathRow.LevelNode -> row.unitAccent
                else -> colors.cyan
            }
        }
    }

    // Auto-load next 10 chapters cleanly when approaching bottom
    val shouldAutoLoadNext10 by remember(chapters.size, chaptersPage?.hasMore, isLoadingMore, isLoading, loadMoreError) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            (chaptersPage?.hasMore == true) &&
                !isLoading &&
                !isLoadingMore &&
                loadMoreError == null &&
                chapters.isNotEmpty() &&
                lastVisible >= (flatRows.size - 3).coerceAtLeast(1)
        }
    }
    LaunchedEffect(shouldAutoLoadNext10) {
        if (shouldAutoLoadNext10) {
            onLoadNext10()
        }
    }

    val currentNodeIndex = remember(flatRows, activeEnrollment.currentChapterNumber) {
        flatRows.indexOfFirst { it is HomePathRow.LevelNode && it.chapter.chapterNumber == activeEnrollment.currentChapterNumber }
    }

    val showJumpFab by remember(currentNodeIndex, chapters.size) {
        derivedStateOf {
            if (chapters.isEmpty()) return@derivedStateOf false
            if (currentNodeIndex < 0) return@derivedStateOf true
            val visibleIndices = listState.layoutInfo.visibleItemsInfo.map { it.index }
            currentNodeIndex !in visibleIndices
        }
    }

    // Open on the current level. Later visits keep the learner's own scroll position.
    var focusedLevel by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(currentNodeIndex, activeEnrollment.id) {
        val level = "${activeEnrollment.id}/${activeEnrollment.currentChapterNumber}"
        if (currentNodeIndex < 0 || focusedLevel == level) return@LaunchedEffect
        val isFirstVisit = focusedLevel == null
        focusedLevel = level
        val levelsBefore = activeEnrollment.currentChapterNumber - chapters.first().chapterNumber
        if (levelsBefore > 1) {
            if (isFirstVisit) listState.scrollToItem(currentNodeIndex - 1) else listState.animateScrollToItem(currentNodeIndex - 1)
        }
    }

    val today = learnerToday(user.timezone)
    val isStreakSafeToday = user.lastLessonCompletedDate == today.toString()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary),
    ) {
        // Animated Dark Aurora + Starfield Backdrop
        AuroraStarfieldBackdrop(
            unitAccent = visibleUnitAccent,
            modifier = Modifier.fillMaxSize(),
        )

        when {
            isLoading && chaptersPage == null -> {
                HomePathSkeleton()
            }

            errorMessage != null && chaptersPage == null -> {
                OpenWordErrorView(
                    errorType = errorType ?: ApiErrorType.SERVER,
                    message = errorMessage,
                    onRetry = { onRefreshRoadmap(activeEnrollment, null) },
                )
            }

            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(TRAIL_SPACING),
                ) {
                    items(
                        items = flatRows,
                        key = { row ->
                            when (row) {
                                is HomePathRow.CompanionHeader -> row.id
                                HomePathRow.DailyQuests -> "daily_quests"
                                HomePathRow.LoadEarlierButton -> "load_earlier_10"
                                is HomePathRow.UnitBanner -> "unit_${row.unitNumber}"
                                is HomePathRow.LevelNode -> "lvl_${row.chapter.chapterNumber}"
                            }
                        },
                        contentType = { row ->
                            when (row) {
                                is HomePathRow.CompanionHeader -> "companion"
                                HomePathRow.DailyQuests -> "daily_quests"
                                HomePathRow.LoadEarlierButton -> "load_earlier"
                                is HomePathRow.UnitBanner -> "unit_banner"
                                is HomePathRow.LevelNode -> "level_node"
                            }
                        },
                    ) { row ->
                        when (row) {
                            is HomePathRow.CompanionHeader -> {
                                AtlasGreeting(
                                    enrollment = activeEnrollment,
                                    currentStreak = user.currentStreak,
                                    isStreakSafeToday = isStreakSafeToday,
                                    totalUnlocked = chaptersPage?.totalChaptersUnlocked ?: activeEnrollment.totalChaptersUnlocked,
                                )
                            }

                            HomePathRow.DailyQuests -> DailyQuestsCard(dailyProgress.questsFor(today), Modifier.appear(1))

                            HomePathRow.LoadEarlierButton -> {
                                OutlinedButton(
                                    onClick = onLoadPrevious10,
                                    enabled = !isLoadingMore,
                                    border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.45f)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Rounded.ExpandLess, contentDescription = null, tint = colors.cyan)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Show the 10 levels before", color = colors.cyan)
                                }
                            }

                            is HomePathRow.UnitBanner -> {
                                UnitBannerCard(
                                    unit = row,
                                    onOpenUnitGuidebook = {
                                        pendingGuidebookChapter = row.representativeChapter
                                        onOpenChapterSheet(activeEnrollment.id, row.representativeChapter)
                                    },
                                )
                            }

                            is HomePathRow.LevelNode -> {
                                val ch = row.chapter
                                val isCurrent = ch.chapterNumber == activeEnrollment.currentChapterNumber
                                WindingLevelNodeItem(
                                    row = row,
                                    isCurrent = isCurrent,
                                    onTapNode = {
                                        if (!ch.isUnlocked) {
                                            toast.showInfo("Complete earlier levels to unlock Level ${ch.chapterNumber}.")
                                        } else {
                                            onOpenChapterTrail(activeEnrollment.id, ch.chapterNumber)
                                        }
                                    },
                                )
                            }
                        }
                    }

                    if (isLoadingMore) {
                        item(key = "home_auto_loader", contentType = "loader") {
                            ListRowSkeleton(count = 2)
                        }
                    } else if (loadMoreError != null) {
                        item(key = "home_load_more_error", contentType = "load_more_error") {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = loadMoreError,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary,
                                    textAlign = TextAlign.Center,
                                )
                                TextButton(onClick = onLoadNext10) {
                                    Text("Load more levels", color = colors.cyan)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating "Jump to Current Level" FAB
        AnimatedVisibility(
            visible = showJumpFab,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp),
        ) {
            FloatingActionButton(
                onClick = {
                    val currentChap = activeEnrollment.currentChapterNumber
                    val idx = flatRows.indexOfFirst {
                        it is HomePathRow.LevelNode && it.chapter.chapterNumber == currentChap
                    }
                    if (idx >= 0) {
                        scope.launch { listState.animateScrollToItem(idx) }
                    } else {
                        val unitOffset = ((currentChap - 1) / 10) * 10
                        onRefreshRoadmap(activeEnrollment, unitOffset)
                    }
                },
                containerColor = colors.cyan,
                contentColor = colors.bgPrimary,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(imageVector = Icons.Rounded.MyLocation, contentDescription = "Jump to Current Level")
                    Text(
                        text = "Level ${activeEnrollment.currentChapterNumber}",
                        fontWeight = FontWeight.Bold,
                        softWrap = false,
                        maxLines = 1,
                    )
                }
            }
        }
    }

    // Chapter Guidebook Modal Bottom Sheet
    val activeGuidebook = guidebookToShow
    if (activeGuidebook != null) {
        ModalBottomSheet(
            onDismissRequest = { guidebookToShow = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.bgElevated,
        ) {
            val layoutDir = if (activeEnrollment.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = "Guidebook",
                        tint = colors.amber,
                    )
                    Text(
                        text = "Guidebook",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                    )
                }

                Text(
                    text = MarkdownFormatter.toAnnotatedString(activeGuidebook.summary, codeColor = colors.cyan),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )

                activeGuidebook.rules.forEach { rule ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = colors.bgInteractive),
                        border = BorderStroke(1.dp, colors.glassStroke),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = rule.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.cyan,
                            )
                            Text(
                                text = MarkdownFormatter.toAnnotatedString(rule.explanation, codeColor = colors.cyan),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary,
                            )
                            CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                                Text(
                                    text = rule.exampleTarget,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.amber,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (!rule.exampleTransliteration.isNullOrBlank()) {
                                Text(
                                    text = rule.exampleTransliteration,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                )
                            }
                            Text(
                                text = rule.exampleEnglish,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuroraStarfieldBackdrop(
    unitAccent: Color,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "aurora")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "drift",
    )
    val twinkle by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "twinkle",
    )

    val stars = remember {
        listOf(
            0.12f to 0.08f, 0.78f to 0.14f, 0.36f to 0.22f, 0.88f to 0.31f,
            0.19f to 0.44f, 0.64f to 0.53f, 0.48f to 0.67f, 0.85f to 0.74f,
            0.14f to 0.82f, 0.58f to 0.91f, 0.29f to 0.16f, 0.72f to 0.41f,
        )
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val orb1Center = Offset(
            x = w * (0.28f + 0.12f * cos(drift)),
            y = h * (0.22f + 0.08f * sin(drift)),
        )
        val orb2Center = Offset(
            x = w * (0.74f + 0.10f * sin(drift)),
            y = h * (0.68f + 0.09f * cos(drift)),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(unitAccent.copy(alpha = 0.18f), Color.Transparent),
                center = orb1Center,
                radius = w * 0.72f,
            ),
            radius = w * 0.72f,
            center = orb1Center,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF2C3192).copy(alpha = 0.22f), Color.Transparent),
                center = orb2Center,
                radius = w * 0.8f,
            ),
            radius = w * 0.8f,
            center = orb2Center,
        )
        stars.forEachIndexed { idx, (sx, sy) ->
            val alpha = if (idx % 2 == 0) twinkle else (1.1f - twinkle).coerceIn(0.2f, 0.85f)
            drawCircle(
                color = Color.White.copy(alpha = alpha * 0.38f),
                radius = if (idx % 3 == 0) 2.2.dp.toPx() else 1.4.dp.toPx(),
                center = Offset(w * sx, h * sy),
            )
        }
    }
}

/** Vibrant hero card with Robot Atlas (hands in hoodie pockets by default), streak status & progress bar. */
@Composable
private fun AtlasGreeting(
    enrollment: EnrollmentDto,
    currentStreak: Int,
    isStreakSafeToday: Boolean,
    totalUnlocked: Int,
) {
    val colors = LocalOpenWordColors.current
    val badgeColor = when {
        isStreakSafeToday -> colors.emerald
        currentStreak > 0 -> colors.amber
        else -> colors.cyan
    }
    val badgeText = when {
        isStreakSafeToday -> "STREAK SAFE"
        currentStreak > 0 -> "$currentStreak-DAY STREAK"
        else -> "START TODAY"
    }
    val progressFraction = (enrollment.currentChapterNumber.toFloat() / totalUnlocked.coerceAtLeast(1)).coerceIn(0f, 1f)

    Card(
        colors = CardDefaults.cardColors(containerColor = colors.bgElevated.copy(alpha = 0.94f)),
        border = BorderStroke(1.2.dp, badgeColor.copy(alpha = 0.42f)),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .appear(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            badgeColor.copy(alpha = 0.16f),
                            colors.indigo.copy(alpha = 0.12f),
                            Color.Transparent,
                        ),
                    ),
                )
                .padding(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Robot Atlas stands cool with hands tucked in his hoodie pockets by default on Home!
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(badgeColor.copy(alpha = 0.10f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AtlasMascot(
                            mood = if (isStreakSafeToday) AtlasMood.CHEER else AtlasMood.IDLE,
                            height = 92.dp,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(badgeColor.copy(alpha = 0.16f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                            Text(
                                text = enrollment.difficulty.replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.bgInteractive)
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        Text(
                            text = when {
                                isStreakSafeToday -> "You nailed today! Keep the momentum going."
                                currentStreak > 0 -> "One quick lesson keeps your streak alive!"
                                else -> "Ready to explore ${enrollment.languageName}?"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Level ${enrollment.currentChapterNumber} of $totalUnlocked · Lesson ${enrollment.currentLessonNumber}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                }
                FillBar(
                    fraction = progressFraction,
                    color = badgeColor,
                    modifier = Modifier.fillMaxWidth(),
                    height = 8.dp,
                )
            }
        }
    }
}

@Composable
private fun UnitBannerCard(
    unit: HomePathRow.UnitBanner,
    onOpenUnitGuidebook: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val ratio = (unit.completedCount.toFloat() / unit.totalCount.coerceAtLeast(1)).coerceIn(0f, 1f)

    Card(
        colors = CardDefaults.cardColors(containerColor = colors.bgElevated.copy(alpha = 0.92f)),
        border = BorderStroke(1.2.dp, unit.accent.copy(alpha = 0.65f)),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .appear(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(unit.accent.copy(alpha = 0.18f), Color.Transparent),
                    ),
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "UNIT ${unit.unitNumber} • LEVELS ${unit.startLevel}–${unit.endLevel}",
                        style = MaterialTheme.typography.labelLarge,
                        color = unit.accent,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = unit.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = onOpenUnitGuidebook,
                    border = BorderStroke(1.dp, unit.accent.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = "Unit Guidebook",
                        tint = unit.accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Guidebook", style = MaterialTheme.typography.labelMedium, color = unit.accent, softWrap = false, maxLines = 1)
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FillBar(ratio, unit.accent, Modifier.weight(1f))
                Text(
                    text = "${unit.completedCount}/${unit.totalCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun WindingLevelNodeItem(
    row: HomePathRow.LevelNode,
    isCurrent: Boolean,
    onTapNode: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val ch = row.chapter
    val isGrammar = ch.chapterType == "grammar"
    val nodeShape = if (isGrammar) HexagonShape else CircleShape

    val nodeColor = when {
        ch.isCompleted -> colors.emerald
        isGrammar -> colors.violet
        isCurrent -> colors.cyan
        else -> row.unitAccent
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .trailPath(
                curveX = row.curveX,
                nextCurveX = row.nextCurveX,
                maxShift = MAX_NODE_SHIFT,
                spacing = TRAIL_SPACING,
                leadInColor = row.isPreviousCompleted?.let { if (it) colors.emerald.edge() else colors.bgInteractive },
                color = if (ch.isCompleted) colors.emerald.edge() else colors.bgInteractive,
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .offset(x = MAX_NODE_SHIFT * row.curveX)
                .appear(),
        ) {
            if (isCurrent) TrailCallout(if (ch.lessonsCompletedCount > 0) "CONTINUE" else "START", colors.cyan)

            TrailNode(
                onClick = onTapNode,
                color = nodeColor,
                size = 74.dp,
                isCurrent = isCurrent,
                isLocked = !ch.isUnlocked,
                shape = nodeShape,
            ) {
                when {
                    !ch.isUnlocked -> Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Level ${ch.chapterNumber}, locked",
                        tint = colors.textMuted,
                        modifier = Modifier.size(26.dp),
                    )
                    ch.isCompleted -> Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Level ${ch.chapterNumber}, completed",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp),
                    )
                    isGrammar -> Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Level ${ch.chapterNumber}, new grammar",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp),
                    )
                    else -> Text(
                        text = "${ch.chapterNumber}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.bgPrimary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isGrammar) "Level ${ch.chapterNumber} • NEW GRAMMAR" else "Level ${ch.chapterNumber}",
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        isGrammar -> colors.amber
                        isCurrent -> colors.cyan
                        ch.isCompleted -> colors.emerald
                        else -> colors.textSecondary
                    },
                    fontWeight = FontWeight.Bold,
                )
                if (ch.isCompleted && ch.totalQuestionsAnswered > 0) {
                    val eff = ((ch.totalCorrectFirstTry * 100f) / ch.totalQuestionsAnswered).roundToInt().coerceIn(0, 100)
                    Text(
                        text = "$eff%",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.emerald,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.emerald.copy(alpha = 0.16f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                } else if (ch.isUnlocked && !ch.isCompleted && ch.lessonsCompletedCount > 0) {
                    Text(
                        text = "${ch.lessonsCompletedCount}/$LESSONS_PER_LEVEL",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.cyan,
                    )
                }
            }

            Text(
                text = ch.title,
                style = MaterialTheme.typography.labelSmall,
                color = if (ch.isUnlocked) colors.textPrimary else colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(176.dp),
            )
        }
    }
}
