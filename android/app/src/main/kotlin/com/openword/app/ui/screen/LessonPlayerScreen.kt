package com.openword.app.ui.screen

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.openword.app.core.audio.LocalSounds
import com.openword.app.core.audio.Sound
import com.openword.app.core.model.CompleteLessonRequestDto
import com.openword.app.core.model.CompleteLessonResponseDto
import com.openword.app.core.model.ExerciseDto
import com.openword.app.core.model.LessonDetailDto
import com.openword.app.core.network.ApiErrorType
import com.openword.app.core.network.ApiResult
import com.openword.app.core.network.OpenWordApi
import com.openword.app.core.network.safeApiCall
import com.openword.app.core.permissions.PermanentlyDeniedPermissionDialog
import com.openword.app.core.permissions.PermissionsManager
import com.openword.app.core.progress.DailyQuest
import com.openword.app.core.util.AnswerGrader
import com.openword.app.core.util.ClipboardHelper
import com.openword.app.core.util.MarkdownFormatter
import com.openword.app.ui.art.AtlasMascot
import com.openword.app.ui.art.AtlasMood
import com.openword.app.ui.components.isRightToLeft
import com.openword.app.ui.components.AnimatedLessonProgressBar
import com.openword.app.ui.components.AnswerMark
import com.openword.app.ui.components.AtlasAsks
import com.openword.app.ui.components.AtlasSays
import com.openword.app.ui.components.InteractiveGlossSentence
import com.openword.app.ui.components.LocalToastController
import com.openword.app.ui.components.MatchTile
import com.openword.app.ui.components.OpenWordAlertDialog
import com.openword.app.ui.components.OpenWordErrorView
import com.openword.app.ui.components.OptionTile
import com.openword.app.ui.components.PlainTextInput
import com.openword.app.ui.components.SnailAudioControlsRow
import com.openword.app.ui.components.TactileButton
import com.openword.app.ui.components.TactileSurface
import com.openword.app.ui.components.WordChip
import com.openword.app.ui.components.appear
import com.openword.app.ui.components.bouncyClick
import com.openword.app.ui.components.edge
import com.openword.app.ui.components.pulsing
import com.openword.app.ui.theme.LocalOpenWordColors
import java.text.Normalizer
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class FeedbackState(
    val isCorrect: Boolean,
    val userAnswer: String,
    val correctAnswer: String,
    val grammarNote: String?,
    val accentTip: String? = null,
)

private val TEACHING_TYPES = setOf("NEW_WORD_INTRO", "MICRO_GRAMMAR_TIP")
private val LISTENING_TYPES = setOf("LISTENING_WORD_BANK", "LISTENING_TYPE", "LISTENING_COMPREHENSION")
private val PRAISE = listOf("Correct!", "Nicely done!", "Great job!", "You got it!", "Excellent!")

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
    loadLesson: suspend () -> LessonDetailDto,
    enrollmentId: String,
    chapterNumber: Int,
    lessonNumber: Int,
    soundEnabled: Boolean,
    quests: List<DailyQuest>,
    onSaved: (CompleteLessonResponseDto) -> Unit,
    onExit: () -> Unit,
    onCompleted: (CompleteLessonResponseDto) -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val context = LocalContext.current
    val view = LocalView.current
    val keyboard = LocalSoftwareKeyboardController.current
    DisposableEffect(view) {
        // Listening and thinking can take longer than the phone's screen timeout.
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    val toast = LocalToastController.current
    val sounds = LocalSounds.current

    var lesson by remember { mutableStateOf<LessonDetailDto?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var loadErrorType by remember { mutableStateOf<ApiErrorType?>(null) }
    var reloadTrigger by remember { mutableIntStateOf(0) }
    var showMicDeniedDialog by remember { mutableStateOf(false) }

    val queue = remember { mutableStateListOf<ExerciseDto>() }
    var currentIndex by remember { mutableIntStateOf(0) }
    var solvedCount by remember { mutableIntStateOf(0) }
    var initialQueueSize by remember { mutableIntStateOf(0) }
    var firstPassCorrect by remember { mutableIntStateOf(0) }
    var totalFirstPass by remember { mutableIntStateOf(0) }
    var comboCount by remember { mutableIntStateOf(0) }
    var maxAnswerStreakInLesson by remember { mutableIntStateOf(0) }
    var mistakeCountInSession by remember { mutableIntStateOf(0) }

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
    var speechProblem by remember { mutableStateOf<String?>(null) }

    // Match pairs state
    var selectedLeftId by remember { mutableStateOf<String?>(null) }
    var selectedRightId by remember { mutableStateOf<String?>(null) }
    val matchedPairIds = remember { mutableStateListOf<String>() }
    var mismatchedPair by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pairMistakes by remember { mutableIntStateOf(0) }

    // Mistake spotting & dialogue progressive reveal state
    var selectedMistakeTokenIdx by remember { mutableStateOf<Int?>(null) }
    var revealedDialogueCount by remember { mutableIntStateOf(1) }

    // Feedback state
    var feedback by remember { mutableStateOf<FeedbackState?>(null) }

    // Completion state
    var saveAttempt by remember { mutableIntStateOf(0) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var showExitDialog by remember { mutableStateOf(false) }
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

    /** Plays [text]. A tap always gets either sound or a reason; automatic playback stays quiet. */
    fun speakText(text: String, slow: Boolean = false, automatic: Boolean = false) {
        if (text.isBlank() || (automatic && !soundEnabled)) return
        if (!ttsReady) {
            if (!automatic) toast.showInfo("The voice isn't ready yet. Try again in a moment.")
            return
        }
        val voice = tts.setLanguage(Locale.forLanguageTag(lesson?.ttsLocale ?: "en-US"))
        if (voice == TextToSpeech.LANG_MISSING_DATA || voice == TextToSpeech.LANG_NOT_SUPPORTED) {
            if (!automatic) {
                toast.showWarning(
                    "This phone has no ${lesson?.languageName.orEmpty()} voice. Add it in the phone's Text-to-speech settings.",
                )
            }
            return
        }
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
            override fun onReadyForSpeech(params: Bundle?) {
                isListeningMic = true
                speechProblem = null
                sounds?.play(Sound.LISTEN)
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListeningMic = false }
            override fun onError(error: Int) {
                isListeningMic = false
                speechProblem = when (error) {
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Speech needs an internet connection. Check it and try again."
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        "I didn't catch that. Tap the microphone and try again."
                    else -> "The microphone didn't work this time. Try again, or type your answer."
                }
            }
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
        speechProblem = null
        selectedLeftId = null
        selectedRightId = null
        matchedPairIds.clear()
        mismatchedPair = null
        pairMistakes = 0
        selectedMistakeTokenIdx = null
        revealedDialogueCount = 1
        feedback = null
    }

    LaunchedEffect(enrollmentId, chapterNumber, lessonNumber, reloadTrigger) {
        isLoading = true
        loadError = null
        loadErrorType = null
        when (val res = safeApiCall { loadLesson() }) {
            is ApiResult.Success -> {
                val detail = res.data
                lesson = detail
                queue.clear()
                queue.addAll(detail.exercises)
                initialQueueSize = detail.exercises.size
                totalFirstPass = detail.exercises.count {
                    canonicalExerciseType(it.type) !in TEACHING_TYPES
                }.coerceAtLeast(1)
                firstPassCorrect = 0
                comboCount = 0
                maxAnswerStreakInLesson = 0
                mistakeCountInSession = 0
                currentIndex = 0
                solvedCount = 0
                saveError = null
                resetExerciseInputs()
                isLoading = false
            }
            is ApiResult.Error -> {
                loadError = res.message
                loadErrorType = res.type
                isLoading = false
            }
            ApiResult.Loading -> Unit
        }
    }

    if (isLoading) {
        LessonLoading(chapterNumber, lessonNumber)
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
                Text("Back to the lessons", color = colors.textSecondary)
            }
        }
        return
    }

    val activeLesson = lesson!!
    val layoutDir = if (activeLesson.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    // Completed Celebration View
    val finished = completionResult
    if (finished != null) {
        BackHandler { onCompleted(finished) }
        LessonCompleteScreen(
            result = finished,
            chapterNumber = chapterNumber,
            lessonNumber = lessonNumber,
            languageName = activeLesson.languageName,
            quests = quests,
            onContinue = { onCompleted(finished) },
        )
        return
    }

    val currentExercise = queue.getOrNull(currentIndex)
    if (currentExercise == null) {
        val completionKey = remember(enrollmentId, chapterNumber, lessonNumber) {
            java.util.UUID.randomUUID().toString()
        }
        LaunchedEffect(saveAttempt) {
            saveError = null
            val request = CompleteLessonRequestDto(
                enrollmentId = enrollmentId,
                chapterNumber = chapterNumber,
                lessonNumber = lessonNumber,
                accuracy = ((firstPassCorrect * 100) / totalFirstPass.coerceAtLeast(1)).coerceIn(0, 100),
                maxAnswerStreakInLesson = maxAnswerStreakInLesson,
                firstTryCorrectCount = firstPassCorrect,
                totalQuestionsCount = totalFirstPass,
                isPerfectLesson = firstPassCorrect >= totalFirstPass && mistakeCountInSession == 0,
            )
            when (val res = safeApiCall { api.completeLesson(request, completionKey) }) {
                is ApiResult.Success -> {
                    onSaved(res.data)
                    completionResult = res.data
                }
                is ApiResult.Error -> saveError = res.message
                ApiResult.Loading -> Unit
            }
        }
        BackHandler { if (saveError != null) showExitDialog = true }
        SavingLessonView(
            errorMessage = saveError,
            onRetry = { saveAttempt++ },
            onLeave = { showExitDialog = true },
        )
        if (showExitDialog) {
            LeaveLessonDialog(
                message = "This lesson isn't saved yet. If you leave now, you'll lose its XP.",
                onStay = { showExitDialog = false },
                onLeave = onExit,
            )
        }
        return
    }

    fun requestExit() {
        if (currentIndex > 0 || feedback != null) showExitDialog = true else onExit()
    }
    BackHandler(onBack = ::requestExit)

    val currentType = canonicalExerciseType(currentExercise.type)
    val expectedAnswer = currentExercise.resolvedExpectedAnswer()
    val instructionText = currentExercise.resolvedInstruction()
        .replace("the target language", activeLesson.languageName)

    val isTeachingCard = currentType in TEACHING_TYPES
    val isListening = currentType in LISTENING_TYPES
    val answersInTarget = currentExercise.answerLanguage == activeLesson.languageCode ||
        (currentExercise.answerLanguage.isBlank() && currentExercise.direction == "ENGLISH_TO_TARGET")
    val spokenPrompt = currentExercise.ttsText?.takeIf { it.isNotBlank() } ?: when {
        currentType == "NEW_WORD_INTRO" -> currentExercise.newWordTarget ?: currentExercise.prompt
        isListening -> expectedAnswer
        else -> null
    }
    // Once a listening question is answered, the bubble shows what was said.
    val promptText = spokenPrompt?.takeIf { isListening && feedback != null && "_" !in currentExercise.resolvedPrompt() }
        ?: currentExercise.resolvedPrompt()

    LaunchedEffect(currentIndex, currentExercise.id, ttsReady) {
        if (ttsReady && spokenPrompt != null && (isListening || currentType == "NEW_WORD_INTRO")) {
            delay(350)
            speakText(spokenPrompt, automatic = true)
        }
    }

    fun nextExercise() {
        if (isTeachingCard) solvedCount++
        currentIndex++
        sounds?.play(Sound.WHOOSH)
        resetExerciseInputs()
    }

    /** Takes this and every later listening question out of the lesson, without counting a mistake. */
    fun skipListening() {
        tts.stop()
        for (index in queue.indices.reversed()) {
            if (index < currentIndex || canonicalExerciseType(queue[index].type) !in LISTENING_TYPES) continue
            queue.removeAt(index)
            if (index < initialQueueSize) {
                initialQueueSize--
                totalFirstPass--
            } else {
                // A repeated question was counted the first time, so it only stops being owed.
                solvedCount++
            }
        }
        resetExerciseInputs()
        toast.showInfo("Listening questions are off for the rest of this lesson.")
    }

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
        if (feedback != null) return
        keyboard?.hide()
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
        if (isCorrect && pairMistakes > 0) {
            // Every pair was found in the end, but not at the first try.
            solvedCount++
            sounds?.playCorrect(0)
        } else if (isCorrect) {
            solvedCount++
            view.performHapticFeedback(
                if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.KEYBOARD_TAP,
            )
            if (isFirstPass) firstPassCorrect++
            comboCount++
            if (comboCount > maxAnswerStreakInLesson) {
                maxAnswerStreakInLesson = comboCount
            }
            sounds?.playCorrect(comboCount)
            if (isPraised(comboCount)) sounds?.play(if (comboCount >= 5) Sound.STREAK else Sound.COMBO)
        } else {
            comboCount = 0
            sounds?.play(Sound.WRONG)
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            mistakeCountInSession++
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
        if (isCorrect && answersInTarget && currentType != "MATCH_PAIRS") {
            speakText(expectedAnswer, automatic = true)
        }
    }

    fun onPairTapped(leftId: String?, rightId: String?) {
        if (feedback != null || mismatchedPair != null) return
        val left = leftId ?: selectedLeftId
        val right = rightId ?: selectedRightId
        if (left == null || right == null) {
            selectedLeftId = left
            selectedRightId = right
            return
        }
        selectedLeftId = null
        selectedRightId = null
        if (left == right) {
            sounds?.play(Sound.POP, 1f + 0.06f * matchedPairIds.size)
            matchedPairIds.add(left)
        } else {
            mismatchedPair = left to right
            pairMistakes++
            mistakeCountInSession++
            comboCount = 0
            sounds?.play(Sound.WRONG)
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
    }

    LaunchedEffect(mismatchedPair) {
        if (mismatchedPair != null) {
            delay(500)
            mismatchedPair = null
        }
    }
    LaunchedEffect(matchedPairIds.size) {
        if (currentType == "MATCH_PAIRS" && canCheck) {
            delay(300)
            submitAnswer()
        }
    }

    val stageTint = when {
        feedback?.isCorrect == true -> colors.emerald.copy(alpha = 0.10f)
        feedback?.isCorrect == false -> colors.coral.copy(alpha = 0.08f)
        comboCount >= 3 -> colors.amber.copy(alpha = 0.08f)
        else -> colors.cyan.copy(alpha = 0.06f)
    }
    val exerciseBadgeLabel = when (currentType) {
        "NEW_WORD_INTRO" -> "NEW WORD"
        "GRAMMAR_NOTE" -> "GRAMMAR"
        "MINI_STORY", "STORY_READING", "READING_COMPREHENSION" -> "STORY"
        "LISTENING_MULTIPLE_CHOICE", "LISTENING_WORD_BANK", "LISTENING_TYPE" -> "LISTENING"
        "SPEAKING_PRACTICE" -> "SPEAKING"
        "MATCH_PAIRS" -> "MATCH PAIRS"
        "SPOT_THE_MISTAKE" -> "FIX IT"
        "FILL_IN_THE_BLANK" -> "FILL IN"
        else -> "PRACTICE"
    }
    val exerciseBadgeColor = when (currentType) {
        "NEW_WORD_INTRO" -> colors.cyan
        "GRAMMAR_NOTE" -> colors.violet
        "MINI_STORY", "STORY_READING", "READING_COMPREHENSION" -> colors.emerald
        "LISTENING_MULTIPLE_CHOICE", "LISTENING_WORD_BANK", "LISTENING_TYPE" -> colors.indigoBright
        "SPEAKING_PRACTICE" -> colors.amber
        "SPOT_THE_MISTAKE" -> colors.coral
        else -> colors.cyan
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        stageTint.compositeOver(colors.bgPrimary),
                        colors.bgPrimary,
                        colors.bgPrimary,
                    ),
                ),
            )
            .systemBarsPadding()
            .imePadding(),
    ) {
        // Elevated Top Lesson Progress Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.bgElevated.copy(alpha = 0.88f))
                .border(1.dp, colors.glassStroke, RoundedCornerShape(20.dp))
                .padding(start = 2.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = ::requestExit) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Exit Lesson",
                    tint = colors.textSecondary,
                )
            }

            AnimatedLessonProgressBar(
                progress = solvedCount.toFloat() / initialQueueSize.coerceAtLeast(1),
                modifier = Modifier.weight(1f),
            )

            Text(
                text = "${(solvedCount + 1).coerceAtMost(initialQueueSize.coerceAtLeast(1))}/${initialQueueSize.coerceAtLeast(1)}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                fontWeight = FontWeight.Bold,
            )

            AnimatedVisibility(comboCount >= 2, enter = scaleIn(spring(0.45f, 400f)) + fadeIn(), exit = scaleOut() + fadeOut()) {
                Row(
                    modifier = Modifier
                        .pulsing(0.08f)
                        .background(colors.amber.copy(alpha = 0.20f), CircleShape)
                        .border(1.dp, colors.amber.copy(alpha = 0.5f), CircleShape)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = "Right answers in a row",
                        tint = colors.amber,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "$comboCount",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.amber,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
            if (activeLesson.languageCode in setOf("ja", "zh", "ko", "ur")) {
                RoundTool(
                    icon = Icons.Rounded.Translate,
                    label = if (showTransliteration) "Hide the Latin letters" else "Show the Latin letters",
                    color = if (showTransliteration) colors.cyan else colors.textMuted,
                    onClick = { showTransliteration = !showTransliteration },
                )
            }
            RoundTool(Icons.AutoMirrored.Rounded.MenuBook, "Guidebook", colors.amber) { showGuidebookSheet = true }
        }

        // Scrollable Exercise Stage with Smooth 3D Spring Entrance
        val stageAnimOffset = remember(currentIndex) { Animatable(52f) }
        val stageAnimAlpha = remember(currentIndex) { Animatable(0f) }
        val stageAnimScale = remember(currentIndex) { Animatable(0.94f) }
        LaunchedEffect(currentIndex) {
            stageAnimOffset.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow))
        }
        LaunchedEffect(currentIndex) {
            stageAnimAlpha.animateTo(1f, tween(240))
        }
        LaunchedEffect(currentIndex) {
            stageAnimScale.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow))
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
                    rotationY = (stageAnimOffset.value / 52f) * 3.5f
                    cameraDistance = 14f * density
                }
                .verticalScroll(remember(currentIndex) { ScrollState(0) })
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (currentIndex >= initialQueueSize) "REVIEW & FIX" else exerciseBadgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (currentIndex >= initialQueueSize) colors.coral else exerciseBadgeColor,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .background(
                            (if (currentIndex >= initialQueueSize) colors.coral else exerciseBadgeColor).copy(alpha = 0.16f),
                            CircleShape,
                        )
                        .border(
                            1.dp,
                            (if (currentIndex >= initialQueueSize) colors.coral else exerciseBadgeColor).copy(alpha = 0.45f),
                            CircleShape,
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = instructionText,
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f),
                )
                if (currentExercise.questionGuide != null) {
                    RoundTool(Icons.Rounded.Lightbulb, "Hint", colors.amber) { showQuestionGuideSheet = true }
                }
            }
            val mood = when {
                feedback?.isCorrect == true -> AtlasMood.CHEER
                feedback != null -> AtlasMood.SAD
                isTeachingCard -> AtlasMood.TALK
                isListening || currentType == "SPEAKING_PRACTICE" -> AtlasMood.LISTEN
                canCheck -> AtlasMood.IDLE
                else -> AtlasMood.THINK
            }

            // DIALOGUE_STORY Animated Bubble-by-Bubble Conversation Cards
            if (currentType == "DIALOGUE_STORY" && currentExercise.dialogue.isNotEmpty()) {
                val visibleDialogue = currentExercise.dialogue.take(revealedDialogueCount.coerceAtLeast(1))
                LaunchedEffect(currentExercise.id, currentExercise.dialogue.size) {
                    revealedDialogueCount = 1
                    for (step in 2..currentExercise.dialogue.size) {
                        delay(900)
                        if (revealedDialogueCount < step) {
                            revealedDialogueCount = step
                            sounds?.play(Sound.POP)
                        }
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
                                    text = "STORY",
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
                                    .fillMaxWidth(0.9f)
                                    .align(if (isSecondSpeaker) Alignment.End else Alignment.Start)
                                    .appear()
                                    .background(
                                        if (isSecondSpeaker) colors.cyan.copy(alpha = 0.16f) else colors.bgInteractive,
                                        RoundedCornerShape(
                                            topStart = 18.dp,
                                            topEnd = 18.dp,
                                            bottomStart = if (isSecondSpeaker) 18.dp else 4.dp,
                                            bottomEnd = if (isSecondSpeaker) 4.dp else 18.dp,
                                        ),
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
                                        modifier = Modifier.size(40.dp),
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
                AtlasSays(mood, "Here is a new word. Say it out loud with me!", height = 104.dp)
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
                                style = MaterialTheme.typography.displaySmall,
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
                                text = currentExercise.newWordMeaning,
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
                                Text("In a sentence", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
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
                        SnailAudioControlsRow(
                            isSpeakingNormal = isSpeakingNormal,
                            isSpeakingSnail = isSpeakingSnail,
                            onPlayNormal = { speakText(spokenPrompt.orEmpty()) },
                            onPlaySnail = { speakText(spokenPrompt.orEmpty(), slow = true) },
                        )
                    }
                }
            } else if (currentType == "MICRO_GRAMMAR_TIP") {
                AtlasSays(mood, "This is how the words work together.", height = 104.dp)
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
                                text = currentExercise.microGrammarTitle ?: "How it works",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.amber,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = MarkdownFormatter.toAnnotatedString(
                                currentExercise.microGrammarBody ?: currentExercise.grammarNote ?: currentExercise.prompt,
                                codeColor = colors.cyan,
                            ),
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
                AtlasAsks(mood) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (isListening && feedback == null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                PlayButton(Icons.AutoMirrored.Rounded.VolumeUp, "Play", 72.dp, isSpeakingNormal) {
                                    speakText(spokenPrompt.orEmpty())
                                }
                                PlayButton(Icons.Rounded.SlowMotionVideo, "Play slowly", 52.dp, isSpeakingSnail) {
                                    speakText(spokenPrompt.orEmpty(), slow = true)
                                }
                            }
                        } else if (currentType == "SPOT_THE_MISTAKE" && currentExercise.mistakeSentenceTokens.isNotEmpty()) {
                            // What the sentence should say: without it, nobody could know which word is wrong.
                            Text(
                                text = promptText,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Tap the wrong word, then the right one below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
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
                                                .bouncyClick(enabled = feedback == null) {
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
                            CompositionLocalProvider(LocalLayoutDirection provides if (isRightToLeft(promptText)) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                                Text(
                                    text = promptText,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = colors.textPrimary,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        if (showTransliteration && !currentExercise.promptTransliteration.isNullOrBlank() && (!isListening || feedback != null)) {
                            Text(
                                text = currentExercise.promptTransliteration,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.amber,
                            )
                        }

                        if (spokenPrompt != null && !(isListening && feedback == null) && currentType != "READING_PASSAGE") {
                            SnailAudioControlsRow(
                                isSpeakingNormal = isSpeakingNormal,
                                isSpeakingSnail = isSpeakingSnail,
                                onPlayNormal = { speakText(spokenPrompt) },
                                onPlaySnail = { speakText(spokenPrompt, slow = true) },
                            )
                        }
                    }
                }
            }

            // Exercise Interactive Body
            when {
                currentType == "MATCH_PAIRS" -> {
                    val leftItems = remember(currentExercise.id) { currentExercise.pairs.shuffled() }
                    val rightItems = remember(currentExercise.id) { currentExercise.pairs.shuffled() }
                    fun markOf(id: String, selectedId: String?, mismatchedId: String?) = when (id) {
                        in matchedPairIds -> AnswerMark.CORRECT
                        mismatchedId -> AnswerMark.WRONG
                        selectedId -> AnswerMark.SELECTED
                        else -> AnswerMark.IDLE
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            leftItems.forEach { pair ->
                                MatchTile(
                                    text = pair.left,
                                    mark = markOf(pair.id, selectedLeftId, mismatchedPair?.first),
                                    onClick = { onPairTapped(leftId = pair.id, rightId = null) },
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rightItems.forEach { pair ->
                                MatchTile(
                                    text = pair.right,
                                    mark = markOf(pair.id, selectedRightId, mismatchedPair?.second),
                                    onClick = { onPairTapped(leftId = null, rightId = pair.id) },
                                )
                            }
                        }
                    }
                }

                isWordBankMode -> {
                    CompositionLocalProvider(
                        LocalLayoutDirection provides if (answersInTarget) layoutDir else LayoutDirection.Ltr,
                    ) {
                    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        // Answer Tray
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.bgElevated)
                                .border(1.dp, colors.glassStroke, RoundedCornerShape(16.dp))
                                .heightIn(min = 76.dp)
                                .padding(14.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (selectedWordBank.isEmpty()) {
                                Text(
                                    text = "Tap the words in order",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textMuted,
                                )
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    selectedWordBank.forEach { wordIdx ->
                                        key(wordIdx) {
                                            WordChip(
                                                text = currentExercise.wordBank[wordIdx],
                                                enabled = feedback == null,
                                                popIn = true,
                                                onClick = {
                                                    selectedWordBank.remove(wordIdx)
                                                },
                                            )
                                        }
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
                                WordChip(
                                    text = word,
                                    isUsed = idx in selectedWordBank,
                                    enabled = feedback == null,
                                    onClick = {
                                        selectedWordBank.add(idx)
                                        if (answersInTarget && !isListening) speakText(word, automatic = true)
                                    },
                                )
                            }
                        }
                    }
                    }
                }

                isEffectiveTyping -> {
                    PlainTextInput {
                        OutlinedTextField(
                            value = typedAnswer,
                            onValueChange = { if (feedback == null) typedAnswer = it.replace("\n", "") },
                            label = { Text(if (isListening) "Type what you hear" else "Type your answer") },
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                autoCorrectEnabled = false,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { if (canCheck) submitAnswer() }),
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
                }

                currentType == "SPEAKING_PRACTICE" -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .pulsing(0.12f, 480, enabled = isListeningMic)
                                .size(96.dp)
                                .bouncyClick(enabled = feedback == null, sound = null) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) startSpeechRecognition()
                                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                                .background(if (isListeningMic) colors.coral else colors.cyan, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isListeningMic) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                                contentDescription = "Speak Now",
                                tint = colors.bgPrimary,
                                modifier = Modifier.size(44.dp),
                            )
                        }

                        Text(
                            text = when {
                                isListeningMic -> "Listening… speak now"
                                speechProblem != null -> speechProblem.orEmpty()
                                spokenTranscript.isNotBlank() -> "Heard: \"$spokenTranscript\""
                                else -> "Tap the microphone to speak"
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = when {
                                speechProblem != null -> colors.amber
                                spokenTranscript.isNotBlank() -> colors.cyan
                                else -> colors.textSecondary
                            },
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
                            val given = feedback
                            OptionTile(
                                text = option,
                                mark = when {
                                    given == null -> if (option == selectedOption) AnswerMark.SELECTED else AnswerMark.IDLE
                                    AnswerGrader.gradeTextAnswer(option, expectedAnswer, currentExercise.acceptedAnswers).isCorrect ->
                                        AnswerMark.CORRECT
                                    option == selectedOption -> AnswerMark.WRONG
                                    else -> AnswerMark.IDLE
                                },
                                enabled = given == null,
                                onClick = {
                                    selectedOption = option
                                },
                            )
                        }
                    }
                }
            }

            if (isListening && feedback == null) {
                TextButton(onClick = ::skipListening, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Can't listen now", color = colors.textSecondary)
                }
            }
        }
        StreakPraise(comboCount, Modifier.align(Alignment.BottomCenter))
        }

        // Slide-Up Feedback Sheet + Bottom Action Bar
        val activeFeedback = feedback
        AnimatedVisibility(
            visible = activeFeedback != null,
            enter = slideInVertically(spring(0.75f, Spring.StiffnessMediumLow)) { it } + fadeIn(),
        ) {
            if (activeFeedback != null) {
                val bannerColor = if (activeFeedback.isCorrect) colors.emerald else colors.coral
                Surface(
                    color = bannerColor.copy(alpha = 0.16f).compositeOver(colors.bgElevated),
                    shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Column(
                        modifier = Modifier
                            .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.45f).dp)
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FeedbackHeading(
                            isCorrect = activeFeedback.isCorrect,
                            text = when {
                                !activeFeedback.isCorrect -> "Not quite"
                                pairMistakes > 0 -> "All pairs found"
                                else -> PRAISE[currentIndex % PRAISE.size]
                            },
                            color = bannerColor,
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
                            Text("Correct answer", style = MaterialTheme.typography.labelLarge, color = bannerColor)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = activeFeedback.correctAnswer,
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
                                    modifier = Modifier.size(40.dp),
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

                        currentExercise.englishHint?.let {
                            Text(
                                text = "It means: $it",
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textPrimary,
                            )
                        }

                        if (!activeFeedback.grammarNote.isNullOrBlank() && activeFeedback.grammarNote != currentExercise.englishHint) {
                            Text(
                                text = MarkdownFormatter.toAnnotatedString(activeFeedback.grammarNote, codeColor = colors.cyan),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }

                    }
                    TactileButton(
                        text = if (activeFeedback.isCorrect) "Continue" else "Got it",
                        color = bannerColor,
                        onClick = ::nextExercise,
                    )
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
                TactileButton(
                    text = if (isTeachingCard) "Continue" else "Check",
                    color = if (isTeachingCard) colors.emerald else colors.cyan,
                    enabled = isTeachingCard || canCheck,
                    onClick = { if (isTeachingCard) nextExercise() else submitAnswer() },
                )
            }
        }
    }

    if (showExitDialog) {
        LeaveLessonDialog(
            message = "You'll lose your progress in this lesson.",
            onStay = { showExitDialog = false },
            onLeave = onExit,
        )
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
                    .verticalScroll(rememberScrollState())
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
                    .verticalScroll(rememberScrollState())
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
private fun FeedbackHeading(isCorrect: Boolean, text: String, color: Color) {
    val pop = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) {
        pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = if (isCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
            contentDescription = null,
            tint = color,
            modifier = Modifier
                .size(30.dp)
                .graphicsLayer {
                    scaleX = pop.value
                    scaleY = pop.value
                },
        )
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            color = color,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
private fun LeaveLessonDialog(message: String, onStay: () -> Unit, onLeave: () -> Unit) {
    OpenWordAlertDialog(
        title = "Leave this lesson?",
        message = message,
        confirmText = "Leave",
        dismissText = "Stay",
        isDestructive = true,
        onConfirm = onLeave,
        onDismiss = onStay,
    )
}

/** Shown while a finished lesson is being saved, and when that failed. The result is kept for a retry. */
@Composable
private fun SavingLessonView(errorMessage: String?, onRetry: () -> Unit, onLeave: () -> Unit) {
    val colors = LocalOpenWordColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .systemBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        if (errorMessage == null) {
            AtlasMascot(AtlasMood.CHEER, 190.dp)
            Text("Saving your lesson…", style = MaterialTheme.typography.titleMedium, color = colors.textSecondary)
        } else {
            AtlasMascot(AtlasMood.SAD, 170.dp)
            Text(
                text = "Your lesson isn't saved yet",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "$errorMessage\n\nYour answers are kept here until it saves.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
            TactileButton(text = "Save again", color = colors.emerald, onClick = onRetry)
            TextButton(onClick = onLeave) {
                Text("Leave without saving", color = colors.textSecondary)
            }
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

/** Atlas jumps up after 3 and 5 right answers in a row, and after every 5 more. */
private fun isPraised(combo: Int) = combo == 3 || (combo > 0 && combo % 5 == 0)

private fun praiseFor(combo: Int) = when {
    combo >= 20 -> "$combo in a row! Are you a native speaker?"
    combo >= 15 -> "$combo in a row! Nothing can stop you!"
    combo >= 10 -> "$combo in a row! Incredible!"
    combo >= 5 -> "$combo in a row! You're on fire!"
    else -> "$combo in a row! Keep it up!"
}

@Composable
private fun StreakPraise(combo: Int, modifier: Modifier = Modifier) {
    val colors = LocalOpenWordColors.current
    var isShown by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    LaunchedEffect(combo) {
        if (isPraised(combo)) {
            text = praiseFor(combo)
            isShown = true
            delay(2000)
        }
        isShown = false
    }
    AnimatedVisibility(
        visible = isShown,
        enter = slideInVertically(spring(0.5f, 300f)) { it } + scaleIn(spring(0.5f, 300f), initialScale = 0.6f) + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleLarge,
                color = colors.bgPrimary,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .pulsing(0.05f, 350)
                    .background(colors.amber, RoundedCornerShape(18.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            )
            AtlasMascot(AtlasMood.CELEBRATE, 190.dp)
        }
    }
}

@Composable
private fun RoundTool(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .bouncyClick(label = label, onClick = onClick)
            .padding(3.dp)
            .background(color.copy(alpha = 0.16f), CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(21.dp)) }
}

/** The big speaker of a listening question. It beats while the voice speaks. */
@Composable
private fun PlayButton(icon: ImageVector, label: String, size: Dp, isPlaying: Boolean, onClick: () -> Unit) {
    val colors = LocalOpenWordColors.current
    TactileSurface(
        onClick = onClick,
        color = colors.cyan,
        edgeColor = colors.cyan.edge(),
        shape = RoundedCornerShape(size * 0.3f),
        sound = null,
        modifier = Modifier
            .pulsing(0.08f, 320, enabled = isPlaying)
            .size(size),
    ) { Icon(icon, contentDescription = label, tint = colors.bgPrimary, modifier = Modifier.size(size * 0.52f)) }
}

@Composable
private fun LessonLoading(chapterNumber: Int, lessonNumber: Int) {
    val colors = LocalOpenWordColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .systemBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
    ) {
        AtlasMascot(AtlasMood.HELLO, 220.dp)
        Text(
            text = "Level $chapterNumber • Lesson $lessonNumber",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary,
            fontWeight = FontWeight.ExtraBold,
        )
        Text("Atlas is packing your lesson…", style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary)
        LinearProgressIndicator(
            color = colors.cyan,
            trackColor = colors.bgInteractive,
            modifier = Modifier
                .padding(top = 8.dp)
                .width(180.dp),
        )
    }
}
