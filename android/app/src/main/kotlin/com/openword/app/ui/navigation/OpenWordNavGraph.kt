package com.openword.app.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.openword.app.core.model.UserSummary
import com.openword.app.ui.components.AddLanguageDialog
import com.openword.app.ui.components.LearnNewLanguagePromptDialog
import com.openword.app.ui.components.MilestoneCompletionDialog
import com.openword.app.ui.components.OpenWordTopBar
import com.openword.app.ui.screen.AdminPanelScreen
import com.openword.app.ui.screen.DifficultyRequestScreen
import com.openword.app.ui.screen.ForgotPasswordScreen
import com.openword.app.ui.screen.FriendsScreen
import com.openword.app.ui.screen.HomeScreen
import com.openword.app.ui.screen.LessonPlayerScreen
import com.openword.app.ui.screen.LoginScreen
import com.openword.app.ui.screen.OnboardingScreen
import com.openword.app.ui.screen.ProfileScreen
import com.openword.app.ui.screen.SettingsScreen
import com.openword.app.ui.screen.SignUpScreen
import com.openword.app.ui.screen.SplashScreen
import com.openword.app.ui.viewmodel.OpenWordViewModel
import com.openword.app.ui.viewmodel.SessionDestination

@Composable
fun OpenWordNavGraph(
    viewModel: OpenWordViewModel = viewModel(),
) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val currentUser = uiState.user ?: UserSummary()

    NavHost(
        navController = navController,
        startDestination = AppRoute.Splash,
        modifier = Modifier.fillMaxSize(),
    ) {
        composable<AppRoute.Splash> {
            SplashScreen(
                isAppReady = !uiState.isBootstrapping,
                onFinished = {
                    val destRoute = when (uiState.sessionDestination) {
                        SessionDestination.LOGIN -> AppRoute.Login
                        SessionDestination.ONBOARDING -> AppRoute.Onboarding
                        SessionDestination.HOME -> AppRoute.Home
                    }
                    navController.navigate(destRoute) {
                        popUpTo(AppRoute.Splash) { inclusive = true }
                    }
                },
            )
        }

        composable<AppRoute.Login> {
            LoginScreen(
                isLoading = uiState.isAuthLoading,
                errorMessage = uiState.authError,
                onLogin = { email, password ->
                    viewModel.login(email, password) { dest ->
                        val next = if (dest == SessionDestination.HOME) AppRoute.Home else AppRoute.Onboarding
                        navController.navigate(next) {
                            popUpTo(AppRoute.Login) { inclusive = true }
                        }
                    }
                },
                onNavigateToSignUp = {
                    viewModel.clearAuthError()
                    navController.navigate(AppRoute.SignUp)
                },
                onNavigateToForgotPassword = {
                    viewModel.clearAuthError()
                    viewModel.resetForgotPasswordFlow()
                    navController.navigate(AppRoute.ForgotPassword)
                },
                onClearError = { viewModel.clearAuthError() },
            )
        }

        composable<AppRoute.SignUp> {
            SignUpScreen(
                isLoading = uiState.isAuthLoading,
                errorMessage = uiState.authError,
                onSignUp = { email, password ->
                    viewModel.signUp(email, password) {
                        navController.navigate(AppRoute.Onboarding) {
                            popUpTo(AppRoute.Login) { inclusive = true }
                        }
                    }
                },
                onNavigateToLogin = {
                    viewModel.clearAuthError()
                    navController.popBackStack()
                },
                onClearError = { viewModel.clearAuthError() },
            )
        }

        composable<AppRoute.ForgotPassword> {
            ForgotPasswordScreen(
                state = uiState.forgotPassword,
                onRequestOtp = { viewModel.requestPasswordOtp(it) },
                onVerifyOtp = { viewModel.verifyPasswordOtp(it) },
                onResetPassword = { viewModel.submitPasswordReset(it) },
                onBackToLogin = {
                    viewModel.resetForgotPasswordFlow()
                    navController.popBackStack()
                },
            )
        }

        composable<AppRoute.Onboarding> {
            OnboardingScreen(
                initialDisplayName = currentUser.displayName,
                languages = uiState.languages,
                usernameCheck = uiState.usernameCheck,
                isLoading = uiState.isAuthLoading,
                errorMessage = uiState.authError,
                onLoadLanguages = { viewModel.loadLanguagesIfEmpty() },
                onCheckUsername = { viewModel.checkUsernameDebounced(it) },
                onComplete = { displayName, username, avatarUrl, languageCode, difficulty ->
                    viewModel.completeOnboarding(
                        displayName = displayName,
                        username = username,
                        avatarUrl = avatarUrl,
                        languageCode = languageCode,
                        difficulty = difficulty,
                    ) {
                        navController.navigate(AppRoute.Home) {
                            popUpTo(AppRoute.Onboarding) { inclusive = true }
                        }
                    }
                },
            )
        }

        composable<AppRoute.Home> {
            Column(modifier = Modifier.fillMaxSize()) {
                OpenWordTopBar(
                    user = currentUser,
                    activeTab = TopNavTab.LEARN,
                    enrollments = uiState.enrollments,
                    activeEnrollment = uiState.activeEnrollment,
                    onProfileClick = { navController.navigate(AppRoute.Profile) },
                    onTabSelected = { tab ->
                        when (tab) {
                            TopNavTab.LEARN -> Unit
                            TopNavTab.FRIENDS -> navController.navigate(AppRoute.Friends)
                            TopNavTab.SETTINGS -> navController.navigate(AppRoute.Settings)
                            TopNavTab.ADMIN -> navController.navigate(AppRoute.Admin)
                        }
                    },
                    onSwitchLanguage = { viewModel.switchActiveEnrollment(it) },
                    onAddLanguageClick = { viewModel.openAddLanguageModal() },
                )
                HomeScreen(
                    activeEnrollment = uiState.activeEnrollment,
                    chaptersPage = uiState.chaptersPage,
                    expandedChapterNumber = uiState.expandedChapterNumber,
                    expandedChapterDetail = uiState.expandedChapterDetail,
                    isLoading = uiState.isRoadmapLoading,
                    errorMessage = uiState.roadmapError,
                    onRefreshRoadmap = { enrollment, offset ->
                        viewModel.loadRoadmapForEnrollment(enrollment, offsetOverride = offset)
                    },
                    onToggleChapter = { enrollmentId, chNum ->
                        viewModel.toggleChapterExpanded(enrollmentId, chNum)
                    },
                    onStartLesson = { enrollmentId, chNum, lNum ->
                        navController.navigate(
                            AppRoute.LessonPlayer(
                                enrollmentId = enrollmentId,
                                chapterNumber = chNum,
                                lessonNumber = lNum,
                            ),
                        )
                    },
                )
            }
        }

        composable<AppRoute.Friends> {
            Column(modifier = Modifier.fillMaxSize()) {
                OpenWordTopBar(
                    user = currentUser,
                    activeTab = TopNavTab.FRIENDS,
                    enrollments = uiState.enrollments,
                    activeEnrollment = uiState.activeEnrollment,
                    onProfileClick = { navController.navigate(AppRoute.Profile) },
                    onTabSelected = { tab ->
                        when (tab) {
                            TopNavTab.LEARN -> navController.navigate(AppRoute.Home) {
                                popUpTo(AppRoute.Home) { inclusive = true }
                            }
                            TopNavTab.FRIENDS -> Unit
                            TopNavTab.SETTINGS -> navController.navigate(AppRoute.Settings)
                            TopNavTab.ADMIN -> navController.navigate(AppRoute.Admin)
                        }
                    },
                    onSwitchLanguage = { viewModel.switchActiveEnrollment(it) },
                    onAddLanguageClick = { viewModel.openAddLanguageModal() },
                )
                FriendsScreen(user = currentUser)
            }
        }

        composable<AppRoute.Settings> {
            Column(modifier = Modifier.fillMaxSize()) {
                OpenWordTopBar(
                    user = currentUser,
                    activeTab = TopNavTab.SETTINGS,
                    enrollments = uiState.enrollments,
                    activeEnrollment = uiState.activeEnrollment,
                    onProfileClick = { navController.navigate(AppRoute.Profile) },
                    onTabSelected = { tab ->
                        when (tab) {
                            TopNavTab.LEARN -> navController.navigate(AppRoute.Home) {
                                popUpTo(AppRoute.Home) { inclusive = true }
                            }
                            TopNavTab.FRIENDS -> navController.navigate(AppRoute.Friends)
                            TopNavTab.SETTINGS -> Unit
                            TopNavTab.ADMIN -> navController.navigate(AppRoute.Admin)
                        }
                    },
                    onSwitchLanguage = { viewModel.switchActiveEnrollment(it) },
                    onAddLanguageClick = { viewModel.openAddLanguageModal() },
                )
                SettingsScreen(
                    user = currentUser,
                    enrollments = uiState.enrollments,
                    soundEnabled = uiState.soundEnabled,
                    isSavingAccount = uiState.isSavingAccount,
                    accountMessage = uiState.accountMessage,
                    accountError = uiState.accountError,
                    appUpdateInfo = uiState.appUpdateInfo,
                    isCheckingUpdate = uiState.isCheckingUpdate,
                    isDownloadingUpdate = uiState.isDownloadingUpdate,
                    updateStatusMessage = uiState.updateStatusMessage,
                    onAddLanguageClick = { viewModel.openAddLanguageModal() },
                    onSwitchLanguage = { viewModel.switchActiveEnrollment(it) },
                    onOpenDifficultyRequest = {
                        viewModel.clearAccountMessages()
                        navController.navigate(AppRoute.DifficultyRequest)
                    },
                    onToggleSound = { viewModel.setSoundEnabled(it) },
                    onUpdateTimezone = { tz ->
                        viewModel.updateProfile(currentUser.displayName, null, false, tz)
                    },
                    onChangePassword = { cur, next -> viewModel.changePassword(cur, next) },
                    onCheckUpdates = { viewModel.checkForAppUpdates() },
                    onDownloadInstallUpdate = { url, name -> viewModel.downloadAndInstallApk(url, name) },
                    onReplaySplash = {
                        navController.navigate(AppRoute.Splash)
                    },
                    onLogout = {
                        viewModel.logout {
                            navController.navigate(AppRoute.Login) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    },
                )
            }
        }

        composable<AppRoute.DifficultyRequest> {
            DifficultyRequestScreen(
                enrollments = uiState.enrollments,
                activeEnrollment = uiState.activeEnrollment,
                myRequests = uiState.myDifficultyRequests,
                isSubmitting = uiState.isSavingAccount,
                successMessage = uiState.accountMessage,
                errorMessage = uiState.accountError,
                onLoadRequests = { viewModel.loadMyDifficultyRequests() },
                onSubmitRequest = { eid, diff, reason ->
                    viewModel.submitDifficultyRequest(eid, diff, reason)
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable<AppRoute.Profile> {
            Column(modifier = Modifier.fillMaxSize()) {
                OpenWordTopBar(
                    user = currentUser,
                    activeTab = null,
                    enrollments = uiState.enrollments,
                    activeEnrollment = uiState.activeEnrollment,
                    onProfileClick = {},
                    onTabSelected = { tab ->
                        when (tab) {
                            TopNavTab.LEARN -> navController.navigate(AppRoute.Home) {
                                popUpTo(AppRoute.Home) { inclusive = true }
                            }
                            TopNavTab.FRIENDS -> navController.navigate(AppRoute.Friends)
                            TopNavTab.SETTINGS -> navController.navigate(AppRoute.Settings)
                            TopNavTab.ADMIN -> navController.navigate(AppRoute.Admin)
                        }
                    },
                    onSwitchLanguage = { viewModel.switchActiveEnrollment(it) },
                    onAddLanguageClick = { viewModel.openAddLanguageModal() },
                )
                ProfileScreen(
                    user = currentUser,
                    enrollments = uiState.enrollments,
                    isSaving = uiState.isSavingAccount,
                    successMessage = uiState.accountMessage,
                    errorMessage = uiState.accountError,
                    onSaveProfile = { name, avatar, reset ->
                        viewModel.updateProfile(name, avatar, reset, null)
                    },
                    onSwitchLanguage = {
                        viewModel.switchActiveEnrollment(it)
                        navController.navigate(AppRoute.Home) {
                            popUpTo(AppRoute.Home) { inclusive = true }
                        }
                    },
                )
            }
        }

        composable<AppRoute.Admin> {
            Column(modifier = Modifier.fillMaxSize()) {
                OpenWordTopBar(
                    user = currentUser,
                    activeTab = TopNavTab.ADMIN,
                    enrollments = uiState.enrollments,
                    activeEnrollment = uiState.activeEnrollment,
                    onProfileClick = { navController.navigate(AppRoute.Profile) },
                    onTabSelected = { tab ->
                        when (tab) {
                            TopNavTab.LEARN -> navController.navigate(AppRoute.Home) {
                                popUpTo(AppRoute.Home) { inclusive = true }
                            }
                            TopNavTab.FRIENDS -> navController.navigate(AppRoute.Friends)
                            TopNavTab.SETTINGS -> navController.navigate(AppRoute.Settings)
                            TopNavTab.ADMIN -> Unit
                        }
                    },
                    onSwitchLanguage = { viewModel.switchActiveEnrollment(it) },
                    onAddLanguageClick = { viewModel.openAddLanguageModal() },
                )
                AdminPanelScreen(
                    requests = uiState.adminDifficultyRequests,
                    isLoading = uiState.isAdminLoading,
                    successMessage = uiState.accountMessage,
                    errorMessage = uiState.accountError,
                    onLoadRequests = { filter -> viewModel.loadAdminDifficultyRequests(filter) },
                    onApprove = { id, note, filter -> viewModel.approveAdminRequest(id, note, filter) },
                    onReject = { id, note, filter -> viewModel.rejectAdminRequest(id, note, filter) },
                )
            }
        }

        composable<AppRoute.LessonPlayer> { backStackEntry ->
            val args = backStackEntry.toRoute<AppRoute.LessonPlayer>()
            LessonPlayerScreen(
                api = viewModel.api,
                enrollmentId = args.enrollmentId,
                chapterNumber = args.chapterNumber,
                lessonNumber = args.lessonNumber,
                initialHearts = currentUser.hearts,
                soundEnabled = uiState.soundEnabled,
                onExit = { navController.popBackStack() },
                onCompleted = { result ->
                    viewModel.onLessonCompletedMilestoneCheck(result.reachedChapterMilestone)
                    navController.popBackStack()
                },
            )
        }
    }

    val reachedMilestone = uiState.milestoneReachedChapter
    if (reachedMilestone != null) {
        MilestoneCompletionDialog(
            reachedLevel = reachedMilestone,
            languageName = uiState.activeEnrollment?.languageName ?: "this language",
            isExtending = uiState.isExtendingCurriculum,
            onExtend100 = { viewModel.extendCurriculum100() },
            onDecline = { viewModel.declineExtendAndAskNewLanguage() },
        )
    }

    if (uiState.showMilestoneNewLanguagePrompt) {
        LearnNewLanguagePromptDialog(
            onAcceptNewLanguage = { viewModel.openAddLanguageModal() },
            onDismiss = { viewModel.dismissMilestoneDialogs() },
        )
    }

    if (uiState.showAddLanguageModal) {
        AddLanguageDialog(
            languages = uiState.languages,
            existingEnrollments = uiState.enrollments,
            isSubmitting = uiState.isAddingLanguage,
            onEnroll = { code, diff -> viewModel.enrollAdditionalLanguage(code, diff) },
            onDismiss = { viewModel.closeAddLanguageModal() },
        )
    }
}
