package es.ulpgc.pamn.carteleracine.backend.occupancy

import es.ulpgc.pamn.carteleracine.backend.auth.PasswordHasher
import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.ValidationFixtures
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class OccupancyAccessTest {

    private val routes = listOf(
        "/api/v1/cinemas/c0000000-0000-0000-0000-000000000001/showtimes",
        "/api/v1/showtimes/3f2b8c1e-7a4d-4e9b-9c2a-1d5e6f708192/occupancy",
    )

    @Test
    fun `without a session both routes are unauthenticated`() = testApp {
        routes.forEach { assertEquals(HttpStatusCode.Unauthorized, client.get(it).status, it) }
    }

    @Test
    fun `a customer or an admin is forbidden`() = testApp {
        val customer = ValidationFixtures.login(
            client, ValidationFixtures.CUSTOMER_EMAIL, ValidationFixtures.CUSTOMER_PASSWORD,
        )
        routes.forEach { assertEquals(HttpStatusCode.Forbidden, status(it, customer.token), it) }

        val adminEmail = "admin-${UUID.randomUUID()}@example.com"
        TestDatabase.execute(
            TestDatabase.url,
            "INSERT INTO users (name, email, password_hash, role, is_active) VALUES " +
                "('Admin', '$adminEmail', '${PasswordHasher.hash("contrasena-de-prueba")}', 'ADMIN', true)",
        )
        val admin = ValidationFixtures.login(client, adminEmail, "contrasena-de-prueba")
        routes.forEach { assertEquals(HttpStatusCode.Forbidden, status(it, admin.token), it) }
    }

    private suspend fun ApplicationTestBuilder.status(route: String, token: String) =
        client.get(route) { bearerAuth(token) }.status
}
