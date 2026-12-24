package com.openword.app.core.util

import java.text.Normalizer
import kotlin.math.max

data class GradeResult(
    val isCorrect: Boolean,
    val exactMatch: Boolean,
    val accentTip: String? = null,
)

object AnswerGrader {
    /** Marks of all course languages. Hyphens count as spaces, so "well-known" equals "well known". */
    private val PUNCTUATION = Regex("[¿?¡!.,;:\"'()\\[\\]{}؟۔،؛。！？、，．；：‘’“”«»„…–—‐‑\\-「」『』《》・]")

    fun gradeTextAnswer(
        userAnswer: String,
        expectedAnswer: String,
        acceptedAnswers: List<String> = emptyList(),
        allowFuzzyTypo: Boolean = false,
    ): GradeResult {
        val candidates = (listOf(expectedAnswer) + acceptedAnswers)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        if (candidates.isEmpty()) {
            return GradeResult(isCorrect = false, exactMatch = false)
        }

        val userStrict = normalizeStrict(userAnswer)
        if (userStrict.isBlank()) {
            return GradeResult(isCorrect = false, exactMatch = false)
        }

        // 1. Exact case-and-punctuation-normalized match WITH accents preserved
        for (candidate in candidates) {
            if (userStrict == normalizeStrict(candidate)) {
                return GradeResult(isCorrect = true, exactMatch = true)
            }
        }

        // 2. Accent / umlaut / diacritic folded match with helpful tip
        val userFolded = normalizeFolded(userAnswer)
        for (candidate in candidates) {
            if (userFolded == normalizeFolded(candidate)) {
                return GradeResult(
                    isCorrect = true,
                    exactMatch = false,
                    accentTip = "Watch the accent/punctuation: \"$candidate\"",
                )
            }
        }

        // 3. Smart minor typo tolerance for longer phrases (>= 6 chars) when enabled
        if (allowFuzzyTypo && userFolded.length >= 6) {
            val bestCandidate = candidates.firstOrNull { cand ->
                val normCand = normalizeFolded(cand)
                normCand.length >= 6 && similarity(userFolded, normCand) >= 0.88
            }
            if (bestCandidate != null) {
                return GradeResult(
                    isCorrect = true,
                    exactMatch = false,
                    accentTip = "Close! Exact spelling: \"$bestCandidate\"",
                )
            }
        }

        return GradeResult(isCorrect = false, exactMatch = false)
    }

    fun normalizeStrict(input: String): String {
        return Normalizer.normalize(input, Normalizer.Form.NFC)
            .lowercase()
            .replace(PUNCTUATION, " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun normalizeFolded(input: String): String {
        val nfd = Normalizer.normalize(input, Normalizer.Form.NFD)
        return nfd.replace(Regex("\\p{M}+"), "")
            .lowercase()
            .replace("ß", "ss")
            .replace(PUNCTUATION, " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun similarity(a: String, b: String): Double {
        if (a == b) return 1.0
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val dist = levenshtein(a, b)
        return 1.0 - dist.toDouble() / max(a.length, b.length).toDouble()
    }

    private fun levenshtein(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = minOf(
                    dp[i - 1][j] + 1,
                    dp[i][j - 1] + 1,
                    dp[i - 1][j - 1] + cost,
                )
            }
        }
        return dp[a.length][b.length]
    }
}
