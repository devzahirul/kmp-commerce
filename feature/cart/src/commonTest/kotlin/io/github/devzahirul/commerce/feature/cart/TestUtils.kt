package io.github.devzahirul.commerce.feature.cart

import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher

/** `stateIn(WhileSubscribed)` only runs while collected; tests that drive actions need a subscriber. */
internal fun TestScope.backgroundCollect(vm: CartViewModel): Job =
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
