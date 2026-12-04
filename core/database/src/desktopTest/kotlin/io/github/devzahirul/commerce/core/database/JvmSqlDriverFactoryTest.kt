package io.github.devzahirul.commerce.core.database

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals

class JvmSqlDriverFactoryTest {
    @Test
    fun inMemoryDatabaseIsSharedAcrossThreads() {
        val db = createDatabase(JvmSqlDriverFactory(inMemory = true))
        thread {
            db.cartItemEntityQueries.upsert("p1", "Mug", "", 100, "USD", 1, 5, 1)
        }.join()
        val count =
            runBlocking {
                withContext(Dispatchers.IO) {
                    db.cartItemEntityQueries
                        .selectAll()
                        .executeAsList()
                        .size
                }
            }
        assertEquals(1, count, "a row written on one thread must be visible on another")
    }

    @Test
    fun inMemoryDatabasesAreIsolatedFromEachOther() {
        val a = createDatabase(JvmSqlDriverFactory(inMemory = true))
        val b = createDatabase(JvmSqlDriverFactory(inMemory = true))
        a.cartItemEntityQueries.upsert("p1", "Mug", "", 100, "USD", 1, 5, 1)
        assertEquals(
            0,
            b.cartItemEntityQueries
                .selectAll()
                .executeAsList()
                .size,
        )
    }
}
