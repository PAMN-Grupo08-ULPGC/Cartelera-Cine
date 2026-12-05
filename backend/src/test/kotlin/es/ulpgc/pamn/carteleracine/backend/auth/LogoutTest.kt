package es.ulpgc.pamn.carteleracine.backend.auth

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
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class LogoutTest {

    private companion object {
        const val PASSWORD = "contrasena-de-prueba"
    }

    /** Envía [body] a /auth/[path] y devuelve el token de la respuesta. */
    private suspend fun ApplicationTestBuilder.tokenFrom(path: String, body: String): String =
        Json.parseToJsonElement(client.post("/api/v1/auth/$path") {
            contentType(ContentType.Application.Json)
            setBody(body)
        }.bodyAsText()).jsonObject.getValue("token").jsonPrimitive.content

    private suspend fun ApplicationTestBuilder.logout(token: String? = null) =
        client.post("/api/v1/auth/logout") { token?.let { bearerAuth(it) } }.status

    private suspend fun ApplicationTestBuilder.meStatus(token: String) =
        client.get("/api/v1/me") { bearerAuth(token) }.status

    @Test
    fun `logout closes only the session of its token`() = testApp {
        val email = "user-${UUID.randomUUID()}@example.com"
        val sessionA = tokenFrom("register", """{"name":"Ana","email":"$email","password":"$PASSWORD"}""")
        val sessionB = tokenFrom("login", """{"email":"$email","password":"$PASSWORD"}""")

        assertEquals(HttpStatusCode.NoContent, logout(sessionA))

        assertEquals(HttpStatusCode.Unauthorized, meStatus(sessionA))
        assertEquals(HttpStatusCode.OK, meStatus(sessionB))
    }

    @Test
    fun `logout without a valid session is unauthenticated`() = testApp {
        val email = "user-${UUID.randomUUID()}@example.com"
        val token = tokenFrom("register", """{"name":"Ana","email":"$email","password":"$PASSWORD"}""")
        assertEquals(HttpStatusCode.NoContent, logout(token))

        assertEquals(HttpStatusCode.Unauthorized, logout(token))                    // segunda vez
        assertEquals(HttpStatusCode.Unauthorized, logout())                         // sin token
        assertEquals(HttpStatusCode.Unauthorized, logout(SessionTokens.generate())) // inventado
    }
}
