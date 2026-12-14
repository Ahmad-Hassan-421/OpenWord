package com.openword.app.ui.screen

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.openword.app.core.model.CompleteLessonRequestDto
import com.openword.app.core.model.CompleteLessonResponseDto
import com.openword.app.core.model.ExerciseDto
import com.openword.app.core.model.ExplainMistakeRequestDto
import com.openword.app.core.model.LessonDetailDto
import com.openword.app.core.model.MistakeReportItemDto
import com.openword.app.core.network.ApiClient
import com.openword.app.core.network.OpenWordApi
import com.openword.app.ui.components.ErrorBanner
import com.openword.app.ui.theme.LocalOpenWordColors
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.util.Locale

private data class FeedbackState(
    val isCorrect: Boolean,
    val userAnswer: String,
    val correctAnswer: String,
    val grammarNote: String?,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LessonPlayerScreen(
    api: OpenWordApi,
    enrollmentId: String,
    chapterNumber: Int,
    lessonNumber: Int,
    initialHearts: Int,
    soundEnabled: Boolean,
    onExit: () -> Unit,
    onCompleted: (CompleteLessonResponseDto) -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var lesson by remember { mutableStateOf<LessonDetailDto?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }

    val queue = remember { mutableStateListOf<ExerciseDto>() }
    var currentIndex by remember { mutableIntStateOf(0) }
    var firstPassCorrect by remember { mutableIntStateOf(0) }
    var totalFirstPass by remember { mutableIntStateOf(0) }
    var comboCount by remember { mutableIntStateOf(0) }
    var hearts by remember { mutableIntStateOf(initialHearts.coerceAtLeast(1)) }
    val recordedMistakes = remember { mutableStateListOf<MistakeReportItemDto>() }

    var showTransliteration by remember { mutableStateOf(true) }
    var showGuidebookSheet by remember { mutableStateOf(false) }

    // Per-exercise input state
    var selectedOption by remember { mutableStateOf<String?>(null) }
    val selectedWordBank = remember { mutableStateListOf<Int>() }
    var typedAnswer by remember { mutableStateOf("") }
    var speakingFallbackToTyping by remember { mutableStateOf(false) }
    var spokenTranscript by remember { mutableStateOf("") }
    var isListeningMic by remember { mutableStateOf(false) }

    // Match pairs state
    var selectedLeftId by remember { mutableStateOf<String?>(null) }
    val matchedPairIds = remember { mutableStateListOf<String>() }
    var pairMismatchFlash by remember { mutableStateOf(false) }

    // Feedback & AI Explain state
    var feedback by remember { mutableStateOf<FeedbackState?>(null) }
    var aiExplanation by remember { mutableStateOf<String?>(null) }
    var isLoadingAiExplain by remember { mutableStateOf(false) }

    // Completion state
    var isSubmittingCompletion by remember { mutableStateOf(false) }
    var completionResult by remember { mutableStateOf<CompleteLessonResponseDto?>(null) }

    // Text-To-Speech
    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
            }
        }
        instance
    }

    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    fun speakText(text: String, slow: Boolean = false) {
        if (!soundEnabled || !ttsReady || text.isBlank()) return
        val locale = Locale.forLanguageTag(lesson?.ttsLocale ?: "en-US")
        tts.language = locale
        tts.setSpeechRate(if (slow) 0.65f else 1.0f)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ow_tts_${System.currentTimeMillis()}")
    }

    // Speech Recognizer
    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else {
            null
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            speechRecognizer?.destroy()
        }
    }

    fun startSpeechRecognition() {
        val recognizer = speechRecognizer ?: run {
            speakingFallbackToTyping = true
            return
        }
        val tag = lesson?.ttsLocale ?: "en-US"
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { isListeningMic = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListeningMic = false }
            override fun onError(error: Int) { isListeningMic = false }
            override fun onResults(results: Bundle?) {
                isListeningMic = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val top = matches?.firstOrNull().orEmpty()
                if (top.isNotBlank()) spokenTranscript = top
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val top = matches?.firstOrNull().orEmpty()
                if (top.isNotBlank()) spokenTranscript = top
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        recognizer.startListening(intent)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            startSpeechRecognition()
        } else {
            speakingFallbackToTyping = true
        }
    }

    fun resetExerciseInputs() {
        selectedOption = null
        selectedWordBank.clear()
        typedAnswer = ""
        speakingFallbackToTyping = false
        spokenTranscript = ""
        isListeningMic = false
        selectedLeftId = null
        matchedPairIds.clear()
        pairMismatchFlash = false
        feedback = null
        aiExplanation = null
        isLoadingAiExplain = false
    }

    LaunchedEffect(enrollmentId, chapterNumber, lessonNumber) {
        isLoading = true
        loadError = null
        runCatching {
            api.getLessonDetail(enrollmentId, chapterNumber, lessonNumber)
        }.onSuccess { detail ->
            lesson = detail
            queue.clear()
            queue.addAll(detail.exercises)
            totalFirstPass = detail.exercises.size.coerceAtLeast(1)
            currentIndex = 0
            resetExerciseInputs()
            isLoading = false
        }.onFailure { ex ->
            loadError = ApiClient.extractErrorMessage(ex)
            isLoading = false
        }
    }

    if (isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bgPrimary),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(color = colors.cyan)
                Text(
                    text = "Preparing Level $chapterNumber • Lesson $lessonNumber with Gemini AI...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
        }
        return
    }

    if (loadError != null || lesson == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bgPrimary)
                .systemBarsPadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ErrorBanner(loadError ?: "Unable to load lesson")
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onExit) {
                Text("Back to Roadmap")
            }
        }
        return
    }

    val activeLesson = lesson!!
    val layoutDir = if (activeLesson.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    // Completed Celebration View
    val finished = completionResult
    if (finished != null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bgPrimary)
                .systemBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Lesson Complete",
                tint = colors.emerald,
                modifier = Modifier.size(84.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Lesson $lessonNumber Complete!",
                style = MaterialTheme.typography.displayLarge,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Level $chapterNumber • ${activeLesson.languageName}",
                style = MaterialTheme.typography.titleMedium,
                color = colors.cyan,
            )
            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SummaryStatBox(
                    label = "XP Earned",
                    value = "+${finished.xpEarned}",
                    accent = colors.cyan,
                    modifier = Modifier.weight(1f),
                )
                SummaryStatBox(
                    label = "Streak",
                    value = "${finished.currentStreak}d",
                    accent = colors.amber,
                    modifier = Modifier.weight(1f),
                )
                SummaryStatBox(
                    label = "Accuracy",
                    value = "${((firstPassCorrect * 100) / totalFirstPass.coerceAtLeast(1))}%",
                    accent = colors.emerald,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            Button(
                onClick = { onCompleted(finished) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.emerald,
                    contentColor = colors.bgPrimary,
                ),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text(
                    text = "Continue",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        return
    }

    val currentExercise = queue.getOrNull(currentIndex)
    if (currentExercise == null) {
        LaunchedEffect(Unit) {
            if (!isSubmittingCompletion) {
                isSubmittingCompletion = true
                val acc = ((firstPassCorrect * 100) / totalFirstPass.coerceAtLeast(1)).coerceIn(0, 100)
                runCatching {
                    api.completeLesson(
                        CompleteLessonRequestDto(
                            enrollmentId = enrollmentId,
                            chapterNumber = chapterNumber,
                            lessonNumber = lessonNumber,
                            accuracy = acc,
                            mistakes = recordedMistakes.toList(),
                        ),
                    )
                }.onSuccess { res ->
                    completionResult = res
                }.onFailure { ex ->
                    loadError = ApiClient.extractErrorMessage(ex)
                }
                isSubmittingCompletion = false
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bgPrimary),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = colors.emerald)
        }
        return
    }

    val isEffectiveTyping = currentExercise.type == "free_typing" ||
        (currentExercise.type == "speaking" && speakingFallbackToTyping)

    val canCheck = when {
        feedback != null -> false
        currentExercise.type == "match_pairs" -> matchedPairIds.size == currentExercise.pairs.size
        currentExercise.type == "word_bank" -> selectedWordBank.isNotEmpty()
        isEffectiveTyping -> typedAnswer.isNotBlank()
        currentExercise.type == "speaking" -> spokenTranscript.isNotBlank()
        else -> selectedOption != null
    }

    fun submitAnswer() {
        val userAns = when {
            currentExercise.type == "match_pairs" -> "matched"
            currentExercise.type == "word_bank" -> selectedWordBank.map { currentExercise.wordBank[it] }.joinToString(" ")
            isEffectiveTyping -> typedAnswer.trim()
            currentExercise.type == "speaking" -> spokenTranscript.trim()
            else -> selectedOption.orEmpty()
        }

        val isCorrect = when {
            currentExercise.type == "match_pairs" -> matchedPairIds.size == currentExercise.pairs.size
            currentExercise.type == "speaking" && !speakingFallbackToTyping ->
                computeSimilarity(userAns, currentExercise.correctAnswer) >= 0.60
            isEffectiveTyping -> {
                val candidates = (currentExercise.acceptedAnswers + currentExercise.correctAnswer)
                val normUser = normalizeAnswer(userAns)
                candidates.any { normalizeAnswer(it) == normUser || computeSimilarity(userAns, it) >= 0.88 }
            }
            else -> {
                val candidates = (currentExercise.acceptedAnswers + currentExercise.correctAnswer)
                candidates.any { normalizeAnswer(it) == normalizeAnswer(userAns) }
            }
        }

        val isFirstPass = currentIndex < totalFirstPass
        if (isCorrect) {
            if (isFirstPass) firstPassCorrect++
            comboCount++
        } else {
            comboCount = 0
            if (hearts > 1) hearts--
            recordedMistakes.add(
                MistakeReportItemDto(
                    promptText = currentExercise.prompt,
                    correctAnswer = currentExercise.correctAnswer,
                    grammarNote = currentExercise.grammarNote,
                ),
            )
            // Mistake Loop: requeue at end of lesson
            queue.add(currentExercise)
        }

        feedback = FeedbackState(
            isCorrect = isCorrect,
            userAnswer = userAns,
            correctAnswer = currentExercise.correctAnswer,
            grammarNote = currentExercise.grammarNote,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .systemBarsPadding()
            .imePadding(),
    ) {
        // Top Lesson Progress Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconButton(onClick = onExit) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Exit Lesson",
                    tint = colors.textSecondary,
                )
            }

            LinearProgressIndicator(
                progress = { (currentIndex.toFloat() / queue.size.coerceAtLeast(1)).coerceIn(0f, 1f) },
                color = colors.emerald,
                trackColor = colors.bgInteractive,
                modifier = Modifier
                    .weight(1f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(999.dp)),
            )

            if (comboCount >= 2) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.amber.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = "Combo",
                        tint = colors.amber,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "${comboCount}x",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.amber,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = "Hearts",
                    tint = colors.coral,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "$hearts",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.coral,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Utility Row: Guidebook + Transliteration Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (currentIndex >= totalFirstPass) "Review Mistake" else "Level $chapterNumber • Lesson $lessonNumber",
                style = MaterialTheme.typography.labelLarge,
                color = if (currentIndex >= totalFirstPass) colors.coral else colors.cyan,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (activeLesson.languageCode in setOf("ja", "zh", "ko", "ur")) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.bgInteractive)
                            .border(1.dp, colors.glassStroke, RoundedCornerShape(999.dp))
                            .clickable { showTransliteration = !showTransliteration }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = "Toggle Romanization",
                            tint = colors.cyan,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (showTransliteration) "Script+Hint" else "Script Only",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.bgInteractive)
                        .border(1.dp, colors.amber.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                        .clickable { showGuidebookSheet = true }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = "Guidebook",
                        tint = colors.amber,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "Guide",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.amber,
                    )
                }
            }
        }

        // Scrollable Exercise Stage
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = currentExercise.instruction,
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
            )

            // Mini-Dialogue Conversation Cards
            if (currentExercise.type == "mini_dialogue" && currentExercise.dialogue.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
                    border = BorderStroke(1.dp, colors.glassStroke),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        currentExercise.dialogue.forEach { turn ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.bgInteractive)
                                    .padding(10.dp),
                            ) {
                                Text(
                                    text = turn.speaker,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.cyan,
                                )
                                CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                                    Text(
                                        text = turn.targetLine,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                if (showTransliteration && !turn.transliteration.isNullOrBlank()) {
                                    Text(
                                        text = turn.transliteration,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.amber,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Prompt Card + Audio Controls
            Card(
                colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
                border = BorderStroke(1.dp, colors.glassStroke),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                        Text(
                            text = currentExercise.prompt,
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (showTransliteration && !currentExercise.promptTransliteration.isNullOrBlank()) {
                        Text(
                            text = currentExercise.promptTransliteration,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.amber,
                        )
                    }
                    val speakable = currentExercise.ttsText?.takeIf { it.isNotBlank() }
                        ?: if (currentExercise.type == "listening") currentExercise.correctAnswer else null
                    if (speakable != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { speakText(speakable, slow = false) },
                                border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "Listen Normal",
                                    tint = colors.cyan,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Normal", color = colors.cyan)
                            }
                            OutlinedButton(
                                onClick = { speakText(speakable, slow = true) },
                                border = BorderStroke(1.dp, colors.amber.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SlowMotionVideo,
                                    contentDescription = "Listen Slow",
                                    tint = colors.amber,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("0.65x Slow", color = colors.amber)
                            }
                        }
                    }
                }
            }

            // Exercise Interactive Body
            when {
                currentExercise.type == "match_pairs" -> {
                    val leftItems = remember(currentExercise.id) { currentExercise.pairs.shuffled() }
                    val rightItems = remember(currentExercise.id) { currentExercise.pairs.shuffled() }
                    var selectedRightId by remember(currentExercise.id) { mutableStateOf<String?>(null) }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            leftItems.forEach { pair ->
                                val isMatched = pair.id in matchedPairIds
                                val isSelected = selectedLeftId == pair.id
                                MatchTile(
                                    text = pair.left,
                                    isMatched = isMatched,
                                    isSelected = isSelected,
                                    isError = pairMismatchFlash && isSelected,
                                    onClick = {
                                        if (isMatched || feedback != null) return@MatchTile
                                        pairMismatchFlash = false
                                        selectedLeftId = pair.id
                                        val rId = selectedRightId
                                        if (rId != null) {
                                            if (rId == pair.id) {
                                                matchedPairIds.add(pair.id)
                                                selectedLeftId = null
                                                selectedRightId = null
                                            } else {
                                                pairMismatchFlash = true
                                                selectedLeftId = null
                                                selectedRightId = null
                                            }
                                        }
                                    },
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rightItems.forEach { pair ->
                                val isMatched = pair.id in matchedPairIds
                                val isSelected = selectedRightId == pair.id
                                MatchTile(
                                    text = pair.right,
                                    isMatched = isMatched,
                                    isSelected = isSelected,
                                    isError = pairMismatchFlash && isSelected,
                                    onClick = {
                                        if (isMatched || feedback != null) return@MatchTile
                                        pairMismatchFlash = false
                                        selectedRightId = pair.id
                                        val lId = selectedLeftId
                                        if (lId != null) {
                                            if (lId == pair.id) {
                                                matchedPairIds.add(pair.id)
                                                selectedLeftId = null
                                                selectedRightId = null
                                            } else {
                                                pairMismatchFlash = true
                                                selectedLeftId = null
                                                selectedRightId = null
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                currentExercise.type == "word_bank" -> {
                    // Answer Tray
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.bgElevated)
                            .border(1.dp, colors.glassStroke, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                    ) {
                        if (selectedWordBank.isEmpty()) {
                            Text(
                                text = "Tap word chips below to build your answer",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textMuted,
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                selectedWordBank.forEachIndexed { pos, wordIdx ->
                                    WordChip(
                                        text = currentExercise.wordBank[wordIdx],
                                        selected = true,
                                        onClick = {
                                            if (feedback == null) selectedWordBank.removeAt(pos)
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // Available Bank
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        currentExercise.wordBank.forEachIndexed { idx, word ->
                            val used = idx in selectedWordBank
                            WordChip(
                                text = word,
                                selected = false,
                                enabled = !used && feedback == null,
                                onClick = { selectedWordBank.add(idx) },
                            )
                        }
                    }
                }

                isEffectiveTyping -> {
                    OutlinedTextField(
                        value = typedAnswer,
                        onValueChange = { if (feedback == null) typedAnswer = it },
                        label = { Text("Type your translation") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.bgInteractive,
                            unfocusedContainerColor = colors.bgInteractive,
                            focusedBorderColor = colors.cyan,
                            unfocusedBorderColor = colors.glassStroke,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                currentExercise.type == "speaking" -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(86.dp)
                                .clip(CircleShape)
                                .background(if (isListeningMic) colors.coral else colors.indigo)
                                .border(2.dp, colors.cyan, CircleShape)
                                .clickable(enabled = feedback == null) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) startSpeechRecognition()
                                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isListeningMic) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                                contentDescription = "Speak Now",
                                tint = Color.White,
                                modifier = Modifier.size(36.dp),
                            )
                        }

                        Text(
                            text = when {
                                isListeningMic -> "Listening... speak clearly"
                                spokenTranscript.isNotBlank() -> "Heard: \"$spokenTranscript\""
                                else -> "Tap the microphone to speak"
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (spokenTranscript.isNotBlank()) colors.cyan else colors.textSecondary,
                            textAlign = TextAlign.Center,
                        )

                        OutlinedButton(
                            onClick = { speakingFallbackToTyping = true },
                            border = BorderStroke(1.dp, colors.glassStroke),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Can't speak now — type instead", color = colors.textSecondary)
                        }
                    }
                }

                else -> {
                    // multiple_choice, fill_in_blank, listening, mini_dialogue
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        currentExercise.options.forEach { option ->
                            val isSelected = selectedOption == option
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = feedback == null) {
                                        selectedOption = option
                                    },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) colors.bgInteractive else colors.bgElevated,
                                ),
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) colors.cyan else colors.glassStroke,
                                ),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(
                                    text = option,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.textPrimary,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Slide-Up Feedback Sheet + Bottom Action Bar
        val activeFeedback = feedback
        AnimatedVisibility(
            visible = activeFeedback != null,
            enter = slideInVertically { it } + fadeIn(),
        ) {
            if (activeFeedback != null) {
                val bannerColor = if (activeFeedback.isCorrect) colors.emerald else colors.coral
                Surface(
                    color = colors.bgElevated,
                    border = BorderStroke(1.5.dp, bannerColor),
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = if (activeFeedback.isCorrect) "Awesome! Correct" else "Not quite right",
                            style = MaterialTheme.typography.titleLarge,
                            color = bannerColor,
                            fontWeight = FontWeight.ExtraBold,
                        )

                        if (!activeFeedback.isCorrect) {
                            Text(
                                text = "Correct answer: ${activeFeedback.correctAnswer}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        if (!activeFeedback.grammarNote.isNullOrBlank()) {
                            Text(
                                text = activeFeedback.grammarNote,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }

                        if (!activeFeedback.isCorrect) {
                            if (aiExplanation != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.bgInteractive)
                                        .border(1.dp, colors.cyan.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                        .padding(12.dp),
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = "AI Tutor",
                                            tint = colors.cyan,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = aiExplanation!!,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textPrimary,
                                        )
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        if (isLoadingAiExplain) return@OutlinedButton
                                        isLoadingAiExplain = true
                                        scope.launch {
                                            runCatching {
                                                api.explainMistake(
                                                    ExplainMistakeRequestDto(
                                                        languageName = activeLesson.languageName,
                                                        promptText = currentExercise.prompt,
                                                        userAnswer = activeFeedback.userAnswer,
                                                        correctAnswer = activeFeedback.correctAnswer,
                                                        grammarNote = activeFeedback.grammarNote,
                                                    ),
                                                )
                                            }.onSuccess { res ->
                                                aiExplanation = res.explanation
                                            }.onFailure { ex ->
                                                aiExplanation = ApiClient.extractErrorMessage(ex)
                                            }
                                            isLoadingAiExplain = false
                                        }
                                    },
                                    border = BorderStroke(1.dp, colors.cyan),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    if (isLoadingAiExplain) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            color = colors.cyan,
                                            strokeWidth = 2.dp,
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Asking Gemini AI...", color = colors.cyan)
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Psychology,
                                            contentDescription = "Explain with AI",
                                            tint = colors.cyan,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Explain with AI", color = colors.cyan)
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                currentIndex++
                                resetExerciseInputs()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = bannerColor,
                                contentColor = colors.bgPrimary,
                            ),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("Continue", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (activeFeedback == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bgElevated)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Button(
                    onClick = { submitAnswer() },
                    enabled = canCheck,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.cyan,
                        contentColor = colors.bgPrimary,
                        disabledContainerColor = colors.bgInteractive,
                        disabledContentColor = colors.textMuted,
                    ),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(
                        text = "Check Answer",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }

    if (showGuidebookSheet) {
        ModalBottomSheet(
            onDismissRequest = { showGuidebookSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.bgElevated,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Level $chapterNumber Guidebook",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.amber,
                )
                Text(
                    text = activeLesson.guidebook.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                activeLesson.guidebook.rules.forEach { rule ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = colors.bgInteractive),
                        border = BorderStroke(1.dp, colors.glassStroke),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(rule.title, style = MaterialTheme.typography.titleMedium, color = colors.cyan)
                            Text(rule.explanation, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                            Text(rule.exampleTarget, style = MaterialTheme.typography.bodyLarge, color = colors.amber)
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
private fun MatchTile(
    text: String,
    isMatched: Boolean,
    isSelected: Boolean,
    isError: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val bg = when {
        isMatched -> colors.emerald.copy(alpha = 0.18f)
        isError -> colors.coral.copy(alpha = 0.22f)
        isSelected -> colors.indigo
        else -> colors.bgElevated
    }
    val stroke = when {
        isMatched -> colors.emerald
        isError -> colors.coral
        isSelected -> colors.cyan
        else -> colors.glassStroke
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.5.dp, stroke, RoundedCornerShape(14.dp))
            .clickable(enabled = !isMatched, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isMatched) colors.emerald else colors.textPrimary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun WordChip(
    text: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    !enabled -> colors.bgPrimary
                    selected -> colors.indigo
                    else -> colors.bgInteractive
                },
            )
            .border(
                1.dp,
                when {
                    !enabled -> colors.glassStroke.copy(alpha = 0.4f)
                    selected -> colors.cyan
                    else -> colors.glassStroke
                },
                RoundedCornerShape(12.dp),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) colors.textPrimary else colors.textMuted,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun SummaryStatBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOpenWordColors.current
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = accent,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
            )
        }
    }
}

private fun normalizeAnswer(raw: String): String {
    val decomposed = Normalizer.normalize(raw.lowercase().trim(), Normalizer.Form.NFD)
    val noMarks = decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    return noMarks.replace(Regex("[^\\p{L}\\p{N}\\s]"), "").replace(Regex("\\s+"), " ").trim()
}

private fun computeSimilarity(a: String, b: String): Double {
    val s1 = normalizeAnswer(a)
    val s2 = normalizeAnswer(b)
    if (s1.isEmpty() || s2.isEmpty()) return 0.0
    if (s1 == s2) return 1.0
    val dp = Array(s1.length + 1) { IntArray(s2.length + 1) }
    for (i in 0..s1.length) dp[i][0] = i
    for (j in 0..s2.length) dp[0][j] = j
    for (i in 1..s1.length) {
        for (j in 1..s2.length) {
            val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
            dp[i][j] = minOf(dp[i - 1][j] + 1, dp[i][j - 1] + 1, dp[i - 1][j - 1] + cost)
        }
    }
    val maxLen = maxOf(s1.length, s2.length)
    return 1.0 - (dp[s1.length][s2.length].toDouble() / maxLen)
}
