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
        testApp(databaseUrl = url, isSeedDataEnabled = false) { startApplication() }
        TestDatabase.execute(url, "INSERT INTO movies (title, genre, duration_minutes, age_rating, poster_url, synopsis) " +
            "VALUES ('Prueba', 'Drama', 90, '7', 'https://placehold.co/300x450', 'Sinopsis')")

        testApp(databaseUrl = url, isSeedDataEnabled = false) { startApplication() }

        assertEquals("1", TestDatabase.queryOne(url, "SELECT count(*) FROM movies"))
        assertEquals("1", TestDatabase.queryOne(url, "SELECT count(*) FROM flyway_schema_history WHERE success"))
    }

    private fun count(url: String, table: String) = TestDatabase.queryOne(url, "SELECT count(*) FROM $table").toInt()

    @Test
    fun `loads seed data only when it is enabled`() {                // escenario 11
        val withSeed = TestDatabase.createEmptyDatabase("seed_on_${System.nanoTime()}")
        testApp(databaseUrl = withSeed, isSeedDataEnabled = true) { startApplication() }
        assertEquals(3, count(withSeed, "cinemas"))
        assertEquals(6, count(withSeed, "halls"))
        assertEquals(2, count(withSeed, "users"))      // cliente y trabajador de prueba (sin ADMIN: no hay variables)
        assertEquals(708, count(withSeed, "seats"))                   // 3 × (8×12 + 10×14)
        assertEquals(6, count(withSeed, "movies"))
        assertEquals("t", TestDatabase.queryOne(withSeed,
            "SELECT count(*) > 0 FROM showtimes WHERE starts_at > now() + interval '6 days'"))

        val withoutSeed = TestDatabase.createEmptyDatabase("seed_off_${System.nanoTime()}")
        testApp(databaseUrl = withoutSeed, isSeedDataEnabled = false) { startApplication() }
        for (table in listOf("cinemas", "halls", "seats", "movies", "showtimes", "users")) {
            assertEquals(0, count(withoutSeed, table), table)
        }
    }

    @Test
    fun `seed data is not duplicated on restart`() {
        val url = TestDatabase.createEmptyDatabase("seed_twice_${System.nanoTime()}")
        testApp(databaseUrl = url) { startApplication() }
        val before = listOf("seats", "showtimes").map { count(url, it) }
        testApp(databaseUrl = url) { startApplication() }
        assertEquals(before, listOf("seats", "showtimes").map { count(url, it) })
    }
}
