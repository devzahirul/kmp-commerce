package io.github.devzahirul.commerce.core.testing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

/**
 * Runs a ViewModel test with `Dispatchers.Main` replaced by a test dispatcher.
 *
 * `viewModelScope` uses `Dispatchers.Main`, which does not exist in unit tests. Swapping in a
 * [StandardTestDispatcher] that shares the [runTest] scheduler means all coroutines run on
 * virtual time: `delay(300)` debounces complete instantly and deterministically, and the test
 * controls exactly when queued work runs (`runCurrent()`, `advanceUntilIdle()`).
 *
 * A function rather than a JUnit rule/base class: works on every KMP target and composes.
 */
fun runViewModelTest(
    dispatcher: TestDispatcher = StandardTestDispatcher(),
    testBody: suspend TestScope.() -> Unit,
) {
    Dispatchers.setMain(dispatcher)
    try {
        runTest(dispatcher) { testBody() }
    } finally {
        Dispatchers.resetMain()
    }
}
