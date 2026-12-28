package com.openword.app.core.util

/** Shared input validation rules mirroring the backend (SDPRG 03.03, 03.11). */
object Validators {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val USERNAME_REGEX = Regex("^[a-zA-Z0-9_]{3,24}$")

    fun emailError(raw: String): String? {
        val trimmed = raw.trim()
        return when {
            trimmed.isEmpty() -> "Enter your email address."
            !EMAIL_REGEX.matches(trimmed) -> "Enter a valid email address."
            else -> null
        }
    }

    fun usernameError(raw: String): String? {
        val trimmed = raw.trim()
        return when {
            trimmed.isEmpty() -> "Choose a username."
            !USERNAME_REGEX.matches(trimmed) -> "Use 3–24 letters, numbers, or underscores."
            else -> null
        }
    }

    fun displayNameError(raw: String): String? {
        val trimmed = raw.trim()
        return when {
            trimmed.length < 2 -> "Name must be at least 2 characters."
            trimmed.length > 40 -> "Name must be 40 characters or fewer."
            else -> null
        }
    }

    fun passwordError(raw: String): String? = when {
        raw.length < 8 -> "Password must be at least 8 characters."
        !raw.any { it.isUpperCase() } -> "Add an uppercase letter."
        !raw.any { it.isLowerCase() } -> "Add a lowercase letter."
        !raw.any { it.isDigit() } -> "Add a number."
        raw.all { it.isLetterOrDigit() } -> "Add a symbol (e.g. !@#)."
        else -> null
    }
}
