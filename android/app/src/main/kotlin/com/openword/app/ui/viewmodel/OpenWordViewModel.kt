package com.openword.app.ui.viewmodel

import android.app.Application
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.openword.app.core.model.AddEnrollmentRequestDto
import com.openword.app.core.model.AdminDecisionRequestDto
import com.openword.app.core.model.AppUpdateInfoDto
import com.openword.app.core.model.ChangePasswordRequestDto
import com.openword.app.core.model.ChapterDetailDto
import com.openword.app.core.model.ChaptersPageDto
import com.openword.app.core.model.CompleteOnboardingRequestDto
import com.openword.app.core.model.CreateDifficultyRequestDto
import com.openword.app.core.model.DifficultyChangeRequestDto
import com.openword.app.core.model.EnrollmentDto
import com.openword.app.core.model.ExtendCurriculumRequestDto
import com.openword.app.core.model.LanguageDto
import com.openword.app.core.model.LoginRequestDto
import com.openword.app.core.model.RequestOtpRequestDto
import com.openword.app.core.model.ResetPasswordRequestDto
import com.openword.app.core.model.SignUpRequestDto
import com.openword.app.core.model.UpdateProfileRequestDto
import com.openword.app.core.model.UserSummary
import com.openword.app.core.model.VerifyOtpRequestDto
import com.openword.app.core.network.ApiClient
import com.openword.app.core.storage.SessionStore
import com.openword.app.notifications.FcmTokenSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.TimeZone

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
    val usernameCheck: UsernameCheckState = UsernameCheckState(),
    val forgotPassword: ForgotPasswordState = ForgotPasswordState(),
    val soundEnabled: Boolean = true,
    val chaptersPage: ChaptersPageDto? = null,
    val expandedChapterNumber: Int? = null,
    val expandedChapterDetail: ChapterDetailDto? = null,
    val isRoadmapLoading: Boolean = false,
    val roadmapError: String? = null,
    val milestoneReachedChapter: Int? = null,
    val showMilestoneNewLanguagePrompt: Boolean = false,
    val showAddLanguageModal: Boolean = false,
    val isExtendingCurriculum: Boolean = false,
    val isAddingLanguage: Boolean = false,
    val accountMessage: String? = null,
    val accountError: String? = null,
    val isSavingAccount: Boolean = false,
    val myDifficultyRequests: List<DifficultyChangeRequestDto> = emptyList(),
    val adminDifficultyRequests: List<DifficultyChangeRequestDto> = emptyList(),
    val isAdminLoading: Boolean = false,
    val appUpdateInfo: AppUpdateInfoDto? = null,
    val isCheckingUpdate: Boolean = false,
    val isDownloadingUpdate: Boolean = false,
    val updateStatusMessage: String? = null,
)

class OpenWordViewModel(application: Application) : AndroidViewModel(application) {
    val sessionStore = SessionStore(application.applicationContext)
    val api = ApiClient.create(sessionStore)

    private val _uiState = MutableStateFlow(
        OpenWordUiState(soundEnabled = sessionStore.isSoundEnabled()),
    )
    val uiState: StateFlow<OpenWordUiState> = _uiState.asStateFlow()

    private var usernameCheckJob: Job? = null

    init {
        bootstrapSession()
    }

    fun bootstrapSession() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBootstrapping = true) }
            val languages = runCatching { api.getLanguages() }.getOrDefault(emptyList())
            val token = sessionStore.getToken()
            if (token.isNullOrBlank()) {
                _uiState.update {
                    it.copy(
                        isBootstrapping = false,
                        isAuthenticated = false,
                        sessionDestination = SessionDestination.LOGIN,
                        languages = languages,
                    )
                }
                return@launch
            }

            runCatching { api.getMe() }
                .onSuccess { auth ->
                    FcmTokenSync.syncIfAvailable(getApplication(), sessionStore)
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
                            languages = languages,
                        )
                    }
                    auth.activeEnrollment?.let { loadRoadmapForEnrollment(it) }
                }
                .onFailure {
                    sessionStore.clearToken()
                    _uiState.update {
                        it.copy(
                            isBootstrapping = false,
                            isAuthenticated = false,
                            sessionDestination = SessionDestination.LOGIN,
                            user = null,
                            enrollments = emptyList(),
                            activeEnrollment = null,
                            languages = languages,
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
        _uiState.update { it.copy(authError = null) }
    }

    fun login(
        email: String,
        password: String,
        onSuccess: (SessionDestination) -> Unit,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true, authError = null) }
            val tz = TimeZone.getDefault().id
            runCatching {
                api.login(LoginRequestDto(email = email.trim(), password = password, timezone = tz))
            }.onSuccess { auth ->
                if (auth.token.isNotBlank()) sessionStore.saveToken(auth.token)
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
                _uiState.update {
                    it.copy(
                        isAuthLoading = false,
                        authError = ApiClient.extractErrorMessage(ex),
                    )
                }
            }
        }
    }

    fun signUp(
        email: String,
        password: String,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true, authError = null) }
            val tz = TimeZone.getDefault().id
            runCatching {
                api.signUp(SignUpRequestDto(email = email.trim(), password = password, timezone = tz))
            }.onSuccess { auth ->
                if (auth.token.isNotBlank()) sessionStore.saveToken(auth.token)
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
                _uiState.update {
                    it.copy(
                        isAuthLoading = false,
                        authError = ApiClient.extractErrorMessage(ex),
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
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true, authError = null) }
            val tz = TimeZone.getDefault().id
            runCatching {
                api.completeOnboarding(
                    CompleteOnboardingRequestDto(
                        displayName = displayName.trim(),
                        username = username.trim().lowercase(),
                        avatarUrl = avatarUrl,
                        languageCode = languageCode,
                        difficulty = difficulty,
                        timezone = tz,
                    ),
                )
            }.onSuccess { auth ->
                _uiState.update {
                    it.copy(
                        isAuthLoading = false,
                        sessionDestination = SessionDestination.HOME,
                        user = auth.user,
                        enrollments = auth.enrollments,
                        activeEnrollment = auth.activeEnrollment,
                    )
                }
                auth.activeEnrollment?.let { loadRoadmapForEnrollment(it) }
                onSuccess()
            }.onFailure { ex ->
                _uiState.update {
                    it.copy(
                        isAuthLoading = false,
                        authError = ApiClient.extractErrorMessage(ex),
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

    fun refreshUserSnapshot() {
        viewModelScope.launch {
            runCatching { api.getMe() }.onSuccess { auth ->
                _uiState.update {
                    it.copy(
                        user = auth.user,
                        enrollments = auth.enrollments,
                        activeEnrollment = auth.activeEnrollment,
                    )
                }
                auth.activeEnrollment?.let { loadRoadmapForEnrollment(it, focusCurrentChapter = false) }
            }
        }
    }

    fun loadRoadmapForEnrollment(
        enrollment: EnrollmentDto,
        offsetOverride: Int? = null,
        focusCurrentChapter: Boolean = true,
    ) {
        viewModelScope.launch {
            val targetOffset = offsetOverride ?: (((enrollment.currentChapterNumber - 1) / 60) * 60)
            _uiState.update { it.copy(isRoadmapLoading = true, roadmapError = null) }
            runCatching {
                api.getChaptersPage(enrollment.id, offset = targetOffset, limit = 60)
            }.onSuccess { page ->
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
            }.onFailure { ex ->
                _uiState.update {
                    it.copy(
                        isRoadmapLoading = false,
                        roadmapError = ApiClient.extractErrorMessage(ex),
                    )
                }
            }
        }
    }

    fun openChapterDetail(enrollmentId: String, chapterNumber: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(expandedChapterNumber = chapterNumber) }
            runCatching {
                api.getChapterDetail(enrollmentId, chapterNumber)
            }.onSuccess { detail ->
                _uiState.update {
                    it.copy(
                        expandedChapterNumber = chapterNumber,
                        expandedChapterDetail = detail,
                    )
                }
            }
        }
    }

    fun toggleChapterExpanded(enrollmentId: String, chapterNumber: Int) {
        if (_uiState.value.expandedChapterNumber == chapterNumber) {
            _uiState.update { it.copy(expandedChapterNumber = null) }
        } else {
            openChapterDetail(enrollmentId, chapterNumber)
        }
    }

    fun onLessonCompletedMilestoneCheck(reachedMilestone: Int?) {
        refreshUserSnapshot()
        if (reachedMilestone != null) {
            _uiState.update { it.copy(milestoneReachedChapter = reachedMilestone) }
        }
    }

    fun extendCurriculum100() {
        val active = _uiState.value.activeEnrollment ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExtendingCurriculum = true, roadmapError = null) }
            runCatching {
                api.extendCurriculum(ExtendCurriculumRequestDto(active.id))
            }.onSuccess { res ->
                _uiState.update {
                    it.copy(
                        isExtendingCurriculum = false,
                        milestoneReachedChapter = null,
                        activeEnrollment = res.activeEnrollment ?: it.activeEnrollment,
                    )
                }
                refreshUserSnapshot()
                res.activeEnrollment?.let { loadRoadmapForEnrollment(it, focusCurrentChapter = true) }
            }.onFailure { ex ->
                _uiState.update {
                    it.copy(
                        isExtendingCurriculum = false,
                        roadmapError = ApiClient.extractErrorMessage(ex),
                    )
                }
            }
        }
    }

    fun declineExtendAndAskNewLanguage() {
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
            runCatching {
                api.activateEnrollment(enrollment.id)
            }.onSuccess { auth ->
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
            }
        }
    }

    fun clearAccountMessages() {
        _uiState.update { it.copy(accountMessage = null, accountError = null) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        sessionStore.setSoundEnabled(enabled)
        _uiState.update { it.copy(soundEnabled = enabled) }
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
                _uiState.update {
                    it.copy(isSavingAccount = false, accountError = ApiClient.extractErrorMessage(ex))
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
                _uiState.update {
                    it.copy(isSavingAccount = false, accountError = ApiClient.extractErrorMessage(ex))
                }
            }
        }
    }

    fun loadMyDifficultyRequests() {
        viewModelScope.launch {
            runCatching { api.getMyDifficultyRequests() }
                .onSuccess { list -> _uiState.update { it.copy(myDifficultyRequests = list) } }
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
                _uiState.update {
                    it.copy(isSavingAccount = false, accountError = ApiClient.extractErrorMessage(ex))
                }
            }
        }
    }

    fun loadAdminDifficultyRequests(statusFilter: String = "pending") {
        viewModelScope.launch {
            _uiState.update { it.copy(isAdminLoading = true, accountError = null) }
            runCatching { api.getAdminDifficultyRequests(statusFilter) }
                .onSuccess { list ->
                    _uiState.update { it.copy(isAdminLoading = false, adminDifficultyRequests = list) }
                }
                .onFailure { ex ->
                    _uiState.update {
                        it.copy(isAdminLoading = false, accountError = ApiClient.extractErrorMessage(ex))
                    }
                }
        }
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

    fun checkForAppUpdates() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingUpdate = true, updateStatusMessage = null) }
            runCatching { api.getLatestAppRelease() }
                .onSuccess { info ->
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            appUpdateInfo = info,
                            updateStatusMessage = if (!info.hasRelease) {
                                info.releaseTitle
                            } else {
                                "Latest GitHub Release: v${info.latestVersion}"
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

    fun downloadAndInstallApk(downloadUrl: String, fileName: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isDownloadingUpdate = true, updateStatusMessage = "Downloading update APK...") }
            val app = getApplication<Application>()
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val client = OkHttpClient()
                    val req = Request.Builder().url(downloadUrl).build()
                    val dir = File(app.cacheDir, "updates").apply { mkdirs() }
                    val outFile = File(dir, fileName?.takeIf { it.endsWith(".apk") } ?: "openword-update.apk")
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) error("Download failed (HTTP ${resp.code})")
                        resp.body?.byteStream()?.use { input ->
                            outFile.outputStream().use { output -> input.copyTo(output) }
                        } ?: error("Empty APK response")
                    }
                    outFile
                }
            }

            result.onSuccess { file ->
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        updateStatusMessage = "APK downloaded. Opening Android installer...",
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
                        it.copy(updateStatusMessage = "Saved APK, tap to install failed: ${ex.message}")
                    }
                }
            }.onFailure { ex ->
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        updateStatusMessage = ex.message ?: "Failed to download update",
                    )
                }
            }
        }
    }

    fun logout(onLoggedOut: () -> Unit) {
        sessionStore.clearToken()
        _uiState.update {
            OpenWordUiState(
                isBootstrapping = false,
                sessionDestination = SessionDestination.LOGIN,
                isAuthenticated = false,
                languages = it.languages,
                soundEnabled = it.soundEnabled,
            )
        }
        onLoggedOut()
    }
}
