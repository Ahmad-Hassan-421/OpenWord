package com.openword.app.ui.viewmodel

import android.app.Application
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.openword.app.core.audio.SoundEffectsManager
import com.openword.app.core.config.AppConfig
import com.openword.app.core.course.LessonPacks
import com.openword.app.core.model.AchievementDto
import com.openword.app.core.model.ActiveSessionDto
import com.openword.app.core.model.AddEnrollmentRequestDto
import com.openword.app.core.model.AdminDecisionRequestDto
import com.openword.app.core.model.AppUpdateInfoDto
import com.openword.app.core.model.ArchivedUserDto
import com.openword.app.core.model.AuthResponseDto
import com.openword.app.core.model.ChangePasswordRequestDto
import com.openword.app.core.model.ChapterDetailDto
import com.openword.app.core.model.ChaptersPageDto
import com.openword.app.core.model.CompleteLessonResponseDto
import com.openword.app.core.model.CompleteOnboardingRequestDto
import com.openword.app.core.model.ContactSupportRequestDto
import com.openword.app.core.model.CreateDifficultyRequestDto
import com.openword.app.core.model.DataExportRequestDto
import com.openword.app.core.model.DifficultyChangeRequestDto
import com.openword.app.core.model.EnrollmentDto
import com.openword.app.core.model.HardDeleteAccountRequestDto
import com.openword.app.core.model.LanguageDto
import com.openword.app.core.model.LessonDetailDto
import com.openword.app.core.model.LoginRequestDto
import com.openword.app.core.model.NotificationPreferencesDto
import com.openword.app.core.model.NotificationsPageDto
import com.openword.app.core.model.RemoteAppConfigDto
import com.openword.app.core.model.RequestOtpRequestDto
import com.openword.app.core.model.ResetPasswordRequestDto
import com.openword.app.core.model.SignUpRequestDto
import com.openword.app.core.model.UpdateProfileRequestDto
import com.openword.app.core.model.UserSummary
import com.openword.app.core.model.VerifyOtpRequestDto
import com.openword.app.core.network.ApiClient
import com.openword.app.core.network.ApiErrorType
import com.openword.app.core.network.ApiResult
import com.openword.app.core.network.safeApiCall
import com.openword.app.core.network.toApiError
import com.openword.app.core.progress.DailyProgress
import com.openword.app.core.progress.learnerToday
import com.openword.app.core.storage.SessionStore
import com.openword.app.core.storage.ThemePreference
import com.openword.app.core.util.VersionComparator
import com.openword.app.notifications.FcmTokenSync
import com.openword.app.notifications.SmartReminderScheduler
import com.openword.app.widget.OpenWordStreakWidget
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.TimeZone
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException

enum class SessionDestination {
    LOGIN,
    ONBOARDING,
    HOME,
}

data class UsernameCheckState(
    val isChecking: Boolean = false,
    val available: Boolean? = null,
    val message: String? = null,
)

data class ForgotPasswordState(
    val step: Int = 1, // 1 = email, 2 = 6-digit OTP, 3 = new password, 4 = done
    val email: String = "",
    val resetToken: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val infoMessage: String? = null,
)

data class OpenWordUiState(
    val isBootstrapping: Boolean = true,
    val sessionDestination: SessionDestination = SessionDestination.LOGIN,
    val isAuthenticated: Boolean = false,
    val user: UserSummary? = null,
    val enrollments: List<EnrollmentDto> = emptyList(),
    val activeEnrollment: EnrollmentDto? = null,
    val languages: List<LanguageDto> = emptyList(),
    val isAuthLoading: Boolean = false,
    val authError: String? = null,
    /** The server's code for [authError], which tells the field it is about. */
    val authErrorCode: String? = null,
    val usernameCheck: UsernameCheckState = UsernameCheckState(),
    val forgotPassword: ForgotPasswordState = ForgotPasswordState(),
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val themePreference: ThemePreference = ThemePreference.DARK,
    val remoteConfig: RemoteAppConfigDto? = null,
    val notificationPreferences: NotificationPreferencesDto = NotificationPreferencesDto(),
    val notificationsPage: NotificationsPageDto = NotificationsPageDto(),
    val activeSessions: List<ActiveSessionDto> = emptyList(),
    val isExportingData: Boolean = false,
    val chaptersPage: ChaptersPageDto? = null,
    val expandedChapterNumber: Int? = null,
    val expandedChapterDetail: ChapterDetailDto? = null,
    val isRoadmapLoading: Boolean = false,
    val isLoadingMoreChapters: Boolean = false,
    val loadMoreError: String? = null,
    val dailyProgress: DailyProgress = DailyProgress(),
    val roadmapError: String? = null,
    val roadmapErrorType: ApiErrorType? = null,
    val milestoneReachedChapter: Int? = null,
    val showMilestoneNewLanguagePrompt: Boolean = false,
    val showAddLanguageModal: Boolean = false,
    val isAddingLanguage: Boolean = false,
    val accountMessage: String? = null,
    val accountError: String? = null,
    val isSavingAccount: Boolean = false,
    val isUploadingAvatar: Boolean = false,
    val myDifficultyRequests: List<DifficultyChangeRequestDto> = emptyList(),
    val adminDifficultyRequests: List<DifficultyChangeRequestDto> = emptyList(),
    val adminDifficultyRequestsPage: Int = 1,
    val adminDifficultyRequestsHasMore: Boolean = false,
    val adminArchivedUsers: List<ArchivedUserDto> = emptyList(),
    val adminLastArchivedRequestId: String? = null,
    val isAdminLoading: Boolean = false,
    val shouldPromptNotificationPermission: Boolean = false,
    val supportEmail: String = "",
    val appUpdateInfo: AppUpdateInfoDto? = null,
    val isCheckingUpdate: Boolean = false,
    val isDownloadingUpdate: Boolean = false,
    val updateDownloadProgress: Float? = null,
    val isUpdatePromptVisible: Boolean = false,
    val updateStatusMessage: String? = null,
    val updateSignatureConflictMessage: String? = null,
)

private const val UPDATE_SNOOZE_MS = 24 * 60 * 60 * 1000L

class OpenWordViewModel(application: Application) : AndroidViewModel(application) {
    val sessionStore = SessionStore(application.applicationContext)
    val api = ApiClient.create(sessionStore)
    val lessonPacks = LessonPacks(application, api)
    val sounds = SoundEffectsManager(application).apply { enabled = sessionStore.isSoundEnabled() }

    private val _uiState = MutableStateFlow(
        OpenWordUiState(
            soundEnabled = sessionStore.isSoundEnabled(),
            hapticsEnabled = sessionStore.isHapticsEnabled(),
            themePreference = sessionStore.getThemePreference(),
        ),
    )
    val uiState: StateFlow<OpenWordUiState> = _uiState.asStateFlow()

    private val globalCoroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        _uiState.update {
            it.copy(
                isBootstrapping = false,
                isAuthLoading = false,
                isRoadmapLoading = false,
                isAdminLoading = false,
                isSavingAccount = false,
                accountError = throwable.message ?: "An unexpected error occurred.",
            )
        }
    }

    private var usernameCheckJob: Job? = null

    init {
        bootstrapSession()
        loadRemoteConfig()
        offerNewVersion()
    }

    fun loadRemoteConfig() {
        viewModelScope.launch {
            runCatching { api.getRemoteAppConfig() }
                .onSuccess { cfg -> _uiState.update { it.copy(remoteConfig = cfg) } }
        }
    }

    private fun persistSnapshot(
        user: UserSummary?,
        enrollments: List<EnrollmentDto>,
        activeEnrollment: EnrollmentDto?,
    ) {
        if (user != null && user.id.isNotBlank()) {
            sessionStore.saveSessionSnapshot(user, enrollments, activeEnrollment)
            if (activeEnrollment != null) viewModelScope.launch { lessonPacks.prepare(activeEnrollment) }
            val daily = sessionStore.getDailyProgress(user.id)
            val today = learnerToday(user.timezone)
            val todayStats = daily.on(today)
            val hint = activeEnrollment?.let { "${it.languageName} L${it.currentChapterNumber}·${it.currentLessonNumber}" }
                ?: "your next lesson"
            sessionStore.saveWidgetSnapshot(
                streak = user.currentStreak,
                lessonsToday = todayStats.lessons,
                progressHint = hint,
                playedTodayDate = user.lastLessonCompletedDate?.takeIf { it == today.toString() },
            )
            runCatching { OpenWordStreakWidget.updateAll(getApplication()) }
            _uiState.update { it.copy(dailyProgress = daily) }
        }
    }

    fun handleUnauthorizedIfNeeded(throwable: Throwable): Boolean {
        if (throwable is HttpException && throwable.code() == 401) {
            sessionStore.clearSession()
            _uiState.update {
                OpenWordUiState(
                    isBootstrapping = false,
                    sessionDestination = SessionDestination.LOGIN,
                    isAuthenticated = false,
                    languages = it.languages,
                    soundEnabled = it.soundEnabled,
                    accountError = "Your session expired. Please log in again.",
                )
            }
            return true
        }
        return false
    }

    fun bootstrapSession() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBootstrapping = true) }
            launch { loadLanguagesIfEmpty() }
            val token = sessionStore.getToken()
            if (token.isNullOrBlank()) {
                _uiState.update {
                    it.copy(
                        isBootstrapping = false,
                        isAuthenticated = false,
                        sessionDestination = SessionDestination.LOGIN,
                    )
                }
                return@launch
            }

            // Open with what this phone already knows. The server may need a while to answer.
            val cachedUser = sessionStore.getCachedUser()?.takeIf { it.onboardingCompleted }
            val cachedActive = sessionStore.getCachedActiveEnrollment()
            if (cachedUser != null) {
                _uiState.update {
                    it.copy(
                        isBootstrapping = false,
                        isAuthenticated = true,
                        sessionDestination = SessionDestination.HOME,
                        user = cachedUser,
                        enrollments = sessionStore.getCachedEnrollments(),
                        activeEnrollment = cachedActive,
                        dailyProgress = sessionStore.getDailyProgress(cachedUser.id),
                    )
                }
                cachedActive?.let { loadRoadmapForEnrollment(it) }
            }

            runCatching { api.getMe() }
                .onSuccess { auth ->
                    FcmTokenSync.syncIfAvailable(getApplication(), sessionStore)
                    persistSnapshot(auth.user, auth.enrollments, auth.activeEnrollment)
                    val dest = if (auth.user.onboardingCompleted) {
                        SessionDestination.HOME
                    } else {
                        SessionDestination.ONBOARDING
                    }
                    _uiState.update {
                        it.copy(
                            isBootstrapping = false,
                            isAuthenticated = true,
                            sessionDestination = dest,
                            user = auth.user,
                            enrollments = auth.enrollments,
                            activeEnrollment = auth.activeEnrollment,
                        )
                    }
                    val active = auth.activeEnrollment
                    val isAlreadyLoading = cachedUser != null &&
                        active?.id == cachedActive?.id &&
                        active?.currentChapterNumber == cachedActive?.currentChapterNumber
                    if (active != null && !isAlreadyLoading) loadRoadmapForEnrollment(active)
                }
                .onFailure { ex ->
                    if (handleUnauthorizedIfNeeded(ex) || cachedUser != null) return@onFailure
                    _uiState.update {
                        it.copy(
                            isBootstrapping = false,
                            isAuthenticated = false,
                            sessionDestination = SessionDestination.LOGIN,
                            accountError = ApiClient.extractErrorMessage(ex),
                        )
                    }
                }
        }
    }

    fun loadLanguagesIfEmpty() {
        if (_uiState.value.languages.isNotEmpty()) return
        viewModelScope.launch {
            runCatching { api.getLanguages() }.onSuccess { langs ->
                _uiState.update { it.copy(languages = langs) }
            }
        }
    }

    fun clearAuthError() {
        _uiState.update { it.copy(authError = null, authErrorCode = null) }
    }

    fun login(
        email: String,
        password: String,
        onSuccess: (SessionDestination) -> Unit,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true, authError = null, authErrorCode = null) }
            val tz = TimeZone.getDefault().id
            runCatching {
                api.login(LoginRequestDto(email = email.trim(), password = password, timezone = tz))
            }.onSuccess { auth ->
                if (auth.token.isNotBlank()) sessionStore.saveToken(auth.token)
                if (auth.refreshToken.isNotBlank()) sessionStore.saveRefreshToken(auth.refreshToken)
                persistSnapshot(auth.user, auth.enrollments, auth.activeEnrollment)
                FcmTokenSync.syncIfAvailable(getApplication(), sessionStore)
                val dest = if (auth.user.onboardingCompleted) {
                    SessionDestination.HOME
                } else {
                    SessionDestination.ONBOARDING
                }
                _uiState.update {
                    it.copy(
                        isAuthLoading = false,
                        isAuthenticated = true,
                        sessionDestination = dest,
                        user = auth.user,
                        enrollments = auth.enrollments,
                        activeEnrollment = auth.activeEnrollment,
                    )
                }
                auth.activeEnrollment?.let { loadRoadmapForEnrollment(it) }
                onSuccess(dest)
            }.onFailure { ex ->
                val problem = ex.toApiError()
                _uiState.update {
                    it.copy(
                        isAuthLoading = false,
                        authError = problem.message,
                        authErrorCode = problem.code,
                    )
                }
            }
        }
    }

    fun signUp(
        email: String,
        password: String,
        privacyPolicyAccepted: Boolean,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true, authError = null, authErrorCode = null) }
            val tz = TimeZone.getDefault().id
            runCatching {
                api.signUp(
                    SignUpRequestDto(
                        email = email.trim(),
                        password = password,
                        timezone = tz,
                        privacyPolicyAccepted = privacyPolicyAccepted,
                        privacyPolicyVersion = "1.0",
                    ),
                )
            }.onSuccess { auth ->
                if (auth.token.isNotBlank()) sessionStore.saveToken(auth.token)
                if (auth.refreshToken.isNotBlank()) sessionStore.saveRefreshToken(auth.refreshToken)
                persistSnapshot(auth.user, auth.enrollments, auth.activeEnrollment)
                FcmTokenSync.syncIfAvailable(getApplication(), sessionStore)
                _uiState.update {
                    it.copy(
                        isAuthLoading = false,
                        isAuthenticated = true,
                        sessionDestination = SessionDestination.ONBOARDING,
                        user = auth.user,
                        enrollments = auth.enrollments,
                        activeEnrollment = auth.activeEnrollment,
                    )
                }
                onSuccess()
            }.onFailure { ex ->
                val problem = ex.toApiError()
                _uiState.update {
                    it.copy(
                        isAuthLoading = false,
                        authError = problem.message,
                        authErrorCode = problem.code,
                    )
                }
            }
        }
    }

    fun checkUsernameDebounced(username: String) {
        usernameCheckJob?.cancel()
        val trimmed = username.trim()
        if (trimmed.length < 3) {
            _uiState.update {
                it.copy(
                    usernameCheck = UsernameCheckState(
                        isChecking = false,
                        available = false,
                        message = if (trimmed.isEmpty()) null else "At least 3 characters required",
                    ),
                )
            }
            return
        }
        usernameCheckJob = viewModelScope.launch {
            _uiState.update { it.copy(usernameCheck = UsernameCheckState(isChecking = true)) }
            delay(380)
            runCatching { api.checkUsername(trimmed) }
                .onSuccess { res ->
                    _uiState.update {
                        it.copy(
                            usernameCheck = UsernameCheckState(
                                isChecking = false,
                                available = res.available,
                                message = res.reason ?: if (res.available) "@${res.username} is available" else "Unavailable",
                            ),
                        )
                    }
                }
                .onFailure { ex ->
                    _uiState.update {
                        it.copy(
                            usernameCheck = UsernameCheckState(
                                isChecking = false,
                                available = null,
                                message = ApiClient.extractErrorMessage(ex),
                            ),
                        )
                    }
                }
        }
    }

    fun completeOnboarding(
        displayName: String,
        username: String,
        avatarUrl: String?,
        languageCode: String,
        difficulty: String,
        pendingAvatarBytes: ByteArray? = null,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true, authError = null, authErrorCode = null) }
            val tz = TimeZone.getDefault().id
            runCatching {
                val auth = api.completeOnboarding(
                    CompleteOnboardingRequestDto(
                        displayName = displayName.trim(),
                        username = username.trim().lowercase(),
                        avatarUrl = avatarUrl,
                        languageCode = languageCode,
                        difficulty = difficulty,
                        timezone = tz,
                    ),
                )
                var avatarWarning: String? = null
                var finalAuth = auth
                if (pendingAvatarBytes != null && pendingAvatarBytes.isNotEmpty()) {
                    val uploadRes = runCatching {
                        val reqBody = pendingAvatarBytes.toRequestBody("image/jpeg".toMediaType())
                        val part = MultipartBody.Part.createFormData(
                            "avatar",
                            "avatar_${System.currentTimeMillis()}.jpg",
                            reqBody,
                        )
                        api.uploadAvatar(part)
                    }
                    uploadRes.onSuccess { uploaded ->
                        finalAuth = auth.copy(
                            user = uploaded.user,
                            enrollments = uploaded.enrollments,
                            activeEnrollment = uploaded.activeEnrollment,
                        )
                    }.onFailure { ex ->
                        avatarWarning = "Account ready, but profile photo could not be uploaded: ${ApiClient.extractErrorMessage(ex)}"
                    }
                }
                finalAuth to avatarWarning
            }.onSuccess { (auth, avatarWarning) ->
                persistSnapshot(auth.user, auth.enrollments, auth.activeEnrollment)
                _uiState.update {
                    it.copy(
                        isAuthLoading = false,
                        sessionDestination = SessionDestination.HOME,
                        user = auth.user,
                        enrollments = auth.enrollments,
                        activeEnrollment = auth.activeEnrollment,
                        accountError = avatarWarning,
                        shouldPromptNotificationPermission = !sessionStore.hasPromptedNotificationPermission(),
                    )
                }
                auth.activeEnrollment?.let { loadRoadmapForEnrollment(it) }
                onSuccess()
            }.onFailure { ex ->
                val problem = ex.toApiError()
                _uiState.update {
                    it.copy(
                        isAuthLoading = false,
                        authError = problem.message,
                        authErrorCode = problem.code,
                    )
                }
            }
        }
    }

    fun resetForgotPasswordFlow() {
        _uiState.update { it.copy(forgotPassword = ForgotPasswordState()) }
    }

    fun requestPasswordOtp(email: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    forgotPassword = it.forgotPassword.copy(
                        email = email.trim(),
                        isLoading = true,
                        error = null,
                    ),
                )
            }
            runCatching {
                api.requestPasswordOtp(RequestOtpRequestDto(email.trim()))
            }.onSuccess { res ->
                _uiState.update {
                    it.copy(
                        forgotPassword = it.forgotPassword.copy(
                            step = 2,
                            isLoading = false,
                            infoMessage = res.message,
                        ),
                    )
                }
            }.onFailure { ex ->
                _uiState.update {
                    it.copy(
                        forgotPassword = it.forgotPassword.copy(
                            isLoading = false,
                            error = ApiClient.extractErrorMessage(ex),
                        ),
                    )
                }
            }
        }
    }

    fun verifyPasswordOtp(otp: String) {
        val email = _uiState.value.forgotPassword.email
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    forgotPassword = it.forgotPassword.copy(isLoading = true, error = null),
                )
            }
            runCatching {
                api.verifyPasswordOtp(VerifyOtpRequestDto(email = email, otp = otp.trim()))
            }.onSuccess { res ->
                _uiState.update {
                    it.copy(
                        forgotPassword = it.forgotPassword.copy(
                            step = 3,
                            resetToken = res.resetToken,
                            isLoading = false,
                            infoMessage = "Code verified. Choose your new strong password.",
                        ),
                    )
                }
            }.onFailure { ex ->
                _uiState.update {
                    it.copy(
                        forgotPassword = it.forgotPassword.copy(
                            isLoading = false,
                            error = ApiClient.extractErrorMessage(ex),
                        ),
                    )
                }
            }
        }
    }

    fun submitPasswordReset(newPassword: String) {
        val resetToken = _uiState.value.forgotPassword.resetToken
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    forgotPassword = it.forgotPassword.copy(isLoading = true, error = null),
                )
            }
            runCatching {
                api.resetPassword(ResetPasswordRequestDto(resetToken = resetToken, newPassword = newPassword))
            }.onSuccess { res ->
                _uiState.update {
                    it.copy(
                        forgotPassword = it.forgotPassword.copy(
                            step = 4,
                            isLoading = false,
                            infoMessage = res.message,
                        ),
                    )
                }
            }.onFailure { ex ->
                _uiState.update {
                    it.copy(
                        forgotPassword = it.forgotPassword.copy(
                            isLoading = false,
                            error = ApiClient.extractErrorMessage(ex),
                        ),
                    )
                }
            }
        }
    }

    /** Takes over the account as the server describes it after a change. */
    fun onAccountChanged(auth: AuthResponseDto) {
        persistSnapshot(auth.user, auth.enrollments, auth.activeEnrollment)
        _uiState.update {
            it.copy(user = auth.user, enrollments = auth.enrollments, activeEnrollment = auth.activeEnrollment)
        }
    }

    suspend fun loadLesson(enrollmentId: String, chapter: Int, lesson: Int): LessonDetailDto {
        val enrollment = _uiState.value.enrollments.find { it.id == enrollmentId }
        return lessonPacks.lesson(enrollment, enrollmentId, chapter, lesson)
    }

    override fun onCleared() = sounds.release()

    fun refreshUserSnapshot() {
        viewModelScope.launch {
            runCatching { api.getMe() }
                .onSuccess { auth ->
                    persistSnapshot(auth.user, auth.enrollments, auth.activeEnrollment)
                    _uiState.update {
                        it.copy(
                            user = auth.user,
                            enrollments = auth.enrollments,
                            activeEnrollment = auth.activeEnrollment,
                        )
                    }
                    auth.activeEnrollment?.let { loadRoadmapForEnrollment(it, focusCurrentChapter = false) }
                }
                .onFailure { ex ->
                    handleUnauthorizedIfNeeded(ex)
                }
        }
    }

    fun loadRoadmapForEnrollment(
        enrollment: EnrollmentDto,
        offsetOverride: Int? = null,
        focusCurrentChapter: Boolean = true,
    ) {
        viewModelScope.launch(globalCoroutineExceptionHandler) {
            val existing = _uiState.value.chaptersPage
            val keepWindow = offsetOverride == null &&
                existing != null &&
                existing.enrollmentId == enrollment.id &&
                existing.chapters.isNotEmpty()
            val targetOffset = offsetOverride ?: if (keepWindow) {
                (existing!!.chapters.first().chapterNumber - 1).coerceAtLeast(0)
            } else {
                ((enrollment.currentChapterNumber - 1) / 10) * 10
            }
            val targetLimit = if (keepWindow) {
                val endChNeeded = maxOf(
                    existing!!.chapters.last().chapterNumber,
                    ((enrollment.currentChapterNumber - 1) / 10 + 1) * 10,
                )
                (endChNeeded - targetOffset).coerceIn(10, 120)
            } else {
                10
            }

            _uiState.update {
                it.copy(isRoadmapLoading = true, roadmapError = null, roadmapErrorType = null, loadMoreError = null)
            }
            when (val res = safeApiCall { api.getChaptersPage(enrollment.id, offset = targetOffset, limit = targetLimit) }) {
                is ApiResult.Success -> {
                    val page = res.data
                    _uiState.update {
                        it.copy(
                            isRoadmapLoading = false,
                            chaptersPage = page,
                        )
                    }
                    val chToExpand = if (focusCurrentChapter) page.currentChapterNumber else _uiState.value.expandedChapterNumber
                    if (chToExpand != null && page.chapters.any { c -> c.chapterNumber == chToExpand }) {
                        openChapterDetail(enrollment.id, chToExpand)
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isRoadmapLoading = false,
                            roadmapError = res.message,
                            roadmapErrorType = res.type,
                        )
                    }
                }
                ApiResult.Loading -> Unit
            }
        }
    }

    fun loadNext10Chapters() {
        val enrollment = _uiState.value.activeEnrollment ?: return
        val currentPage = _uiState.value.chaptersPage ?: return
        if (_uiState.value.isLoadingMoreChapters || !currentPage.hasMore) return

        val nextOffset = (currentPage.chapters.lastOrNull()?.chapterNumber ?: currentPage.offset + currentPage.limit)
        viewModelScope.launch(globalCoroutineExceptionHandler) {
            _uiState.update { it.copy(isLoadingMoreChapters = true, loadMoreError = null) }
            when (val res = safeApiCall { api.getChaptersPage(enrollment.id, offset = nextOffset, limit = 10) }) {
                is ApiResult.Success -> {
                    val incoming = res.data
                    _uiState.update { state ->
                        val existingChapters = state.chaptersPage?.chapters.orEmpty()
                        val merged = (existingChapters + incoming.chapters).distinctBy { it.chapterNumber }
                        state.copy(
                            isLoadingMoreChapters = false,
                            chaptersPage = incoming.copy(
                                offset = existingChapters.firstOrNull()?.chapterNumber?.minus(1) ?: incoming.offset,
                                chapters = merged,
                            ),
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isLoadingMoreChapters = false, loadMoreError = res.message) }
                }
                ApiResult.Loading -> Unit
            }
        }
    }

    fun loadPrevious10Chapters() {
        val enrollment = _uiState.value.activeEnrollment ?: return
        val currentPage = _uiState.value.chaptersPage ?: return
        val firstCh = currentPage.chapters.firstOrNull()?.chapterNumber ?: return
        if (_uiState.value.isLoadingMoreChapters || firstCh <= 1) return

        val prevOffset = (firstCh - 11).coerceAtLeast(0)
        val fetchCount = (firstCh - 1) - prevOffset
        viewModelScope.launch(globalCoroutineExceptionHandler) {
            _uiState.update { it.copy(isLoadingMoreChapters = true) }
            when (val res = safeApiCall { api.getChaptersPage(enrollment.id, offset = prevOffset, limit = fetchCount) }) {
                is ApiResult.Success -> {
                    val incoming = res.data
                    _uiState.update { state ->
                        val existing = state.chaptersPage ?: incoming
                        val merged = (incoming.chapters + existing.chapters).distinctBy { it.chapterNumber }
                        state.copy(
                            isLoadingMoreChapters = false,
                            chaptersPage = existing.copy(
                                offset = prevOffset,
                                chapters = merged,
                            ),
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isLoadingMoreChapters = false, accountError = res.message) }
                }
                ApiResult.Loading -> Unit
            }
        }
    }

    /** [reportFailure] is for a chapter the learner asked for, as opposed to one loaded ahead of time. */
    fun openChapterDetail(enrollmentId: String, chapterNumber: Int, reportFailure: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    expandedChapterNumber = chapterNumber,
                    accountError = if (reportFailure) null else it.accountError,
                )
            }
            runCatching {
                api.getChapterDetail(enrollmentId, chapterNumber)
            }.onSuccess { detail ->
                _uiState.update {
                    it.copy(
                        expandedChapterNumber = chapterNumber,
                        expandedChapterDetail = detail,
                    )
                }
            }.onFailure { ex ->
                if (reportFailure) _uiState.update { it.copy(accountError = ApiClient.extractErrorMessage(ex)) }
            }
        }
    }

    /** Counts a saved lesson towards today's quests and fetches the new totals. */
    fun onLessonSaved(result: CompleteLessonResponseDto) {
        val user = _uiState.value.user ?: return
        val today = learnerToday(user.timezone)
        val progress = _uiState.value.dailyProgress.withLesson(
            date = today,
            xp = result.xpEarned,
            isPerfect = result.isPerfectLesson,
            answerStreak = result.maxAnswerStreakInLesson,
        )
        sessionStore.saveDailyProgress(user.id, progress)
        sessionStore.recordLessonHour(java.time.LocalTime.now().hour)
        val hint = _uiState.value.activeEnrollment?.let {
            "${it.languageName} L${result.nextChapterNumber}·${result.nextLessonNumber}"
        } ?: "your next lesson"
        sessionStore.saveWidgetSnapshot(
            streak = result.currentStreak,
            lessonsToday = progress.on(today).lessons,
            progressHint = hint,
            playedTodayDate = today.toString(),
        )
        runCatching {
            OpenWordStreakWidget.updateAll(getApplication())
            SmartReminderScheduler.scheduleAll(getApplication())
        }
        _uiState.update { it.copy(dailyProgress = progress) }
        refreshUserSnapshot()
    }

    fun celebrateMilestone(reachedMilestone: Int?) {
        if (reachedMilestone != null) {
            _uiState.update { it.copy(milestoneReachedChapter = reachedMilestone) }
        }
    }

    fun askForNewLanguage() {
        _uiState.update {
            it.copy(
                milestoneReachedChapter = null,
                showMilestoneNewLanguagePrompt = true,
            )
        }
    }

    fun dismissMilestoneDialogs() {
        _uiState.update {
            it.copy(
                milestoneReachedChapter = null,
                showMilestoneNewLanguagePrompt = false,
            )
        }
    }

    fun openAddLanguageModal() {
        loadLanguagesIfEmpty()
        _uiState.update {
            it.copy(
                showMilestoneNewLanguagePrompt = false,
                showAddLanguageModal = true,
            )
        }
    }

    fun closeAddLanguageModal() {
        _uiState.update { it.copy(showAddLanguageModal = false) }
    }

    fun enrollAdditionalLanguage(languageCode: String, difficulty: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAddingLanguage = true, roadmapError = null) }
            runCatching {
                api.addEnrollment(AddEnrollmentRequestDto(languageCode, difficulty))
            }.onSuccess { auth ->
                persistSnapshot(auth.user, auth.enrollments, auth.activeEnrollment)
                _uiState.update {
                    it.copy(
                        isAddingLanguage = false,
                        showAddLanguageModal = false,
                        user = auth.user,
                        enrollments = auth.enrollments,
                        activeEnrollment = auth.activeEnrollment,
                    )
                }
                auth.activeEnrollment?.let { loadRoadmapForEnrollment(it, focusCurrentChapter = true) }
            }.onFailure { ex ->
                _uiState.update {
                    it.copy(
                        isAddingLanguage = false,
                        roadmapError = ApiClient.extractErrorMessage(ex),
                    )
                }
            }
        }
    }

    fun switchActiveEnrollment(enrollment: EnrollmentDto) {
        viewModelScope.launch {
            _uiState.update { it.copy(accountError = null) }
            runCatching {
                api.activateEnrollment(enrollment.id)
            }.onSuccess { auth ->
                persistSnapshot(auth.user, auth.enrollments, auth.activeEnrollment)
                _uiState.update {
                    it.copy(
                        user = auth.user,
                        enrollments = auth.enrollments,
                        activeEnrollment = auth.activeEnrollment,
                        expandedChapterNumber = null,
                        expandedChapterDetail = null,
                    )
                }
                auth.activeEnrollment?.let { loadRoadmapForEnrollment(it, focusCurrentChapter = true) }
            }.onFailure { ex ->
                _uiState.update { it.copy(accountError = ApiClient.extractErrorMessage(ex)) }
            }
        }
    }

    fun clearAccountMessages() {
        _uiState.update { it.copy(accountMessage = null, accountError = null) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        sessionStore.setSoundEnabled(enabled)
        sounds.enabled = enabled
        _uiState.update { it.copy(soundEnabled = enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        sessionStore.setHapticsEnabled(enabled)
        _uiState.update { it.copy(hapticsEnabled = enabled) }
    }

    fun setThemePreference(preference: ThemePreference) {
        sessionStore.setThemePreference(preference)
        _uiState.update { it.copy(themePreference = preference) }
    }

    fun loadNotificationPreferences() {
        viewModelScope.launch {
            runCatching { api.getNotificationPreferences() }
                .onSuccess { prefs -> _uiState.update { it.copy(notificationPreferences = prefs) } }
        }
    }

    fun saveNotificationPreferences(prefs: NotificationPreferencesDto) {
        viewModelScope.launch {
            runCatching { api.updateNotificationPreferences(prefs) }
                .onSuccess { saved ->
                    _uiState.update {
                        it.copy(
                            notificationPreferences = saved,
                            accountMessage = "Notification preferences saved.",
                        )
                    }
                }
                .onFailure { ex ->
                    _uiState.update { it.copy(accountError = ApiClient.extractErrorMessage(ex)) }
                }
        }
    }

    fun loadNotifications() {
        viewModelScope.launch {
            runCatching { api.getNotifications() }
                .onSuccess { page -> _uiState.update { it.copy(notificationsPage = page) } }
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            runCatching { api.markAllNotificationsRead() }
                .onSuccess { loadNotifications() }
        }
    }

    fun loadActiveSessions() {
        viewModelScope.launch {
            runCatching { api.getActiveSessions() }
                .onSuccess { list -> _uiState.update { it.copy(activeSessions = list) } }
                .onFailure { ex ->
                    _uiState.update { it.copy(accountError = ApiClient.extractErrorMessage(ex)) }
                }
        }
    }

    fun revokeSession(sessionId: String) {
        viewModelScope.launch {
            runCatching { api.revokeSession(sessionId) }
                .onSuccess {
                    _uiState.update { it.copy(accountMessage = "Device signed out.") }
                    loadActiveSessions()
                }
                .onFailure { ex ->
                    _uiState.update { it.copy(accountError = ApiClient.extractErrorMessage(ex)) }
                }
        }
    }

    fun exportPersonalData(password: String, onExported: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExportingData = true, accountError = null) }
            runCatching {
                withContext(Dispatchers.IO) {
                    api.exportPersonalData(DataExportRequestDto(password)).string()
                }
            }.onSuccess { json ->
                _uiState.update {
                    it.copy(
                        isExportingData = false,
                        accountMessage = "Your data export is ready.",
                    )
                }
                onExported(json)
            }.onFailure { ex ->
                _uiState.update {
                    it.copy(
                        isExportingData = false,
                        accountError = ApiClient.extractErrorMessage(ex),
                    )
                }
            }
        }
    }

    fun uploadCroppedAvatar(jpegBytes: ByteArray, onUploaded: () -> Unit = {}) {
        viewModelScope.launch(globalCoroutineExceptionHandler) {
            _uiState.update { it.copy(isUploadingAvatar = true, accountError = null, accountMessage = null) }
            when (
                val res = safeApiCall {
                    val reqBody = jpegBytes.toRequestBody("image/jpeg".toMediaType())
                    val part = MultipartBody.Part.createFormData(
                        "avatar",
                        "avatar_${System.currentTimeMillis()}.jpg",
                        reqBody,
                    )
                    api.uploadAvatar(part)
                }
            ) {
                is ApiResult.Success -> {
                    persistSnapshot(res.data.user, res.data.enrollments, res.data.activeEnrollment)
                    _uiState.update {
                        it.copy(
                            isUploadingAvatar = false,
                            user = res.data.user,
                            enrollments = res.data.enrollments,
                            activeEnrollment = res.data.activeEnrollment,
                            accountMessage = "Your profile picture is saved.",
                        )
                    }
                    onUploaded()
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isUploadingAvatar = false, accountError = res.message) }
                }
                ApiResult.Loading -> Unit
            }
        }
    }

    fun deleteAvatar() {
        viewModelScope.launch(globalCoroutineExceptionHandler) {
            _uiState.update { it.copy(isUploadingAvatar = true, accountError = null, accountMessage = null) }
            when (val res = safeApiCall { api.deleteAvatar() }) {
                is ApiResult.Success -> {
                    persistSnapshot(res.data.user, res.data.enrollments, res.data.activeEnrollment)
                    _uiState.update {
                        it.copy(
                            isUploadingAvatar = false,
                            user = res.data.user,
                            enrollments = res.data.enrollments,
                            activeEnrollment = res.data.activeEnrollment,
                            accountMessage = "Profile picture reset to default avatar.",
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isUploadingAvatar = false, accountError = res.message) }
                }
                ApiResult.Loading -> Unit
            }
        }
    }

    fun updateProfile(
        displayName: String,
        avatarUrl: String?,
        resetAvatarToDefault: Boolean,
        timezone: String?,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingAccount = true, accountError = null, accountMessage = null) }
            runCatching {
                api.updateProfile(
                    UpdateProfileRequestDto(
                        displayName = displayName.trim(),
                        avatarUrl = avatarUrl,
                        resetAvatarToDefault = resetAvatarToDefault,
                        timezone = timezone,
                    ),
                )
            }.onSuccess { auth ->
                persistSnapshot(auth.user, auth.enrollments, auth.activeEnrollment)
                _uiState.update {
                    it.copy(
                        isSavingAccount = false,
                        user = auth.user,
                        enrollments = auth.enrollments,
                        activeEnrollment = auth.activeEnrollment,
                        accountMessage = "Profile updated successfully.",
                    )
                }
            }.onFailure { ex ->
                if (!handleUnauthorizedIfNeeded(ex)) {
                    _uiState.update {
                        it.copy(isSavingAccount = false, accountError = ApiClient.extractErrorMessage(ex))
                    }
                }
            }
        }
    }

    fun changePassword(currentPassword: String, newPassword: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingAccount = true, accountError = null, accountMessage = null) }
            runCatching {
                api.changePassword(ChangePasswordRequestDto(currentPassword, newPassword))
            }.onSuccess { res ->
                _uiState.update { it.copy(isSavingAccount = false, accountMessage = res.message) }
            }.onFailure { ex ->
                if (!handleUnauthorizedIfNeeded(ex)) {
                    _uiState.update {
                        it.copy(isSavingAccount = false, accountError = ApiClient.extractErrorMessage(ex))
                    }
                }
            }
        }
    }

    fun loadMyDifficultyRequests() {
        viewModelScope.launch {
            runCatching { api.getMyDifficultyRequests() }
                .onSuccess { list -> _uiState.update { it.copy(myDifficultyRequests = list) } }
                .onFailure { ex -> handleUnauthorizedIfNeeded(ex) }
        }
    }

    fun submitDifficultyRequest(
        enrollmentId: String,
        requestedDifficulty: String,
        reason: String?,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingAccount = true, accountError = null, accountMessage = null) }
            runCatching {
                api.createDifficultyRequest(
                    CreateDifficultyRequestDto(
                        enrollmentId = enrollmentId,
                        requestedDifficulty = requestedDifficulty,
                        reason = reason,
                    ),
                )
            }.onSuccess { res ->
                _uiState.update { it.copy(isSavingAccount = false, accountMessage = res.message) }
                loadMyDifficultyRequests()
            }.onFailure { ex ->
                if (!handleUnauthorizedIfNeeded(ex)) {
                    _uiState.update {
                        it.copy(isSavingAccount = false, accountError = ApiClient.extractErrorMessage(ex))
                    }
                }
            }
        }
    }

    fun loadAdminDifficultyRequests(statusFilter: String = "pending", page: Int = 1) {
        viewModelScope.launch(globalCoroutineExceptionHandler) {
            _uiState.update { it.copy(isAdminLoading = true, accountError = null) }
            when (val res = safeApiCall { api.getAdminDifficultyRequests(statusFilter, page = page, pageSize = 25) }) {
                is ApiResult.Success -> {
                    val paged = res.data
                    _uiState.update { state ->
                        val merged = if (page <= 1) {
                            paged.items
                        } else {
                            (state.adminDifficultyRequests + paged.items).distinctBy { it.id }
                        }
                        state.copy(
                            isAdminLoading = false,
                            adminDifficultyRequests = merged,
                            adminDifficultyRequestsPage = paged.page,
                            adminDifficultyRequestsHasMore = paged.hasMore,
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(isAdminLoading = false, accountError = res.message)
                    }
                }
                ApiResult.Loading -> Unit
            }
        }
    }

    fun markNotificationPermissionPrompted() {
        sessionStore.setPromptedNotificationPermission()
        _uiState.update { it.copy(shouldPromptNotificationPermission = false) }
    }

    fun approveAdminRequest(id: String, note: String?, statusFilter: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAdminLoading = true, accountError = null, accountMessage = null) }
            runCatching {
                api.approveDifficultyRequest(id, AdminDecisionRequestDto(note))
            }.onSuccess { res ->
                _uiState.update { it.copy(accountMessage = res.message) }
                loadAdminDifficultyRequests(statusFilter)
                refreshUserSnapshot()
            }.onFailure { ex ->
                _uiState.update {
                    it.copy(isAdminLoading = false, accountError = ApiClient.extractErrorMessage(ex))
                }
            }
        }
    }

    fun rejectAdminRequest(id: String, note: String?, statusFilter: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAdminLoading = true, accountError = null, accountMessage = null) }
            runCatching {
                api.rejectDifficultyRequest(id, AdminDecisionRequestDto(note))
            }.onSuccess { res ->
                _uiState.update { it.copy(accountMessage = res.message) }
                loadAdminDifficultyRequests(statusFilter)
            }.onFailure { ex ->
                _uiState.update {
                    it.copy(isAdminLoading = false, accountError = ApiClient.extractErrorMessage(ex))
                }
            }
        }
    }

    /** Looks for a new version when the app opens. A version put off for a day isn't offered again until then. */
    private fun offerNewVersion() {
        viewModelScope.launch {
            val info = runCatching { api.getLatestAppRelease() }.getOrNull() ?: return@launch
            val isNewer = info.hasRelease && VersionComparator.isRemoteNewer(info.latestVersion, AppConfig.versionName)
            val (snoozedVersion, snoozedAt) = sessionStore.getSnoozedUpdate()
            val isSnoozed = snoozedVersion == info.latestVersion &&
                System.currentTimeMillis() - snoozedAt < UPDATE_SNOOZE_MS
            if (isNewer && !isSnoozed && !info.apkDownloadUrl.isNullOrBlank()) {
                _uiState.update { it.copy(appUpdateInfo = info, isUpdatePromptVisible = true) }
            }
        }
    }

    fun snoozeUpdatePrompt() {
        _uiState.value.appUpdateInfo?.let { sessionStore.snoozeUpdate(it.latestVersion, System.currentTimeMillis()) }
        _uiState.update { it.copy(isUpdatePromptVisible = false, updateStatusMessage = null) }
    }

    fun checkForAppUpdates() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingUpdate = true, updateStatusMessage = null) }
            runCatching { api.getLatestAppRelease() }
                .onSuccess { info ->
                    val newer = info.hasRelease && VersionComparator.isRemoteNewer(info.latestVersion, AppConfig.versionName)
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            appUpdateInfo = info,
                            updateStatusMessage = when {
                                !info.hasRelease -> info.releaseTitle
                                newer -> "Update available: v${VersionComparator.normalize(info.latestVersion)}"
                                else -> "No update available"
                            },
                        )
                    }
                }
                .onFailure { ex ->
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            updateStatusMessage = ApiClient.extractErrorMessage(ex),
                        )
                    }
                }
        }
    }

    fun dismissUpdateSignatureConflict() {
        _uiState.update { it.copy(updateSignatureConflictMessage = null) }
    }

    private fun extractPackageCertSha256Set(pkgInfo: PackageInfo?): Set<String> {
        if (pkgInfo == null) return emptySet()
        val sigBytes: List<ByteArray> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pkgInfo.signingInfo
            val signers = info?.apkContentsSigners ?: info?.signingCertificateHistory
            signers?.map { it.toByteArray() } ?: emptyList()
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.signatures?.map { it.toByteArray() } ?: emptyList()
        }
        val digest = MessageDigest.getInstance("SHA-256")
        return sigBytes.map { bytes ->
            digest.digest(bytes).joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    private fun getInstalledCertSha256Set(app: Application): Set<String> {
        return runCatching {
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
            @Suppress("DEPRECATION")
            val info = app.packageManager.getPackageInfo(app.packageName, flags)
            extractPackageCertSha256Set(info)
        }.getOrDefault(emptySet())
    }

    private fun saveApkCopyToPublicDownloads(app: Application, sourceFile: File, targetName: String): String? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, targetName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/OpenWord")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = app.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                "Downloads/OpenWord/$targetName"
            } else {
                null
            }
        }.getOrNull()
    }

    private fun copyWithProgress(input: InputStream, output: OutputStream, total: Long) {
        val buffer = ByteArray(64 * 1024)
        var copied = 0L
        var shownPercent = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) return
            output.write(buffer, 0, read)
            copied += read
            val percent = if (total > 0) (copied * 100 / total).toInt() else 0
            if (percent != shownPercent) {
                shownPercent = percent
                _uiState.update { it.copy(updateDownloadProgress = percent / 100f) }
            }
        }
    }

    fun downloadAndInstallApk(downloadUrl: String, fileName: String?) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            if (!app.packageManager.canRequestPackageInstalls()) {
                _uiState.update {
                    it.copy(
                        updateStatusMessage = "Allow OpenWord to install apps in the screen that opened, then come back and tap the update button again.",
                    )
                }
                runCatching {
                    val settingsIntent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${app.packageName}"),
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    app.startActivity(settingsIntent)
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    isDownloadingUpdate = true,
                    updateDownloadProgress = 0f,
                    updateStatusMessage = null,
                    updateSignatureConflictMessage = null,
                )
            }
            val finalFileName = fileName?.takeIf { it.endsWith(".apk") } ?: "openword-update.apk"
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val client = OkHttpClient()
                    val req = Request.Builder().url(downloadUrl).build()
                    val dir = File(app.cacheDir, "updates").apply { mkdirs() }
                    val outFile = File(dir, finalFileName)
                    if (outFile.exists()) outFile.delete()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) error("Download failed (HTTP ${resp.code})")
                        val body = resp.body ?: error("The download was empty.")
                        body.byteStream().use { input ->
                            outFile.outputStream().use { output ->
                                copyWithProgress(input, output, body.contentLength())
                            }
                        }
                    }
                    if (!outFile.exists() || outFile.length() < 1_000_000L) {
                        outFile.delete()
                        error("Downloaded APK file is incomplete or corrupted.")
                    }
                    val archiveFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        PackageManager.GET_SIGNING_CERTIFICATES
                    } else {
                        @Suppress("DEPRECATION")
                        PackageManager.GET_SIGNATURES
                    }
                    @Suppress("DEPRECATION")
                    val pkgInfo = app.packageManager.getPackageArchiveInfo(outFile.absolutePath, archiveFlags)
                    if (pkgInfo == null || pkgInfo.packageName != app.packageName) {
                        outFile.delete()
                        error("APK package verification failed (${pkgInfo?.packageName ?: "invalid archive"}). Please try downloading again.")
                    }
                    val installedCerts = getInstalledCertSha256Set(app)
                    val apkCerts = extractPackageCertSha256Set(pkgInfo)
                    val signatureMismatch = installedCerts.isNotEmpty() &&
                        apkCerts.isNotEmpty() &&
                        installedCerts.intersect(apkCerts).isEmpty()
                    val savedDownloadsPath = if (signatureMismatch) {
                        saveApkCopyToPublicDownloads(app, outFile, finalFileName)
                    } else {
                        null
                    }
                    Triple(outFile, signatureMismatch, savedDownloadsPath)
                }
            }

            result.onSuccess { (file, signatureMismatch, savedDownloadsPath) ->
                if (signatureMismatch) {
                    val locationHint = savedDownloadsPath ?: "the GitHub Release page"
                    _uiState.update {
                        it.copy(
                            isDownloadingUpdate = false,
                            isUpdatePromptVisible = false,
                            updateStatusMessage = "Signing key changed (USB debug -> official release). Saved APK to $locationHint.",
                            updateSignatureConflictMessage = "Your installed build was signed with a local USB debug key, while this update uses OpenWord's official release certificate.\n\nTo avoid 'package conflicts with an existing package', uninstall this debug build once and open $finalFileName from $locationHint (your account, streak, and photo are safely stored in the cloud). Future updates will install in-place automatically.",
                        )
                    }
                    return@onSuccess
                }

                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        isUpdatePromptVisible = false,
                        updateStatusMessage = "Update downloaded. Follow the installer to finish.",
                    )
                }
                runCatching {
                    val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    app.startActivity(intent)
                }.onFailure { ex ->
                    _uiState.update {
                        it.copy(updateStatusMessage = "The installer did not open: ${ex.message}")
                    }
                }
            }.onFailure { ex ->
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        updateStatusMessage = if (ex is IOException) ApiClient.extractErrorMessage(ex) else ex.message ?: "The update could not be downloaded.",
                    )
                }
            }
        }
    }

    fun loadSupportInfo() {
        viewModelScope.launch {
            runCatching { api.getSupportInfo() }.onSuccess { info ->
                _uiState.update { it.copy(supportEmail = info.supportEmail) }
            }
        }
    }

    fun submitContactSupport(name: String, email: String, subject: String, message: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingAccount = true, accountError = null, accountMessage = null) }
            runCatching {
                api.submitContactSupport(ContactSupportRequestDto(name, email, subject, message))
            }.onSuccess { res ->
                _uiState.update { it.copy(isSavingAccount = false, accountMessage = res.message) }
            }.onFailure { ex ->
                _uiState.update { it.copy(isSavingAccount = false, accountError = ApiClient.extractErrorMessage(ex)) }
            }
        }
    }

    fun softDeleteAccount(onDone: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingAccount = true, accountError = null) }
            runCatching { api.softDeleteAccount() }
                .onSuccess {
                    logout(onDone)
                }
                .onFailure { ex ->
                    _uiState.update { it.copy(isSavingAccount = false, accountError = ApiClient.extractErrorMessage(ex)) }
                }
        }
    }

    fun hardDeleteAccount(password: String, confirmationText: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingAccount = true, accountError = null) }
            runCatching {
                api.hardDeleteAccount(HardDeleteAccountRequestDto(password, confirmationText))
            }.onSuccess {
                logout(onDone)
            }.onFailure { ex ->
                _uiState.update { it.copy(isSavingAccount = false, accountError = ApiClient.extractErrorMessage(ex)) }
            }
        }
    }

    fun loadAdminArchivedUsers() {
        viewModelScope.launch {
            runCatching { api.getArchivedUsers() }
                .onSuccess { list -> _uiState.update { it.copy(adminArchivedUsers = list) } }
        }
    }

    fun restoreArchivedUser(userId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAdminLoading = true, accountError = null, accountMessage = null) }
            runCatching { api.restoreArchivedUser(userId) }
                .onSuccess { res ->
                    _uiState.update { it.copy(isAdminLoading = false, accountMessage = res.message) }
                    loadAdminArchivedUsers()
                }
                .onFailure { ex ->
                    _uiState.update { it.copy(isAdminLoading = false, accountError = ApiClient.extractErrorMessage(ex)) }
                }
        }
    }

    fun purgeArchivedUser(userId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAdminLoading = true, accountError = null, accountMessage = null) }
            runCatching { api.purgeArchivedUser(userId) }
                .onSuccess { res ->
                    _uiState.update { it.copy(isAdminLoading = false, accountMessage = res.message) }
                    loadAdminArchivedUsers()
                }
                .onFailure { ex ->
                    _uiState.update { it.copy(isAdminLoading = false, accountError = ApiClient.extractErrorMessage(ex)) }
                }
        }
    }

    fun softDeleteAdminRequest(id: String, statusFilter: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAdminLoading = true, accountError = null, accountMessage = null) }
            runCatching { api.softDeleteDifficultyRequest(id) }
                .onSuccess { res ->
                    _uiState.update { it.copy(accountMessage = res.message, adminLastArchivedRequestId = id) }
                    loadAdminDifficultyRequests(statusFilter)
                }
                .onFailure { ex ->
                    _uiState.update { it.copy(isAdminLoading = false, accountError = ApiClient.extractErrorMessage(ex)) }
                }
        }
    }

    fun restoreAdminRequest(id: String, statusFilter: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAdminLoading = true, accountError = null, accountMessage = null) }
            runCatching { api.restoreDifficultyRequest(id) }
                .onSuccess { res ->
                    _uiState.update { it.copy(accountMessage = res.message, adminLastArchivedRequestId = null) }
                    loadAdminDifficultyRequests(statusFilter)
                }
                .onFailure { ex ->
                    _uiState.update { it.copy(isAdminLoading = false, accountError = ApiClient.extractErrorMessage(ex)) }
                }
        }
    }

    fun purgeAdminRequest(id: String, statusFilter: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAdminLoading = true, accountError = null, accountMessage = null) }
            runCatching { api.purgeDifficultyRequest(id) }
                .onSuccess { res ->
                    _uiState.update { it.copy(accountMessage = res.message) }
                    loadAdminDifficultyRequests(statusFilter)
                }
                .onFailure { ex ->
                    _uiState.update { it.copy(isAdminLoading = false, accountError = ApiClient.extractErrorMessage(ex)) }
                }
        }
    }

    fun logout(onLoggedOut: () -> Unit) {
        val hadToken = !sessionStore.getToken().isNullOrBlank()
        if (hadToken) {
            // Best-effort server revocation and FCM cleanup; local wipe happens immediately.
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { api.deleteFcmToken() }
                runCatching { api.logout() }
            }
        }
        sessionStore.clearSession()
        _uiState.update {
            OpenWordUiState(
                isBootstrapping = false,
                sessionDestination = SessionDestination.LOGIN,
                isAuthenticated = false,
                languages = it.languages,
                soundEnabled = it.soundEnabled,
                hapticsEnabled = it.hapticsEnabled,
                themePreference = it.themePreference,
            )
        }
        onLoggedOut()
    }
}
