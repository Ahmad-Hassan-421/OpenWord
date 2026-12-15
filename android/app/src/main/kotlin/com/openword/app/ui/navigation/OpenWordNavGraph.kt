package com.openword.app.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.openword.app.core.model.UserSummary
import com.openword.app.core.permissions.NotificationPermissionPrompt
import com.openword.app.ui.components.AddLanguageDialog
import com.openword.app.ui.components.CelebrationConfettiOverlay
import com.openword.app.ui.components.LearnNewLanguagePromptDialog
import com.openword.app.ui.components.LocalToastController
import com.openword.app.ui.components.MilestoneCompletionDialog
import com.openword.app.ui.components.OpenWordToastController
import com.openword.app.ui.components.OpenWordToastHost
import com.openword.app.ui.components.OpenWordTopBar
import com.openword.app.ui.screen.AboutScreen
import com.openword.app.ui.screen.AdminPanelScreen
import com.openword.app.ui.screen.AiCooldownScreen
import com.openword.app.ui.screen.ChapterLessonsScreen
import com.openword.app.ui.screen.ContactScreen
import com.openword.app.ui.screen.DifficultyRequestScreen
import com.openword.app.ui.screen.FaqScreen
import com.openword.app.ui.screen.ForgotPasswordScreen
import com.openword.app.ui.screen.FriendsScreen
import com.openword.app.ui.screen.HomeScreen
import com.openword.app.ui.screen.LessonPlayerScreen
import com.openword.app.ui.screen.LoginScreen
import com.openword.app.ui.screen.MistakesScreen
import com.openword.app.ui.screen.OnboardingScreen
import com.openword.app.ui.screen.PrivacyPolicyScreen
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
    val toastController = remember { OpenWordToastController() }

    val currentUser = uiState.user ?: UserSummary()

    LaunchedEffect(uiState.accountError) {
        val err = uiState.accountError
        if (!err.isNullOrBlank()) {
            toastController.showError(err)
        }
    }

    LaunchedEffect(uiState.sessionDestination, uiState.isBootstrapping) {
        if (!uiState.isBootstrapping && !uiState.isAuthenticated && uiState.sessionDestination == SessionDestination.LOGIN) {
            val currentRoute = navController.currentBackStackEntry?.destination?.route ?: ""
            if (currentRoute.isNotBlank() &&
                !currentRoute.contains("Login") &&
                !currentRoute.contains("SignUp") &&
                !currentRoute.contains("ForgotPassword") &&
                !currentRoute.contains("PrivacyPolicy") &&
                !currentRoute.contains("Splash")
            ) {
                navController.navigate(AppRoute.Login) {
                    popUpTo(0) { inclusive = true }
                }
            }
        }
    }

    CompositionLocalProvider(LocalToastController provides toastController) {
    Box(modifier = Modifier.fillMaxSize()) {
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
                onSignUp = { email, password, privacyAccepted ->
                    viewModel.signUp(email, password, privacyAccepted) {
                        navController.navigate(AppRoute.Onboarding) {
                            popUpTo(AppRoute.Login) { inclusive = true }
                        }
                    }
                },
                onOpenPrivacyPolicy = { navController.navigate(AppRoute.PrivacyPolicy) },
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
                onComplete = { displayName, username, avatarUrl, languageCode, difficulty, pendingAvatarBytes ->
                    viewModel.completeOnboarding(
                        displayName = displayName,
                        username = username,
                        avatarUrl = avatarUrl,
                        languageCode = languageCode,
                        difficulty = difficulty,
                        pendingAvatarBytes = pendingAvatarBytes,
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
                    user = currentUser,
                    activeEnrollment = uiState.activeEnrollment,
                    chaptersPage = uiState.chaptersPage,
                    expandedChapterNumber = uiState.expandedChapterNumber,
                    expandedChapterDetail = uiState.expandedChapterDetail,
                    isLoading = uiState.isRoadmapLoading,
                    isLoadingMore = uiState.isLoadingMoreChapters,
                    errorMessage = uiState.roadmapError,
                    errorType = uiState.roadmapErrorType,
                    onRefreshRoadmap = { enrollment, offset ->
                        viewModel.loadRoadmapForEnrollment(enrollment, offsetOverride = offset)
                    },
                    onLoadNext10 = { viewModel.loadNext10Chapters() },
                    onLoadPrevious10 = { viewModel.loadPrevious10Chapters() },
                    onOpenChapterSheet = { enrollmentId, chNum ->
                        viewModel.openChapterDetail(enrollmentId, chNum)
                    },
                    onOpenChapterTrail = { enrollmentId, chNum ->
                        navController.navigate(
                            AppRoute.ChapterLessons(
                                enrollmentId = enrollmentId,
                                chapterNumber = chNum,
                            ),
                        )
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
                    updateSignatureConflictMessage = uiState.updateSignatureConflictMessage,
                    onDismissUpdateSignatureConflict = { viewModel.dismissUpdateSignatureConflict() },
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
                    onOpenPrivacyPolicy = { navController.navigate(AppRoute.PrivacyPolicy) },
                    onOpenFaq = { navController.navigate(AppRoute.Faq) },
                    onOpenAbout = { navController.navigate(AppRoute.About) },
                    onOpenContact = {
                        viewModel.clearAccountMessages()
                        navController.navigate(AppRoute.Contact)
                    },
                    onSoftDeleteAccount = {
                        viewModel.softDeleteAccount {
                            navController.navigate(AppRoute.Login) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    },
                    onHardDeleteAccount = { pw, confirm ->
                        viewModel.hardDeleteAccount(pw, confirm) {
                            navController.navigate(AppRoute.Login) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    },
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
            var isProfileCropping by remember { mutableStateOf(false) }
            Column(modifier = Modifier.fillMaxSize()) {
                if (!isProfileCropping) {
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
                }
                ProfileScreen(
                    user = currentUser,
                    enrollments = uiState.enrollments,
                    isSaving = uiState.isSavingAccount,
                    isUploadingAvatar = uiState.isUploadingAvatar,
                    isExportingData = uiState.isExportingData,
                    exportedDataJson = uiState.exportedDataJson,
                    successMessage = uiState.accountMessage,
                    errorMessage = uiState.accountError,
                    onSaveProfile = { name, avatar, reset ->
                        viewModel.updateProfile(name, avatar, reset, null)
                    },
                    onUploadCroppedAvatar = { bytes, onDone ->
                        viewModel.uploadCroppedAvatar(bytes, onDone)
                    },
                    onResetAvatar = { viewModel.deleteAvatar() },
                    onSwitchLanguage = {
                        viewModel.switchActiveEnrollment(it)
                        navController.navigate(AppRoute.Home) {
                            popUpTo(AppRoute.Home) { inclusive = true }
                        }
                    },
                    onOpenMistakes = {
                        viewModel.loadMistakes(1)
                        navController.navigate(AppRoute.Mistakes)
                    },
                    onExportData = { viewModel.exportUserData() },
                    onClearExportedData = { viewModel.clearExportedData() },
                    onCropActiveChanged = { isProfileCropping = it },
                    onClearMessages = { viewModel.clearAccountMessages() },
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
                    archivedUsers = uiState.adminArchivedUsers,
                    lastArchivedRequestId = uiState.adminLastArchivedRequestId,
                    isLoading = uiState.isAdminLoading,
                    hasMore = uiState.adminDifficultyRequestsHasMore,
                    successMessage = uiState.accountMessage,
                    errorMessage = uiState.accountError,
                    onLoadRequests = { filter -> viewModel.loadAdminDifficultyRequests(filter, page = 1) },
                    onLoadMoreRequests = { filter ->
                        viewModel.loadAdminDifficultyRequests(filter, page = uiState.adminDifficultyRequestsPage + 1)
                    },
                    onLoadArchivedUsers = { viewModel.loadAdminArchivedUsers() },
                    onApprove = { id, note, filter -> viewModel.approveAdminRequest(id, note, filter) },
                    onReject = { id, note, filter -> viewModel.rejectAdminRequest(id, note, filter) },
                    onArchiveRequest = { id, filter -> viewModel.softDeleteAdminRequest(id, filter) },
                    onRestoreRequest = { id, filter -> viewModel.restoreAdminRequest(id, filter) },
                    onPurgeRequest = { id, filter -> viewModel.purgeAdminRequest(id, filter) },
                    onRestoreUser = { uid -> viewModel.restoreArchivedUser(uid) },
                    onPurgeUser = { uid -> viewModel.purgeArchivedUser(uid) },
                )
            }
        }

        composable<AppRoute.PrivacyPolicy> {
            PrivacyPolicyScreen(onBack = { navController.popBackStack() })
        }

        composable<AppRoute.Faq> {
            FaqScreen(onBack = { navController.popBackStack() })
        }

        composable<AppRoute.About> {
            AboutScreen(onBack = { navController.popBackStack() })
        }

        composable<AppRoute.Contact> {
            ContactScreen(
                defaultName = currentUser.displayName,
                defaultEmail = currentUser.email,
                supportEmail = uiState.supportEmail,
                isSubmitting = uiState.isSavingAccount,
                successMessage = uiState.accountMessage,
                errorMessage = uiState.accountError,
                onLoadSupportInfo = { viewModel.loadSupportInfo() },
                onSubmit = { name, email, subject, message ->
                    viewModel.submitContactSupport(name, email, subject, message)
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable<AppRoute.Mistakes> {
            MistakesScreen(
                mistakes = uiState.mistakes,
                isLoading = uiState.isMistakesLoading,
                hasMore = uiState.mistakesHasMore,
                errorType = uiState.mistakesErrorType,
                errorMessage = uiState.mistakesError,
                onRefresh = { viewModel.loadMistakes(1) },
                onLoadNextPage = { viewModel.loadMistakes(uiState.mistakesPage + 1) },
                onArchiveMistake = { id, onArchived -> viewModel.archiveMistake(id, onArchived) },
                onBack = { navController.popBackStack() },
            )
        }

        composable<AppRoute.ChapterLessons> { backStackEntry ->
            val args = backStackEntry.toRoute<AppRoute.ChapterLessons>()
            ChapterLessonsScreen(
                api = viewModel.api,
                enrollmentId = args.enrollmentId,
                chapterNumber = args.chapterNumber,
                isRtl = uiState.activeEnrollment?.isRtl == true,
                justCompletedLessonNumber = args.justCompletedLessonNumber,
                onBack = { navController.popBackStack() },
                onStartLesson = { lessonNum ->
                    navController.navigate(
                        AppRoute.LessonPlayer(
                            enrollmentId = args.enrollmentId,
                            chapterNumber = args.chapterNumber,
                            lessonNumber = lessonNum,
                        ),
                    )
                },
            )
        }

        composable<AppRoute.LessonPlayer> { backStackEntry ->
            val args = backStackEntry.toRoute<AppRoute.LessonPlayer>()
            LessonPlayerScreen(
                api = viewModel.api,
                enrollmentId = args.enrollmentId,
                chapterNumber = args.chapterNumber,
                lessonNumber = args.lessonNumber,
                soundEnabled = uiState.soundEnabled,
                onExit = { navController.popBackStack() },
                onCompleted = { result ->
                    viewModel.onLessonCompletedMilestoneCheck(result.reachedChapterMilestone)
                    navController.navigate(
                        AppRoute.ChapterLessons(
                            enrollmentId = args.enrollmentId,
                            chapterNumber = args.chapterNumber,
                            justCompletedLessonNumber = args.lessonNumber,
                        ),
                    ) {
                        popUpTo<AppRoute.ChapterLessons> { inclusive = true }
                    }
                },
            )
        }
    }

    val reachedMilestone = uiState.milestoneReachedChapter
    if (reachedMilestone != null) {
        CelebrationConfettiOverlay(
            triggerKey = reachedMilestone,
            visible = true,
            modifier = Modifier.fillMaxSize(),
        )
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

    NotificationPermissionPrompt(
        visible = uiState.shouldPromptNotificationPermission,
        onDone = { viewModel.markNotificationPermissionPrompted() },
    )

    val cooldownSecs = uiState.aiCooldownRetrySeconds
    if (cooldownSecs != null) {
        AiCooldownScreen(
            retryAfterSeconds = cooldownSecs,
            nextRefillAt = uiState.aiCooldownNextRefillAt,
            onResume = {
                viewModel.clearAiCooldown()
                viewModel.extendCurriculum100()
            },
            onBack = { viewModel.clearAiCooldown() },
        )
    }

    OpenWordToastHost(
        controller = toastController,
        modifier = Modifier.align(Alignment.TopCenter),
    )
    }
    }
}
