package com.openword.backend.db

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.ReferenceOption
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.javatime.CurrentTimestampWithTimeZone
import org.jetbrains.exposed.sql.javatime.date
import org.jetbrains.exposed.sql.javatime.timestampWithTimeZone
import org.jetbrains.exposed.sql.json.jsonb

private val jsonFormat = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

object SchemaMigrationsTable : Table("schema_migrations") {
    val id = varchar("id", 100)
    val appliedAt = timestampWithTimeZone("applied_at").defaultExpression(CurrentTimestampWithTimeZone)
    override val primaryKey = PrimaryKey(id)
}

object UsersTable : UUIDTable("users") {
    val email = text("email").uniqueIndex("idx_users_email")
    val passwordHash = text("password_hash")
    val displayName = text("display_name")
    val username = text("username").uniqueIndex("idx_users_username")
    val avatarUrl = text("avatar_url").nullable()
    val avatarObjectKey = varchar("avatar_object_key", 512).nullable()
    val role = varchar("role", 20).default("user")
    val timezone = varchar("timezone", 64).default("UTC")
    val currentStreak = integer("current_streak").default(0)
    val longestStreak = integer("longest_streak").default(0)
    val currentPerfectStreak = integer("current_perfect_streak").default(0)
    val bestPerfectStreak = integer("best_perfect_streak").default(0)
    val bestAnswerStreak = integer("best_answer_streak").default(0)
    val lastLessonCompletedDate = date("last_lesson_completed_date").nullable()
    val totalXp = integer("total_xp").default(0)
    val onboardingCompleted = bool("onboarding_completed").default(false)
    val privacyPolicyAcceptedAt = timestampWithTimeZone("privacy_policy_accepted_at")
        .defaultExpression(CurrentTimestampWithTimeZone)
    val privacyPolicyVersion = varchar("privacy_policy_version", 20).default("1.0")
    val fcmToken = text("fcm_token").nullable()
    val deletedAt = timestampWithTimeZone("deleted_at").nullable()
    val createdAt = timestampWithTimeZone("created_at").defaultExpression(CurrentTimestampWithTimeZone)
    val updatedAt = timestampWithTimeZone("updated_at").defaultExpression(CurrentTimestampWithTimeZone)
}

object PasswordResetOtpsTable : UUIDTable("password_reset_otps") {
    val userId = reference("user_id", UsersTable, onDelete = ReferenceOption.CASCADE)
    val email = text("email").index("idx_otp_email")
    val otpHash = text("otp_hash")
    val attempts = integer("attempts").default(0)
    val expiresAt = timestampWithTimeZone("expires_at")
    val usedAt = timestampWithTimeZone("used_at").nullable()
    val createdAt = timestampWithTimeZone("created_at").defaultExpression(CurrentTimestampWithTimeZone)
}

object LanguagesTable : UUIDTable("languages") {
    val code = varchar("code", 10).uniqueIndex("idx_languages_code")
    val name = text("name")
    val nativeName = text("native_name")
    val isRtl = bool("is_rtl").default(false)
    val ttsLocale = varchar("tts_locale", 20)
    val description = text("description")
}

object UserLanguageEnrollmentsTable : UUIDTable("user_language_enrollments") {
    val userId = reference("user_id", UsersTable, onDelete = ReferenceOption.CASCADE)
    val languageId = reference("language_id", LanguagesTable, onDelete = ReferenceOption.CASCADE)
    val difficulty = varchar("difficulty", 20)
    val currentChapterNumber = integer("current_chapter_number").default(1)
    val currentLessonNumber = integer("current_lesson_number").default(1)
    val totalChaptersUnlocked = integer("total_chapters_unlocked").default(500)
    val languageXp = integer("language_xp").default(0)
    val isActive = bool("is_active").default(true)
    val introducedVocabJson = jsonb(
        "introduced_vocab_json",
        jsonFormat,
        ListSerializer(String.serializer()),
    ).default(emptyList())
    val createdAt = timestampWithTimeZone("created_at").defaultExpression(CurrentTimestampWithTimeZone)

    init {
        uniqueIndex("uq_enrollment_user_language", userId, languageId)
        index("idx_enrollment_user_active", false, userId, isActive)
    }
}

object ChaptersTable : UUIDTable("chapters") {
    val enrollmentId = reference("enrollment_id", UserLanguageEnrollmentsTable, onDelete = ReferenceOption.CASCADE)
    val languageId = reference("language_id", LanguagesTable, onDelete = ReferenceOption.CASCADE)
    val chapterNumber = integer("chapter_number")
    val title = text("title")
    val description = text("description")
    val chapterType = varchar("chapter_type", 20) // "standard" | "grammar"
    val difficultyTier = varchar("difficulty_tier", 20)
    val cefrLevel = varchar("cefr_level", 16)
    val targetWordCountRange = varchar("target_word_count_range", 32).default("3-5 words")
    val isCompleted = bool("is_completed").default(false)
    val lessonsCompletedCount = integer("lessons_completed_count").default(0)
    val totalQuestionsAnswered = integer("total_questions_answered").default(0)
    val totalCorrectFirstTry = integer("total_correct_first_try").default(0)
    val guidebookJson = jsonb("guidebook_json", jsonFormat, JsonElement.serializer()).nullable()
    val syllabusMetadata = jsonb("syllabus_metadata", jsonFormat, JsonElement.serializer()).nullable()
    val createdAt = timestampWithTimeZone("created_at").defaultExpression(CurrentTimestampWithTimeZone)

    init {
        uniqueIndex("uq_chapter_enrollment_num", enrollmentId, chapterNumber)
        index("idx_chapters_enrollment_completed", false, enrollmentId, isCompleted)
    }
}

object LessonsTable : UUIDTable("lessons") {
    val chapterId = reference("chapter_id", ChaptersTable, onDelete = ReferenceOption.CASCADE)
    val sectionNumber = integer("section_number") // 1..3
    val lessonNumber = integer("lesson_number") // 1..15
    val title = text("title")
    val focusArea = text("focus_area")
    val lessonArchetype = varchar("lesson_archetype", 40).default("MIXED_PRACTICE")
    val microTopic = text("micro_topic").default("")
    val targetVocabJson = jsonb("target_vocab_json", jsonFormat, ListSerializer(String.serializer())).default(emptyList())
    val cacheSchemaVersion = integer("cache_schema_version").default(1)
    val exercisesJson = jsonb("exercises_json", jsonFormat, JsonElement.serializer()).nullable()
    val isCompleted = bool("is_completed").default(false)
    val bestAccuracy = integer("best_accuracy").default(0)
    val completedAt = timestampWithTimeZone("completed_at").nullable()

    init {
        uniqueIndex("uq_lesson_chapter_num", chapterId, lessonNumber)
    }
}

object LessonCacheTable : UUIDTable("lesson_cache") {
    val cacheSchemaVersion = integer("cache_schema_version").default(1)
    val languageCode = varchar("language_code", 10)
    val difficultyTier = varchar("difficulty_tier", 20)
    val cefrBand = varchar("cefr_band", 20).default("Pre-A1")
    val chapterNumber = integer("chapter_number")
    val chapterType = varchar("chapter_type", 20)
    val lessonNumber = integer("lesson_number")
    val lessonArchetype = varchar("lesson_archetype", 40).default("MIXED_PRACTICE")
    val exercisesJson = jsonb("exercises_json", jsonFormat, JsonElement.serializer())
    val createdAt = timestampWithTimeZone("created_at").defaultExpression(CurrentTimestampWithTimeZone)

    init {
        uniqueIndex(
            "uq_lesson_cache_v3_key",
            cacheSchemaVersion,
            languageCode,
            difficultyTier,
            cefrBand,
            chapterNumber,
            chapterType,
            lessonNumber,
            lessonArchetype,
        )
    }
}

object UnitBlueprintsTable : UUIDTable("unit_blueprints") {
    val cacheSchemaVersion = integer("cache_schema_version").default(3)
    val languageCode = varchar("language_code", 10)
    val difficultyTier = varchar("difficulty_tier", 20)
    val blockStartChapter = integer("block_start_chapter")
    val blockEndChapter = integer("block_end_chapter")
    val blueprintJson = jsonb("blueprint_json", jsonFormat, JsonElement.serializer())
    val createdAt = timestampWithTimeZone("created_at").defaultExpression(CurrentTimestampWithTimeZone)

    init {
        uniqueIndex(
            "uq_unit_blueprint_block",
            cacheSchemaVersion,
            languageCode,
            difficultyTier,
            blockStartChapter,
        )
    }
}

object UserMistakesTable : UUIDTable("user_mistakes") {
    val userId = reference("user_id", UsersTable, onDelete = ReferenceOption.CASCADE)
    val languageId = reference("language_id", LanguagesTable, onDelete = ReferenceOption.CASCADE)
    val promptText = text("prompt_text")
    val correctAnswer = text("correct_answer")
    val grammarNote = text("grammar_note").nullable()
    val mastered = bool("mastered").default(false)
    val deletedAt = timestampWithTimeZone("deleted_at").nullable()
    val createdAt = timestampWithTimeZone("created_at").defaultExpression(CurrentTimestampWithTimeZone)

    init {
        index("idx_mistakes_user_lang", false, userId, languageId, mastered)
    }
}

object DifficultyChangeRequestsTable : UUIDTable("difficulty_change_requests") {
    val userId = reference("user_id", UsersTable, onDelete = ReferenceOption.CASCADE)
    val enrollmentId = reference("enrollment_id", UserLanguageEnrollmentsTable, onDelete = ReferenceOption.CASCADE)
    val languageId = reference("language_id", LanguagesTable, onDelete = ReferenceOption.CASCADE)
    val currentDifficulty = varchar("current_difficulty", 20)
    val requestedDifficulty = varchar("requested_difficulty", 20)
    val currentChapterAtRequest = integer("current_chapter_at_request")
    val reason = text("reason").nullable()
    val status = varchar("status", 20).default("pending") // "pending" | "approved" | "rejected"
    val adminNote = text("admin_note").nullable()
    val reviewedBy = reference("reviewed_by", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val reviewedAt = timestampWithTimeZone("reviewed_at").nullable()
    val deletedAt = timestampWithTimeZone("deleted_at").nullable()
    val createdAt = timestampWithTimeZone("created_at").defaultExpression(CurrentTimestampWithTimeZone)

    init {
        index("idx_diff_requests_status", false, status, createdAt)
    }
}

object EmailLogsTable : UUIDTable("email_logs") {
    val userId = reference("user_id", UsersTable, onDelete = ReferenceOption.CASCADE)
    val emailType = varchar("email_type", 30) // "welcome" | "otp_reset" | "streak_reminder" | "difficulty_approved"
    val sentDate = date("sent_date")
    val status = varchar("status", 30)
    val createdAt = timestampWithTimeZone("created_at").defaultExpression(CurrentTimestampWithTimeZone)

    init {
        index("idx_email_logs_dedup", false, userId, emailType, sentDate)
    }
}

object FriendInvitesTable : UUIDTable("friend_invites") {
    val senderId = reference("sender_id", UsersTable, onDelete = ReferenceOption.CASCADE)
    val inviteCode = varchar("invite_code", 40).uniqueIndex("idx_friend_invite_code")
    val status = varchar("status", 20).default("pending")
    val createdAt = timestampWithTimeZone("created_at").defaultExpression(CurrentTimestampWithTimeZone)
}

object SupportMessagesTable : UUIDTable("support_messages") {
    val userId = reference("user_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val name = text("name")
    val email = text("email")
    val subject = text("subject")
    val message = text("message")
    val createdAt = timestampWithTimeZone("created_at").defaultExpression(CurrentTimestampWithTimeZone)
}

val ALL_TABLES = arrayOf(
    SchemaMigrationsTable,
    UsersTable,
    PasswordResetOtpsTable,
    LanguagesTable,
    UserLanguageEnrollmentsTable,
    ChaptersTable,
    LessonsTable,
    LessonCacheTable,
    UnitBlueprintsTable,
    UserMistakesTable,
    DifficultyChangeRequestsTable,
    EmailLogsTable,
    FriendInvitesTable,
    SupportMessagesTable,
)
