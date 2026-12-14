package es.ulpgc.pamn.carteleracine.backend.tickets

import es.ulpgc.pamn.carteleracine.backend.auth.PasswordHasher
import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.ValidationFixtures
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class TicketValidationAccessTest {

    private val body = """{"qrCode":"v1.3f2b8c1e-7a4d-4e9b-9c2a-1d5e6f708192.firma"}"""

    @Test
    fun `without a session is unauthenticated`() = testApp {
        assertEquals(
            HttpStatusCode.Unauthorized,
            client.post("/api/v1/ticket-validations") {
                contentType(ContentType.Application.Json)
                setBody(body)
            }.status,
        )
    }

    @Test
    fun `a customer or an admin is forbidden`() = testApp {
        val customer = ValidationFixtures.login(
            client, ValidationFixtures.CUSTOMER_EMAIL, ValidationFixtures.CUSTOMER_PASSWORD,
        )
        assertEquals(HttpStatusCode.Forbidden, post(customer.token))

        val adminEmail = "admin-${UUID.randomUUID()}@example.com"
        TestDatabase.execute(
            TestDatabase.url,
            "INSERT INTO users (name, email, password_hash, role, is_active) VALUES " +
                "('Admin', '$adminEmail', '${PasswordHasher.hash("contrasena-de-prueba")}', 'ADMIN', true)",
        )
        val admin = ValidationFixtures.login(client, adminEmail, "contrasena-de-prueba")
        assertEquals(HttpStatusCode.Forbidden, post(admin.token))
    }

    private suspend fun io.ktor.server.testing.ApplicationTestBuilder.post(token: String) =
        client.post("/api/v1/ticket-validations") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(body)
        }.status
}
