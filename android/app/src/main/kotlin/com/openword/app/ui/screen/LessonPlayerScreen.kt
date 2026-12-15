package com.openword.app.ui.screen

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.School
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.openword.app.core.audio.SoundEffectsManager
import com.openword.app.core.model.CompleteLessonRequestDto
import com.openword.app.core.model.CompleteLessonResponseDto
import com.openword.app.core.model.ExerciseDto
import com.openword.app.core.model.ExplainMistakeRequestDto
import com.openword.app.core.model.LessonDetailDto
import com.openword.app.core.model.MistakeReportItemDto
import com.openword.app.core.network.ApiClient
import com.openword.app.core.network.ApiErrorType
import com.openword.app.core.network.ApiResult
import com.openword.app.core.network.OpenWordApi
import com.openword.app.core.network.safeApiCall
import com.openword.app.core.permissions.PermissionsManager
import com.openword.app.core.permissions.PermanentlyDeniedPermissionDialog
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.Headphones
import com.openword.app.core.util.AnswerGrader
import com.openword.app.core.util.ClipboardHelper
import com.openword.app.core.util.MarkdownFormatter
import com.openword.app.ui.components.AnimatedLessonProgressBar
import com.openword.app.ui.components.CelebrationConfettiOverlay
import com.openword.app.ui.components.ComboStreakBurstOverlay
import com.openword.app.ui.components.ErrorBanner
import com.openword.app.ui.components.InteractiveGlossSentence
import com.openword.app.ui.components.LessonQuestionSkeleton
import com.openword.app.ui.components.LocalToastController
import com.openword.app.ui.components.OpenWordErrorView
import com.openword.app.ui.components.SnailAudioControlsRow
import com.openword.app.ui.theme.LocalOpenWordColors
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.util.Locale

private data class FeedbackState(
    val isCorrect: Boolean,
    val userAnswer: String,
    val correctAnswer: String,
    val grammarNote: String?,
    val accentTip: String? = null,
)

private fun canonicalExerciseType(rawType: String): String {
    return when (rawType.trim().uppercase()) {
        "NEW_WORD_INTRO" -> "NEW_WORD_INTRO"
        "MICRO_GRAMMAR_TIP" -> "MICRO_GRAMMAR_TIP"
        "WORD_BANK", "WORD_BANK_TRANSLATE" -> "WORD_BANK_TRANSLATE"
        "FREE_TYPING", "FREE_TYPE_TRANSLATE" -> "FREE_TYPE_TRANSLATE"
        "MULTIPLE_CHOICE", "MULTIPLE_CHOICE_CONTEXT" -> "MULTIPLE_CHOICE_CONTEXT"
        "MATCH_PAIRS" -> "MATCH_PAIRS"
        "FILL_IN_BLANK", "FILL_IN_THE_BLANK" -> "FILL_IN_THE_BLANK"
        "LISTENING", "LISTENING_WORD_BANK" -> "LISTENING_WORD_BANK"
        "LISTENING_TYPE" -> "LISTENING_TYPE"
        "LISTENING_COMPREHENSION" -> "LISTENING_COMPREHENSION"
        "READING_PASSAGE" -> "READING_PASSAGE"
        "MINI_DIALOGUE", "DIALOGUE_STORY" -> "DIALOGUE_STORY"
        "SPEAKING", "SPEAKING_PRACTICE" -> "SPEAKING_PRACTICE"
        "SPOT_THE_MISTAKE" -> "SPOT_THE_MISTAKE"
        else -> rawType.trim().uppercase()
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LessonPlayerScreen(
    api: OpenWordApi,
    enrollmentId: String,
    chapterNumber: Int,
    lessonNumber: Int,
    soundEnabled: Boolean,
    onExit: () -> Unit,
    onCompleted: (CompleteLessonResponseDto) -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val toast = LocalToastController.current
    val scope = rememberCoroutineScope()

    val sfx = remember { SoundEffectsManager(context) }
    LaunchedEffect(soundEnabled) {
        sfx.enabled = soundEnabled
    }
    DisposableEffect(Unit) {
        onDispose { sfx.release() }
    }

    var lesson by remember { mutableStateOf<LessonDetailDto?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var loadErrorType by remember { mutableStateOf<ApiErrorType?>(null) }
    var cooldownRetryAfterSeconds by remember { mutableStateOf(60L) }
    var cooldownNextRefillAt by remember { mutableStateOf<String?>(null) }
    var reloadTrigger by remember { mutableIntStateOf(0) }
    var showMicDeniedDialog by remember { mutableStateOf(false) }

    val queue = remember { mutableStateListOf<ExerciseDto>() }
    var currentIndex by remember { mutableIntStateOf(0) }
    var initialQueueSize by remember { mutableIntStateOf(0) }
    var firstPassCorrect by remember { mutableIntStateOf(0) }
    var totalFirstPass by remember { mutableIntStateOf(0) }
    var comboCount by remember { mutableIntStateOf(0) }
    var maxAnswerStreakInLesson by remember { mutableIntStateOf(0) }
    val recordedMistakes = remember { mutableStateListOf<MistakeReportItemDto>() }

    var showTransliteration by remember { mutableStateOf(true) }
    var showGuidebookSheet by remember { mutableStateOf(false) }
    var showQuestionGuideSheet by remember { mutableStateOf(false) }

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

    // Mistake spotting & dialogue progressive reveal state
    var selectedMistakeTokenIdx by remember { mutableStateOf<Int?>(null) }
    var revealedDialogueCount by remember { mutableIntStateOf(1) }

    // Feedback & AI Explain state
    var feedback by remember { mutableStateOf<FeedbackState?>(null) }
    var aiExplanation by remember { mutableStateOf<String?>(null) }
    var isLoadingAiExplain by remember { mutableStateOf(false) }

    // Completion state
    var isSubmittingCompletion by remember { mutableStateOf(false) }
    var completionResult by remember { mutableStateOf<CompleteLessonResponseDto?>(null) }

    // Text-To-Speech with 0.55x Snail mode & ripple tracking
    var ttsReady by remember { mutableStateOf(false) }
    var isSpeakingNormal by remember { mutableStateOf(false) }
    var isSpeakingSnail by remember { mutableStateOf(false) }
    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
            }
        }
        instance.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                val slow = utteranceId?.startsWith("snail_") == true
                isSpeakingNormal = !slow
                isSpeakingSnail = slow
            }

            override fun onDone(utteranceId: String?) {
                isSpeakingNormal = false
                isSpeakingSnail = false
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                isSpeakingNormal = false
                isSpeakingSnail = false
            }
        })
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
        tts.setSpeechRate(if (slow) 0.55f else 1.0f)
        val prefix = if (slow) "snail_" else "normal_"
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "$prefix${System.currentTimeMillis()}")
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
            val canAskAgain = PermissionsManager.shouldShowRationale(context, Manifest.permission.RECORD_AUDIO)
            if (!canAskAgain) {
                showMicDeniedDialog = true
            }
            speakingFallbackToTyping = true
        }
    }

    if (showMicDeniedDialog) {
        PermanentlyDeniedPermissionDialog(
            permissionName = "Microphone",
            reason = "Microphone access lets you practice speaking exercises. You can also continue typing translations or enable the mic in Android App Settings.",
            onDismiss = { showMicDeniedDialog = false },
        )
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
        selectedMistakeTokenIdx = null
        revealedDialogueCount = 1
        feedback = null
        aiExplanation = null
        isLoadingAiExplain = false
    }

    LaunchedEffect(enrollmentId, chapterNumber, lessonNumber, reloadTrigger) {
        isLoading = true
        loadError = null
        loadErrorType = null
        when (val res = safeApiCall { api.getLessonDetail(enrollmentId, chapterNumber, lessonNumber) }) {
            is ApiResult.Success -> {
                val detail = res.data
                lesson = detail
                queue.clear()
                queue.addAll(detail.exercises)
                initialQueueSize = detail.exercises.size
                totalFirstPass = detail.exercises.count {
                    canonicalExerciseType(it.type) !in setOf("NEW_WORD_INTRO", "MICRO_GRAMMAR_TIP")
                }.coerceAtLeast(1)
                firstPassCorrect = 0
                comboCount = 0
                maxAnswerStreakInLesson = 0
                recordedMistakes.clear()
                currentIndex = 0
                resetExerciseInputs()
                isLoading = false
            }
            is ApiResult.Error -> {
                loadError = res.message
                loadErrorType = res.type
                cooldownRetryAfterSeconds = res.retryAfterSeconds ?: 60L
                cooldownNextRefillAt = res.nextRefillAt
                isLoading = false
            }
            ApiResult.Loading -> Unit
        }
    }

    if (isLoading) {
        AnimatedLessonIntroLoading(
            chapterNumber = chapterNumber,
            lessonNumber = lessonNumber,
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bgPrimary)
                .systemBarsPadding(),
        )
        return
    }

    if (loadErrorType == ApiErrorType.GEMINI_QUOTA) {
        AiCooldownScreen(
            retryAfterSeconds = cooldownRetryAfterSeconds,
            nextRefillAt = cooldownNextRefillAt,
            onResume = { reloadTrigger++ },
            onBack = onExit,
        )
        return
    }

    if (loadError != null || lesson == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bgPrimary)
                .systemBarsPadding(),
        ) {
            OpenWordErrorView(
                errorType = loadErrorType ?: ApiErrorType.SERVER,
                message = loadError ?: "Unable to load lesson",
                onRetry = { reloadTrigger++ },
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = onExit,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
            ) {
                Text("Back to Roadmap", color = colors.textSecondary)
            }
        }
        return
    }

    val activeLesson = lesson!!
    val layoutDir = if (activeLesson.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    // Completed Celebration View
    val finished = completionResult
    if (finished != null) {
        LessonCompleteScreen(
            result = finished,
            chapterNumber = chapterNumber,
            lessonNumber = lessonNumber,
            languageName = activeLesson.languageName,
            onContinue = { onCompleted(finished) },
        )
        return
    }

    val currentExercise = queue.getOrNull(currentIndex)
    if (currentExercise == null) {
        LaunchedEffect(Unit) {
            if (!isSubmittingCompletion) {
                isSubmittingCompletion = true
                val acc = ((firstPassCorrect * 100) / totalFirstPass.coerceAtLeast(1)).coerceIn(0, 100)
                val isPerfect = firstPassCorrect >= totalFirstPass && recordedMistakes.isEmpty()
                runCatching {
                    api.completeLesson(
                        CompleteLessonRequestDto(
                            enrollmentId = enrollmentId,
                            chapterNumber = chapterNumber,
                            lessonNumber = lessonNumber,
                            accuracy = acc,
                            mistakes = recordedMistakes.toList(),
                            maxAnswerStreakInLesson = maxAnswerStreakInLesson,
                            firstTryCorrectCount = firstPassCorrect,
                            totalQuestionsCount = totalFirstPass,
                            isPerfectLesson = isPerfect,
                        ),
                    )
                }.onSuccess { res ->
                    sfx.playLessonComplete(res.isPerfectLesson)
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

    val currentType = canonicalExerciseType(currentExercise.type)
    val expectedAnswer = currentExercise.resolvedExpectedAnswer()
    val promptText = currentExercise.resolvedPrompt()
    val instructionText = currentExercise.resolvedInstruction()

    val isWordBankMode = currentType in setOf("WORD_BANK_TRANSLATE", "LISTENING_WORD_BANK") ||
        (currentType == "FILL_IN_THE_BLANK" && currentExercise.options.isEmpty() && currentExercise.wordBank.isNotEmpty())
    val isEffectiveTyping = currentType in setOf("FREE_TYPE_TRANSLATE", "LISTENING_TYPE") ||
        (currentType == "FILL_IN_THE_BLANK" && currentExercise.options.isEmpty() && currentExercise.wordBank.isEmpty()) ||
        (currentType == "SPEAKING_PRACTICE" && speakingFallbackToTyping)

    val canCheck = when {
        feedback != null -> false
        currentType == "MATCH_PAIRS" -> matchedPairIds.size == currentExercise.pairs.size
        isWordBankMode -> selectedWordBank.isNotEmpty()
        isEffectiveTyping -> typedAnswer.isNotBlank()
        currentType == "SPEAKING_PRACTICE" -> spokenTranscript.isNotBlank()
        currentType == "SPOT_THE_MISTAKE" -> {
            val needToken = currentExercise.mistakeSentenceTokens.isNotEmpty()
            (!needToken || selectedMistakeTokenIdx != null) && selectedOption != null
        }
        else -> selectedOption != null
    }

    fun submitAnswer() {
        val isUnspacedTarget = activeLesson.languageCode in setOf("ja", "zh") &&
            (currentExercise.answerLanguage == activeLesson.languageCode || !expectedAnswer.contains(' '))
        val wordBankJoined = selectedWordBank.map { currentExercise.wordBank[it] }.joinToString(
            if (isUnspacedTarget) "" else " ",
        )
        val userAns = when {
            currentType == "MATCH_PAIRS" -> "matched"
            isWordBankMode -> wordBankJoined
            isEffectiveTyping -> typedAnswer.trim()
            currentType == "SPEAKING_PRACTICE" -> spokenTranscript.trim()
            else -> selectedOption.orEmpty()
        }

        val acceptedList = currentExercise.acceptedAnswers
        var accentTip: String? = null

        val isCorrect = when {
            currentType == "MATCH_PAIRS" -> matchedPairIds.size == currentExercise.pairs.size
            currentType == "SPEAKING_PRACTICE" && !speakingFallbackToTyping ->
                computeSimilarity(userAns, expectedAnswer) >= 0.60
            currentType == "SPOT_THE_MISTAKE" -> {
                val tokenOk = if (currentExercise.mistakeSentenceTokens.isEmpty()) {
                    true
                } else {
                    currentExercise.mistakeSentenceTokens.firstOrNull { it.tokenIndex == selectedMistakeTokenIdx }?.isWrong == true
                }
                val optionGrade = AnswerGrader.gradeTextAnswer(userAns, expectedAnswer, acceptedList)
                accentTip = optionGrade.accentTip
                tokenOk && optionGrade.isCorrect
            }
            isWordBankMode -> {
                val spaced = selectedWordBank.map { currentExercise.wordBank[it] }.joinToString(" ")
                val compact = selectedWordBank.map { currentExercise.wordBank[it] }.joinToString("")
                val g1 = AnswerGrader.gradeTextAnswer(spaced, expectedAnswer, acceptedList)
                val g2 = if (!g1.isCorrect && isUnspacedTarget) {
                    AnswerGrader.gradeTextAnswer(compact, expectedAnswer, acceptedList)
                } else g1
                accentTip = g2.accentTip
                g2.isCorrect
            }
            isEffectiveTyping -> {
                val grade = AnswerGrader.gradeTextAnswer(userAns, expectedAnswer, acceptedList, allowFuzzyTypo = true)
                accentTip = grade.accentTip
                grade.isCorrect
            }
            else -> {
                val grade = AnswerGrader.gradeTextAnswer(userAns, expectedAnswer, acceptedList)
                accentTip = grade.accentTip
                grade.isCorrect
            }
        }

        val isFirstPass = currentIndex < initialQueueSize
        if (isCorrect) {
            if (isFirstPass) firstPassCorrect++
            comboCount++
            if (comboCount > maxAnswerStreakInLesson) {
                maxAnswerStreakInLesson = comboCount
            }
            sfx.playCorrect(comboCount)
            if (comboCount in setOf(3, 5, 8, 10) || (comboCount > 10 && comboCount % 5 == 0)) {
                sfx.playCombo()
            }
        } else {
            comboCount = 0
            sfx.playWrong()
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            recordedMistakes.add(
                MistakeReportItemDto(
                    promptText = promptText,
                    correctAnswer = expectedAnswer,
                    grammarNote = currentExercise.grammarNote,
                ),
            )
            // Mistake Loop: requeue at end of lesson
            queue.add(currentExercise)
        }

        feedback = FeedbackState(
            isCorrect = isCorrect,
            userAnswer = userAns,
            correctAnswer = expectedAnswer,
            grammarNote = currentExercise.grammarNote,
            accentTip = accentTip,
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

            AnimatedLessonProgressBar(
                progress = (currentIndex.toFloat() / queue.size.coerceAtLeast(1)).coerceIn(0f, 1f),
                modifier = Modifier.weight(1f),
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
                text = if (currentIndex >= initialQueueSize) "Review Mistake" else "Level $chapterNumber • Lesson $lessonNumber",
                style = MaterialTheme.typography.labelLarge,
                color = if (currentIndex >= initialQueueSize) colors.coral else colors.cyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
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
                            softWrap = false,
                            maxLines = 1,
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
                        softWrap = false,
                        maxLines = 1,
                    )
                }
            }
        }

        // Scrollable Exercise Stage with 3D Spring Entrance + Live Combo Overlay
        val stageAnimOffset = remember(currentIndex) { Animatable(64f) }
        val stageAnimAlpha = remember(currentIndex) { Animatable(0f) }
        val stageAnimScale = remember(currentIndex) { Animatable(0.95f) }
        LaunchedEffect(currentIndex) {
            stageAnimOffset.animateTo(0f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium))
        }
        LaunchedEffect(currentIndex) {
            stageAnimAlpha.animateTo(1f, tween(220))
        }
        LaunchedEffect(currentIndex) {
            stageAnimScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = stageAnimOffset.value
                    alpha = stageAnimAlpha.value
                    scaleX = stageAnimScale.value
                    scaleY = stageAnimScale.value
                    cameraDistance = 12f * density
                }
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val dirBadgeText = when (currentExercise.direction) {
                    "ENGLISH_TO_TARGET" -> "EN -> ${activeLesson.languageCode.uppercase()}"
                    "TARGET_TO_ENGLISH" -> "${activeLesson.languageCode.uppercase()} -> EN"
                    else -> activeLesson.languageCode.uppercase()
                }
                if (currentType !in setOf("NEW_WORD_INTRO", "MICRO_GRAMMAR_TIP")) {
                    Text(
                        text = dirBadgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.cyan,
                        fontWeight = FontWeight.Bold,
                        softWrap = false,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.cyan.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Text(
                    text = instructionText,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
            }

            // DIALOGUE_STORY Animated Bubble-by-Bubble Conversation Cards
            if (currentType == "DIALOGUE_STORY" && currentExercise.dialogue.isNotEmpty()) {
                val visibleDialogue = currentExercise.dialogue.take(revealedDialogueCount.coerceAtLeast(1))
                LaunchedEffect(currentExercise.id, currentExercise.dialogue.size) {
                    revealedDialogueCount = 1
                    for (step in 2..currentExercise.dialogue.size) {
                        kotlinx.coroutines.delay(380L)
                        revealedDialogueCount = step
                    }
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
                    border = BorderStroke(1.dp, colors.coral.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChatBubbleOutline,
                                    contentDescription = null,
                                    tint = colors.coral,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "DIALOGUE STORY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.coral,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                            if (revealedDialogueCount < currentExercise.dialogue.size) {
                                Text(
                                    text = "Show All",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.cyan,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { revealedDialogueCount = currentExercise.dialogue.size }
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        visibleDialogue.forEachIndexed { turnIdx, turn ->
                            val isSecondSpeaker = turnIdx % 2 == 1
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSecondSpeaker) colors.bgInteractive.copy(alpha = 0.85f) else colors.bgInteractive)
                                    .border(
                                        1.dp,
                                        if (isSecondSpeaker) colors.cyan.copy(alpha = 0.28f) else colors.glassStroke,
                                        RoundedCornerShape(14.dp),
                                    )
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = turn.speaker,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSecondSpeaker) colors.amber else colors.cyan,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    IconButton(
                                        onClick = { speakText(turn.targetLine, slow = false) },
                                        modifier = Modifier.size(26.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                            contentDescription = "Speak line",
                                            tint = colors.cyan,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                                val turnGloss = turn.promptGloss
                                if (turnGloss != null && turnGloss.tokens.isNotEmpty()) {
                                    InteractiveGlossSentence(
                                        text = turn.targetLine,
                                        promptGloss = turnGloss,
                                        layoutDirection = layoutDir,
                                        textStyle = MaterialTheme.typography.titleMedium,
                                        onSpeakWord = { w -> speakText(w, slow = false) },
                                    )
                                } else {
                                    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                                        Text(
                                            text = turn.targetLine,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.textPrimary,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                                if (showTransliteration && !turn.transliteration.isNullOrBlank()) {
                                    Text(
                                        text = turn.transliteration,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.amber,
                                    )
                                }
                                if (feedback != null) {
                                    Text(
                                        text = turn.englishLine,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // READING_PASSAGE Dedicated Card
            if (currentType == "READING_PASSAGE" && !currentExercise.passageText.isNullOrBlank()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
                    border = BorderStroke(1.5.dp, colors.amber.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoStories,
                                    contentDescription = null,
                                    tint = colors.amber,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = (currentExercise.passageGenre ?: "READING").uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.amber,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                            if (!currentExercise.passageTitle.isNullOrBlank()) {
                                Text(
                                    text = currentExercise.passageTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.cyan,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        val passageGloss = currentExercise.passageGloss
                        if (passageGloss != null && passageGloss.tokens.isNotEmpty()) {
                            InteractiveGlossSentence(
                                text = currentExercise.passageText,
                                promptGloss = passageGloss,
                                layoutDirection = layoutDir,
                                textStyle = MaterialTheme.typography.titleMedium,
                                onSpeakWord = { w -> speakText(w, slow = false) },
                            )
                        } else {
                            CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                                Text(
                                    text = currentExercise.passageText,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        if (showTransliteration && !currentExercise.passageTransliteration.isNullOrBlank()) {
                            Text(
                                text = currentExercise.passageTransliteration,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.amber,
                            )
                        }
                        SnailAudioControlsRow(
                            isSpeakingNormal = isSpeakingNormal,
                            isSpeakingSnail = isSpeakingSnail,
                            onPlayNormal = { speakText(currentExercise.passageText, slow = false) },
                            onPlaySnail = { speakText(currentExercise.passageText, slow = true) },
                        )
                    }
                }
            }

            // Prompt Card + Audio Controls + Per-Question Non-Spoiler Guide Button
            if (currentType == "NEW_WORD_INTRO") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
                    border = BorderStroke(1.5.dp, colors.cyan.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "NEW WORD",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.cyan,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            if (!currentExercise.newWordPartOfSpeech.isNullOrBlank()) {
                                Text(
                                    text = currentExercise.newWordPartOfSpeech.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.amber,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.amber.copy(alpha = 0.16f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                        CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                            Text(
                                text = currentExercise.newWordTarget ?: currentExercise.prompt,
                                style = MaterialTheme.typography.displayMedium,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        val translit = currentExercise.newWordTransliteration ?: currentExercise.promptTransliteration
                        if (showTransliteration && !translit.isNullOrBlank()) {
                            Text(
                                text = translit,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.amber,
                            )
                        }
                        if (!currentExercise.newWordMeaning.isNullOrBlank()) {
                            Text(
                                text = "Meaning: ${currentExercise.newWordMeaning}",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.emerald,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (!currentExercise.newWordUsageExample.isNullOrBlank()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.bgInteractive)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text("Example:", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                                CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                                    Text(
                                        text = currentExercise.newWordUsageExample,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                if (!currentExercise.newWordUsageEnglish.isNullOrBlank()) {
                                    Text(
                                        text = currentExercise.newWordUsageEnglish,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary,
                                    )
                                }
                            }
                        }
                        val wordSpeak = currentExercise.ttsText?.takeIf { it.isNotBlank() }
                            ?: currentExercise.newWordTarget
                            ?: currentExercise.prompt
                        SnailAudioControlsRow(
                            isSpeakingNormal = isSpeakingNormal,
                            isSpeakingSnail = isSpeakingSnail,
                            onPlayNormal = { speakText(wordSpeak, slow = false) },
                            onPlaySnail = { speakText(wordSpeak, slow = true) },
                        )
                    }
                }
            } else if (currentType == "MICRO_GRAMMAR_TIP") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
                    border = BorderStroke(1.5.dp, colors.violet.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.School, contentDescription = null, tint = colors.amber)
                            Text(
                                text = currentExercise.microGrammarTitle ?: "Micro-Grammar Insight",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.amber,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = currentExercise.microGrammarBody ?: currentExercise.grammarNote ?: currentExercise.prompt,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textPrimary,
                        )
                        if (!currentExercise.microGrammarExample.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.bgInteractive)
                                    .border(1.dp, colors.cyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                    .padding(14.dp),
                            ) {
                                Text(
                                    text = currentExercise.microGrammarExample,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.cyan,
                                )
                            }
                        }
                        if (currentExercise.resolvedTokens().isNotEmpty()) {
                            InteractiveGlossSentence(
                                text = promptText,
                                promptGloss = currentExercise.promptGloss,
                                wordBreakdown = currentExercise.resolvedTokens(),
                                phraseGroups = currentExercise.resolvedPhraseGroups(),
                                layoutDirection = layoutDir,
                                onSpeakWord = { w -> speakText(w, slow = false) },
                            )
                        }
                    }
                }
            } else {
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
                    border = BorderStroke(1.dp, colors.glassStroke),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val isListeningOnly = currentType in setOf("LISTENING_WORD_BANK", "LISTENING_TYPE", "LISTENING_COMPREHENSION")
                        if (isListeningOnly && feedback == null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Headphones,
                                    contentDescription = null,
                                    tint = colors.cyan,
                                    modifier = Modifier.size(24.dp),
                                )
                                Text(
                                    text = if (currentType == "LISTENING_COMPREHENSION") {
                                        "Listen to the audio clip and answer below"
                                    } else {
                                        "Tap Normal or Slow 0.55x to hear the phrase"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        } else if (currentType == "SPOT_THE_MISTAKE" && currentExercise.mistakeSentenceTokens.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FindReplace,
                                    contentDescription = null,
                                    tint = colors.coral,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Step 1: Tap the wrong word • Step 2: Pick the fix",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.coral,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    currentExercise.mistakeSentenceTokens.forEach { mTok ->
                                        val isChosen = selectedMistakeTokenIdx == mTok.tokenIndex
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isChosen) colors.coral.copy(alpha = 0.22f) else colors.bgInteractive)
                                                .border(
                                                    width = if (isChosen) 1.5.dp else 1.dp,
                                                    color = if (isChosen) colors.coral else colors.glassStroke,
                                                    shape = RoundedCornerShape(10.dp),
                                                )
                                                .clickable(enabled = feedback == null) {
                                                    sfx.playTap()
                                                    selectedMistakeTokenIdx = mTok.tokenIndex
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                        ) {
                                            Text(
                                                text = mTok.text,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (isChosen) colors.coral else colors.textPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (currentExercise.resolvedTokens().isNotEmpty()) {
                            InteractiveGlossSentence(
                                text = promptText,
                                promptGloss = currentExercise.promptGloss,
                                wordBreakdown = currentExercise.resolvedTokens(),
                                phraseGroups = currentExercise.resolvedPhraseGroups(),
                                layoutDirection = layoutDir,
                                onSpeakWord = { w -> speakText(w, slow = false) },
                            )
                        } else {
                            CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                                Text(
                                    text = promptText,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = colors.textPrimary,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        if (showTransliteration && !currentExercise.promptTransliteration.isNullOrBlank() && (!isListeningOnly || feedback != null)) {
                            Text(
                                text = currentExercise.promptTransliteration,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.amber,
                            )
                        }

                        val speakable = currentExercise.ttsText?.takeIf { it.isNotBlank() }
                            ?: if (isListeningOnly) expectedAnswer else null

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (speakable != null) {
                                SnailAudioControlsRow(
                                    isSpeakingNormal = isSpeakingNormal,
                                    isSpeakingSnail = isSpeakingSnail,
                                    onPlayNormal = { speakText(speakable, slow = false) },
                                    onPlaySnail = { speakText(speakable, slow = true) },
                                )
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }

                            if (currentExercise.questionGuide != null) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(colors.amber.copy(alpha = 0.14f))
                                        .border(1.dp, colors.amber.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                                        .clickable { showQuestionGuideSheet = true }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lightbulb,
                                        contentDescription = "Question Guide",
                                        tint = colors.amber,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = "Guide",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.amber,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Exercise Interactive Body
            when {
                currentType == "MATCH_PAIRS" -> {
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
                                                sfx.playTap()
                                                selectedLeftId = null
                                                selectedRightId = null
                                            } else {
                                                pairMismatchFlash = true
                                                sfx.playWrong()
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                selectedLeftId = null
                                                selectedRightId = null
                                            }
                                        } else {
                                            sfx.playTap()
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
                                                sfx.playTap()
                                                selectedLeftId = null
                                                selectedRightId = null
                                            } else {
                                                pairMismatchFlash = true
                                                sfx.playWrong()
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                selectedLeftId = null
                                                selectedRightId = null
                                            }
                                        } else {
                                            sfx.playTap()
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                isWordBankMode -> {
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

                currentType == "SPEAKING_PRACTICE" -> {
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
                            val optScale by animateFloatAsState(
                                targetValue = if (isSelected) 0.98f else 1f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                label = "opt_scale",
                            )
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer { scaleX = optScale; scaleY = optScale }
                                    .clickable(enabled = feedback == null) {
                                        sfx.playTap()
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
        ComboStreakBurstOverlay(
            comboCount = comboCount,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp),
        )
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

                        if (!activeFeedback.accentTip.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.amber.copy(alpha = 0.14f))
                                    .border(1.dp, colors.amber.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = activeFeedback.accentTip,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.amber,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        if (!activeFeedback.isCorrect) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Correct answer: ${activeFeedback.correctAnswer}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        ClipboardHelper.copy(
                                            context = context,
                                            label = "OpenWord Answer",
                                            text = activeFeedback.correctAnswer,
                                            toastController = toast,
                                            feedbackMessage = "Correct answer copied",
                                        )
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy answer",
                                        tint = colors.cyan,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }

                        if (!activeFeedback.grammarNote.isNullOrBlank()) {
                            Text(
                                text = MarkdownFormatter.toAnnotatedString(activeFeedback.grammarNote, codeColor = colors.cyan),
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
                                            text = MarkdownFormatter.toAnnotatedString(aiExplanation!!, codeColor = colors.cyan),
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
                                                        promptText = promptText,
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
                                        Text("Asking Gemini AI...", color = colors.cyan, softWrap = false, maxLines = 1)
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Psychology,
                                            contentDescription = "Explain with AI",
                                            tint = colors.cyan,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Explain with AI", color = colors.cyan, softWrap = false, maxLines = 1)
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
                            Text("Continue", fontWeight = FontWeight.Bold, softWrap = false, maxLines = 1)
                        }
                    }
                }
            }
        }

        if (activeFeedback == null) {
            val isTeachingCard = currentType in setOf("NEW_WORD_INTRO", "MICRO_GRAMMAR_TIP")
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bgElevated)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Button(
                    onClick = {
                        if (isTeachingCard) {
                            currentIndex++
                            resetExerciseInputs()
                        } else {
                            submitAnswer()
                        }
                    },
                    enabled = isTeachingCard || canCheck,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isTeachingCard) colors.emerald else colors.cyan,
                        contentColor = colors.bgPrimary,
                        disabledContainerColor = colors.bgInteractive,
                        disabledContentColor = colors.textMuted,
                    ),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(
                        text = if (isTeachingCard) "Got It • Continue" else "Check Answer",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        softWrap = false,
                        maxLines = 1,
                    )
                }
            }
        }
    }

    val activeQuestionGuide = currentExercise.questionGuide
    if (showQuestionGuideSheet && activeQuestionGuide != null) {
        ModalBottomSheet(
            onDismissRequest = { showQuestionGuideSheet = false },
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = colors.amber)
                    Text(
                        text = activeQuestionGuide.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.amber,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = MarkdownFormatter.toAnnotatedString(activeQuestionGuide.hint, codeColor = colors.cyan),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textPrimary,
                )
                if (!activeQuestionGuide.patternExample.isNullOrBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = colors.bgInteractive),
                        border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Pattern Clue", style = MaterialTheme.typography.labelSmall, color = colors.cyan)
                            Text(activeQuestionGuide.patternExample, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
                        }
                    }
                }
                if (!activeQuestionGuide.keyRule.isNullOrBlank()) {
                    Text(
                        text = MarkdownFormatter.toAnnotatedString("Key Rule: ${activeQuestionGuide.keyRule}", codeColor = colors.cyan),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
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
                    text = MarkdownFormatter.toAnnotatedString(activeLesson.guidebook.summary, codeColor = colors.cyan),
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
                            Text(
                                text = MarkdownFormatter.toAnnotatedString(rule.explanation, codeColor = colors.cyan),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary,
                            )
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
    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(isError) {
        if (isError) {
            listOf(-14f, 14f, -10f, 10f, -5f, 0f).forEach { target ->
                shakeOffset.animateTo(target, tween(45))
            }
        }
    }
    val tileScale by animateFloatAsState(
        targetValue = when {
            isMatched -> 0.96f
            isSelected -> 0.95f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "match_scale",
    )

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
            .graphicsLayer {
                translationX = shakeOffset.value
                scaleX = tileScale
                scaleY = tileScale
            }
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
    val chipScale by animateFloatAsState(
        targetValue = if (selected) 0.95f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "chip_scale",
    )
    Box(
        modifier = Modifier
            .graphicsLayer { scaleX = chipScale; scaleY = chipScale }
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

@Composable
private fun AnimatedLessonIntroLoading(
    chapterNumber: Int,
    lessonNumber: Int,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOpenWordColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "lesson_intro_pulse")
    val haloScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "halo_scale",
    )

    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .size(88.dp)
                .graphicsLayer { scaleX = haloScale; scaleY = haloScale }
                .clip(CircleShape)
                .background(colors.indigo.copy(alpha = 0.25f))
                .border(2.dp, colors.cyan.copy(alpha = 0.7f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = colors.cyan,
                modifier = Modifier.size(38.dp),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "Level $chapterNumber • Lesson $lessonNumber",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = "Preparing interactive drills, glosses & audio...",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.cyan,
                textAlign = TextAlign.Center,
            )
        }
        LessonQuestionSkeleton(modifier = Modifier.weight(1f))
    }
}
