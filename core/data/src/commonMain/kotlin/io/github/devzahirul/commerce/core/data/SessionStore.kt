package io.github.devzahirul.commerce.core.data

import io.github.devzahirul.commerce.core.model.Session
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Where the session token lives. Deliberately an interface: the current implementation keeps the
 * token in memory (user signs in again after process death), and #20 swaps in Keychain /
 * Android Keystore-backed storage without touching any caller.
 */
interface SessionStore {
    val session: StateFlow<Session?>

    fun save(session: Session)

    fun clear()
}

class InMemorySessionStore : SessionStore {
    private val state = MutableStateFlow<Session?>(null)
    override val session: StateFlow<Session?> = state.asStateFlow()

    override fun save(session: Session) {
        state.value = session
    }

    override fun clear() {
        state.value = null
    }
}
