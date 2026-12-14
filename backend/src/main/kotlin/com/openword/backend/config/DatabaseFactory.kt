package com.openword.backend.config

import com.openword.backend.db.ALL_TABLES
import com.openword.backend.db.SeedData
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.transactions.TransactionManager
import org.jetbrains.exposed.sql.transactions.transaction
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
            dataSource = ds
            Database.connect(ds)

            transaction {
                SchemaUtils.createMissingTablesAndColumns(*ALL_TABLES)
                TransactionManager.current().exec(
                    "CREATE UNIQUE INDEX IF NOT EXISTS idx_users_username_lower ON users (LOWER(username));",
                )
                SeedData.seedLanguages()
            }

            initError = null
            logger.info("Connected to Neon PostgreSQL and verified all 11 OpenWord schema tables.")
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
