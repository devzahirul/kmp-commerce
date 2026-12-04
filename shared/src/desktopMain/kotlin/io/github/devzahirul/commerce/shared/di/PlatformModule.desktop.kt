package io.github.devzahirul.commerce.shared.di

import io.github.devzahirul.commerce.core.database.JvmSqlDriverFactory
import io.github.devzahirul.commerce.core.database.SqlDriverFactory
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.java.Java
import org.koin.dsl.module

actual fun platformModule() =
    module {
        single<SqlDriverFactory> { JvmSqlDriverFactory() }
        single<HttpClientEngine> { Java.create() }
    }
