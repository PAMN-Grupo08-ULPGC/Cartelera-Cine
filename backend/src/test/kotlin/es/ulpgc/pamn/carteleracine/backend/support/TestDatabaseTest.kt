package es.ulpgc.pamn.carteleracine.backend.support

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TestDatabaseTest {

    @Test
    fun `connects to a real PostgreSQL 18`() {
        assertTrue(TestDatabase.queryOne(TestDatabase.url, "SHOW server_version").startsWith("18"))
    }

    @Test
    fun `creates an empty database in the same container`() {
        val url = TestDatabase.createEmptyDatabase("smoke_${System.nanoTime()}")
        assertEquals("0", TestDatabase.queryOne(url, "SELECT count(*) FROM pg_tables WHERE schemaname = 'public'"))
    }
}
