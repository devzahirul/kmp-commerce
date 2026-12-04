package io.github.devzahirul.commerce.core.common

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Abstracted so tests get deterministic ids (e.g. idempotency keys) without global state. */
fun interface IdGenerator {
    fun newId(): String

    companion object {
        @OptIn(ExperimentalUuidApi::class)
        val Random: IdGenerator = IdGenerator { Uuid.random().toString() }
    }
}
