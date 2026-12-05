package es.ulpgc.pamn.carteleracine.backend.auth

import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes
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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class RegisterTest {

    private companion object {
        const val PASSWORD = "contrasena-de-prueba"
    }

    private fun uniqueEmail() = "user-${UUID.randomUUID()}@example.com"

    private suspend fun ApplicationTestBuilder.register(
        email: String,
        name: String = "Ana García",
        password: String = PASSWORD,
        extraFields: String = "",
    ): HttpResponse = client.post("/api/v1/auth/register") {
        contentType(ContentType.Application.Json)
        setBody("""{"name":"$name","email":"$email","password":"$password"$extraFields}""")
    }

    private suspend fun HttpResponse.json(): JsonObject = Json.parseToJsonElement(bodyAsText()).jsonObject

    private fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content

    private fun accountsWith(email: String) =
        TestDatabase.queryOne(TestDatabase.url, "SELECT count(*) FROM users WHERE email = '$email'").toInt()

    @Test
    fun `valid data creates a customer with a session and a hashed password`() = testApp {
        val email = uniqueEmail()
        val response = register(email)

        assertEquals(HttpStatusCode.Created, response.status)
        val body = response.json()
        val user = body.getValue("user").jsonObject
        assertEquals(listOf("CUSTOMER", "Ana García", email), listOf(user.text("role"), user.text("name"), user.text("email")))
        val fingerprint = SessionTokens.fingerprintOf(body.text("token"))
        assertEquals("1", TestDatabase.queryOne(TestDatabase.url,
            "SELECT count(*) FROM sessions WHERE token_hash = '$fingerprint' AND user_id = '${user.text("id")}'"))
        val storedHash = TestDatabase.queryOne(TestDatabase.url, "SELECT password_hash FROM users WHERE email = '$email'")
        assertTrue(storedHash.startsWith("\$argon2id\$"))
        assertNotEquals(PASSWORD, storedHash)
    }

    @Test
    fun `invalid fields are reported one by one and nothing is created`() = testApp {
        val response = register(email = "ana@example", name = "   ", password = "1234567")

        assertEquals(HttpStatusCode.BadRequest, response.status)
        val body = response.json()
        assertEquals(ProblemTypes.VALIDATION_FAILED, body.text("type"))
        val fields = body.getValue("errors").jsonArray.map { it.jsonObject.text("field") }.toSet()
        assertEquals(setOf("name", "email", "password"), fields)
        assertEquals(0, accountsWith("ana@example"))
    }

    @Test
    fun `email already registered with other case is rejected and the account does not change`() = testApp {
        val email = uniqueEmail()
        register(email, name = "Original")
        val response = register(email.uppercase(), name = "Otra")

        assertEquals(HttpStatusCode.Conflict, response.status)
        val body = response.json()
        assertEquals(EMAIL_ALREADY_REGISTERED, body.text("type"))
        assertEquals("email", body.getValue("errors").jsonArray.single().jsonObject.text("field"))
        assertEquals("Original", TestDatabase.queryOne(TestDatabase.url, "SELECT name FROM users WHERE email = '$email'"))
    }

    @Test
    fun `role cannot be chosen when registering`() = testApp {
        for (role in listOf("WORKER", "ADMIN")) {
            val email = uniqueEmail()
            val response = register(email, extraFields = ""","role":"$role"""")

            assertEquals(HttpStatusCode.BadRequest, response.status)
            assertEquals(ProblemTypes.VALIDATION_FAILED, response.json().text("type"))
            assertEquals(0, accountsWith(email))
        }
    }

    @Test
    fun `email of an existing worker cannot be registered`() = testApp {
        val email = uniqueEmail()
        TestDatabase.execute(TestDatabase.url, "INSERT INTO users (name, email, role) VALUES ('Trabajador', '$email', 'WORKER')")

        assertEquals(HttpStatusCode.Conflict, register(email).status)
        assertEquals("WORKER", TestDatabase.queryOne(TestDatabase.url, "SELECT role FROM users WHERE email = '$email'"))
    }

    @Test
    fun `control characters are a validation error and not a server error`() = testApp {
        val response = register(email = "ana\\u0000@example.com", name = "Ana\\u0000")

        assertEquals(HttpStatusCode.BadRequest, response.status)
        val fields = response.json().getValue("errors").jsonArray.map { it.jsonObject.text("field") }.toSet()
        assertEquals(setOf("name", "email"), fields)
    }

    @Test
    fun `two simultaneous registrations with the same email create a single account`() = testApp {
        val email = uniqueEmail()
        val statuses = coroutineScope { List(2) { async { register(email).status } }.awaitAll() }

        assertEquals(listOf(HttpStatusCode.Created, HttpStatusCode.Conflict), statuses.sortedBy { it.value })
        assertEquals(1, accountsWith(email))
    }

    @Test
    fun `name and email are stored trimmed and email in lowercase`() = testApp {
        val id = UUID.randomUUID()
        val response = register(email = "  User-$id@Example.COM ", name = " Ana ")

        assertEquals(HttpStatusCode.Created, response.status)
        val user = response.json().getValue("user").jsonObject
        assertEquals(listOf("Ana", "user-$id@example.com"), listOf(user.text("name"), user.text("email")))
    }

    @Test
    fun `password of 128 characters is accepted and of 129 rejected`() = testApp {
        assertEquals(HttpStatusCode.Created, register(uniqueEmail(), password = "a".repeat(128)).status)
        assertEquals(HttpStatusCode.BadRequest, register(uniqueEmail(), password = "a".repeat(129)).status)
    }
}
