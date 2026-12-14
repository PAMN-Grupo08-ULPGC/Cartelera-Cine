package es.ulpgc.pamn.carteleracine.backend.auth

import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class MeTest {

    @Test
    fun `me returns the account of the session without any password field`() = testApp {
        val email = "user-${UUID.randomUUID()}@example.com"
        val registered = Json.parseToJsonElement(client.post("/api/v1/auth/register") {
            contentType(ContentType.Application.Json)
            setBody("""{"name":"Ana García","email":"$email","password":"contrasena-de-prueba"}""")
        }.bodyAsText()).jsonObject

        val response = client.get("/api/v1/me") { bearerAuth(registered.getValue("token").jsonPrimitive.content) }

        assertEquals(HttpStatusCode.OK, response.status)
        val user = Json.parseToJsonElement(response.bodyAsText()).jsonObject
        assertEquals(setOf("id", "name", "email", "role"), user.keys)   // nada de contraseña ni hash
        assertEquals(registered.getValue("user"), user)
    }

    @Test
    fun `me without token is unauthenticated`() = testApp {
        val response = client.get("/api/v1/me")

        assertEquals(HttpStatusCode.Unauthorized, response.status)
        assertContains(response.bodyAsText(), ProblemTypes.UNAUTHENTICATED)
    }
}
