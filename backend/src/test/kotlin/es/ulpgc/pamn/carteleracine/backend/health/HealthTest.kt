package es.ulpgc.pamn.carteleracine.backend.health

import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes
import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTimedValue

class HealthTest {

    private companion object {
        val MAX_UNAVAILABLE_RESPONSE: Duration = 4.seconds   // el límite de 2 s, con margen
    }

    @Test
    fun `health returns 200 with status UP when the database answers`() = testApp {
        val response = client.get("/api/v1/health")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(ContentType.Application.Json, response.contentType()?.withoutParameters())
        assertEquals("""{"status":"UP"}""", response.bodyAsText())
    }

    @Test
    fun `health returns 503 while the database is paused and recovers without restarting`() = testApp { // 11b
        assertEquals(HttpStatusCode.OK, client.get("/api/v1/health").status)

        TestDatabase.pause()
        try {
            val (response, elapsed) = measureTimedValue { client.get("/api/v1/health") }
            assertEquals(HttpStatusCode.ServiceUnavailable, response.status)
            assertEquals("application/problem+json", response.contentType()?.withoutParameters().toString())
            assertContains(response.bodyAsText(), ProblemTypes.SERVICE_UNAVAILABLE)
            assertTrue(elapsed < MAX_UNAVAILABLE_RESPONSE, "tardó $elapsed: el límite de 2 s no funciona")
        } finally {
            TestDatabase.unpause()   // el contenedor es compartido: nunca se queda congelado
        }

        assertEquals(HttpStatusCode.OK, client.get("/api/v1/health").status)   // el mismo servidor
    }
}
