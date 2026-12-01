package es.ulpgc.pamn.carteleracine.backend.errors

import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.testing.ApplicationTestBuilder
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ErrorHandlingTest {

    @Serializable
    data class EchoRequest(val name: String)

    private fun Route.errorTestRoutes() {
        post("/test/echo") { call.respond(call.receive<EchoRequest>()) }
        get("/test/boom") { error("detalle interno que no debe salir") }
    }

    private suspend fun HttpResponse.problem() = Json.parseToJsonElement(bodyAsText()).jsonObject

    private fun assertProblem(response: HttpResponse, status: HttpStatusCode, type: String) {
        assertEquals(status, response.status)
        assertEquals("application/problem+json", response.contentType()?.withoutParameters().toString())
        runBlocking { assertEquals(type, response.problem()["type"]?.jsonPrimitive?.content) }
    }

    private suspend fun ApplicationTestBuilder.postEcho(body: String) =
        client.post("/api/v1/test/echo") { contentType(ContentType.Application.Json); setBody(body) }

    @Test
    fun `unknown route returns 404 problem`() = testApp {                       // escenario 4
        val response = client.get("/api/v1/no-existe")
        assertProblem(response, HttpStatusCode.NotFound, ProblemTypes.NOT_FOUND)
        assertEquals("/api/v1/no-existe", response.problem()["instance"]?.jsonPrimitive?.content)
    }

    @Test
    fun `malformed or incomplete body returns 400 problem`() = testApp(testRoutes = { errorTestRoutes() }) { // 5
        assertProblem(postEcho("{no es json"), HttpStatusCode.BadRequest, ProblemTypes.VALIDATION_FAILED)

        val missing = postEcho("{}")
        assertProblem(missing, HttpStatusCode.BadRequest, ProblemTypes.VALIDATION_FAILED)
        assertContains(missing.bodyAsText(), "\"field\":\"name\"")

        val unknown = postEcho("""{"name":"Ana","extra":1}""")
        assertProblem(unknown, HttpStatusCode.BadRequest, ProblemTypes.VALIDATION_FAILED)
        assertContains(unknown.bodyAsText(), "\"field\":\"extra\"")
    }

    @Test
    fun `wrong method returns 405 problem`() = testApp {                        // escenario 5b
        assertProblem(client.delete("/api/v1/health"), HttpStatusCode.MethodNotAllowed, ProblemTypes.METHOD_NOT_ALLOWED)
    }

    @Test
    fun `unexpected error returns 500 without internal details`() = testApp(testRoutes = { errorTestRoutes() }) { // 6
        val response = client.get("/api/v1/test/boom")
        assertProblem(response, HttpStatusCode.InternalServerError, ProblemTypes.INTERNAL_ERROR)
        assertFalse("detalle interno" in response.bodyAsText())
    }
}
