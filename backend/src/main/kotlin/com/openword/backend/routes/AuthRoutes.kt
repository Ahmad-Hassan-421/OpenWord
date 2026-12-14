package com.openword.backend.routes

import com.openword.backend.config.EnvConfig
import com.openword.backend.db.LanguagesTable
import com.openword.backend.db.PasswordResetOtpsTable
import com.openword.backend.db.UserLanguageEnrollmentsTable
import com.openword.backend.db.UsersTable
import com.openword.backend.models.ApiErrorResponse
import com.openword.backend.models.ApiMessageResponse
import com.openword.backend.models.AuthResponse
import com.openword.backend.models.CheckUsernameResponse
import com.openword.backend.models.CompleteOnboardingRequest
import com.openword.backend.models.EnrollmentDto
import com.openword.backend.models.LanguageDto
import com.openword.backend.models.LoginRequest
import com.openword.backend.models.RequestOtpRequest
import com.openword.backend.models.ResetPasswordRequest
import com.openword.backend.models.SignUpRequest
import com.openword.backend.models.UserDto
import com.openword.backend.models.VerifyOtpRequest
import com.openword.backend.models.VerifyOtpResponse
import com.openword.backend.security.JwtService
import com.openword.backend.security.PasswordValidator
import com.openword.backend.services.BrevoEmailService
import com.openword.backend.services.CurriculumPlannerService
import com.openword.backend.services.StreakService
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.insertAndGetId
import org.jetbrains.exposed.sql.lowerCase
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import org.mindrot.jbcrypt.BCrypt
import java.security.SecureRandom
import java.time.OffsetDateTime
import java.util.UUID

private val secureRandom = SecureRandom()
private val emailScope = CoroutineScope(Dispatchers.IO)

fun ApplicationCall.authenticatedUserId(): UUID? {
    val raw = principal<JWTPrincipal>()?.payload?.getClaim("userId")?.asString() ?: return null
    return runCatching { UUID.fromString(raw) }.getOrNull()
}

fun ApplicationCall.isAdminPrincipal(): Boolean {
    val role = principal<JWTPrincipal>()?.payload?.getClaim("role")?.asString() ?: return false
    return role.equals("admin", ignoreCase = true)
}

fun ResultRow.toUserDto(): UserDto = UserDto(
    id = this[UsersTable.id].value.toString(),
    email = this[UsersTable.email],
    displayName = this[UsersTable.displayName],
    username = this[UsersTable.username],
    avatarUrl = this[UsersTable.avatarUrl],
    role = this[UsersTable.role],
    timezone = this[UsersTable.timezone],
    currentStreak = this[UsersTable.currentStreak],
    longestStreak = this[UsersTable.longestStreak],
    currentPerfectStreak = this[UsersTable.currentPerfectStreak],
    bestPerfectStreak = this[UsersTable.bestPerfectStreak],
    bestAnswerStreak = this[UsersTable.bestAnswerStreak],
    lastLessonCompletedDate = this[UsersTable.lastLessonCompletedDate]?.toString(),
    totalXp = this[UsersTable.totalXp],
    onboardingCompleted = this[UsersTable.onboardingCompleted],
    privacyPolicyAcceptedAt = this[UsersTable.privacyPolicyAcceptedAt].toString(),
    privacyPolicyVersion = this[UsersTable.privacyPolicyVersion],
)

fun fetchUserSnapshot(userId: UUID): Triple<UserDto, List<EnrollmentDto>, EnrollmentDto?>? {
    StreakService.syncAndCheckExpiration(userId)
    return transaction {
        val userRow = UsersTable.selectAll()
            .where { (UsersTable.id eq userId) and UsersTable.deletedAt.isNull() }
            .singleOrNull()
            ?: return@transaction null
        val userDto = userRow.toUserDto()

        val enrollments = (UserLanguageEnrollmentsTable innerJoin LanguagesTable)
            .selectAll()
            .where { UserLanguageEnrollmentsTable.userId eq userId }
            .orderBy(UserLanguageEnrollmentsTable.createdAt, SortOrder.ASC)
            .map { row ->
                EnrollmentDto(
                    id = row[UserLanguageEnrollmentsTable.id].value.toString(),
                    languageId = row[LanguagesTable.id].value.toString(),
                    languageCode = row[LanguagesTable.code],
                    languageName = row[LanguagesTable.name],
                    nativeName = row[LanguagesTable.nativeName],
                    isRtl = row[LanguagesTable.isRtl],
                    ttsLocale = row[LanguagesTable.ttsLocale],
                    difficulty = row[UserLanguageEnrollmentsTable.difficulty],
                    currentChapterNumber = row[UserLanguageEnrollmentsTable.currentChapterNumber],
                    currentLessonNumber = row[UserLanguageEnrollmentsTable.currentLessonNumber],
                    totalChaptersUnlocked = row[UserLanguageEnrollmentsTable.totalChaptersUnlocked],
                    languageXp = row[UserLanguageEnrollmentsTable.languageXp],
                    isActive = row[UserLanguageEnrollmentsTable.isActive],
                )
            }

        val active = enrollments.firstOrNull { it.isActive } ?: enrollments.firstOrNull()
        Triple(userDto, enrollments, active)
    }
}

fun Route.authRoutes(
    envConfig: EnvConfig,
    jwtService: JwtService,
    brevoEmailService: BrevoEmailService,
) {
    get("/api/languages") {
        val list = transaction {
            LanguagesTable.selectAll()
                .orderBy(LanguagesTable.name, SortOrder.ASC)
                .map { row ->
                    LanguageDto(
                        id = row[LanguagesTable.id].value.toString(),
                        code = row[LanguagesTable.code],
                        name = row[LanguagesTable.name],
                        nativeName = row[LanguagesTable.nativeName],
                        isRtl = row[LanguagesTable.isRtl],
                        ttsLocale = row[LanguagesTable.ttsLocale],
                        description = row[LanguagesTable.description],
                    )
                }
        }
        call.respond(HttpStatusCode.OK, list)
    }

    route("/api/auth") {
        get("/check-username") {
            val raw = call.request.queryParameters["username"].orEmpty().trim()
            val err = PasswordValidator.validateUsername(raw)
            if (err != null) {
                call.respond(
                    HttpStatusCode.OK,
                    CheckUsernameResponse(username = raw, available = false, reason = err),
                )
                return@get
            }

            val currentUserId = call.authenticatedUserId()
            val taken = transaction {
                val existing = UsersTable
                    .selectAll()
                    .where { UsersTable.username.lowerCase() eq raw.lowercase() }
                    .singleOrNull()
                existing != null && existing[UsersTable.id].value != currentUserId
            }

            call.respond(
                HttpStatusCode.OK,
                CheckUsernameResponse(
                    username = raw.lowercase(),
                    available = !taken,
                    reason = if (taken) "Username @$raw is already taken." else null,
                ),
            )
        }

        post("/signup") {
            val req = call.receive<SignUpRequest>()
            if (!req.privacyPolicyAccepted) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiErrorResponse(
                        "privacy_policy_required",
                        "You must read and agree to the OpenWord Privacy Policy to create an account.",
                    ),
                )
                return@post
            }

            val email = req.email.trim().lowercase()
            if (!PasswordValidator.isValidEmail(email)) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiErrorResponse("invalid_email", "Please enter a valid email address."),
                )
                return@post
            }

            val pwError = PasswordValidator.validatePassword(req.password)
            if (pwError != null) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiErrorResponse("weak_password", pwError),
                )
                return@post
            }

            val existing = transaction {
                UsersTable.selectAll().where { UsersTable.email.lowerCase() eq email }.count() > 0
            }
            if (existing) {
                call.respond(
                    HttpStatusCode.Conflict,
                    ApiErrorResponse("email_exists", "An OpenWord account already exists for this email."),
                )
                return@post
            }

            val hash = BCrypt.hashpw(req.password, BCrypt.gensalt(12))
            val initialDisplayName = req.displayName?.trim()?.takeIf { it.isNotBlank() }
                ?: email.substringBefore("@").replaceFirstChar { it.uppercase() }.take(32)
            val tempUsername = "learner_${UUID.randomUUID().toString().replace("-", "").take(10)}"
            val assignedRole = if (
                envConfig.adminEmail.isNotBlank() && email.equals(envConfig.adminEmail.trim(), ignoreCase = true)
            ) {
                "admin"
            } else {
                "user"
            }
            val tz = StreakService.resolveZone(req.timezone).id

            val now = OffsetDateTime.now()
            val userId = transaction {
                UsersTable.insertAndGetId {
                    it[UsersTable.email] = email
                    it[passwordHash] = hash
                    it[displayName] = initialDisplayName
                    it[username] = tempUsername
                    it[role] = assignedRole
                    it[timezone] = tz
                    it[onboardingCompleted] = false
                    it[privacyPolicyAcceptedAt] = now
                    it[privacyPolicyVersion] = req.privacyPolicyVersion.trim().ifBlank { "1.0" }.take(20)
                }.value
            }

            emailScope.launch {
                brevoEmailService.sendWelcomeEmail(
                    userId = userId,
                    toEmail = email,
                    displayName = initialDisplayName,
                    username = tempUsername,
                )
            }

            val token = jwtService.generateSessionToken(userId, email, assignedRole)
            val snapshot = fetchUserSnapshot(userId)!!
            call.respond(
                HttpStatusCode.Created,
                AuthResponse(
                    token = token,
                    user = snapshot.first,
                    enrollments = snapshot.second,
                    activeEnrollment = snapshot.third,
                ),
            )
        }

        post("/login") {
            val req = call.receive<LoginRequest>()
            val email = req.email.trim().lowercase()
            if (email.isBlank() || req.password.isBlank()) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiErrorResponse("invalid_credentials", "Email and password are required."),
                )
                return@post
            }

            val userRow = transaction {
                UsersTable.selectAll().where { UsersTable.email.lowerCase() eq email }.singleOrNull()
            }

            if (userRow == null || !BCrypt.checkpw(req.password, userRow[UsersTable.passwordHash])) {
                call.respond(
                    HttpStatusCode.Unauthorized,
                    ApiErrorResponse("invalid_credentials", "Invalid email or password."),
                )
                return@post
            }

            if (userRow[UsersTable.deletedAt] != null) {
                call.respond(
                    HttpStatusCode.Forbidden,
                    ApiErrorResponse(
                        "account_deactivated",
                        "This account has been deactivated. Please contact support or an admin to restore it.",
                    ),
                )
                return@post
            }

            val userId = userRow[UsersTable.id].value
            val syncedRole = if (
                envConfig.adminEmail.isNotBlank() && email.equals(envConfig.adminEmail.trim(), ignoreCase = true)
            ) {
                "admin"
            } else {
                userRow[UsersTable.role]
            }

            transaction {
                UsersTable.update({ UsersTable.id eq userId }) {
                    if (syncedRole != userRow[UsersTable.role]) {
                        it[role] = syncedRole
                    }
                    if (!req.timezone.isNullOrBlank()) {
                        it[timezone] = StreakService.resolveZone(req.timezone).id
                    }
                    it[updatedAt] = OffsetDateTime.now()
                }
            }

            val token = jwtService.generateSessionToken(userId, email, syncedRole)
            val snapshot = fetchUserSnapshot(userId)!!
            call.respond(
                HttpStatusCode.OK,
                AuthResponse(
                    token = token,
                    user = snapshot.first,
                    enrollments = snapshot.second,
                    activeEnrollment = snapshot.third,
                ),
            )
        }

        post("/forgot-password/request-otp") {
            val req = call.receive<RequestOtpRequest>()
            val email = req.email.trim().lowercase()
            if (!PasswordValidator.isValidEmail(email)) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiErrorResponse("invalid_email", "Please enter a valid email address."),
                )
                return@post
            }

            val userRow = transaction {
                UsersTable.selectAll().where { UsersTable.email.lowerCase() eq email }.singleOrNull()
            }

            if (userRow != null) {
                val userId = userRow[UsersTable.id].value
                val displayName = userRow[UsersTable.displayName]
                val otpCode = (secureRandom.nextInt(900_000) + 100_000).toString()
                val otpHash = BCrypt.hashpw(otpCode, BCrypt.gensalt(10))
                val now = OffsetDateTime.now()

                transaction {
                    // Invalidate prior unused OTPs
                    PasswordResetOtpsTable.update({
                        (PasswordResetOtpsTable.userId eq userId) and PasswordResetOtpsTable.usedAt.isNull()
                    }) {
                        it[usedAt] = now
                    }
                    PasswordResetOtpsTable.insert {
                        it[PasswordResetOtpsTable.userId] = userId
                        it[PasswordResetOtpsTable.email] = email
                        it[PasswordResetOtpsTable.otpHash] = otpHash
                        it[attempts] = 0
                        it[expiresAt] = now.plusMinutes(15)
                    }
                }

                emailScope.launch {
                    brevoEmailService.sendPasswordResetOtpEmail(
                        userId = userId,
                        toEmail = email,
                        displayName = displayName,
                        otpCode = otpCode,
                    )
                }
            }

            call.respond(
                HttpStatusCode.OK,
                ApiMessageResponse(
                    success = true,
                    message = "If an OpenWord account exists for $email, a 6-digit verification code has been sent.",
                ),
            )
        }

        post("/forgot-password/verify-otp") {
            val req = call.receive<VerifyOtpRequest>()
            val email = req.email.trim().lowercase()
            val otp = req.otp.trim()

            if (!Regex("^\\d{6}$").matches(otp)) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiErrorResponse("invalid_otp", "Please enter the 6-digit verification code."),
                )
                return@post
            }

            val now = OffsetDateTime.now()
            val otpRow = transaction {
                PasswordResetOtpsTable
                    .selectAll()
                    .where {
                        (PasswordResetOtpsTable.email eq email) and PasswordResetOtpsTable.usedAt.isNull()
                    }
                    .orderBy(PasswordResetOtpsTable.createdAt, SortOrder.DESC)
                    .firstOrNull()
            }

            if (otpRow == null) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiErrorResponse("otp_not_found", "No active verification code found. Please request a new code."),
                )
                return@post
            }

            val otpId = otpRow[PasswordResetOtpsTable.id].value
            val attempts = otpRow[PasswordResetOtpsTable.attempts]
            val expiresAt = otpRow[PasswordResetOtpsTable.expiresAt]

            if (now.isAfter(expiresAt)) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiErrorResponse("otp_expired", "This verification code has expired. Please request a new one."),
                )
                return@post
            }

            if (attempts >= 5) {
                call.respond(
                    HttpStatusCode.TooManyRequests,
                    ApiErrorResponse("otp_attempts_exceeded", "Maximum 5 verification attempts reached. Request a new code."),
                )
                return@post
            }

            val matches = BCrypt.checkpw(otp, otpRow[PasswordResetOtpsTable.otpHash])
            if (!matches) {
                transaction {
                    PasswordResetOtpsTable.update({ PasswordResetOtpsTable.id eq otpId }) {
                        it[PasswordResetOtpsTable.attempts] = attempts + 1
                    }
                }
                val remaining = (4 - attempts).coerceAtLeast(0)
                call.respond(
                    HttpStatusCode.Unauthorized,
                    ApiErrorResponse(
                        "otp_mismatch",
                        "Incorrect verification code. $remaining attempt(s) remaining.",
                    ),
                )
                return@post
            }

            val resetToken = jwtService.generateResetToken(
                userId = otpRow[PasswordResetOtpsTable.userId].value,
                otpId = otpId,
                email = email,
            )

            call.respond(
                HttpStatusCode.OK,
                VerifyOtpResponse(verified = true, resetToken = resetToken),
            )
        }

        post("/forgot-password/reset") {
            val req = call.receive<ResetPasswordRequest>()
            val decoded = jwtService.verifyResetToken(req.resetToken)
            if (decoded == null) {
                call.respond(
                    HttpStatusCode.Unauthorized,
                    ApiErrorResponse("invalid_reset_token", "Reset session expired. Please verify your code again."),
                )
                return@post
            }

            val pwError = PasswordValidator.validatePassword(req.newPassword)
            if (pwError != null) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiErrorResponse("weak_password", pwError),
                )
                return@post
            }

            val userId = UUID.fromString(decoded.getClaim("userId").asString())
            val otpId = UUID.fromString(decoded.getClaim("otpId").asString())
            val newHash = BCrypt.hashpw(req.newPassword, BCrypt.gensalt(12))
            val now = OffsetDateTime.now()

            val updated = transaction {
                val otpRow = PasswordResetOtpsTable
                    .selectAll()
                    .where {
                        (PasswordResetOtpsTable.id eq otpId) and PasswordResetOtpsTable.usedAt.isNull()
                    }
                    .singleOrNull() ?: return@transaction false

                UsersTable.update({ UsersTable.id eq userId }) {
                    it[passwordHash] = newHash
                    it[updatedAt] = now
                }
                PasswordResetOtpsTable.update({ PasswordResetOtpsTable.id eq otpRow[PasswordResetOtpsTable.id].value }) {
                    it[usedAt] = now
                }
                true
            }

            if (!updated) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiErrorResponse("otp_already_used", "This reset token has already been used."),
                )
                return@post
            }

            call.respond(
                HttpStatusCode.OK,
                ApiMessageResponse(success = true, message = "Your password has been updated. You can now log in."),
            )
        }

        authenticate("auth-jwt") {
            get("/me") {
                val userId = call.authenticatedUserId()
                    ?: return@get call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Invalid token"))

                val snapshot = fetchUserSnapshot(userId)
                    ?: return@get call.respond(HttpStatusCode.NotFound, ApiErrorResponse("user_not_found", "User not found"))

                call.respond(
                    HttpStatusCode.OK,
                    AuthResponse(
                        token = "",
                        user = snapshot.first,
                        enrollments = snapshot.second,
                        activeEnrollment = snapshot.third,
                    ),
                )
            }
        }
    }

    authenticate("auth-jwt") {
        post("/api/onboarding/complete") {
            val userId = call.authenticatedUserId()
                ?: return@post call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Unauthorized"))

            val req = call.receive<CompleteOnboardingRequest>()
            val displayName = req.displayName.trim()
            if (displayName.length < 2 || displayName.length > 40) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiErrorResponse("invalid_display_name", "Display name must be 2–40 characters."),
                )
                return@post
            }

            val username = req.username.trim().lowercase()
            val usernameErr = PasswordValidator.validateUsername(username)
            if (usernameErr != null) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiErrorResponse("invalid_username", usernameErr),
                )
                return@post
            }

            val difficulty = req.difficulty.trim().lowercase()
            if (difficulty !in setOf("beginner", "intermediate", "advanced", "fluent")) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiErrorResponse("invalid_difficulty", "Difficulty must be beginner, intermediate, advanced, or fluent."),
                )
                return@post
            }

            val avatarUrl = req.avatarUrl?.trim()?.takeIf { it.isNotBlank() }
            if (avatarUrl != null && avatarUrl.length > 600_000) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ApiErrorResponse("avatar_too_large", "Profile photo is too large. Please pick a smaller image."),
                )
                return@post
            }

            val usernameTaken = transaction {
                val existing = UsersTable
                    .selectAll()
                    .where { UsersTable.username.lowerCase() eq username }
                    .singleOrNull()
                existing != null && existing[UsersTable.id].value != userId
            }
            if (usernameTaken) {
                call.respond(
                    HttpStatusCode.Conflict,
                    ApiErrorResponse("username_taken", "Username @$username is already taken."),
                )
                return@post
            }

            val langRow = transaction {
                LanguagesTable.selectAll().where { LanguagesTable.code eq req.languageCode.trim().lowercase() }.singleOrNull()
            } ?: return@post call.respond(
                HttpStatusCode.BadRequest,
                ApiErrorResponse("invalid_language", "Unsupported language code: ${req.languageCode}"),
            )

            val langId = langRow[LanguagesTable.id].value
            val langName = langRow[LanguagesTable.name]

            val enrollmentId = transaction {
                UsersTable.update({ UsersTable.id eq userId }) {
                    it[UsersTable.displayName] = displayName
                    it[UsersTable.username] = username
                    if (avatarUrl != null) it[UsersTable.avatarUrl] = avatarUrl
                    if (!req.timezone.isNullOrBlank()) {
                        it[UsersTable.timezone] = StreakService.resolveZone(req.timezone).id
                    }
                    it[UsersTable.onboardingCompleted] = true
                    it[UsersTable.updatedAt] = OffsetDateTime.now()
                }

                // Deactivate previous enrollments if any
                UserLanguageEnrollmentsTable.update({ UserLanguageEnrollmentsTable.userId eq userId }) {
                    it[isActive] = false
                }

                val existingEnrollment = UserLanguageEnrollmentsTable
                    .selectAll()
                    .where {
                        (UserLanguageEnrollmentsTable.userId eq userId) and
                            (UserLanguageEnrollmentsTable.languageId eq langId)
                    }
                    .singleOrNull()

                if (existingEnrollment != null) {
                    val eid = existingEnrollment[UserLanguageEnrollmentsTable.id].value
                    UserLanguageEnrollmentsTable.update({ UserLanguageEnrollmentsTable.id eq eid }) {
                        it[isActive] = true
                    }
                    eid to false
                } else {
                    val eid = UserLanguageEnrollmentsTable.insertAndGetId {
                        it[UserLanguageEnrollmentsTable.userId] = userId
                        it[UserLanguageEnrollmentsTable.languageId] = langId
                        it[UserLanguageEnrollmentsTable.difficulty] = difficulty
                        it[currentChapterNumber] = 1
                        it[currentLessonNumber] = 1
                        it[totalChaptersUnlocked] = 500
                        it[languageXp] = 0
                        it[isActive] = true
                    }.value
                    eid to true
                }
            }

            if (enrollmentId.second) {
                CurriculumPlannerService.generateChaptersForEnrollment(
                    enrollmentId = enrollmentId.first,
                    languageId = langId,
                    languageName = langName,
                    difficulty = difficulty,
                    startChapter = 1,
                    endChapter = 500,
                )
            }

            val snapshot = fetchUserSnapshot(userId)!!
            call.respond(
                HttpStatusCode.OK,
                AuthResponse(
                    token = "",
                    user = snapshot.first,
                    enrollments = snapshot.second,
                    activeEnrollment = snapshot.third,
                ),
            )
        }
    }
}
