package io.github.devzahirul.commerce.core.database

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver

class AndroidSqlDriverFactory(private val context: Context) : SqlDriverFactory {
    override fun create(): SqlDriver = AndroidSqliteDriver(CommerceDatabase.Schema, context, DATABASE_NAME)
}
