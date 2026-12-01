package es.ulpgc.pamn.carteleracine.backend.support

import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TestDatabaseTest {

    private fun queryOne(url: String, sql: String): String =
        DriverManager.getConnection(url, TestDatabase.user, TestDatabase.password).use { connection ->
            connection.createStatement().executeQuery(sql).use { result -> result.next(); result.getString(1) }
        }

    @Test
    fun `connects to a real PostgreSQL 18`() {
        assertTrue(queryOne(TestDatabase.url, "SHOW server_version").startsWith("18"))
    }

    @Test
    fun `creates an empty database in the same container`() {
        val url = TestDatabase.createEmptyDatabase("smoke_${System.nanoTime()}")
        assertEquals("0", queryOne(url, "SELECT count(*) FROM pg_tables WHERE schemaname = 'public'"))
    }
}
