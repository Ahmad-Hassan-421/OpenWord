package com.openword.app.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.openword.app.core.audio.LocalSounds
import com.openword.app.core.audio.Sound
import com.openword.app.core.model.CompleteLessonResponseDto
import com.openword.app.core.model.PuzzleGainDto
import com.openword.app.core.progress.DailyQuest
import com.openword.app.ui.art.AtlasMascot
import com.openword.app.ui.art.AtlasMood
import com.openword.app.ui.components.AtlasSays
import com.openword.app.ui.components.CelebrationConfettiOverlay
import com.openword.app.ui.components.DailyQuestsCard
import com.openword.app.ui.components.PUZZLE_PIECES
import com.openword.app.ui.components.PuzzleBoard
import com.openword.app.ui.components.SunRays
import com.openword.app.ui.components.TactileButton
import com.openword.app.ui.components.appear
import com.openword.app.ui.components.pulsing
import com.openword.app.ui.theme.LocalOpenWordColors
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private enum class CompletePage { RESULT, PUZZLE, TODAY }

/** Celebrates a saved lesson one thing at a time: the result, the puzzle piece, then the day so far. */
@Composable
fun LessonCompleteScreen(
    result: CompleteLessonResponseDto,
    chapterNumber: Int,
    lessonNumber: Int,
    languageName: String,
    quests: List<DailyQuest>,
    onContinue: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val pages = remember(result) {
        CompletePage.entries.filter { it != CompletePage.PUZZLE || result.rewards.puzzle != null }
    }
    var index by remember(result) { mutableIntStateOf(0) }
    fun next() {
        if (index < pages.lastIndex) index++ else onContinue()
    }
    BackHandler(onBack = ::next)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .systemBarsPadding(),
    ) {
        Column(Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = pages[index],
                transitionSpec = {
                    (slideInHorizontally(spring(0.8f, 300f)) { it } + fadeIn()) togetherWith (slideOutHorizontally { -it } + fadeOut())
                },
                label = "page",
                modifier = Modifier.weight(1f),
            ) { page ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
                ) {
                    when (page) {
                        CompletePage.RESULT -> ResultPage(result, "Level $chapterNumber • Lesson $lessonNumber • $languageName")
                        CompletePage.PUZZLE -> result.rewards.puzzle?.let { PuzzlePage(it) }
                        CompletePage.TODAY -> TodayPage(result, quests)
                    }
                }
            }
            TactileButton(
                text = "Continue",
                color = colors.emerald,
                onClick = ::next,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
        CelebrationConfettiOverlay(
            triggerKey = result,
            visible = index == 0,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun ColumnScope.ResultPage(result: CompleteLessonResponseDto, lessonName: String) {
    val colors = LocalOpenWordColors.current
    val sounds = LocalSounds.current
    val accent = if (result.isPerfectLesson) colors.amber else colors.emerald
    val counter = remember { Animatable(0f) }
    LaunchedEffect(result) {
        sounds?.play(if (result.isPerfectLesson) Sound.PERFECT else Sound.LESSON_COMPLETE)
        delay(450)
        counter.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
    }
    fun counted(value: Int) = (value * counter.value).roundToInt()

    Box(contentAlignment = Alignment.Center) {
        SunRays(accent, Modifier.size(280.dp))
        AtlasMascot(AtlasMood.CELEBRATE, 230.dp)
    }
    Text(
        text = when {
            result.chapterCompleted -> "Level complete!"
            result.isPerfectLesson -> "Perfect lesson!"
            else -> "Lesson complete!"
        },
        style = MaterialTheme.typography.displayLarge,
        color = accent,
        textAlign = TextAlign.Center,
        modifier = Modifier.appear(1),
    )
    Text(lessonName, style = MaterialTheme.typography.labelLarge, color = colors.textSecondary, textAlign = TextAlign.Center)
    Text(
        text = result.commentaryMessage,
        style = MaterialTheme.typography.bodyLarge,
        color = colors.textPrimary,
        textAlign = TextAlign.Center,
        modifier = Modifier.appear(2),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .appear(3),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StatTile(Icons.Rounded.AutoAwesome, "+${counted(result.xpEarned)}", "XP", colors.cyan)
        StatTile(Icons.Rounded.TrackChanges, "${counted(result.accuracyPercent)}%", "First try", colors.emerald)
        StatTile(Icons.Rounded.Bolt, "${counted(result.maxAnswerStreakInLesson)}", "In a row", colors.amber)
    }
}

@Composable
private fun ColumnScope.PuzzlePage(puzzle: PuzzleGainDto) {
    val colors = LocalOpenWordColors.current
    var isLaid by remember { mutableStateOf(false) }
    val gained = (puzzle.pieces - puzzle.piecesBefore).coerceAtLeast(1)
    val left = PUZZLE_PIECES - puzzle.pieces
    Text(
        text = when {
            isLaid && puzzle.isComplete -> "Puzzle complete!"
            gained == 1 -> "You found a puzzle piece!"
            else -> "You found $gained puzzle pieces!"
        },
        style = MaterialTheme.typography.headlineMedium,
        color = colors.textPrimary,
        fontWeight = FontWeight.ExtraBold,
        textAlign = TextAlign.Center,
    )
    PuzzleBoard(
        avatarId = puzzle.avatarId,
        pieces = puzzle.pieces,
        piecesBefore = puzzle.piecesBefore,
        onLaid = { isLaid = true },
        modifier = Modifier
            .pulsing(0.03f, enabled = isLaid && puzzle.isComplete)
            .size(260.dp),
    )
    AtlasSays(
        mood = if (puzzle.isComplete && isLaid) AtlasMood.CELEBRATE else AtlasMood.CHEER,
        text = when {
            !isLaid -> "Where does this one go?"
            puzzle.isComplete -> "${puzzle.name} is yours now!"
            left == 1 -> "Just 1 more piece and ${puzzle.name} is yours!"
            else -> "$left more pieces and ${puzzle.name} is yours."
        },
    )
}

@Composable
private fun ColumnScope.TodayPage(result: CompleteLessonResponseDto, quests: List<DailyQuest>) {
    val colors = LocalOpenWordColors.current
    val flame = remember { Animatable(0f) }
    LaunchedEffect(Unit) { flame.animateTo(1f, spring(0.4f, 160f)) }
    Icon(
        imageVector = Icons.Rounded.LocalFireDepartment,
        contentDescription = null,
        tint = colors.amber,
        modifier = Modifier
            .graphicsLayer {
                scaleX = flame.value
                scaleY = flame.value
            }
            .pulsing(0.06f)
            .size(130.dp),
    )
    Text(
        text = "${result.currentStreak}-day streak",
        style = MaterialTheme.typography.displayLarge,
        color = colors.amber,
        textAlign = TextAlign.Center,
    )
    Text(
        text = if (result.currentStreak >= result.longestStreak && result.currentStreak > 1) {
            "This is your longest streak ever!"
        } else {
            "Come back tomorrow to keep it burning!"
        },
        style = MaterialTheme.typography.bodyLarge,
        color = colors.textSecondary,
        textAlign = TextAlign.Center,
    )
    DailyQuestsCard(quests, Modifier.appear(2))
}
