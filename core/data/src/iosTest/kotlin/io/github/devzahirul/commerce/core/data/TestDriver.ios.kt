package io.github.devzahirul.commerce.core.data

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.inMemoryDriver
import io.github.devzahirul.commerce.core.database.CommerceDatabase

actual fun inMemorySqlDriver(): SqlDriver = inMemoryDriver(CommerceDatabase.Schema)
