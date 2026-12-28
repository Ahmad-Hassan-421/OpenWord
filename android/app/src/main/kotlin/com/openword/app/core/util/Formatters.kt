package com.openword.app.core.util

import java.util.Locale

/** Reusable number and size formatting utilities (SDPRG 03.11). */
object Formatters {
    fun compactCount(value: Int): String = when {
        value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
        value >= 10_000 -> String.format(Locale.US, "%.0fK", value / 1_000.0)
        value >= 1_000 -> String.format(Locale.US, "%.1fK", value / 1_000.0)
        else -> value.toString()
    }

    fun fileSize(bytes: Long): String = when {
        bytes <= 0 -> "0 B"
        bytes >= 1_048_576L -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
        bytes >= 1_024L -> String.format(Locale.US, "%.1f KB", bytes / 1_024.0)
        else -> "$bytes B"
    }

    fun fuzzyMatches(query: String, vararg candidates: String): Boolean {
        val q = normalize(query)
        if (q.isEmpty()) return true
        return candidates.any { candidate ->
            val target = normalize(candidate)
            if (target.contains(q)) return@any true
            if (q.length >= 3) {
                // Allow a single character typo or subsequence match for short queries.
                isSubsequence(q, target) || target.split(' ').any { word ->
                    editDistance(q, word) <= if (q.length <= 4) 1 else 2
                }
            } else {
                false
            }
        }
    }

    private fun normalize(text: String): String =
        java.text.Normalizer.normalize(text.trim().lowercase(Locale.ROOT), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")

    private fun isSubsequence(needle: String, haystack: String): Boolean {
        var i = 0
        for (ch in haystack) {
            if (i < needle.length && ch == needle[i]) i++
        }
        return i == needle.length
    }

    internal fun editDistance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(prev[j] + 1, curr[j - 1] + 1, prev[j - 1] + cost)
            }
            curr.copyInto(prev)
        }
        return prev[b.length]
    }
}
