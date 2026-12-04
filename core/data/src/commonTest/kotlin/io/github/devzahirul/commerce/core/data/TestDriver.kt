package io.github.devzahirul.commerce.core.data

import app.cash.sqldelight.db.SqlDriver

/** Fresh in-memory database per test: real SQL semantics, zero disk I/O, no shared state. */
expect fun inMemorySqlDriver(): SqlDriver
