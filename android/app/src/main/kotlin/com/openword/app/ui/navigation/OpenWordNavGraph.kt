package com.openword.app.ui.navigation

import android.content.Intent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.openword.app.core.audio.LocalSounds
import com.openword.app.core.config.AppConfig
import com.openword.app.core.model.GiftDto
import com.openword.app.core.model.UserSummary
import com.openword.app.core.permissions.NotificationPermissionPrompt
import com.openword.app.core.progress.learnerToday
import com.openword.app.core.util.VersionComparator
import com.openword.app.ui.components.AddLanguageDialog
import com.openword.app.ui.components.AppUpdateDialog
import com.openword.app.ui.components.BackBar
import com.openword.app.ui.components.CelebrationConfettiOverlay
import com.openword.app.ui.components.CelebrationScreen
import com.openword.app.ui.components.CourseFinishedDialog
import com.openword.app.ui.components.ForceUpdateScreen
import com.openword.app.ui.components.GiftScreen
import com.openword.app.ui.components.LearnNewLanguagePromptDialog
import com.openword.app.ui.components.LocalToastController
import com.openword.app.ui.components.MainTabBar
import com.openword.app.ui.components.MaintenanceScreen
import com.openword.app.ui.components.OfflineBanner
import com.openword.app.ui.components.OpenWordToastController
import com.openword.app.ui.components.OpenWordToastHost
import com.openword.app.ui.components.StatsBar
import com.openword.app.ui.screen.AboutScreen
import com.openword.app.ui.screen.AchievementsScreen
import com.openword.app.ui.screen.AdminPanelScreen
import com.openword.app.ui.screen.AvatarEditorScreen
import com.openword.app.ui.screen.AvatarsScreen
import com.openword.app.ui.screen.ChapterLessonsScreen
import com.openword.app.ui.screen.CommunityScreen
import com.openword.app.ui.screen.ContactScreen
import com.openword.app.ui.screen.DifficultyRequestScreen
import com.openword.app.ui.screen.FaqScreen
import com.openword.app.ui.screen.ForgotPasswordScreen
import com.openword.app.ui.screen.HomeScreen
import com.openword.app.ui.screen.LeagueResultScreen
import com.openword.app.ui.screen.LeagueScreen
import com.openword.app.ui.screen.LessonPlayerScreen
import com.openword.app.ui.screen.LoginScreen
import com.openword.app.ui.screen.OnboardingScreen
import com.openword.app.ui.screen.PlayerSheet
import com.openword.app.ui.screen.PostComposer
import com.openword.app.ui.screen.PrivacyPolicyScreen
import com.openword.app.ui.screen.ProfileScreen
import com.openword.app.ui.screen.SettingsScreen
import com.openword.app.ui.screen.SignUpScreen
import com.openword.app.ui.screen.SplashScreen
import com.openword.app.ui.viewmodel.Attachment
import com.openword.app.ui.viewmodel.Celebration
import com.openword.app.ui.viewmodel.GameViewModel
import com.openword.app.ui.viewmodel.OpenWordViewModel
import com.openword.app.ui.viewmodel.SessionDestination

@Composable
fun OpenWordNavGraph(
    viewModel: OpenWordViewModel = viewModel(),
    isOnline: Boolean = true,
) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val toastController = remember { OpenWordToastController() }

    val remoteConfig = uiState.remoteConfig
    if (remoteConfig?.maintenanceMode == true) {
        MaintenanceScreen(
            message = remoteConfig.maintenanceMessage,
            onRetry = { viewModel.loadRemoteConfig() },
        )
        return
    }
    if (remoteConfig != null &&
        VersionComparator.isRemoteNewer(remoteConfig.minSupportedVersion, AppConfig.versionName)
    ) {
        val context = LocalContext.current
        ForceUpdateScreen(
            minVersion = remoteConfig.minSupportedVersion,
            onOpenDownload = {
                val url = uiState.appUpdateInfo?.releasePageUrl
                    ?.takeIf { it.isNotBlank() }
                    ?: "https://github.com/Ahmad-Hassan-421/OpenWord/releases/latest"
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
                }
            },
        )
        return
    }

    val currentUser = uiState.user ?: UserSummary()
    val context = LocalContext.current
    val game = viewModel { GameViewModel(viewModel.api, viewModel::onAccountChanged, viewModel::refreshUserSnapshot) }
    val gameState by game.uiState.collectAsStateWithLifecycle()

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

    /** Shows a main screen. Home stays below it, so back always leads there. */
    fun openTab(route: AppRoute) {
        navController.navigate(route) {
            popUpTo<AppRoute.Home> { inclusive = route == AppRoute.Home }
            launchSingleTop = true
        }
    }

    val currentEntry by navController.currentBackStackEntryAsState()
    val activeTab = MainTab.entries.find { currentEntry?.destination?.hasRoute(it.route::class) == true }
    val isInAccount = uiState.isAuthenticated && uiState.sessionDestination == SessionDestination.HOME && currentUser.id.isNotBlank()
    var gift by remember { mutableStateOf<GiftDto?>(null) }

    LaunchedEffect(currentUser.id, isInAccount) {
        if (isInAccount) {
            game.loadGifts()
            game.loadLeague()
        } else {
            gift = null
            game.reset()
        }
    }
    LaunchedEffect(gameState.message, gameState.error) {
        gameState.message?.let(toastController::showSuccess)
        // The composer shows its own problems.
        if (gameState.draft == null) gameState.error?.let(toastController::showError)
        if (gameState.message != null || (gameState.error != null && gameState.draft == null)) game.clearMessages()
    }

    fun backToLogin() = navController.navigate(AppRoute.Login) {
        popUpTo(0) { inclusive = true }
    }

    fun showOff(attachment: Attachment) = game.startPost(attachment)

    fun inviteFriend() {
        val text = "Learn a language with me on OpenWord! I am @${currentUser.username}. " +
            "Get the app here: https://github.com/Ahmad-Hassan-421/OpenWord/releases/latest"
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        context.startActivity(Intent.createChooser(intent, "Invite a friend"))
    }

    CompositionLocalProvider(LocalToastController provides toastController, LocalSounds provides viewModel.sounds) {
    Box(modifier = Modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
    if (activeTab != null) {
        StatsBar(
            user = currentUser,
            enrollments = uiState.enrollments,
            activeEnrollment = uiState.activeEnrollment,
            giftCount = gameState.gifts.size,
            onSwitchLanguage = { viewModel.switchActiveEnrollment(it) },
            onAddLanguage = { viewModel.openAddLanguageModal() },
            onOpenGift = { gift = gameState.gifts.firstOrNull() },
        )
    }
    NavHost(
        navController = navController,
        startDestination = AppRoute.Splash,
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
        enterTransition = { fadeIn(tween(240)) + scaleIn(tween(240), initialScale = 0.96f) },
        exitTransition = { fadeOut(tween(120)) },
        popEnterTransition = { fadeIn(tween(200)) },
        popExitTransition = { fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.97f) },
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
                errorCode = uiState.authErrorCode,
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
                errorCode = uiState.authErrorCode,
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
            HomeScreen(
                user = currentUser,
                activeEnrollment = uiState.activeEnrollment,
                chaptersPage = uiState.chaptersPage,
                expandedChapterNumber = uiState.expandedChapterNumber,
                expandedChapterDetail = uiState.expandedChapterDetail,
                isLoading = uiState.isRoadmapLoading,
                isLoadingMore = uiState.isLoadingMoreChapters,
                loadMoreError = uiState.loadMoreError,
                dailyProgress = uiState.dailyProgress,
                errorMessage = uiState.roadmapError,
                errorType = uiState.roadmapErrorType,
                onRefreshRoadmap = { enrollment, offset ->
                    viewModel.loadRoadmapForEnrollment(enrollment, offsetOverride = offset)
                },
                onLoadNext10 = { viewModel.loadNext10Chapters() },
                onLoadPrevious10 = { viewModel.loadPrevious10Chapters() },
                onOpenChapterSheet = { enrollmentId, chNum ->
                    viewModel.openChapterDetail(enrollmentId, chNum, reportFailure = true)
                },
                onOpenChapterTrail = { enrollmentId, chNum ->
                    navController.navigate(
                        AppRoute.ChapterLessons(
                            enrollmentId = enrollmentId,
                            chapterNumber = chNum,
                        ),
                    )
                },
            )
        }

        composable<AppRoute.League> {
            LeagueScreen(
                league = gameState.league,
                errorMessage = gameState.leagueError,
                onLoad = game::loadLeague,
                onOpenPlayer = game::openPlayer,
                onShare = { showOff(Attachment("league", "${it.tier}", "${it.name} League")) },
                onStartLearning = { openTab(AppRoute.Home) },
            )
        }

        composable<AppRoute.Community> {
            CommunityScreen(
                user = currentUser,
                state = gameState,
                onRefresh = game::loadPosts,
                onLoadMore = game::loadMorePosts,
                onWrite = { game.startPost() },
                onInvite = ::inviteFriend,
                onLike = game::toggleLike,
                onDelete = game::deletePost,
                onReport = game::reportPost,
                onBlock = game::blockLearner,
                onOpenPlayer = game::openPlayer,
            )
        }

        composable<AppRoute.Achievements> {
            AchievementsScreen(
                achievements = gameState.achievements,
                onLoad = game::loadAchievements,
                onShare = { showOff(Attachment("achievement", it.code, it.title)) },
                onBack = { navController.popBackStack() },
            )
        }

        composable<AppRoute.Avatars> {
            AvatarsScreen(
                currentUrl = currentUser.avatarUrl,
                collection = gameState.avatars,
                isUploading = uiState.isUploadingAvatar,
                uploadError = uiState.accountError,
                onLoad = game::loadCollection,
                onUse = { game.useAvatar(avatarId = it) },
                onCreate = { navController.navigate(AppRoute.AvatarEditor) },
                onUploadPhoto = { bytes, onUploaded -> viewModel.uploadCroppedAvatar(bytes, onUploaded) },
                onBack = { navController.popBackStack() },
            )
        }

        composable<AppRoute.AvatarEditor> {
            AvatarEditorScreen(
                currentUrl = currentUser.avatarUrl,
                isSaving = gameState.isSavingAvatar,
                onSave = { code -> game.useAvatar(custom = code) { navController.popBackStack() } },
                onClose = { navController.popBackStack() },
            )
        }

        composable<AppRoute.Settings> {
            SettingsScreen(
                user = currentUser,
                enrollments = uiState.enrollments,
                soundEnabled = uiState.soundEnabled,
                hapticsEnabled = uiState.hapticsEnabled,
                themePreference = uiState.themePreference,
                notificationPreferences = uiState.notificationPreferences,
                notificationsPage = uiState.notificationsPage,
                activeSessions = uiState.activeSessions,
                isExportingData = uiState.isExportingData,
                isSavingAccount = uiState.isSavingAccount,
                accountMessage = uiState.accountMessage,
                accountError = uiState.accountError,
                appUpdateInfo = uiState.appUpdateInfo,
                isCheckingUpdate = uiState.isCheckingUpdate,
                isDownloadingUpdate = uiState.isDownloadingUpdate,
                downloadProgress = uiState.updateDownloadProgress,
                updateStatusMessage = uiState.updateStatusMessage,
                updateSignatureConflictMessage = uiState.updateSignatureConflictMessage,
                onDismissUpdateSignatureConflict = { viewModel.dismissUpdateSignatureConflict() },
                onClearMessages = { viewModel.clearAccountMessages() },
                onAddLanguageClick = { viewModel.openAddLanguageModal() },
                onSwitchLanguage = { viewModel.switchActiveEnrollment(it) },
                onOpenDifficultyRequest = {
                    viewModel.clearAccountMessages()
                    navController.navigate(AppRoute.DifficultyRequest)
                },
                onToggleSound = { viewModel.setSoundEnabled(it) },
                onToggleHaptics = { viewModel.setHapticsEnabled(it) },
                onChangeTheme = { viewModel.setThemePreference(it) },
                onLoadNotificationPrefs = { viewModel.loadNotificationPreferences() },
                onSaveNotificationPrefs = { viewModel.saveNotificationPreferences(it) },
                onLoadNotifications = { viewModel.loadNotifications() },
                onMarkAllNotificationsRead = { viewModel.markAllNotificationsRead() },
                onLoadActiveSessions = { viewModel.loadActiveSessions() },
                onRevokeSession = { viewModel.revokeSession(it) },
                onExportData = { pw, onJson -> viewModel.exportPersonalData(pw, onJson) },
                onUpdateTimezone = { viewModel.updateProfile(currentUser.displayName, null, false, it) },
                onChangePassword = { current, next -> viewModel.changePassword(current, next) },
                onCheckUpdates = { viewModel.checkForAppUpdates() },
                onDownloadInstallUpdate = { url, name -> viewModel.downloadAndInstallApk(url, name) },
                onOpenPrivacyPolicy = { navController.navigate(AppRoute.PrivacyPolicy) },
                onOpenFaq = { navController.navigate(AppRoute.Faq) },
                onOpenAbout = { navController.navigate(AppRoute.About) },
                onOpenContact = {
                    viewModel.clearAccountMessages()
                    navController.navigate(AppRoute.Contact)
                },
                onOpenAdmin = { navController.navigate(AppRoute.Admin) },
                onSoftDeleteAccount = { viewModel.softDeleteAccount(::backToLogin) },
                onHardDeleteAccount = { password, confirmation ->
                    viewModel.hardDeleteAccount(password, confirmation, ::backToLogin)
                },
                onReplaySplash = { navController.navigate(AppRoute.Splash) },
                onLogout = { viewModel.logout(::backToLogin) },
            )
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
            ProfileScreen(
                user = currentUser,
                enrollments = uiState.enrollments,
                league = gameState.league,
                achievements = gameState.achievements,
                collection = gameState.avatars,
                accountMessage = uiState.accountMessage,
                accountError = uiState.accountError,
                onLoad = {
                    game.loadLeague()
                    game.loadAchievements()
                    game.loadCollection()
                },
                onClearMessages = { viewModel.clearAccountMessages() },
                onRename = { viewModel.updateProfile(it, null, false, null) },
                onEditAvatar = { navController.navigate(AppRoute.AvatarEditor) },
                onOpenAvatars = { navController.navigate(AppRoute.Avatars) },
                onOpenAchievements = { navController.navigate(AppRoute.Achievements) },
                onOpenLeague = { openTab(AppRoute.League) },
                onSwitchLanguage = {
                    viewModel.switchActiveEnrollment(it)
                    openTab(AppRoute.Home)
                },
            )
        }

        composable<AppRoute.Admin> {
            Column(modifier = Modifier.fillMaxSize()) {
                BackBar("Admin", onBack = { navController.popBackStack() })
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

        composable<AppRoute.LessonPlayer>(
            enterTransition = { slideInVertically(tween(300)) { it / 5 } + fadeIn(tween(240)) },
        ) { backStackEntry ->
            val args = backStackEntry.toRoute<AppRoute.LessonPlayer>()
            LessonPlayerScreen(
                api = viewModel.api,
                loadLesson = { viewModel.loadLesson(args.enrollmentId, args.chapterNumber, args.lessonNumber) },
                enrollmentId = args.enrollmentId,
                chapterNumber = args.chapterNumber,
                lessonNumber = args.lessonNumber,
                soundEnabled = uiState.soundEnabled,
                quests = uiState.dailyProgress.questsFor(learnerToday(currentUser.timezone)),
                onSaved = { viewModel.onLessonSaved(it) },
                onExit = { navController.popBackStack() },
                onCompleted = { result ->
                    viewModel.celebrateMilestone(result.reachedChapterMilestone)
                    game.celebrate(result.rewards.newAvatars, result.rewards.achievements)
                    game.loadCollection()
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
    if (activeTab != null) {
        MainTabBar(activeTab) { tab -> if (tab != activeTab) openTab(tab.route) }
    }
    }

    val leagueResult = gameState.league?.lastResult
    val celebration = gameState.celebrations.firstOrNull()
    val openGift = gift
    when {
        openGift != null -> GiftScreen(
            gift = openGift,
            opened = gameState.openedGift,
            isOpening = gameState.isOpeningGift,
            onOpen = { game.openGift(openGift) },
            onClose = {
                gift = null
                game.closeGift()
            },
        )
        celebration != null -> CelebrationScreen(
            celebration = celebration,
            onShare = {
                showOff(
                    when (celebration) {
                        is Celebration.Achievement -> Attachment("achievement", celebration.card.code, celebration.card.title)
                        is Celebration.Avatar -> Attachment("avatar", "${celebration.card.id}", celebration.card.name)
                    },
                )
                game.nextCelebration()
            },
            onContinue = game::nextCelebration,
        )
        // Only on a main screen, so that it never lands in the middle of a lesson.
        leagueResult != null && activeTab != null -> LeagueResultScreen(
            result = leagueResult,
            onShare = {
                game.closeLeagueResult()
                showOff(Attachment("league", "${leagueResult.toTier}", "${leagueResult.toName} League"))
            },
            onContinue = game::closeLeagueResult,
        )
    }

    gameState.player?.let { PlayerSheet(it, onDismiss = game::closePlayer) }
    gameState.draft?.let { draft ->
        PostComposer(
            draft = draft,
            user = currentUser,
            state = gameState,
            onLoadEarned = {
                game.loadAchievements()
                game.loadCollection()
                if (gameState.league == null) game.loadLeague()
            },
            onPost = game::createPost,
            onDismiss = game::closeDraft,
        )
    }

    val reachedMilestone = uiState.milestoneReachedChapter
    if (reachedMilestone != null) {
        CelebrationConfettiOverlay(
            triggerKey = reachedMilestone,
            visible = true,
            modifier = Modifier.fillMaxSize(),
        )
        CourseFinishedDialog(
            languageName = uiState.activeEnrollment?.languageName ?: "this language",
            onNewLanguage = { viewModel.askForNewLanguage() },
            onDismiss = { viewModel.dismissMilestoneDialogs() },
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

    val updateInfo = uiState.appUpdateInfo
    // Only on Home, so that it never lands in the middle of a lesson.
    if (uiState.isUpdatePromptVisible && updateInfo != null && activeTab == MainTab.LEARN && openGift == null) {
        AppUpdateDialog(
            info = updateInfo,
            isDownloading = uiState.isDownloadingUpdate,
            downloadProgress = uiState.updateDownloadProgress,
            statusMessage = uiState.updateStatusMessage,
            onUpdate = {
                updateInfo.apkDownloadUrl?.let { viewModel.downloadAndInstallApk(it, updateInfo.apkFileName) }
            },
            onLater = { viewModel.snoozeUpdatePrompt() },
        )
    }

    // Asked once there is a streak to remind of, and never over a lesson or a celebration.
    NotificationPermissionPrompt(
        visible = uiState.shouldPromptNotificationPermission && activeTab == MainTab.LEARN &&
            currentUser.currentStreak > 0 && celebration == null && openGift == null && leagueResult == null,
        onDone = { viewModel.markNotificationPermissionPrompted() },
    )

    OpenWordToastHost(
        controller = toastController,
        modifier = Modifier.align(Alignment.TopCenter),
    )

    OfflineBanner(
        isOffline = !isOnline,
        modifier = Modifier.align(Alignment.TopCenter),
    )
    }
    }
}
