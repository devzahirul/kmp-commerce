package io.github.devzahirul.commerce.shared

import androidx.compose.ui.window.ComposeUIViewController
import io.github.devzahirul.commerce.shared.di.initKoin
import platform.UIKit.UIViewController

private var koinStarted = false

/** Called from SwiftUI (`ContentView.swift`). Starts DI exactly once per process. */
@Suppress("FunctionName", "unused")
fun MainViewController(): UIViewController {
    if (!koinStarted) {
        initKoin()
        koinStarted = true
    }
    return ComposeUIViewController { App() }
}
