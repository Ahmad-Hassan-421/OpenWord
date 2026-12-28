package com.openword.app.core.network

import com.openword.app.core.model.AchievementDto
import com.openword.app.core.model.ActiveSessionDto
import com.openword.app.core.model.AddEnrollmentRequestDto
import com.openword.app.core.model.AdminDecisionRequestDto
import com.openword.app.core.model.ApiMessageDto
import com.openword.app.core.model.AppUpdateInfoDto
import com.openword.app.core.model.ArchivedUserDto
import com.openword.app.core.model.AuthResponseDto
import com.openword.app.core.model.AvatarCollectionDto
import com.openword.app.core.model.AvatarUploadResponseDto
import com.openword.app.core.model.ChangePasswordRequestDto
import com.openword.app.core.model.ChapterDetailDto
import com.openword.app.core.model.ChaptersPageDto
import com.openword.app.core.model.CheckUsernameResponseDto
import com.openword.app.core.model.CompleteLessonRequestDto
import com.openword.app.core.model.CompleteLessonResponseDto
import com.openword.app.core.model.CompleteOnboardingRequestDto
import com.openword.app.core.model.ContactSupportRequestDto
import com.openword.app.core.model.CreateDifficultyRequestDto
import com.openword.app.core.model.CreatePostRequestDto
import com.openword.app.core.model.CreatedPostDto
import com.openword.app.core.model.DataExportRequestDto
import com.openword.app.core.model.DifficultyChangeRequestDto
import com.openword.app.core.model.GiftDto
import com.openword.app.core.model.HardDeleteAccountRequestDto
import com.openword.app.core.model.LanguageDto
import com.openword.app.core.model.LeagueDto
import com.openword.app.core.model.LessonDetailDto
import com.openword.app.core.model.LikeResultDto
import com.openword.app.core.model.LoginRequestDto
import com.openword.app.core.model.NotificationPreferencesDto
import com.openword.app.core.model.NotificationsPageDto
import com.openword.app.core.model.OpenedGiftDto
import com.openword.app.core.model.PagedDifficultyRequestsDto
import com.openword.app.core.model.PlayerDto
import com.openword.app.core.model.PostsPageDto
import com.openword.app.core.model.RegisterFcmTokenRequestDto
import com.openword.app.core.model.RemoteAppConfigDto
import com.openword.app.core.model.ReportPostRequestDto
import com.openword.app.core.model.RequestOtpRequestDto
import com.openword.app.core.model.ResetPasswordRequestDto
import com.openword.app.core.model.SetAvatarRequestDto
import com.openword.app.core.model.SignUpRequestDto
import com.openword.app.core.model.SupportInfoDto
import com.openword.app.core.model.UpdateProfileRequestDto
import com.openword.app.core.model.VerifyOtpRequestDto
import com.openword.app.core.model.VerifyOtpResponseDto
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface OpenWordApi {

    @GET("api/languages")
    suspend fun getLanguages(): List<LanguageDto>

    @GET("api/auth/check-username")
    suspend fun checkUsername(@Query("username") username: String): CheckUsernameResponseDto

    @POST("api/auth/signup")
    suspend fun signUp(@Body request: SignUpRequestDto): AuthResponseDto

    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequestDto): AuthResponseDto

    @GET("api/auth/me")
    suspend fun getMe(): AuthResponseDto

    @POST("api/auth/forgot-password/request-otp")
    suspend fun requestPasswordOtp(@Body request: RequestOtpRequestDto): ApiMessageDto

    @POST("api/auth/forgot-password/verify-otp")
    suspend fun verifyPasswordOtp(@Body request: VerifyOtpRequestDto): VerifyOtpResponseDto

    @POST("api/auth/forgot-password/reset")
    suspend fun resetPassword(@Body request: ResetPasswordRequestDto): ApiMessageDto

    @POST("api/onboarding/complete")
    suspend fun completeOnboarding(@Body request: CompleteOnboardingRequestDto): AuthResponseDto

    @POST("api/notifications/fcm-token")
    suspend fun registerFcmToken(@Body request: RegisterFcmTokenRequestDto): ApiMessageDto

    @GET("api/curriculum/{enrollmentId}/chapters")
    suspend fun getChaptersPage(
        @Path("enrollmentId") enrollmentId: String,
        @Query("offset") offset: Int,
        @Query("limit") limit: Int = 60,
    ): ChaptersPageDto

    @GET("api/curriculum/{enrollmentId}/chapters/{chapterNumber}")
    suspend fun getChapterDetail(
        @Path("enrollmentId") enrollmentId: String,
        @Path("chapterNumber") chapterNumber: Int,
    ): ChapterDetailDto

    @GET("api/lessons/{enrollmentId}/{chapterNumber}/{lessonNumber}")
    suspend fun getLessonDetail(
        @Path("enrollmentId") enrollmentId: String,
        @Path("chapterNumber") chapterNumber: Int,
        @Path("lessonNumber") lessonNumber: Int,
    ): LessonDetailDto

    @POST("api/lessons/complete")
    suspend fun completeLesson(
        @Body request: CompleteLessonRequestDto,
        @Header("Idempotency-Key") idempotencyKey: String? = null,
    ): CompleteLessonResponseDto

    @POST("api/enrollments")
    suspend fun addEnrollment(@Body request: AddEnrollmentRequestDto): AuthResponseDto

    @POST("api/enrollments/{enrollmentId}/activate")
    suspend fun activateEnrollment(@Path("enrollmentId") enrollmentId: String): AuthResponseDto

    @Multipart
    @POST("api/profile/avatar")
    suspend fun uploadAvatar(@Part avatar: MultipartBody.Part): AvatarUploadResponseDto

    @DELETE("api/profile/avatar")
    suspend fun deleteAvatar(): AuthResponseDto

    @PUT("api/profile")
    suspend fun updateProfile(@Body request: UpdateProfileRequestDto): AuthResponseDto

    @POST("api/profile/change-password")
    suspend fun changePassword(@Body request: ChangePasswordRequestDto): ApiMessageDto

    @GET("api/difficulty-requests")
    suspend fun getMyDifficultyRequests(): List<DifficultyChangeRequestDto>

    @POST("api/difficulty-requests")
    suspend fun createDifficultyRequest(@Body request: CreateDifficultyRequestDto): ApiMessageDto

    @GET("api/admin/difficulty-requests")
    suspend fun getAdminDifficultyRequests(
        @Query("status") status: String = "pending",
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 25,
    ): PagedDifficultyRequestsDto

    @POST("api/admin/difficulty-requests/{id}/approve")
    suspend fun approveDifficultyRequest(
        @Path("id") id: String,
        @Body request: AdminDecisionRequestDto,
    ): ApiMessageDto

    @POST("api/admin/difficulty-requests/{id}/reject")
    suspend fun rejectDifficultyRequest(
        @Path("id") id: String,
        @Body request: AdminDecisionRequestDto,
    ): ApiMessageDto

    @GET("api/app/latest-release")
    suspend fun getLatestAppRelease(): AppUpdateInfoDto

    @GET("api/support/info")
    suspend fun getSupportInfo(): SupportInfoDto

    @POST("api/support/contact")
    suspend fun submitContactSupport(@Body request: ContactSupportRequestDto): ApiMessageDto

    @POST("api/account/soft-delete")
    suspend fun softDeleteAccount(): ApiMessageDto

    @POST("api/account/hard-delete")
    suspend fun hardDeleteAccount(@Body request: HardDeleteAccountRequestDto): ApiMessageDto

    @POST("api/admin/difficulty-requests/{id}/soft-delete")
    suspend fun softDeleteDifficultyRequest(@Path("id") id: String): ApiMessageDto

    @POST("api/admin/difficulty-requests/{id}/restore")
    suspend fun restoreDifficultyRequest(@Path("id") id: String): ApiMessageDto

    @DELETE("api/admin/difficulty-requests/{id}/purge")
    suspend fun purgeDifficultyRequest(@Path("id") id: String): ApiMessageDto

    @GET("api/admin/users/archived")
    suspend fun getArchivedUsers(): List<ArchivedUserDto>

    @POST("api/admin/users/{id}/restore")
    suspend fun restoreArchivedUser(@Path("id") id: String): ApiMessageDto

    @DELETE("api/admin/users/{id}/purge")
    suspend fun purgeArchivedUser(@Path("id") id: String): ApiMessageDto

    /** Ten chapters of lessons as raw JSON, which is stored as it is. */
    @GET("api/course/{enrollmentId}/pack")
    suspend fun getLessonPack(
        @Path("enrollmentId") enrollmentId: String,
        @Query("from") fromChapter: Int,
    ): ResponseBody

    @GET("api/avatars")
    suspend fun getAvatars(): AvatarCollectionDto

    @PUT("api/avatars/current")
    suspend fun setAvatar(@Body request: SetAvatarRequestDto): AuthResponseDto

    @GET("api/gifts")
    suspend fun getGifts(): List<GiftDto>

    @POST("api/gifts/{id}/open")
    suspend fun openGift(@Path("id") id: String): OpenedGiftDto

    @GET("api/achievements")
    suspend fun getAchievements(): List<AchievementDto>

    @GET("api/league")
    suspend fun getLeague(): LeagueDto

    @POST("api/league/result-seen")
    suspend fun markLeagueResultSeen(): ApiMessageDto

    @GET("api/players/{username}")
    suspend fun getPlayer(@Path("username") username: String): PlayerDto

    @GET("api/community/posts")
    suspend fun getPosts(@Query("before") before: String? = null, @Query("limit") limit: Int = 20): PostsPageDto

    @POST("api/community/posts")
    suspend fun createPost(@Body request: CreatePostRequestDto): CreatedPostDto

    @DELETE("api/community/posts/{id}")
    suspend fun deletePost(@Path("id") id: String): ApiMessageDto

    @POST("api/community/posts/{id}/like")
    suspend fun likePost(@Path("id") id: String): LikeResultDto

    @DELETE("api/community/posts/{id}/like")
    suspend fun unlikePost(@Path("id") id: String): LikeResultDto

    @POST("api/community/posts/{id}/report")
    suspend fun reportPost(@Path("id") id: String, @Body request: ReportPostRequestDto): ApiMessageDto

    @POST("api/community/blocks/{username}")
    suspend fun blockLearner(@Path("username") username: String): ApiMessageDto

    @POST("api/auth/logout")
    suspend fun logout(): ApiMessageDto

    @GET("api/auth/sessions")
    suspend fun getActiveSessions(): List<ActiveSessionDto>

    @DELETE("api/auth/sessions/{sessionId}")
    suspend fun revokeSession(@Path("sessionId") sessionId: String): ApiMessageDto

    @GET("api/app/config")
    suspend fun getRemoteAppConfig(): RemoteAppConfigDto

    @GET("api/profile/preferences")
    suspend fun getNotificationPreferences(): NotificationPreferencesDto

    @PUT("api/profile/preferences")
    suspend fun updateNotificationPreferences(@Body request: NotificationPreferencesDto): NotificationPreferencesDto

    @POST("api/profile/data-export")
    suspend fun exportPersonalData(@Body request: DataExportRequestDto): ResponseBody

    @DELETE("api/notifications/fcm-token")
    suspend fun deleteFcmToken(): ApiMessageDto

    @GET("api/notifications")
    suspend fun getNotifications(
        @Query("offset") offset: Int = 0,
        @Query("limit") limit: Int = 20,
    ): NotificationsPageDto

    @POST("api/notifications/{id}/read")
    suspend fun markNotificationRead(@Path("id") id: String): ApiMessageDto

    @POST("api/notifications/read-all")
    suspend fun markAllNotificationsRead(): ApiMessageDto
}
