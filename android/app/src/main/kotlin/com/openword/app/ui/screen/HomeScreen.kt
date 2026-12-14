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
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
import com.openword.app.core.model.LessonItemDto
import com.openword.app.core.model.UserSummary
import com.openword.app.core.network.ApiErrorType
import com.openword.app.core.util.MarkdownFormatter
import com.openword.app.ui.components.HomePathSkeleton
import com.openword.app.ui.components.ListRowSkeleton
import com.openword.app.ui.components.LocalToastController
import com.openword.app.ui.components.OpenWordErrorView
import com.openword.app.ui.theme.LocalOpenWordColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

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

private sealed interface HomePathRow {
    data class CompanionHeader(val id: String) : HomePathRow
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
        val prevCurveX: Float?,
        val curveX: Float,
        val nextCurveX: Float?,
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
    errorMessage: String?,
    errorType: ApiErrorType? = null,
    onRefreshRoadmap: (EnrollmentDto, Int?) -> Unit,
    onLoadNext10: () -> Unit = {},
    onLoadPrevious10: () -> Unit = {},
    onOpenChapterSheet: (String, Int) -> Unit,
    onStartLesson: (enrollmentId: String, chapterNumber: Int, lessonNumber: Int) -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val toast = LocalToastController.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var selectedChapterForSheet by remember { mutableStateOf<ChapterSummaryDto?>(null) }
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
        colors.indigo,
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
                    val prevCurveX = if (idx > 0) sin((idx - 1) * 0.95).toFloat() else null
                    val nextCurveX = if (idx < unitChapters.lastIndex) sin((idx + 1) * 0.95).toFloat() else null
                    add(
                        HomePathRow.LevelNode(
                            chapter = ch,
                            prevCurveX = prevCurveX,
                            curveX = curveX,
                            nextCurveX = nextCurveX,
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
    val shouldAutoLoadNext10 by remember(chapters.size, chaptersPage?.hasMore, isLoadingMore, isLoading) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            (chaptersPage?.hasMore == true) &&
                !isLoading &&
                !isLoadingMore &&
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

    val isStreakSafeToday = remember(user.lastLessonCompletedDate, user.timezone) {
        runCatching {
            val zone = ZoneId.of(user.timezone.ifBlank { "UTC" })
            val todayStr = LocalDate.now(zone).toString()
            user.lastLessonCompletedDate == todayStr
        }.getOrDefault(false)
    }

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
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(
                        items = flatRows,
                        key = { row ->
                            when (row) {
                                is HomePathRow.CompanionHeader -> row.id
                                HomePathRow.LoadEarlierButton -> "load_earlier_10"
                                is HomePathRow.UnitBanner -> "unit_${row.unitNumber}"
                                is HomePathRow.LevelNode -> "lvl_${row.chapter.chapterNumber}"
                            }
                        },
                        contentType = { row ->
                            when (row) {
                                is HomePathRow.CompanionHeader -> "companion"
                                HomePathRow.LoadEarlierButton -> "load_earlier"
                                is HomePathRow.UnitBanner -> "unit_banner"
                                is HomePathRow.LevelNode -> "level_node"
                            }
                        },
                    ) { row ->
                        when (row) {
                            is HomePathRow.CompanionHeader -> {
                                CompanionOrbStatusHeader(
                                    enrollment = activeEnrollment,
                                    currentStreak = user.currentStreak,
                                    isStreakSafeToday = isStreakSafeToday,
                                    totalUnlocked = chaptersPage?.totalChaptersUnlocked ?: activeEnrollment.totalChaptersUnlocked,
                                )
                            }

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
                                    Text("Load Earlier 10 Levels", color = colors.cyan)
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
                                            selectedChapterForSheet = ch
                                            onOpenChapterSheet(activeEnrollment.id, ch.chapterNumber)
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

    // Modal Bottom Sheet for Selected Level's 3 Sections x 5 Lessons (keeps main path decongested!)
    val sheetChapter = selectedChapterForSheet
    if (sheetChapter != null) {
        ModalBottomSheet(
            onDismissRequest = { selectedChapterForSheet = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.bgElevated,
        ) {
            val isGrammar = sheetChapter.chapterType == "grammar"
            val detail = expandedChapterDetail?.takeIf { it.chapter.chapterNumber == sheetChapter.chapterNumber }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Level ${sheetChapter.chapterNumber} • ${sheetChapter.cefrLevel}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isGrammar) colors.amber else colors.cyan,
                                fontWeight = FontWeight.Bold,
                            )
                            if (isGrammar) {
                                Text(
                                    text = "GRAMMAR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.amber,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(colors.violet.copy(alpha = 0.28f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text(
                            text = sheetChapter.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                        )
                    }
                    Text(
                        text = "${sheetChapter.lessonsCompletedCount}/15",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.emerald,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Text(
                    text = sheetChapter.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )

                if (sheetChapter.totalQuestionsAnswered > 0) {
                    val eff = ((sheetChapter.totalCorrectFirstTry * 100f) / sheetChapter.totalQuestionsAnswered).roundToInt().coerceIn(0, 100)
                    Text(
                        text = "Level ${sheetChapter.chapterNumber} Cumulative Efficiency: $eff%",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.emerald,
                    )
                }

                if (detail == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = colors.cyan)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { guidebookToShow = detail.guidebook },
                            border = BorderStroke(1.dp, colors.amber.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = "Guidebook",
                                tint = colors.amber,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Guidebook", color = colors.amber, softWrap = false, maxLines = 1)
                        }

                        val nextLesson = detail.lessons.firstOrNull { !it.isCompleted && it.isUnlocked }
                            ?: detail.lessons.firstOrNull()
                        if (nextLesson != null) {
                            Button(
                                onClick = {
                                    selectedChapterForSheet = null
                                    onStartLesson(activeEnrollment.id, sheetChapter.chapterNumber, nextLesson.lessonNumber)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isGrammar) colors.amber else colors.cyan,
                                    contentColor = colors.bgPrimary,
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1.35f),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Start Lesson ${nextLesson.lessonNumber}",
                                    fontWeight = FontWeight.Bold,
                                    softWrap = false,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    val sections = detail.lessons.groupBy { it.sectionNumber }
                    (1..3).forEach { secNum ->
                        val secTitle = when (secNum) {
                            1 -> "Section 1 • Foundation (1–5)"
                            2 -> "Section 2 • Practice & Drills (6–10)"
                            else -> "Section 3 • Mastery & Checkpoint (11–15)"
                        }
                        SectionRowCard(
                            title = secTitle,
                            lessons = sections[secNum].orEmpty(),
                            isGrammar = isGrammar,
                            onStartLesson = { lessonNum ->
                                selectedChapterForSheet = null
                                onStartLesson(activeEnrollment.id, sheetChapter.chapterNumber, lessonNum)
                            },
                        )
                    }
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
                        text = "Unit & Level Guidebook",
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

@Composable
private fun CompanionOrbStatusHeader(
    enrollment: EnrollmentDto,
    currentStreak: Int,
    isStreakSafeToday: Boolean,
    totalUnlocked: Int,
) {
    val colors = LocalOpenWordColors.current
    val transition = rememberInfiniteTransition(label = "companion_orb")
    val bobY by transition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "bob",
    )
    val ringSpin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "spin",
    )

    val orbAccent = if (isStreakSafeToday) colors.emerald else colors.amber

    Card(
        colors = CardDefaults.cardColors(containerColor = colors.bgElevated.copy(alpha = 0.88f)),
        border = BorderStroke(1.dp, orbAccent.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .graphicsLayer { translationY = bobY },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { rotationZ = ringSpin },
                ) {
                    drawArc(
                        brush = Brush.sweepGradient(listOf(orbAccent, colors.cyan, Color.Transparent, orbAccent)),
                        startAngle = 0f,
                        sweepAngle = 290f,
                        useCenter = false,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(orbAccent.copy(alpha = 0.9f), colors.indigo),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isStreakSafeToday) Icons.Rounded.AutoAwesome else Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${enrollment.languageName} • ${enrollment.nativeName}",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (isStreakSafeToday) {
                        "Today's streak is locked (${currentStreak}d)! Ready for Level ${enrollment.currentChapterNumber}?"
                    } else {
                        "Complete 1 lesson today to keep your ${currentStreak}d streak alive."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = orbAccent,
                )
                Text(
                    text = "Level ${enrollment.currentChapterNumber} of $totalUnlocked • ${enrollment.difficulty.replaceFirstChar { it.uppercase() }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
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
            .padding(top = 8.dp),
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
                LinearProgressIndicator(
                    progress = { ratio },
                    color = unit.accent,
                    trackColor = colors.bgPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .height(7.dp)
                        .clip(RoundedCornerShape(999.dp)),
                )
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

    val pulseTransition = rememberInfiniteTransition(label = "node_${ch.chapterNumber}")
    val haloScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "halo",
    )
    val startBounce by pulseTransition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "start_bounce",
    )

    val nodeGradient = when {
        ch.isCompleted -> Brush.linearGradient(listOf(colors.emerald, colors.cyan))
        isGrammar && ch.isUnlocked -> Brush.linearGradient(listOf(colors.violet, colors.amber))
        isCurrent -> Brush.linearGradient(listOf(colors.indigo, row.unitAccent))
        ch.isUnlocked -> Brush.linearGradient(listOf(colors.indigo, colors.bgInteractive))
        else -> Brush.linearGradient(listOf(colors.bgElevated, colors.bgInteractive))
    }

    val ringColor = when {
        isCurrent -> colors.cyan
        ch.isCompleted -> colors.emerald
        isGrammar && ch.isUnlocked -> colors.amber
        ch.isUnlocked -> row.unitAccent.copy(alpha = 0.65f)
        else -> colors.glassStroke
    }

    val maxShiftPx = 78.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Curved spline connectors to previous and next S-curve nodes
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp),
        ) {
            val shiftPx = maxShiftPx.toPx()
            val cx = size.width / 2f + row.curveX * shiftPx
            val cy = size.height / 2f

            if (row.prevCurveX != null) {
                val px = size.width / 2f + row.prevCurveX * shiftPx
                val path = Path().apply {
                    moveTo(px, 0f)
                    cubicTo(px, cy * 0.45f, cx, cy * 0.55f, cx, cy)
                }
                drawPath(
                    path = path,
                    color = if (ch.isUnlocked) row.unitAccent.copy(alpha = 0.42f) else colors.glassStroke.copy(alpha = 0.4f),
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            if (row.nextCurveX != null) {
                val nx = size.width / 2f + row.nextCurveX * shiftPx
                val path = Path().apply {
                    moveTo(cx, cy)
                    cubicTo(cx, cy + (size.height - cy) * 0.45f, nx, cy + (size.height - cy) * 0.55f, nx, size.height)
                }
                drawPath(
                    path = path,
                    color = if (ch.isCompleted) colors.emerald.copy(alpha = 0.42f) else colors.glassStroke.copy(alpha = 0.35f),
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.offset(x = maxShiftPx * row.curveX),
        ) {
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .graphicsLayer { translationY = startBounce }
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.cyan)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "START",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.bgPrimary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(84.dp),
            ) {
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .size(82.dp)
                            .graphicsLayer {
                                scaleX = haloScale
                                scaleY = haloScale
                            }
                            .clip(nodeShape)
                            .border(2.5.dp, colors.cyan.copy(alpha = 0.55f), nodeShape),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(nodeShape)
                        .background(nodeGradient)
                        .border(if (isCurrent || isGrammar) 2.2.dp else 1.2.dp, ringColor, nodeShape)
                        .clickable(onClick = onTapNode),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        !ch.isUnlocked -> Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Locked",
                            tint = colors.textMuted,
                            modifier = Modifier.size(24.dp),
                        )
                        ch.isCompleted -> Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Completed",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp),
                        )
                        isGrammar -> Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Grammar Mastery",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp),
                        )
                        else -> Text(
                            text = "${ch.chapterNumber}",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isGrammar) "Level ${ch.chapterNumber} • GRAMMAR" else "Level ${ch.chapterNumber}",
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
                        text = "${ch.lessonsCompletedCount}/15",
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

@Composable
private fun SectionRowCard(
    title: String,
    lessons: List<LessonItemDto>,
    isGrammar: Boolean,
    onStartLesson: (Int) -> Unit,
) {
    val colors = LocalOpenWordColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.bgPrimary.copy(alpha = 0.72f))
            .border(1.dp, colors.glassStroke, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = colors.textSecondary,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            lessons.forEach { lesson ->
                val bg = when {
                    lesson.isCompleted -> colors.emerald.copy(alpha = 0.22f)
                    lesson.isUnlocked -> if (isGrammar) colors.amber.copy(alpha = 0.24f) else colors.cyan.copy(alpha = 0.22f)
                    else -> colors.bgInteractive
                }
                val stroke = when {
                    lesson.isCompleted -> colors.emerald
                    lesson.isUnlocked -> if (isGrammar) colors.amber else colors.cyan
                    else -> colors.glassStroke
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bg)
                        .border(1.dp, stroke, RoundedCornerShape(10.dp))
                        .clickable(enabled = lesson.isUnlocked) { onStartLesson(lesson.lessonNumber) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (lesson.isCompleted) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Lesson ${lesson.lessonNumber} Complete",
                            tint = colors.emerald,
                            modifier = Modifier.size(18.dp),
                        )
                    } else if (!lesson.isUnlocked) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Locked",
                            tint = colors.textMuted,
                            modifier = Modifier.size(16.dp),
                        )
                    } else {
                        Text(
                            text = "${lesson.lessonNumber}",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isGrammar) colors.amber else colors.cyan,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
