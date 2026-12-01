package es.ulpgc.pamn.carteleracine.backend.health

import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlin.test.Test
import kotlin.test.assertEquals

class HealthRoutesTest {

    @Test
    fun `health returns 200 with status UP`() = testApp {
        val response = client.get("/api/v1/health")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(ContentType.Application.Json, response.contentType()?.withoutParameters())
        assertEquals("""{"status":"UP"}""", response.bodyAsText())
    }
}
