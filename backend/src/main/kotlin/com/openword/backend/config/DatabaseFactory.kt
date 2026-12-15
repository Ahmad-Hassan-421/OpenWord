package com.openword.backend.config

import com.openword.backend.db.ALL_TABLES
import com.openword.backend.db.ChaptersTable
import com.openword.backend.db.SchemaMigrationsTable
import com.openword.backend.db.SeedData
import com.openword.backend.models.CACHE_SCHEMA_VERSION
import com.openword.backend.services.CurriculumPlannerService
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insertIgnore
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.TransactionManager
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import org.slf4j.LoggerFactory
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class DbHealthStatus(
    val connected: Boolean,
    val status: String,
    val message: String,
    val languageCount: Int = 0,
)

object DatabaseFactory {
    private val logger = LoggerFactory.getLogger(DatabaseFactory::class.java)

    @Volatile
    private var dataSource: HikariDataSource? = null

    @Volatile
    private var initError: String? = null

    fun init(config: EnvConfig) {
        if (!config.isDatabaseConfigured) {
            initError = "DATABASE_URL is not configured in backend/.env"
            logger.warn("Skipping database initialization: {}", initError)
            return
        }

        try {
            val jdbcParams = resolveJdbcConnection(
                rawUrl = config.databaseUrl,
                overrideUser = config.databaseUser,
                overridePass = config.databasePassword,
            )

            val hikariConfig = HikariConfig().apply {
                jdbcUrl = jdbcParams.jdbcUrl
                driverClassName = "org.postgresql.Driver"
                if (jdbcParams.username.isNotBlank()) username = jdbcParams.username
                if (jdbcParams.password.isNotBlank()) password = jdbcParams.password
                maximumPoolSize = 5
                minimumIdle = 1
                idleTimeout = 30_000
                connectionTimeout = 10_000
                maxLifetime = 1_800_000
                isAutoCommit = false
                transactionIsolation = "TRANSACTION_REPEATABLE_READ"
                validate()
            }

            val ds = HikariDataSource(hikariConfig)
            Database.connect(ds)

            try {
                transaction {
                    SchemaUtils.createMissingTablesAndColumns(SchemaMigrationsTable)

                    val v2Applied = SchemaMigrationsTable
                        .selectAll()
                        .where { SchemaMigrationsTable.id eq "v2_clean_slate_001" }
                        .count() > 0

                    if (!v2Applied) {
                        logger.warn("Applying OpenWord v2.0 clean-slate migration (wiping test users, preserving languages & lesson_cache)...")
                        val tm = TransactionManager.current()
                        var usersTableExists = false
                        tm.exec("SELECT to_regclass('public.users') IS NOT NULL") { rs ->
                            if (rs.next()) usersTableExists = rs.getBoolean(1)
                        }
                        if (usersTableExists) {
                            tm.exec("TRUNCATE TABLE users CASCADE;")
                            tm.exec("ALTER TABLE users DROP COLUMN IF EXISTS hearts;")
                            tm.exec("ALTER TABLE users DROP COLUMN IF EXISTS hearts_updated_at;")
                        }
                        SchemaUtils.createMissingTablesAndColumns(*ALL_TABLES)
                        SchemaMigrationsTable.insertIgnore {
                            it[id] = "v2_clean_slate_001"
                        }
                        logger.info("OpenWord v2.0 clean-slate migration applied successfully.")
                    } else {
                        val v4Applied = SchemaMigrationsTable
                            .selectAll()
                            .where { SchemaMigrationsTable.id eq "v4_curriculum_schema_004" }
                            .count() > 0

                        if (!v4Applied) {
                            logger.info("Applying OpenWord v4 curriculum & anti-duplicate migration (CACHE_SCHEMA_VERSION={})...", CACHE_SCHEMA_VERSION)
                            val tm = TransactionManager.current()
                            // Drop legacy unique cache constraints/indexes first and add columns with explicit SQL defaults
                            // BEFORE SchemaUtils inspects constraints.
                            tm.exec("ALTER TABLE lesson_cache DROP CONSTRAINT IF EXISTS uq_lesson_cache_key;")
                            tm.exec("ALTER TABLE lesson_cache DROP CONSTRAINT IF EXISTS uq_lesson_cache_v3_key;")
                            tm.exec("DROP INDEX IF EXISTS uq_lesson_cache_key;")
                            tm.exec("DROP INDEX IF EXISTS uq_lesson_cache_v3_key;")
                            tm.exec("ALTER TABLE chapters ALTER COLUMN cefr_level TYPE VARCHAR(16);")
                            tm.exec("ALTER TABLE chapters ADD COLUMN IF NOT EXISTS target_word_count_range VARCHAR(32) NOT NULL DEFAULT '1-3 words';")
                            tm.exec("ALTER TABLE chapters ADD COLUMN IF NOT EXISTS syllabus_metadata JSONB;")
                            tm.exec("ALTER TABLE lessons ADD COLUMN IF NOT EXISTS lesson_archetype VARCHAR(40) NOT NULL DEFAULT 'MIXED_PRACTICE';")
                            tm.exec("ALTER TABLE lessons ADD COLUMN IF NOT EXISTS micro_topic TEXT NOT NULL DEFAULT '';")
                            tm.exec("ALTER TABLE lessons ADD COLUMN IF NOT EXISTS target_vocab_json JSONB NOT NULL DEFAULT '[]'::jsonb;")
                            tm.exec("ALTER TABLE lessons ADD COLUMN IF NOT EXISTS cache_schema_version INTEGER NOT NULL DEFAULT 1;")
                            tm.exec("ALTER TABLE lesson_cache ADD COLUMN IF NOT EXISTS cache_schema_version INTEGER NOT NULL DEFAULT 1;")
                            tm.exec("ALTER TABLE lesson_cache ADD COLUMN IF NOT EXISTS cefr_band VARCHAR(20) NOT NULL DEFAULT 'Pre-A1';")
                            tm.exec("ALTER TABLE lesson_cache ADD COLUMN IF NOT EXISTS lesson_archetype VARCHAR(40) NOT NULL DEFAULT 'MIXED_PRACTICE';")
                            tm.exec("ALTER TABLE user_language_enrollments ADD COLUMN IF NOT EXISTS introduced_vocab_json JSONB NOT NULL DEFAULT '[]'::jsonb;")

                            // Clear stale cached fallback / pre-v4 lessons while keeping user XP, streaks, and completed flags intact
                            tm.exec("DELETE FROM lesson_cache WHERE cache_schema_version < $CACHE_SCHEMA_VERSION;")
                            var unitBpExists = false
                            tm.exec("SELECT to_regclass('public.unit_blueprints') IS NOT NULL") { rs ->
                                if (rs.next()) unitBpExists = rs.getBoolean(1)
                            }
                            if (unitBpExists) {
                                tm.exec("DELETE FROM unit_blueprints WHERE cache_schema_version < $CACHE_SCHEMA_VERSION;")
                            }
                            tm.exec("UPDATE lessons SET exercises_json = NULL WHERE cache_schema_version < $CACHE_SCHEMA_VERSION;")
                            tm.exec("UPDATE chapters SET syllabus_metadata = NULL WHERE is_completed = FALSE;")
                        }

                        SchemaUtils.createMissingTablesAndColumns(*ALL_TABLES)

                        if (!v4Applied) {
                            // Refresh uncompleted chapter CEFR bands and word-count targets onto the smooth Pre-A1 -> C1 ramp
                            val pendingChapters = ChaptersTable.selectAll()
                                .where { ChaptersTable.isCompleted eq false }
                                .map { row ->
                                    Triple(
                                        row[ChaptersTable.id].value,
                                        row[ChaptersTable.difficultyTier],
                                        row[ChaptersTable.chapterNumber],
                                    )
                                }
                            pendingChapters.forEach { (cid, diffTier, chNum) ->
                                val newCefr = CurriculumPlannerService.cefrForChapter(diffTier, chNum)
                                val newRange = CurriculumPlannerService.wordCountRangeForChapter(diffTier, chNum)
                                ChaptersTable.update({ (ChaptersTable.id eq cid) and (ChaptersTable.isCompleted eq false) }) {
                                    it[cefrLevel] = newCefr
                                    it[targetWordCountRange] = newRange
                                }
                            }

                            // Backfill distinct 15-lesson titles, archetypes & micro-topics for ALL existing chapters/users
                            CurriculumPlannerService.backfillAllExistingChapterLessons()

                            SchemaMigrationsTable.insertIgnore { it[id] = "v3_curriculum_schema_003" }
                            SchemaMigrationsTable.insertIgnore { it[id] = "v4_curriculum_schema_004" }
                            logger.info("OpenWord v4 curriculum & backfill migration applied successfully.")
                        }

                        val v5Applied = SchemaMigrationsTable
                            .selectAll()
                            .where { SchemaMigrationsTable.id eq "v5_remove_mistakes_and_export_005" }
                            .count() > 0
                        if (!v5Applied) {
                            logger.info("Applying OpenWord v5 cleanup migration (dropping user_mistakes table)...")
                            TransactionManager.current().exec("DROP TABLE IF EXISTS user_mistakes CASCADE;")
                            SchemaMigrationsTable.insertIgnore { it[id] = "v5_remove_mistakes_and_export_005" }
                            logger.info("OpenWord v5 cleanup migration applied successfully.")
                        }
                    }

                    TransactionManager.current().exec(
                        "CREATE UNIQUE INDEX IF NOT EXISTS idx_users_username_lower ON users (LOWER(username));",
                    )
                    SeedData.seedLanguages()
                }
                dataSource = ds
                initError = null
                logger.info("Connected to Neon PostgreSQL and verified all OpenWord v2.1.4 schema tables.")
            } catch (dbEx: Exception) {
                runCatching { ds.close() }
                dataSource = null
                throw dbEx
            }
        } catch (ex: Exception) {
            initError = ex.message ?: "Unknown database initialization error"
            logger.error("Failed to initialize Neon PostgreSQL database: {}", initError, ex)
        }
    }

    fun checkHealth(): DbHealthStatus {
        val ds = dataSource ?: return DbHealthStatus(
            connected = false,
            status = "not_configured",
            message = initError ?: "Database has not been initialized.",
        )

        return try {
            val langCount = transaction {
                var count = 0
                TransactionManager.current().exec("SELECT COUNT(*) FROM languages") { rs ->
                    if (rs.next()) count = rs.getInt(1)
                }
                count
            }
            DbHealthStatus(
                connected = true,
                status = "connected",
                message = "Neon PostgreSQL connection healthy",
                languageCount = langCount,
            )
        } catch (ex: Exception) {
            DbHealthStatus(
                connected = false,
                status = "error",
                message = ex.message ?: "Database health query failed",
            )
        }
    }

    fun close() {
        dataSource?.close()
        dataSource = null
    }

    private data class JdbcParams(
        val jdbcUrl: String,
        val username: String,
        val password: String,
    )

    private fun resolveJdbcConnection(
        rawUrl: String,
        overrideUser: String,
        overridePass: String,
    ): JdbcParams {
        val trimmed = rawUrl.trim()
        if (trimmed.startsWith("jdbc:postgresql://")) {
            return JdbcParams(
                jdbcUrl = trimmed,
                username = overrideUser,
                password = overridePass,
            )
        }

        val normalized = trimmed
            .replaceFirst("postgresql://", "postgres://")
            .let { if (it.startsWith("postgres://")) it else "postgres://$it" }

        val uri = URI(normalized)
        val host = uri.host ?: throw IllegalArgumentException("Invalid DATABASE_URL host")
        val portPart = if (uri.port != -1) ":${uri.port}" else ""
        val path = uri.path?.takeIf { it.isNotBlank() } ?: "/neondb"

        val filteredQuery = uri.rawQuery
            ?.split("&")
            ?.filter { it.isNotBlank() && !it.startsWith("channel_binding=") }
            ?.joinToString("&")
            .orEmpty()

        val finalQuery = when {
            filteredQuery.contains("sslmode=") -> filteredQuery
            filteredQuery.isNotBlank() -> "$filteredQuery&sslmode=require"
            else -> "sslmode=require"
        }

        val userInfoParts = uri.rawUserInfo?.split(":", limit = 2)
        val parsedUser = userInfoParts?.getOrNull(0)?.let {
            URLDecoder.decode(it, StandardCharsets.UTF_8)
        }.orEmpty()
        val parsedPass = userInfoParts?.getOrNull(1)?.let {
            URLDecoder.decode(it, StandardCharsets.UTF_8)
        }.orEmpty()

        val finalUser = parsedUser.ifBlank { overrideUser }
        val finalPass = parsedPass.ifBlank { overridePass }

        return JdbcParams(
            jdbcUrl = "jdbc:postgresql://$host$portPart$path?$finalQuery",
            username = finalUser,
            password = finalPass,
        )
    }
}
