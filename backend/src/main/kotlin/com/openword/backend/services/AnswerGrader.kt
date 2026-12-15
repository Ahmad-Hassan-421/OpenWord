package com.openword.backend.services

import java.text.Normalizer

data class GradeResult(
    val isCorrect: Boolean,
    val exactMatch: Boolean = false,
    val accentTip: String? = null,
)

object AnswerGrader {

    fun gradeTextAnswer(
        userAnswer: String,
        expectedAnswer: String,
        acceptedAnswers: List<String> = emptyList(),
        allowFuzzyTypo: Boolean = false,
    ): GradeResult {
        val trimmedUser = userAnswer.trim()
        if (trimmedUser.isEmpty()) return GradeResult(isCorrect = false)

        val candidates = (listOf(expectedAnswer) + acceptedAnswers)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        val strictUser = normalizeStrictKeepDiacritics(trimmedUser)
        if (candidates.any { normalizeStrictKeepDiacritics(it) == strictUser }) {
            return GradeResult(isCorrect = true, exactMatch = true, accentTip = null)
        }

        val foldedUser = normalizeFoldDiacritics(trimmedUser)
        val accentMatch = candidates.firstOrNull { normalizeFoldDiacritics(it) == foldedUser }
        if (accentMatch != null) {
            return GradeResult(
                isCorrect = true,
                exactMatch = false,
                accentTip = "Watch the accent/punctuation: \"$accentMatch\"",
            )
        }

        if (allowFuzzyTypo) {
            val bestFuzzy = candidates.firstOrNull { candidate ->
                val sim = similarity(foldedUser, normalizeFoldDiacritics(candidate))
                normalizeFoldDiacritics(candidate).length >= 5 && sim >= 0.88
            }
            if (bestFuzzy != null) {
                return GradeResult(
                    isCorrect = true,
                    exactMatch = false,
                    accentTip = "Close spelling! Exact form: \"$bestFuzzy\"",
                )
            }
        }

        return GradeResult(isCorrect = false)
    }

    fun normalizeStrictKeepDiacritics(raw: String): String {
        return Normalizer.normalize(raw.trim().lowercase(), Normalizer.Form.NFC)
            .replace(Regex("[¿¡\"'().,!?;:۔،。！？]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun normalizeFoldDiacritics(raw: String): String {
        val nfd = Normalizer.normalize(raw.trim().lowercase(), Normalizer.Form.NFD)
        return nfd.replace(Regex("\\p{M}+"), "")
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun similarity(a: String, b: String): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        if (a == b) return 1.0
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = minOf(dp[i - 1][j] + 1, dp[i][j - 1] + 1, dp[i - 1][j - 1] + cost)
            }
        }
        val maxLen = maxOf(a.length, b.length)
        return 1.0 - (dp[a.length][b.length].toDouble() / maxLen)
    }
}
