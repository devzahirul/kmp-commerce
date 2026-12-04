package io.github.devzahirul.commerce.core.database

import app.cash.sqldelight.db.SqlDriver

const val DATABASE_NAME = "commerce.db"

/** Platform-specific driver creation lives behind this seam; everything else is common code. */
fun interface SqlDriverFactory {
    fun create(): SqlDriver
}

fun createDatabase(factory: SqlDriverFactory): CommerceDatabase = CommerceDatabase(factory.create())
