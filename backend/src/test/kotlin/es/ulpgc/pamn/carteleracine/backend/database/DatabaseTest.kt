package es.ulpgc.pamn.carteleracine.backend.database

import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals

class DatabaseTest {

    private fun countSchemaTables(url: String) = TestDatabase.queryOne(url,
        "SELECT count(*) FROM pg_tables WHERE schemaname = 'public' AND tablename <> 'flyway_schema_history'").toInt()

    @Test
    fun `creates the whole schema on an empty database`() {          // escenario 1
        val url = TestDatabase.createEmptyDatabase("empty_${System.nanoTime()}")
        testApp(databaseUrl = url) {
            assertEquals(HttpStatusCode.OK, client.get("/api/v1/health").status)
        }
        assertEquals(11, countSchemaTables(url))
    }

    @Test
    fun `restarting does not migrate again and keeps the data`() {   // escenario 2
        val url = TestDatabase.createEmptyDatabase("restart_${System.nanoTime()}")
        testApp(databaseUrl = url) { startApplication() }
        TestDatabase.execute(url, "INSERT INTO movies (title, genre, duration_minutes, age_rating, poster_url, synopsis) " +
            "VALUES ('Prueba', 'Drama', 90, '7', 'https://placehold.co/300x450', 'Sinopsis')")

        testApp(databaseUrl = url) { startApplication() }

        assertEquals("1", TestDatabase.queryOne(url, "SELECT count(*) FROM movies"))
        assertEquals("1", TestDatabase.queryOne(url, "SELECT count(*) FROM flyway_schema_history WHERE success"))
    }
}
