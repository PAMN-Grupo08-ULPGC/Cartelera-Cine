package es.ulpgc.pamn.carteleracine.backend.auth

import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LoginTest {

    private companion object {
        const val CUSTOMER_EMAIL = "cliente@cartelera.test"           // cuentas del seed (.env.example)
        const val CUSTOMER_PASSWORD = "cliente-de-prueba"
        const val WORKER_EMAIL = "trabajador@cartelera.test"
        const val WORKER_PASSWORD = "trabajador-de-prueba"
        const val PASSWORD = "contrasena-de-prueba"
        const val TIMING_ATTEMPTS = 5
    }

    private fun uniqueEmail() = "user-${UUID.randomUUID()}@example.com"

    /** Crea una cuenta directamente en la base de datos: el alta de trabajadores y administradores aún no existe. */
    private fun createAccount(role: Role, password: String? = PASSWORD, isActive: Boolean = true): String {
        val email = uniqueEmail()
        val hash = password?.let { "'${PasswordHasher.hash(it)}'" } ?: "NULL"
        TestDatabase.execute(TestDatabase.url, "INSERT INTO users (name, email, password_hash, role, is_active) " +
            "VALUES ('Prueba', '$email', $hash, '$role', $isActive)")
        return email
    }

    private suspend fun ApplicationTestBuilder.login(email: String, password: String): HttpResponse =
        client.post("/api/v1/auth/login") {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"$email","password":"$password"}""")
        }

    private fun sessionCount() = TestDatabase.queryOne(TestDatabase.url, "SELECT count(*) FROM sessions").toInt()

    @Test
    fun `each role logs in with its email in any case and gets a stored session`() = testApp {
        val adminEmail = createAccount(Role.ADMIN)
        val accounts = listOf(
            Triple("Cliente@Cartelera.test", CUSTOMER_PASSWORD, "CUSTOMER"),
            Triple(WORKER_EMAIL.uppercase(), WORKER_PASSWORD, "WORKER"),
            Triple(adminEmail, PASSWORD, "ADMIN"),
        )
        for ((email, password, role) in accounts) {
            val response = login(email, password)
            assertEquals(HttpStatusCode.OK, response.status, "inicio de sesión de $email")
            val body = Json.parseToJsonElement(response.bodyAsText()).jsonObject
            assertEquals(role, body.getValue("user").jsonObject.getValue("role").jsonPrimitive.content)
            val fingerprint = SessionTokens.fingerprintOf(body.getValue("token").jsonPrimitive.content)
            assertEquals("1", TestDatabase.queryOne(TestDatabase.url,
                "SELECT count(*) FROM sessions WHERE token_hash = '$fingerprint'"))
        }
    }

    @Test
    fun `wrong password and unknown email give the same error and no session`() = testApp {
        val sessionsBefore = sessionCount()
        val wrongPassword = login(CUSTOMER_EMAIL, "otra-contrasena")
        val unknownEmail = login(uniqueEmail(), CUSTOMER_PASSWORD)

        assertEquals(HttpStatusCode.Unauthorized, wrongPassword.status)
        assertTrue(wrongPassword.bodyAsText().contains(INVALID_CREDENTIALS))
        assertEquals(wrongPassword.bodyAsText(), unknownEmail.bodyAsText())
        assertEquals(sessionsBefore, sessionCount())
    }

    @Test
    fun `deactivated account and worker without password get the same error`() = testApp {
        val reference = login(CUSTOMER_EMAIL, "otra-contrasena").bodyAsText()
        val deactivated = login(createAccount(Role.WORKER, isActive = false), PASSWORD)
        val withoutPassword = login(createAccount(Role.WORKER, password = null), PASSWORD)

        for (response in listOf(deactivated, withoutPassword)) {
            assertEquals(HttpStatusCode.Unauthorized, response.status)
            assertEquals(reference, response.bodyAsText())
        }
    }

    @Test
    fun `missing password is a validation error`() = testApp {
        val response = client.post("/api/v1/auth/login") {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"$CUSTOMER_EMAIL"}""")
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun `unknown email takes about as long as a wrong password`() = testApp {
        suspend fun averageMillis(email: String): Double {
            val times = List(TIMING_ATTEMPTS) {
                val start = System.nanoTime()
                login(email, "otra-contrasena")
                (System.nanoTime() - start) / 1_000_000.0
            }
            return times.average()
        }
        login(CUSTOMER_EMAIL, "calentamiento")                         // la primera petición carga clases

        val wrongPassword = averageMillis(CUSTOMER_EMAIL)
        val unknownEmail = averageMillis(uniqueEmail())
        assertTrue(unknownEmail >= wrongPassword / 2, "correo inexistente: $unknownEmail ms; contraseña incorrecta: $wrongPassword ms")
    }
}
