package io.github.devzahirul.commerce.core.database

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File
import java.util.Properties

/** Desktop: file database in the user's home; [inMemory] for tests and previews. */
class JvmSqlDriverFactory(private val inMemory: Boolean = false) : SqlDriverFactory {
    override fun create(): SqlDriver {
        val url = if (inMemory) {
            JdbcSqliteDriver.IN_MEMORY
        } else {
            val dir = File(System.getProperty("user.home"), ".kmp-commerce").apply { mkdirs() }
            "jdbc:sqlite:${File(dir, DATABASE_NAME).absolutePath}"
        }
        // This constructor creates or migrates the schema using PRAGMA user_version.
        return JdbcSqliteDriver(url, Properties(), CommerceDatabase.Schema)
    }
}
