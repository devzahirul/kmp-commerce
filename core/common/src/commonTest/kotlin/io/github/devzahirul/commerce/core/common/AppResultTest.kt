package io.github.devzahirul.commerce.core.common

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull

class AppResultTest {
    @Test
    fun `map transforms success only`() {
        assertEquals(AppResult.Success(4), AppResult.Success(2).map { it * 2 })
        val failure: AppResult<Int> = AppResult.Failure(AppError.Network)
        assertEquals(failure, failure.map { it * 2 })
    }

    @Test
    fun `flatMap chains results`() {
        val r = AppResult.Success(2).flatMap { if (it > 1) AppResult.Success("ok") else AppResult.Failure(AppError.Unknown("x")) }
        assertEquals(AppResult.Success("ok"), r)
    }

    @Test
    fun `fold covers both branches`() {
        assertEquals("v=1", AppResult.Success(1).fold(onSuccess = { "v=$it" }, onFailure = { "e" }))
        assertEquals("e", AppResult.Failure(AppError.Unauthorized).fold(onSuccess = { "v" }, onFailure = { "e" }))
    }

    @Test
    fun `getOrNull and errorOrNull`() {
        assertEquals(1, AppResult.Success(1).getOrNull())
        assertNull(AppResult.Failure(AppError.Network).getOrNull())
        assertEquals(AppError.Network, AppResult.Failure(AppError.Network).errorOrNull())
    }

    @Test
    fun `onSuccess and onFailure run side effects`() {
        var seen = ""
        AppResult.Success(1).onSuccess { seen += "s" }.onFailure { seen += "f" }
        AppResult.Failure(AppError.Network).onSuccess { seen += "s" }.onFailure { seen += "f" }
        assertEquals("sf", seen)
    }

    @Test
    fun `runCatchingApp maps thrown exceptions to Unknown`() =
        runTest {
            val r = runCatchingApp<Int> { error("boom") }
            assertIs<AppError.Unknown>(r.errorOrNull())
        }

    @Test
    fun `runCatchingApp never swallows cancellation`() =
        runTest {
            // Swallowing CancellationException breaks structured concurrency (zombie coroutines).
            assertFailsWith<CancellationException> { runCatchingApp<Int> { throw CancellationException("cancelled") } }
        }
}
