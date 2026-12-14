package es.ulpgc.pamn.carteleracine.backend.tickets

import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

class TicketsAccessTest {

    private suspend fun ApplicationTestBuilder.workerToken(): String =
        Json.parseToJsonElement(
            client.post("/api/v1/auth/login") {
                contentType(ContentType.Application.Json)
                setBody("""{"email":"trabajador@cartelera.test","password":"trabajador-de-prueba"}""")
            }.bodyAsText(),
        ).jsonObject.getValue("token").jsonPrimitive.content

    @Test
    fun `without a session both routes are unauthenticated`() = testApp {
        assertEquals(HttpStatusCode.Unauthorized, client.get("/api/v1/me/tickets").status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/api/v1/me/purchases").status)
    }

    @Test
    fun `a worker cannot read customer tickets`() = testApp {
        val token = workerToken()
        assertEquals(
            HttpStatusCode.Forbidden,
            client.get("/api/v1/me/tickets") { bearerAuth(token) }.status,
        )
        assertEquals(
            HttpStatusCode.Forbidden,
            client.get("/api/v1/me/purchases") { bearerAuth(token) }.status,
        )
    }
}
