package com.openword.app.core.util

/** Masks PII and secret tokens for UI display and logging (SDPRG 06.11). */
object PiiMasker {
    private val EMAIL_REGEX = Regex("([A-Za-z0-9._%+-])[A-Za-z0-9._%+-]*@([A-Za-z0-9.-]+\\.[A-Za-z]{2,})")
    private val BEARER_REGEX = Regex("Bearer\\s+[A-Za-z0-9\\-._~+/]+=*", RegexOption.IGNORE_CASE)
    private val JWT_REGEX = Regex("eyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+")

    fun maskEmail(email: String): String {
        val trimmed = email.trim()
        val at = trimmed.indexOf('@')
        if (at <= 0 || at == trimmed.lastIndex) return "***"
        val first = trimmed.first()
        val domain = trimmed.substring(at + 1)
        return "$first***@$domain"
    }

    fun maskPhone(phone: String): String {
        val digits = phone.filter { it.isDigit() }
        if (digits.length <= 4) return "****"
        return "*".repeat(digits.length - 4) + digits.takeLast(4)
    }

    fun redactText(input: String): String =
        input
            .replace(BEARER_REGEX, "Bearer [REDACTED]")
            .replace(JWT_REGEX, "[JWT_REDACTED]")
            .replace(EMAIL_REGEX) { match ->
                "${match.groupValues[1]}***@${match.groupValues[2]}"
            }
}
