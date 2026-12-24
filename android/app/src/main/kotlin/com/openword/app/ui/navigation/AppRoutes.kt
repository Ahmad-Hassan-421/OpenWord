package com.openword.app.ui.navigation

import kotlinx.serialization.Serializable

sealed interface AppRoute {
    @Serializable data object Splash : AppRoute
    @Serializable data object Login : AppRoute
    @Serializable data object SignUp : AppRoute
    @Serializable data object ForgotPassword : AppRoute
    @Serializable data object Onboarding : AppRoute
    @Serializable data object Home : AppRoute
    @Serializable data object League : AppRoute
    @Serializable data object Community : AppRoute
    @Serializable data object Achievements : AppRoute
    @Serializable data object Avatars : AppRoute
    @Serializable data object AvatarEditor : AppRoute
    @Serializable data object Settings : AppRoute
    @Serializable data object DifficultyRequest : AppRoute
    @Serializable data object Profile : AppRoute
    @Serializable data object Admin : AppRoute
    @Serializable data object PrivacyPolicy : AppRoute
    @Serializable data object Faq : AppRoute
    @Serializable data object About : AppRoute
    @Serializable data object Contact : AppRoute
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

/** The main screens, in the order of the bar at the bottom. */
enum class MainTab(val label: String, val route: AppRoute) {
    LEARN("Learn", AppRoute.Home),
    LEAGUE("League", AppRoute.League),
    COMMUNITY("Community", AppRoute.Community),
    PROFILE("Profile", AppRoute.Profile),
    SETTINGS("Settings", AppRoute.Settings),
}
