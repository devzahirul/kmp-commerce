package io.github.devzahirul.commerce.core.database

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File
import java.util.Properties
import java.util.UUID

/** Desktop: file database in the user's home; [inMemory] for tests and previews. */
class JvmSqlDriverFactory(private val inMemory: Boolean = false) : SqlDriverFactory {
    override fun create(): SqlDriver {
        val url =
            if (inMemory) {
                // NOT JdbcSqliteDriver.IN_MEMORY: that opens one connection *per thread*, and every
                // connection is a separate empty database. A named shared-cache DB is visible to all
                // threads (Dispatchers.IO hops threads), and the unique name isolates each instance.
                "jdbc:sqlite:file:commerce-${UUID.randomUUID()}?mode=memory&cache=shared"
            } else {
                val dir = File(System.getProperty("user.home"), ".kmp-commerce").apply { mkdirs() }
                "jdbc:sqlite:${File(dir, DATABASE_NAME).absolutePath}"
            }
        // This constructor creates or migrates the schema using PRAGMA user_version.
        return JdbcSqliteDriver(url, Properties(), CommerceDatabase.Schema)
    }
}
