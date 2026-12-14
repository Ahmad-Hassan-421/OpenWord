package com.openword.backend.security

object PasswordValidator {
    private val upperRegex = Regex("[A-Z]")
    private val lowerRegex = Regex("[a-z]")
    private val digitRegex = Regex("[0-9]")
    private val specialRegex = Regex("[^A-Za-z0-9]")
    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val usernameRegex = Regex("^[a-zA-Z0-9_]{3,24}$")

    fun validatePassword(password: String): String? {
        if (password.length < 8) return "Password must be at least 8 characters long."
        if (!upperRegex.containsMatchIn(password)) return "Password must include at least one uppercase letter."
        if (!lowerRegex.containsMatchIn(password)) return "Password must include at least one lowercase letter."
        if (!digitRegex.containsMatchIn(password)) return "Password must include at least one number."
        if (!specialRegex.containsMatchIn(password)) return "Password must include at least one special character."
        return null
    }

    fun isValidEmail(email: String): Boolean = emailRegex.matches(email.trim())

    fun validateUsername(username: String): String? {
        val trimmed = username.trim()
        if (!usernameRegex.matches(trimmed)) {
            return "Username must be 3–24 characters using only letters, numbers, or underscores."
        }
        return null
    }
}
