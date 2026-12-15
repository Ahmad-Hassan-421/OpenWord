package com.openword.backend.services

import com.openword.backend.models.ExerciseDto
import com.openword.backend.models.GeneratedLessonPayload
import com.openword.backend.models.PhraseGroupDto
import com.openword.backend.models.SentenceGlossDto
import com.openword.backend.models.WordGlossDto
import java.text.Normalizer

data class ValidationOutcome(
    val isValid: Boolean,
    val errors: List<String> = emptyList(),
)

object ExerciseValidator {

    private val validDirections = setOf("TARGET_TO_ENGLISH", "ENGLISH_TO_TARGET", "TARGET_MONO")

    private val latinTargetLanguages = setOf("de", "es", "fr", "it", "pt")
    private val nonLatinTargetLanguages = setOf("ja", "ko", "zh", "ur")

    fun canonicalType(rawType: String): String {
        return when (rawType.trim().uppercase()) {
            "NEW_WORD_INTRO" -> "NEW_WORD_INTRO"
            "MICRO_GRAMMAR_TIP" -> "MICRO_GRAMMAR_TIP"
            "WORD_BANK", "WORD_BANK_TRANSLATE" -> "WORD_BANK_TRANSLATE"
            "FREE_TYPING", "FREE_TYPE_TRANSLATE" -> "FREE_TYPE_TRANSLATE"
            "MULTIPLE_CHOICE", "MULTIPLE_CHOICE_CONTEXT" -> "MULTIPLE_CHOICE_CONTEXT"
            "MATCH_PAIRS" -> "MATCH_PAIRS"
            "FILL_IN_BLANK", "FILL_IN_THE_BLANK" -> "FILL_IN_THE_BLANK"
            "LISTENING_WORD_BANK" -> "LISTENING_WORD_BANK"
            "LISTENING_TYPE" -> "LISTENING_TYPE"
            "LISTENING", "LISTENING_COMPREHENSION" -> "LISTENING_COMPREHENSION"
            "READING_PASSAGE" -> "READING_PASSAGE"
            "MINI_DIALOGUE", "DIALOGUE_STORY" -> "DIALOGUE_STORY"
            "SPEAKING", "SPEAKING_PRACTICE" -> "SPEAKING_PRACTICE"
            "SPOT_THE_MISTAKE" -> "SPOT_THE_MISTAKE"
            else -> rawType.trim().uppercase()
        }
    }

    private val supportedCanonicalTypes = setOf(
        "NEW_WORD_INTRO",
        "MICRO_GRAMMAR_TIP",
        "WORD_BANK_TRANSLATE",
        "FREE_TYPE_TRANSLATE",
        "MULTIPLE_CHOICE_CONTEXT",
        "MATCH_PAIRS",
        "FILL_IN_THE_BLANK",
        "LISTENING_WORD_BANK",
        "LISTENING_TYPE",
        "LISTENING_COMPREHENSION",
        "READING_PASSAGE",
        "DIALOGUE_STORY",
        "SPEAKING_PRACTICE",
        "SPOT_THE_MISTAKE",
    )

    fun normalizeExerciseFields(ex: ExerciseDto, targetLangCode: String): ExerciseDto {
        val rawUpper = ex.type.trim().uppercase()
        val canonType = if (rawUpper == "LISTENING") {
            when {
                ex.wordBank.isNotEmpty() -> "LISTENING_WORD_BANK"
                ex.options.isNotEmpty() -> "LISTENING_COMPREHENSION"
                else -> "LISTENING_TYPE"
            }
        } else {
            canonicalType(rawUpper)
        }
        val resolvedPassageText = if (canonType == "READING_PASSAGE" && ex.passageText.isNullOrBlank() && ex.resolvedPrompt().isNotBlank()) {
            ex.resolvedPrompt().trim()
        } else {
            ex.passageText?.trim()
        }
        val prompt = ex.resolvedPrompt().trim().ifBlank {
            when (canonType) {
                "NEW_WORD_INTRO" -> ex.newWordTarget?.trim().orEmpty()
                "MICRO_GRAMMAR_TIP" -> ex.microGrammarTitle?.trim() ?: ex.microGrammarExample?.trim().orEmpty()
                "MATCH_PAIRS" -> "Tap matching pairs"
                "LISTENING_WORD_BANK", "LISTENING_TYPE", "LISTENING_COMPREHENSION" -> "Listen carefully"
                "READING_PASSAGE" -> ex.passageTitle?.trim()?.takeIf { it.isNotBlank() }
                    ?.let { "Read \"$it\" and choose the right answer" }
                    ?: "Read the passage and answer"
                "DIALOGUE_STORY" -> "Read the conversation and choose the right answer"
                else -> ""
            }
        }
        val dir = ex.direction.trim().uppercase().takeIf { it in validDirections }
            ?: inferDirection(canonType, targetLangCode, ex.promptLanguage, ex.answerLanguage)
        val instr = ex.resolvedInstruction().trim().ifBlank {
            defaultInstruction(canonType, dir)
        }
        val expected = ex.resolvedExpectedAnswer().trim().ifBlank {
            when (canonType) {
                "NEW_WORD_INTRO", "MICRO_GRAMMAR_TIP" -> "continue"
                "MATCH_PAIRS" -> "matched"
                else -> ""
            }
        }
        val pLang = ex.promptLanguage.trim().lowercase().ifBlank {
            when {
                targetLangCode == "en" -> "en"
                dir == "ENGLISH_TO_TARGET" -> "en"
                else -> targetLangCode
            }
        }
        val aLang = ex.answerLanguage.trim().lowercase().ifBlank {
            when {
                targetLangCode == "en" -> "en"
                dir == "TARGET_TO_ENGLISH" -> "en"
                else -> targetLangCode
            }
        }

        val normalizedTokens = normalizeGlossTokens(ex.promptGloss, ex.wordBreakdown)
        val normalizedPhraseGroups = ex.promptGloss?.phraseGroups?.takeIf { it.isNotEmpty() } ?: ex.phraseGroups
        val synthesizedGloss = when {
            ex.promptGloss != null -> ex.promptGloss.copy(
                sentence = ex.promptGloss.sentence.ifBlank { prompt },
                sentenceLanguage = ex.promptGloss.sentenceLanguage.ifBlank { pLang },
                glossLanguage = ex.promptGloss.glossLanguage.ifBlank { if (pLang == "en" && targetLangCode != "en") targetLangCode else "en" },
                tokens = normalizedTokens,
                phraseGroups = normalizedPhraseGroups,
            )
            normalizedTokens.isNotEmpty() -> SentenceGlossDto(
                sentence = prompt,
                sentenceLanguage = pLang,
                glossLanguage = if (pLang == "en" && targetLangCode != "en") targetLangCode else "en",
                tokens = normalizedTokens,
                phraseGroups = normalizedPhraseGroups,
            )
            else -> null
        }

        return ex.copy(
            type = canonType,
            instruction = instr,
            promptInstruction = instr,
            prompt = prompt,
            promptText = prompt,
            correctAnswer = expected,
            expectedAnswer = expected,
            direction = dir,
            promptLanguage = pLang,
            answerLanguage = aLang,
            passageText = resolvedPassageText,
            passageGloss = ex.passageGloss ?: if (canonType == "READING_PASSAGE") synthesizedGloss else null,
            wordBreakdown = normalizedTokens,
            phraseGroups = normalizedPhraseGroups,
            promptGloss = synthesizedGloss,
            acceptedAnswers = (ex.acceptedAnswers + expected).map { it.trim() }.filter { it.isNotBlank() }.distinct(),
        )
    }

    private fun normalizeGlossTokens(
        promptGloss: SentenceGlossDto?,
        wordBreakdown: List<WordGlossDto>,
    ): List<WordGlossDto> {
        val raw = promptGloss?.tokens?.takeIf { it.isNotEmpty() } ?: wordBreakdown
        return raw.mapIndexed { idx, token ->
            if (token.index == 0 && idx > 0) token.copy(index = idx) else token
        }
    }

    private fun defaultInstruction(canonType: String, direction: String): String {
        return when (canonType) {
            "NEW_WORD_INTRO" -> "Meet this new word"
            "MICRO_GRAMMAR_TIP" -> "Quick grammar insight"
            "MATCH_PAIRS" -> "Tap the matching pairs"
            "WORD_BANK_TRANSLATE" -> if (direction == "ENGLISH_TO_TARGET") "Translate into the target language" else "Translate into English"
            "FREE_TYPE_TRANSLATE" -> if (direction == "ENGLISH_TO_TARGET") "Type the translation" else "Type the English meaning"
            "LISTENING_WORD_BANK" -> "Tap the words you hear"
            "LISTENING_TYPE" -> "Type what you hear"
            "LISTENING_COMPREHENSION" -> "Listen and choose the best answer"
            "READING_PASSAGE" -> "Read the passage and answer"
            "DIALOGUE_STORY" -> "Follow the conversation and answer"
            "SPEAKING_PRACTICE" -> "Speak this phrase aloud"
            "SPOT_THE_MISTAKE" -> "Tap the wrong word and pick the fix"
            "FILL_IN_THE_BLANK" -> "Complete the sentence"
            else -> "Choose the best answer"
        }
    }

    private fun inferDirection(
        canonType: String,
        targetLangCode: String,
        promptLanguage: String,
        answerLanguage: String,
    ): String {
        if (targetLangCode == "en") return "TARGET_MONO"
        val p = promptLanguage.trim().lowercase()
        val a = answerLanguage.trim().lowercase()
        if (p == "en" && a == targetLangCode) return "ENGLISH_TO_TARGET"
        if (p == targetLangCode && a == "en") return "TARGET_TO_ENGLISH"
        return when (canonType) {
            "WORD_BANK_TRANSLATE", "FREE_TYPE_TRANSLATE" -> "ENGLISH_TO_TARGET"
            else -> "TARGET_TO_ENGLISH"
        }
    }

    fun validateLesson(
        payload: GeneratedLessonPayload,
        languageCode: String,
    ): ValidationOutcome {
        val errors = mutableListOf<String>()
        if (payload.exercises.size < 6) {
            errors.add("Lesson must contain at least 6 exercises (found ${payload.exercises.size}).")
            return ValidationOutcome(false, errors)
        }

        payload.exercises.forEachIndexed { idx, rawEx ->
            errors.addAll(validateSingleExercise(rawEx, languageCode, idx + 1))
        }

        return ValidationOutcome(errors.isEmpty(), errors)
    }

    fun validateExercise(
        rawEx: ExerciseDto,
        languageCode: String,
        index: Int = 1,
    ): ValidationOutcome {
        val errors = validateSingleExercise(rawEx, languageCode, index)
        return ValidationOutcome(errors.isEmpty(), errors)
    }

    private fun validateSingleExercise(
        rawEx: ExerciseDto,
        languageCode: String,
        index: Int,
    ): List<String> {
        val errors = mutableListOf<String>()
        val ex = normalizeExerciseFields(rawEx, languageCode)
        val label = "Exercise #$index (${ex.id}, type=${ex.type})"

        if (ex.type !in supportedCanonicalTypes) {
            errors.add("$label has unsupported type '${ex.type}'.")
            return errors
        }

        if (ex.resolvedInstruction().isBlank()) {
            errors.add("$label is missing instruction/promptInstruction.")
        }
        if (ex.resolvedPrompt().isBlank()) {
            errors.add("$label is missing prompt/promptText.")
        }
        if (ex.resolvedExpectedAnswer().isBlank()) {
            errors.add("$label is missing correctAnswer/expectedAnswer.")
        }

        validateTranslationAndScript(ex, languageCode, label, errors)
        validateStructureByType(ex, languageCode, label, errors)
        validateGlossIntegrity(ex, label, errors)
        return errors
    }

    private fun validateTranslationAndScript(
        ex: ExerciseDto,
        languageCode: String,
        label: String,
        errors: MutableList<String>,
    ) {
        val promptText = ex.resolvedPrompt()
        val expected = ex.resolvedExpectedAnswer()
        val isTeaching = ex.type in setOf("NEW_WORD_INTRO", "MICRO_GRAMMAR_TIP", "MATCH_PAIRS")
        val isComprehension = ex.type in setOf("READING_PASSAGE", "DIALOGUE_STORY", "LISTENING_COMPREHENSION", "SPOT_THE_MISTAKE", "FILL_IN_THE_BLANK", "SPEAKING_PRACTICE")

        if (ex.direction !in validDirections) {
            errors.add("$label has invalid direction '${ex.direction}'.")
            return
        }

        // Same-text collision check on translation tasks
        if (!isTeaching && !isComprehension && ex.direction in setOf("TARGET_TO_ENGLISH", "ENGLISH_TO_TARGET")) {
            if (!ex.isCognate && normalizeCompare(expected) == normalizeCompare(promptText)) {
                errors.add("$label failed Same-Text Collision check: promptText ('$promptText') equals expectedAnswer ('$expected') for direction ${ex.direction}.")
            }
        }

        if (languageCode == "en") {
            if (!isTeaching && !isComprehension && normalizeCompare(expected) == normalizeCompare(promptText)) {
                errors.add("$label for English course cannot ask for exact same English text as answer.")
            }
            return
        }

        // Explicit language check for Latin targets (de, es, fr, it, pt)
        if (!isTeaching && (ex.type in setOf("WORD_BANK_TRANSLATE", "FREE_TYPE_TRANSLATE") || (ex.type == "MULTIPLE_CHOICE_CONTEXT" && ex.direction != "TARGET_MONO"))) {
            if (ex.promptLanguage == ex.answerLanguage) {
                errors.add("$label promptLanguage ('${ex.promptLanguage}') cannot equal answerLanguage ('${ex.answerLanguage}') for translation.")
            }
            if (ex.direction == "TARGET_TO_ENGLISH" && ex.answerLanguage != "en") {
                errors.add("$label with direction TARGET_TO_ENGLISH must set answerLanguage='en' (was '${ex.answerLanguage}').")
            }
            if (ex.direction == "ENGLISH_TO_TARGET" && ex.answerLanguage != languageCode) {
                errors.add("$label with direction ENGLISH_TO_TARGET must set answerLanguage='$languageCode' (was '${ex.answerLanguage}').")
            }
        }
        if (ex.type == "MULTIPLE_CHOICE_CONTEXT" && ex.direction == "TARGET_MONO" && normalizeCompare(expected) == normalizeCompare(promptText)) {
            errors.add("$label contextual multiple-choice promptText cannot equal expectedAnswer ('$expected').")
        }

        // Non-Latin script checks (ja, ko, zh, ur)
        if (languageCode in nonLatinTargetLanguages && !isTeaching) {
            if (ex.answerLanguage == languageCode && expected.isNotBlank() && ex.type !in setOf("MATCH_PAIRS")) {
                if (!containsTargetNonLatinScript(expected, languageCode)) {
                    errors.add("$label expects answerLanguage='$languageCode' but expectedAnswer '$expected' is missing $languageCode script characters.")
                }
            }
            if (ex.answerLanguage == "en" && expected.isNotBlank() && ex.type !in setOf("MATCH_PAIRS", "SPEAKING_PRACTICE")) {
                if (!containsLatinAsciiLetters(expected) || containsTargetNonLatinScript(expected, languageCode)) {
                    errors.add("$label expects English answerLanguage='en' but expectedAnswer '$expected' contains non-English script or lacks English words.")
                }
            }
            if (ex.promptLanguage == languageCode && ex.type in setOf("WORD_BANK_TRANSLATE", "FREE_TYPE_TRANSLATE", "MULTIPLE_CHOICE_CONTEXT")) {
                if (!containsTargetNonLatinScript(promptText, languageCode)) {
                    errors.add("$label has promptLanguage='$languageCode' but prompt '$promptText' is missing $languageCode script.")
                }
            }
        }

        // Latin target language heuristic check for English -> Target vs Target -> English confusion
        if (languageCode in latinTargetLanguages && ex.type in setOf("WORD_BANK_TRANSLATE", "FREE_TYPE_TRANSLATE")) {
            if (ex.direction == "ENGLISH_TO_TARGET" && ex.promptLanguage != "en") {
                errors.add("$label direction ENGLISH_TO_TARGET must have promptLanguage='en'.")
            }
        }
    }

    private fun validateStructureByType(
        ex: ExerciseDto,
        languageCode: String,
        label: String,
        errors: MutableList<String>,
    ) {
        when (ex.type) {
            "WORD_BANK_TRANSLATE", "LISTENING_WORD_BANK" -> {
                if (ex.wordBank.isEmpty()) {
                    errors.add("$label (${ex.type}) requires non-empty wordBank tiles.")
                } else {
                    val bankNorm = ex.wordBank.map { normalizeTokenForTile(it) }.filter { it.isNotBlank() }.toMutableList()
                    val isUnspacedTarget = ex.answerLanguage in setOf("ja", "zh") &&
                        !ex.resolvedExpectedAnswer().trim().contains(' ')
                    if (isUnspacedTarget) {
                        val expectedCompact = normalizeTokenForTile(ex.resolvedExpectedAnswer()).replace(" ", "")
                        var remaining = expectedCompact
                        val pool = bankNorm.map { it.replace(" ", "") }.toMutableList()
                        while (remaining.isNotEmpty()) {
                            val matchIdx = pool.indices
                                .filter { pool[it].isNotEmpty() && remaining.startsWith(pool[it]) }
                                .maxByOrNull { pool[it].length }
                            if (matchIdx != null) {
                                val used = pool.removeAt(matchIdx)
                                remaining = remaining.removePrefix(used)
                            } else {
                                break
                            }
                        }
                        if (remaining.isNotEmpty()) {
                            errors.add("$label wordBank cannot assemble '${ex.resolvedExpectedAnswer()}' (unmatched remainder '$remaining').")
                        }
                    } else {
                        val requiredTokens = ex.resolvedExpectedAnswer()
                            .split(Regex("\\s+"))
                            .map { normalizeTokenForTile(it) }
                            .filter { it.isNotBlank() }
                        requiredTokens.forEach { tok ->
                            val idx = bankNorm.indexOfFirst { it == tok }
                            if (idx >= 0) {
                                bankNorm.removeAt(idx)
                            } else {
                                errors.add("$label wordBank is missing required answer token '$tok' to assemble '${ex.resolvedExpectedAnswer()}'.")
                            }
                        }
                    }
                }
                if (ex.type == "LISTENING_WORD_BANK" && ex.ttsText.isNullOrBlank()) {
                    errors.add("$label (LISTENING_WORD_BANK) requires non-blank ttsText.")
                }
            }
            "LISTENING_TYPE", "LISTENING_COMPREHENSION" -> {
                if (ex.ttsText.isNullOrBlank()) {
                    errors.add("$label (${ex.type}) requires non-blank ttsText for audio playback.")
                }
                if (ex.type == "LISTENING_COMPREHENSION" && ex.options.size < 3) {
                    errors.add("$label (LISTENING_COMPREHENSION) requires at least 3 options.")
                }
            }
            "MULTIPLE_CHOICE_CONTEXT" -> {
                if (ex.options.size < 3) {
                    errors.add("$label (MULTIPLE_CHOICE_CONTEXT) requires at least 3 options.")
                } else if (ex.options.none { normalizeCompare(it) == normalizeCompare(ex.resolvedExpectedAnswer()) }) {
                    errors.add("$label options must contain expectedAnswer '${ex.resolvedExpectedAnswer()}'.")
                }
            }
            "FILL_IN_THE_BLANK" -> {
                if (ex.options.isNotEmpty() && ex.options.none { normalizeCompare(it) == normalizeCompare(ex.resolvedExpectedAnswer()) }) {
                    errors.add("$label FILL_IN_THE_BLANK options must contain expectedAnswer '${ex.resolvedExpectedAnswer()}'.")
                }
            }
            "MATCH_PAIRS" -> {
                if (ex.pairs.size < 3) {
                    errors.add("$label (MATCH_PAIRS) requires at least 3 pairs.")
                }
            }
            "READING_PASSAGE" -> {
                val passage = ex.passageText?.trim().orEmpty()
                if (passage.length < 6) {
                    errors.add("$label (READING_PASSAGE) requires a meaningful passageText.")
                }
                if (ex.options.size < 3) {
                    errors.add("$label (READING_PASSAGE) requires at least 3 comprehension options.")
                }
            }
            "DIALOGUE_STORY" -> {
                if (ex.dialogue.size < 2) {
                    errors.add("$label (DIALOGUE_STORY) requires at least 2 dialogue turns.")
                }
            }
            "SPOT_THE_MISTAKE" -> {
                if (ex.mistakeSentenceTokens.size < 3 || ex.mistakeSentenceTokens.count { it.isWrong } != 1) {
                    errors.add("$label (SPOT_THE_MISTAKE) requires mistakeSentenceTokens with exactly 1 wrong token.")
                }
                if (ex.options.size < 2) {
                    errors.add("$label (SPOT_THE_MISTAKE) requires replacement options.")
                }
            }
        }
    }

    private fun validateGlossIntegrity(
        ex: ExerciseDto,
        label: String,
        errors: MutableList<String>,
    ) {
        val gloss = ex.promptGloss ?: return
        val tokens = gloss.tokens
        if (tokens.isEmpty()) return

        val sentenceAnswerNorm = normalizeCompare(ex.resolvedExpectedAnswer())
        val sentenceWordsCount = sentenceAnswerNorm.split(" ").count { it.isNotBlank() }

        // Anti-Sentence-Dump Validator: on 4+ word sentences, no single word's meaning may dump the full sentence translation
        if (tokens.size >= 4 && sentenceWordsCount >= 4) {
            tokens.forEach { tok ->
                val tokWordNorm = normalizeCompare(tok.word)
                val meaningNorm = normalizeCompare(tok.meaning)
                val isSingleToken = tokWordNorm.split(" ").count { it.isNotBlank() } <= 1
                if (isSingleToken && meaningNorm.isNotBlank() && meaningNorm == sentenceAnswerNorm) {
                    errors.add("$label failed Anti-Sentence-Dump check: token '${tok.word}' has meaning '${tok.meaning}' identical to full sentence translation.")
                }
            }
        }

        // Validate phrase group references & bounds
        val groupIds = gloss.phraseGroups.map { it.id }.toSet()
        gloss.phraseGroups.forEach { pg ->
            if (pg.combinedMeaning.isBlank()) {
                errors.add("$label phraseGroup '${pg.id}' is missing combinedMeaning.")
            }
            if (pg.tokenIndices.any { it < 0 || it >= tokens.size }) {
                errors.add("$label phraseGroup '${pg.id}' has out-of-bounds tokenIndices ${pg.tokenIndices} for ${tokens.size} tokens.")
            }
        }
        tokens.forEach { tok ->
            if (!tok.phraseGroupId.isNullOrBlank() && tok.phraseGroupId !in groupIds) {
                errors.add("$label token '${tok.word}' references unknown phraseGroupId '${tok.phraseGroupId}'.")
            }
        }
    }

    fun containsTargetNonLatinScript(text: String, languageCode: String): Boolean {
        return when (languageCode) {
            "ja" -> text.any { ch ->
                ch in '\u3040'..'\u30FF' || ch in '\u4E00'..'\u9FFF'
            }
            "ko" -> text.any { ch ->
                ch in '\uAC00'..'\uD7AF' || ch in '\u1100'..'\u11FF'
            }
            "zh" -> text.any { ch ->
                ch in '\u4E00'..'\u9FFF'
            }
            "ur" -> text.any { ch ->
                ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F' || ch in '\uFB50'..'\uFDFF' || ch in '\uFE70'..'\uFEFF'
            }
            else -> true
        }
    }

    fun containsLatinAsciiLetters(text: String): Boolean = text.any { it in 'a'..'z' || it in 'A'..'Z' }

    fun normalizeCompare(raw: String): String {
        val nfd = Normalizer.normalize(raw.lowercase().trim(), Normalizer.Form.NFD)
        return nfd.replace(Regex("\\p{M}+"), "")
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun normalizeTokenForTile(raw: String): String {
        return Normalizer.normalize(raw.trim(), Normalizer.Form.NFKC)
            .lowercase()
            .replace(Regex("^[¿¡\"'().,!?;:۔،。！？]+|[.,!?;:\"'()۔،。！？]+$"), "")
            .trim()
    }
}
