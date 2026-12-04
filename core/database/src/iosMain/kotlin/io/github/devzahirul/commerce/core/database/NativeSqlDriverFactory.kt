package io.github.devzahirul.commerce.core.database

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver

class NativeSqlDriverFactory : SqlDriverFactory {
    override fun create(): SqlDriver = NativeSqliteDriver(CommerceDatabase.Schema, DATABASE_NAME)
}
