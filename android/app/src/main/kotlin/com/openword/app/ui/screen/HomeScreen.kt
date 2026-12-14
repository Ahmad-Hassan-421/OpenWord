package com.openword.app.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.openword.app.core.model.ChapterDetailDto
import com.openword.app.core.model.ChapterGuidebookDto
import com.openword.app.core.model.ChapterSummaryDto
import com.openword.app.core.model.ChaptersPageDto
import com.openword.app.core.model.EnrollmentDto
import com.openword.app.core.model.LessonItemDto
import com.openword.app.ui.components.ErrorBanner
import com.openword.app.ui.theme.LocalOpenWordColors
import kotlinx.coroutines.launch
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    activeEnrollment: EnrollmentDto?,
    chaptersPage: ChaptersPageDto?,
    expandedChapterNumber: Int?,
    expandedChapterDetail: ChapterDetailDto?,
    isLoading: Boolean,
    errorMessage: String?,
    onRefreshRoadmap: (EnrollmentDto, Int?) -> Unit,
    onToggleChapter: (String, Int) -> Unit,
    onStartLesson: (enrollmentId: String, chapterNumber: Int, lessonNumber: Int) -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var guidebookToShow by remember { mutableStateOf<ChapterGuidebookDto?>(null) }

    LaunchedEffect(activeEnrollment?.id) {
        if (activeEnrollment != null && chaptersPage?.enrollmentId != activeEnrollment.id) {
            onRefreshRoadmap(activeEnrollment, null)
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

    val totalUnlocked = chaptersPage?.totalChaptersUnlocked ?: activeEnrollment.totalChaptersUnlocked
    val currentWindowOffset = chaptersPage?.offset ?: (((activeEnrollment.currentChapterNumber - 1) / 60) * 60)
    val windowStarts = remember(totalUnlocked) {
        (0 until totalUnlocked step 60).toList()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Active Course Header + 60-Level Range Picker
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bgElevated.copy(alpha = 0.72f))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "${activeEnrollment.languageName} • ${activeEnrollment.nativeName}",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "Level ${activeEnrollment.currentChapterNumber} of $totalUnlocked • ${activeEnrollment.difficulty.replaceFirstChar { it.uppercase() }} Tier",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.cyan,
                        )
                    }
                    Text(
                        text = "5+1 Grammar",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.amber,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.amber.copy(alpha = 0.14f))
                            .border(1.dp, colors.amber.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }

                // 60-Level Window Selector (Levels 1-60, 61-120, ..., 481-500+)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    windowStarts.forEach { startOffset ->
                        val startLvl = startOffset + 1
                        val endLvl = minOf(startOffset + 60, totalUnlocked)
                        val selected = startOffset == currentWindowOffset
                        val containsCurrent = activeEnrollment.currentChapterNumber in startLvl..endLvl
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        selected -> colors.indigo
                                        containsCurrent -> colors.bgInteractive
                                        else -> colors.bgPrimary
                                    },
                                )
                                .border(
                                    1.dp,
                                    when {
                                        selected -> colors.cyan
                                        containsCurrent -> colors.amber.copy(alpha = 0.6f)
                                        else -> colors.glassStroke
                                    },
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable { onRefreshRoadmap(activeEnrollment, startOffset) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "Levels $startLvl–$endLvl",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) Color.White else if (containsCurrent) colors.amber else colors.textSecondary,
                            )
                        }
                    }
                }
            }

            ErrorBanner(errorMessage)

            if (isLoading && chaptersPage == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = colors.cyan)
                }
            } else {
                val chapters = chaptersPage?.chapters.orEmpty()
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    itemsIndexed(
                        items = chapters,
                        key = { _, item -> item.id },
                    ) { index, chapter ->
                        val isCurrent = chapter.chapterNumber == activeEnrollment.currentChapterNumber
                        val isExpanded = expandedChapterNumber == chapter.chapterNumber
                        val detailForThis = expandedChapterDetail?.takeIf {
                            it.chapter.chapterNumber == chapter.chapterNumber
                        }

                        // Subtle winding offset for the level node badge
                        val waveOffsetDp = (sin(index * 0.85) * 24.0).dp

                        LevelNodeCard(
                            chapter = chapter,
                            isCurrent = isCurrent,
                            isExpanded = isExpanded,
                            chapterDetail = detailForThis,
                            waveOffset = waveOffsetDp,
                            onToggleExpand = {
                                if (chapter.isUnlocked) {
                                    onToggleChapter(activeEnrollment.id, chapter.chapterNumber)
                                }
                            },
                            onOpenGuidebook = { guidebook ->
                                guidebookToShow = guidebook
                            },
                            onStartLesson = { lessonNum ->
                                onStartLesson(activeEnrollment.id, chapter.chapterNumber, lessonNum)
                            },
                        )
                    }
                }
            }
        }

        // Floating "Jump to Current Level" button
        FloatingActionButton(
            onClick = {
                val currentChap = activeEnrollment.currentChapterNumber
                val targetWindow = ((currentChap - 1) / 60) * 60
                if (chaptersPage?.offset != targetWindow) {
                    onRefreshRoadmap(activeEnrollment, targetWindow)
                } else {
                    val idx = chaptersPage.chapters.indexOfFirst { it.chapterNumber == currentChap }
                    if (idx >= 0) {
                        scope.launch { listState.animateScrollToItem(idx) }
                    }
                }
            },
            containerColor = colors.cyan,
            contentColor = colors.bgPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(imageVector = Icons.Rounded.MyLocation, contentDescription = "Jump to Current Level")
                Text(
                    text = "Lvl ${activeEnrollment.currentChapterNumber}",
                    fontWeight = FontWeight.Bold,
                )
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
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MenuBook,
                        contentDescription = "Guidebook",
                        tint = colors.amber,
                    )
                    Text(
                        text = "Level Guidebook",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                    )
                }

                Text(
                    text = activeGuidebook.summary,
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
                                text = rule.explanation,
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
private fun LevelNodeCard(
    chapter: ChapterSummaryDto,
    isCurrent: Boolean,
    isExpanded: Boolean,
    chapterDetail: ChapterDetailDto?,
    waveOffset: androidx.compose.ui.unit.Dp,
    onToggleExpand: () -> Unit,
    onOpenGuidebook: (ChapterGuidebookDto) -> Unit,
    onStartLesson: (Int) -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val isGrammar = chapter.chapterType == "grammar"

    val borderColor = when {
        isCurrent && isGrammar -> colors.amber
        isCurrent -> colors.cyan
        chapter.isCompleted -> colors.emerald.copy(alpha = 0.65f)
        isGrammar && chapter.isUnlocked -> colors.violet.copy(alpha = 0.7f)
        else -> colors.glassStroke
    }

    val badgeGradient = when {
        chapter.isCompleted -> Brush.linearGradient(listOf(colors.emerald, colors.cyan))
        isGrammar && chapter.isUnlocked -> Brush.linearGradient(listOf(colors.violet, colors.amber))
        isCurrent -> Brush.linearGradient(listOf(colors.indigo, colors.cyan))
        chapter.isUnlocked -> Brush.linearGradient(listOf(colors.indigo, colors.bgInteractive))
        else -> Brush.linearGradient(listOf(colors.bgInteractive, colors.bgInteractive))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = chapter.isUnlocked, onClick = onToggleExpand),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrent) colors.bgInteractive else colors.bgElevated,
        ),
        border = BorderStroke(if (isCurrent || isGrammar) 1.5.dp else 1.dp, borderColor),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Winding Level Node Emblem
                Box(
                    modifier = Modifier
                        .offset(x = waveOffset * 0.25f)
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(badgeGradient)
                        .border(
                            width = if (isCurrent) 2.5.dp else 1.dp,
                            color = if (isCurrent) Color.White else borderColor,
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        !chapter.isUnlocked -> Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Locked",
                            tint = colors.textMuted,
                        )
                        chapter.isCompleted -> Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Completed",
                            tint = Color.White,
                        )
                        isGrammar -> Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Grammar Mastery",
                            tint = Color.White,
                        )
                        else -> Text(
                            text = "${chapter.chapterNumber}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Level ${chapter.chapterNumber}",
                            style = MaterialTheme.typography.labelLarge,
                            color = when {
                                isGrammar -> colors.amber
                                isCurrent -> colors.cyan
                                else -> colors.textSecondary
                            },
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "• ${chapter.cefrLevel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted,
                        )
                        if (isGrammar) {
                            Text(
                                text = "GRAMMAR MASTERY",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.amber,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.violet.copy(alpha = 0.25f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }

                    Text(
                        text = chapter.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (chapter.isUnlocked) colors.textPrimary else colors.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (chapter.isUnlocked) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LinearProgressIndicator(
                                progress = { (chapter.lessonsCompletedCount / 15f).coerceIn(0f, 1f) },
                                color = if (isGrammar) colors.amber else colors.cyan,
                                trackColor = colors.bgPrimary,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                            )
                            Text(
                                text = "${chapter.lessonsCompletedCount}/15",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }

                if (chapter.isUnlocked) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = "Expand Level",
                        tint = colors.textSecondary,
                    )
                }
            }

            // Expanded 3 Sections x 5 Lessons Drawer
            AnimatedVisibility(visible = isExpanded && chapter.isUnlocked) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = chapter.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )

                    if (chapterDetail == null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = colors.cyan,
                                strokeWidth = 2.dp,
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { onOpenGuidebook(chapterDetail.guidebook) },
                                border = BorderStroke(1.dp, colors.amber.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MenuBook,
                                    contentDescription = "Guidebook",
                                    tint = colors.amber,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Guidebook", color = colors.amber)
                            }

                            val nextLesson = chapterDetail.lessons.firstOrNull { !it.isCompleted && it.isUnlocked }
                                ?: chapterDetail.lessons.firstOrNull()
                            if (nextLesson != null) {
                                Button(
                                    onClick = { onStartLesson(nextLesson.lessonNumber) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isGrammar) colors.amber else colors.cyan,
                                        contentColor = colors.bgPrimary,
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1.3f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Start",
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Start Lesson ${nextLesson.lessonNumber}",
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }

                        // 3 Sections of 5 Lessons
                        val sections = chapterDetail.lessons.groupBy { it.sectionNumber }
                        (1..3).forEach { secNum ->
                            val secTitle = when (secNum) {
                                1 -> "Section 1 • Foundation (1–5)"
                                2 -> "Section 2 • Practice & Drills (6–10)"
                                else -> "Section 3 • Mastery & Checkpoint (11–15)"
                            }
                            val secLessons = sections[secNum].orEmpty()
                            SectionRowCard(
                                title = secTitle,
                                lessons = secLessons,
                                isGrammar = isGrammar,
                                onStartLesson = onStartLesson,
                            )
                        }
                    }
                }
            }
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
