package io.github.devzahirul.commerce.shared

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.devzahirul.commerce.shared.di.initKoin

fun main() {
    initKoin()
    application {
        Window(onCloseRequest = ::exitApplication, title = "KMP Commerce", state = rememberWindowState(width = 480.dp, height = 900.dp)) {
            App()
        }
    }
}
