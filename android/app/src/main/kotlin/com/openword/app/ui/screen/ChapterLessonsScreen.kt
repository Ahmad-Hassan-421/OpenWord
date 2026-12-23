package com.openword.app.ui.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.openword.app.core.model.ChapterDetailDto
import com.openword.app.core.model.LessonItemDto
import com.openword.app.core.network.ApiErrorType
import com.openword.app.core.network.ApiResult
import com.openword.app.core.network.OpenWordApi
import com.openword.app.core.network.safeApiCall
import com.openword.app.core.util.MarkdownFormatter
import com.openword.app.ui.components.CelebrationConfettiOverlay
import com.openword.app.ui.components.HomePathSkeleton
import com.openword.app.ui.components.LocalToastController
import com.openword.app.ui.components.OpenWordErrorView
import com.openword.app.ui.components.TactileButton
import com.openword.app.ui.components.TrailCallout
import com.openword.app.ui.components.TrailNode
import com.openword.app.ui.components.edge
import com.openword.app.ui.components.trailPath
import com.openword.app.ui.theme.LocalOpenWordColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

private val MAX_NODE_SHIFT = 54.dp
private val TRAIL_SPACING = 8.dp

private sealed interface TrailRow {
    val key: String
    val contentType: String

    data class SectionDivider(
        val sectionNumber: Int,
        val title: String,
        val subtitle: String,
        val completedCount: Int,
        val totalCount: Int,
        val accent: Color,
    ) : TrailRow {
        override val key = "section_$sectionNumber"
        override val contentType = "section_divider"
    }

    data class LessonNode(
        val lesson: LessonItemDto,
        val curveX: Float,
        val nextCurveX: Float?,
        val isPreviousCompleted: Boolean?,
        val isActiveNext: Boolean,
        val justUnlocked: Boolean,
    ) : TrailRow {
        override val key = "lesson_${lesson.lessonNumber}"
        override val contentType = "lesson_node"
    }
}

private data class ArchetypeVisual(
    val label: String,
    val icon: ImageVector,
    val color: Color,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChapterLessonsScreen(
    api: OpenWordApi,
    enrollmentId: String,
    chapterNumber: Int,
    isRtl: Boolean = false,
    justCompletedLessonNumber: Int? = null,
    onBack: () -> Unit,
    onStartLesson: (lessonNumber: Int) -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val toast = LocalToastController.current
    val listState = rememberLazyListState()

    var detail by remember { mutableStateOf<ChapterDetailDto?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var errorType by remember { mutableStateOf<ApiErrorType?>(null) }
    var reloadTrigger by remember { mutableIntStateOf(0) }
    var showGuidebookSheet by remember { mutableStateOf(false) }

    LaunchedEffect(enrollmentId, chapterNumber, reloadTrigger, justCompletedLessonNumber) {
        isLoading = detail == null
        errorMessage = null
        errorType = null
        when (val res = safeApiCall { api.getChapterDetail(enrollmentId, chapterNumber) }) {
            is ApiResult.Success -> {
                detail = res.data
                isLoading = false
            }
            is ApiResult.Error -> {
                errorMessage = res.message
                errorType = res.type
                isLoading = false
            }
            ApiResult.Loading -> Unit
        }
    }

    val unitPalette = listOf(colors.indigoBright, colors.cyan, colors.emerald, colors.amber, colors.violet)
    val unitIndex = ((chapterNumber - 1) / 10).coerceAtLeast(0)
    val baseAccent = if (chapterNumber % 6 == 0) colors.violet else unitPalette[unitIndex % unitPalette.size]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .systemBarsPadding(),
    ) {
        ChapterAuroraBackdrop(accent = baseAccent, modifier = Modifier.fillMaxSize())

        if (isLoading && detail == null) {
            HomePathSkeleton(modifier = Modifier.fillMaxSize())
            return@Box
        }

        val currentDetail = detail
        if (currentDetail == null) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                    }
                    Text("Level $chapterNumber", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                }
                OpenWordErrorView(
                    errorType = errorType ?: ApiErrorType.SERVER,
                    message = errorMessage ?: "Unable to load lessons for Level $chapterNumber",
                    onRetry = { reloadTrigger++ },
                    modifier = Modifier.weight(1f),
                )
            }
            return@Box
        }

        val chapter = currentDetail.chapter
        val isGrammar = chapter.chapterType == "grammar"
        val lessons = currentDetail.lessons.sortedBy { it.lessonNumber }
        val activeNextLesson = lessons.firstOrNull { !it.isCompleted && it.isUnlocked } ?: lessons.lastOrNull()
        val unlockedLessonTarget = justCompletedLessonNumber?.let { it + 1 }

        val trailRows = remember(lessons, activeNextLesson?.lessonNumber, unlockedLessonTarget) {
            buildList {
                val grouped = lessons.groupBy { it.sectionNumber }
                (1..3).forEach { secNum ->
                    val secLessons = grouped[secNum].orEmpty()
                    if (secLessons.isEmpty()) return@forEach
                    val (secTitle, secSubtitle, secAccent) = when (secNum) {
                        1 -> Triple("Section 1 • Foundation", "Core vocabulary & micro-patterns", colors.cyan)
                        2 -> Triple("Section 2 • Reading & Listening", "Audio drills, passages & real context", colors.amber)
                        else -> Triple("Section 3 • Mastery & Story", "Dialogues, synthesis & Level checkpoint", colors.emerald)
                    }
                    add(
                        TrailRow.SectionDivider(
                            sectionNumber = secNum,
                            title = secTitle,
                            subtitle = secSubtitle,
                            completedCount = secLessons.count { it.isCompleted },
                            totalCount = secLessons.size,
                            accent = if (isGrammar) colors.violet else secAccent,
                        ),
                    )
                    secLessons.forEachIndexed { idx, lesson ->
                        val curveX = sin(idx * 0.92).toFloat()
                        val nextCurveX = if (idx < secLessons.lastIndex) sin((idx + 1) * 0.92).toFloat() else null
                        add(
                            TrailRow.LessonNode(
                                lesson = lesson,
                                curveX = curveX,
                                nextCurveX = nextCurveX,
                                isPreviousCompleted = secLessons.getOrNull(idx - 1)?.isCompleted,
                                isActiveNext = activeNextLesson?.lessonNumber == lesson.lessonNumber,
                                justUnlocked = unlockedLessonTarget == lesson.lessonNumber && lesson.isUnlocked,
                            ),
                        )
                    }
                }
            }
        }

        // Scroll softly toward active lesson on entry
        LaunchedEffect(activeNextLesson?.lessonNumber) {
            val activeNum = activeNextLesson?.lessonNumber ?: return@LaunchedEffect
            val idx = trailRows.indexOfFirst { it is TrailRow.LessonNode && it.lesson.lessonNumber == activeNum }
            if (idx > 1) {
                listState.animateScrollToItem((idx - 1).coerceAtLeast(0))
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(TRAIL_SPACING),
        ) {
            item(key = "chapter_hero", contentType = "hero") {
                ChapterHeroHeader(
                    detail = currentDetail,
                    isGrammar = isGrammar,
                    accent = baseAccent,
                    onBack = onBack,
                    onOpenGuidebook = { showGuidebookSheet = true },
                    onStartActive = {
                        activeNextLesson?.let { onStartLesson(it.lessonNumber) }
                    },
                )
            }

            items(
                items = trailRows,
                key = { it.key },
                contentType = { it.contentType },
            ) { row ->
                when (row) {
                    is TrailRow.SectionDivider -> {
                        SectionTrailBanner(row = row)
                    }
                    is TrailRow.LessonNode -> {
                        val visual = archetypeVisual(row.lesson.lessonArchetype, isGrammar, colors)
                        LessonSteppingStoneNode(
                            row = row,
                            visual = visual,
                            onTap = {
                                if (!row.lesson.isUnlocked) {
                                    toast.showInfo("Complete earlier lessons to unlock Lesson ${row.lesson.lessonNumber}.")
                                } else {
                                    onStartLesson(row.lesson.lessonNumber)
                                }
                            },
                        )
                    }
                }
            }
        }

        if (justCompletedLessonNumber != null) {
            CelebrationConfettiOverlay(
                triggerKey = justCompletedLessonNumber,
                visible = true,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    if (showGuidebookSheet && detail != null) {
        val currentDetail = detail!!
        val layoutDir = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        ModalBottomSheet(
            onDismissRequest = { showGuidebookSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.bgElevated,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Level $chapterNumber Guidebook",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.amber,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = MarkdownFormatter.toAnnotatedString(currentDetail.guidebook.summary, codeColor = colors.cyan),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                currentDetail.guidebook.rules.forEach { rule ->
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
                            Text(rule.title, style = MaterialTheme.typography.titleMedium, color = colors.cyan)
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
                                Text(rule.exampleTransliteration, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                            }
                            Text(rule.exampleEnglish, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChapterHeroHeader(
    detail: ChapterDetailDto,
    isGrammar: Boolean,
    accent: Color,
    onBack: () -> Unit,
    onOpenGuidebook: () -> Unit,
    onStartActive: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val ch = detail.chapter
    val progressRatio = (ch.lessonsCompletedCount.toFloat() / detail.lessons.size.coerceAtLeast(1)).coerceIn(0f, 1f)
    val animatedArc by animateFloatAsState(
        targetValue = progressRatio,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "chapter_arc",
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = colors.bgElevated.copy(alpha = 0.94f)),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.22f), Color.Transparent),
                    ),
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Levels",
                            tint = colors.textPrimary,
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "LEVEL ${ch.chapterNumber}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isGrammar) colors.amber else colors.cyan,
                                fontWeight = FontWeight.ExtraBold,
                                softWrap = false,
                                maxLines = 1,
                            )
                            Text(
                                text = ch.cefrLevel,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                softWrap = false,
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(accent.copy(alpha = 0.3f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                            if (isGrammar) {
                                Text(
                                    text = "GRAMMAR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.amber,
                                    fontWeight = FontWeight.Bold,
                                    softWrap = false,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(colors.violet.copy(alpha = 0.3f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text(
                            text = ch.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Animated progress arc
                Box(
                    modifier = Modifier.size(64.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                        val pad = 4.dp.toPx()
                        val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                        drawArc(
                            color = colors.glassStroke,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = stroke,
                        )
                        drawArc(
                            color = if (ch.isCompleted) colors.emerald else colors.cyan,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedArc,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = stroke,
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${ch.lessonsCompletedCount}/${detail.lessons.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }

            Text(
                text = ch.description,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = ch.targetWordCountRange,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    softWrap = false,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.bgInteractive)
                        .border(1.dp, colors.glassStroke, RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
                if (ch.totalQuestionsAnswered > 0) {
                    val eff = ((ch.totalCorrectFirstTry * 100f) / ch.totalQuestionsAnswered).roundToInt().coerceIn(0, 100)
                    Text(
                        text = "$eff% Efficiency",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.emerald,
                        fontWeight = FontWeight.Bold,
                        softWrap = false,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.emerald.copy(alpha = 0.16f))
                            .border(1.dp, colors.emerald.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TactileButton(
                    text = "Guidebook",
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                    color = colors.bgInteractive,
                    contentColor = colors.amber,
                    onClick = onOpenGuidebook,
                    modifier = Modifier.weight(1f),
                )

                val nextLesson = detail.lessons.firstOrNull { !it.isCompleted && it.isUnlocked } ?: detail.lessons.firstOrNull()
                if (nextLesson != null) {
                    TactileButton(
                        text = if (nextLesson.isCompleted) "Replay" else "Lesson ${nextLesson.lessonNumber}",
                        icon = Icons.Rounded.PlayArrow,
                        color = if (isGrammar) colors.amber else colors.cyan,
                        onClick = onStartActive,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTrailBanner(row: TrailRow.SectionDivider) {
    val colors = LocalOpenWordColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = colors.bgInteractive.copy(alpha = 0.88f)),
        border = BorderStroke(1.dp, row.accent.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = row.accent,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = row.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
            Text(
                text = "${row.completedCount}/${row.totalCount}",
                style = MaterialTheme.typography.labelLarge,
                color = if (row.completedCount == row.totalCount) colors.emerald else colors.textPrimary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun LessonSteppingStoneNode(
    row: TrailRow.LessonNode,
    visual: ArchetypeVisual,
    onTap: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val lesson = row.lesson
    val isHighlighted = row.isActiveNext || row.justUnlocked
    val nodeColor = if (lesson.isCompleted) colors.emerald else visual.color

    val entryScale = remember { Animatable(0.86f) }
    LaunchedEffect(Unit) {
        delay((lesson.lessonNumber % 5) * 35L)
        entryScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy))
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
                color = if (lesson.isCompleted) colors.emerald.edge() else colors.bgInteractive,
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .offset(x = MAX_NODE_SHIFT * row.curveX)
                .graphicsLayer {
                    scaleX = entryScale.value
                    scaleY = entryScale.value
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (isHighlighted) {
                TrailCallout(
                    text = when {
                        row.justUnlocked -> "UNLOCKED!"
                        lesson.isCompleted -> "REPLAY"
                        lesson.lessonNumber == 1 -> "START"
                        else -> "NEXT"
                    },
                    color = nodeColor,
                )
            }

            TrailNode(
                onClick = onTap,
                color = nodeColor,
                size = if (isHighlighted) 78.dp else 68.dp,
                isCurrent = isHighlighted,
                isLocked = !lesson.isUnlocked,
            ) {
                Icon(
                    imageVector = when {
                        !lesson.isUnlocked -> Icons.Rounded.Lock
                        lesson.isCompleted -> Icons.Rounded.Check
                        else -> visual.icon
                    },
                    contentDescription = "Lesson ${lesson.lessonNumber}" + when {
                        !lesson.isUnlocked -> ", locked"
                        lesson.isCompleted -> ", completed"
                        else -> ""
                    },
                    tint = if (lesson.isUnlocked) Color.White else colors.textMuted,
                    modifier = Modifier.size(32.dp),
                )
            }

            // Opaque label card below node keeps badges & titles completely clear of connector lines
            Column(
                modifier = Modifier
                    .widthIn(min = 148.dp, max = 232.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.bgPrimary.copy(alpha = 0.96f))
                    .border(1.dp, colors.glassStroke.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = visual.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (lesson.isUnlocked) visual.color else colors.textMuted,
                        fontWeight = FontWeight.Bold,
                        softWrap = false,
                        maxLines = 1,
                    )
                    if (lesson.isCompleted && lesson.bestAccuracy > 0) {
                        Text(
                            text = "${lesson.bestAccuracy}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.emerald,
                            fontWeight = FontWeight.Bold,
                            softWrap = false,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.emerald.copy(alpha = 0.16f))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }

                Text(
                    text = "${lesson.lessonNumber}. ${lesson.title}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (lesson.isUnlocked) colors.textPrimary else colors.textMuted,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (lesson.microTopic.isNotBlank()) {
                    Text(
                        text = lesson.microTopic,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (lesson.isUnlocked) colors.textSecondary else colors.textMuted,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun archetypeVisual(
    archetype: String,
    isGrammar: Boolean,
    colors: com.openword.app.ui.theme.OpenWordColors,
): ArchetypeVisual {
    val listeningColor = colors.indigoBright
    // Green is kept for finished lessons, so that a review never looks done before it is.
    val reviewColor = Color(0xFFEC5FA6)
    return when (archetype.trim().uppercase()) {
        "VOCAB_INTRO" -> ArchetypeVisual("Vocab Intro", Icons.Rounded.Star, colors.cyan)
        "WORD_BUILDER" -> ArchetypeVisual("Word Builder", Icons.Rounded.AutoAwesome, colors.cyan)
        "MICRO_GRAMMAR" -> ArchetypeVisual("Pattern Tip", Icons.Rounded.School, colors.violet)
        "LISTENING_LAB" -> ArchetypeVisual("Listening Lab", Icons.Rounded.Headphones, listeningColor)
        "LISTENING_DRILL" -> ArchetypeVisual("Audio Drill", Icons.Rounded.Headphones, listeningColor)
        "SECTION_REVIEW" -> ArchetypeVisual("Section Review", Icons.Rounded.Bolt, reviewColor)
        "READING_CORNER" -> ArchetypeVisual("Reading Corner", Icons.Rounded.AutoStories, colors.amber)
        "CONVERSATION_PRACTICE", "CONVERSATION_DRILL" -> ArchetypeVisual("Conversation", Icons.Rounded.ChatBubbleOutline, colors.coral)
        "READING_LISTENING_MIX" -> ArchetypeVisual("Read & Listen", Icons.Rounded.GraphicEq, colors.cyan)
        "BIDIRECTIONAL_DRILL" -> ArchetypeVisual("Two-Way Drill", Icons.Rounded.Translate, colors.cyan)
        "SCENARIO_PRACTICE" -> ArchetypeVisual("Real Scenario", Icons.Rounded.ChatBubbleOutline, colors.coral)
        "SPEAKING_STUDIO" -> ArchetypeVisual("Speaking Lab", Icons.Rounded.Mic, colors.coral)
        "GRAMMAR_IN_CONTEXT", "GRAMMAR_BUILDER" -> ArchetypeVisual("Grammar Drill", Icons.Rounded.School, colors.violet)
        "DIALOGUE_STORY", "STORY_DIALOGUE" -> ArchetypeVisual("Story", Icons.Rounded.ChatBubbleOutline, colors.coral)
        "CHAPTER_CHECKPOINT" -> ArchetypeVisual("Checkpoint", Icons.Rounded.EmojiEvents, colors.amber)
        "GRAMMAR_RULE_INTRO" -> ArchetypeVisual("Rule Blueprint", Icons.Rounded.School, colors.violet)
        "CONJUGATION_DRILL" -> ArchetypeVisual("Form Drill", Icons.Rounded.School, colors.violet)
        "CLOZE_BUILDER" -> ArchetypeVisual("Clause Builder", Icons.Rounded.AutoAwesome, colors.violet)
        "LISTENING_GRAMMAR", "SPOKEN_SYNTAX_LAB" -> ArchetypeVisual("Audio Syntax", Icons.Rounded.Headphones, listeningColor)
        "EXPANDED_RULES", "SYNTAX_TRANSFORMS" -> ArchetypeVisual("Syntax Lab", Icons.Rounded.School, colors.violet)
        "READING_GRAMMAR", "APPLIED_READING" -> ArchetypeVisual("Reading Grammar", Icons.Rounded.AutoStories, colors.amber)
        "SPOT_THE_MISTAKE" -> ArchetypeVisual("Spot Mistake", Icons.Rounded.FindReplace, colors.coral)
        "SPEED_REVIEW" -> ArchetypeVisual("Speed Review", Icons.Rounded.Bolt, reviewColor)
        else -> ArchetypeVisual(
            if (isGrammar) "Grammar Drill" else "Practice",
            Icons.Rounded.AutoAwesome,
            if (isGrammar) colors.violet else colors.cyan,
        )
    }
}

@Composable
private fun ChapterAuroraBackdrop(
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "chapter_aurora")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "aurora_drift",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val c1 = Offset(w * (0.25f + 0.1f * cos(drift)), h * 0.16f)
        val c2 = Offset(w * (0.76f - 0.1f * sin(drift)), h * 0.54f)
        drawCircle(
            brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.22f), Color.Transparent), c1, w * 0.65f),
            radius = w * 0.65f,
            center = c1,
        )
        drawCircle(
            brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.12f), Color.Transparent), c2, w * 0.55f),
            radius = w * 0.55f,
            center = c2,
        )
    }
}
