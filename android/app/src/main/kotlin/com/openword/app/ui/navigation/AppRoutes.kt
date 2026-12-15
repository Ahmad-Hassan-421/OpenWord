package com.openword.app.ui.navigation

import kotlinx.serialization.Serializable

sealed interface AppRoute {
    @Serializable data object Splash : AppRoute
    @Serializable data object Login : AppRoute
    @Serializable data object SignUp : AppRoute
    @Serializable data object ForgotPassword : AppRoute
    @Serializable data object Onboarding : AppRoute
    @Serializable data object Home : AppRoute
    @Serializable data object Friends : AppRoute
    @Serializable data object Settings : AppRoute
    @Serializable data object DifficultyRequest : AppRoute
    @Serializable data object Profile : AppRoute
    @Serializable data object Admin : AppRoute
    @Serializable data object PrivacyPolicy : AppRoute
    @Serializable data object Faq : AppRoute
    @Serializable data object About : AppRoute
    @Serializable data object Contact : AppRoute
    @Serializable data object Mistakes : AppRoute
    @Serializable data class ChapterLessons(
        val enrollmentId: String,
        val chapterNumber: Int,
        val justCompletedLessonNumber: Int? = null,
    ) : AppRoute
    @Serializable data class LessonPlayer(
        val enrollmentId: String,
        val chapterNumber: Int,
        val lessonNumber: Int,
    ) : AppRoute
}

enum class TopNavTab(val label: String) {
    LEARN("Learn"),
    FRIENDS("Friends"),
    SETTINGS("Settings"),
    ADMIN("Admin"),
}
