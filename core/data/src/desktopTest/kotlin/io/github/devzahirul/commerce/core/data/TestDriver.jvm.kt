package io.github.devzahirul.commerce.core.data

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.devzahirul.commerce.core.database.CommerceDatabase
import java.util.Properties

actual fun inMemorySqlDriver(): SqlDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties(), CommerceDatabase.Schema)
