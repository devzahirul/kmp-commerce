package io.github.devzahirul.commerce.android

import android.app.Application
import io.github.devzahirul.commerce.shared.di.AppConfig
import io.github.devzahirul.commerce.shared.di.initKoin
import org.koin.android.ext.koin.androidContext

class CommerceApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initKoin(AppConfig(enableNetworkLogging = BuildConfig.DEBUG)) { androidContext(this@CommerceApplication) }
    }
}
