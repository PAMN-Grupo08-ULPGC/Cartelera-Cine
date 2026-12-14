package es.ulpgc.pamn.carteleracine.backend.admin

import es.ulpgc.pamn.carteleracine.backend.auth.Role
import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.sessionFor
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.createAccount
import es.ulpgc.pamn.carteleracine.backend.support.RecordingEmailSender
import es.ulpgc.pamn.carteleracine.backend.support.TestClock
import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.WORKERS
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.accountsWithEmail
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.idOfAccount
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.uniqueEmail
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Escenario 9 de la spec 006: solo el administrador usa las rutas de trabajadores, y los demás no cambian nada. */
class WorkerAccessTest {

    @Test
    fun `worker routes reject guests with 401 and other roles with 403`() {
        val clock = TestClock()
        val emails = RecordingEmailSender()
        testApp(clock, emailSender = emails) {
            startApplication()
            val workerEmail = createAccount(Role.WORKER, name = "Luis")
            val workerId = idOfAccount(workerEmail)
            val newEmail = uniqueEmail()
            val routes: List<suspend ApplicationTestBuilder.(String?) -> HttpResponse> = listOf(
                { token -> client.get(WORKERS) { token?.let { bearerAuth(it) } } },
                { token ->
                    client.post(WORKERS) {
                        token?.let { bearerAuth(it) }
                        contentType(ContentType.Application.Json)
                        setBody("""{"name":"Intruso","email":"$newEmail"}""")
                    }
                },
                { token -> client.get("$WORKERS/$workerId") { token?.let { bearerAuth(it) } } },
                { token ->
                    client.patch("$WORKERS/$workerId") {
                        token?.let { bearerAuth(it) }
                        contentType(ContentType.Application.Json)
                        setBody("""{"name":"Cambiado"}""")
                    }
                },
                { token -> client.delete("$WORKERS/$workerId") { token?.let { bearerAuth(it) } } },
            )
            val expected = listOf(
                null to (HttpStatusCode.Unauthorized to ProblemTypes.UNAUTHENTICATED),
                sessionFor(Role.CUSTOMER, clock) to (HttpStatusCode.Forbidden to ProblemTypes.FORBIDDEN),
                sessionFor(Role.WORKER, clock) to (HttpStatusCode.Forbidden to ProblemTypes.FORBIDDEN),
            )

            routes.forEachIndexed { index, call ->
                expected.forEach { (token, outcome) ->
                    val response = call(token)
                    assertEquals(outcome.first, response.status, "ruta $index, ${if (token == null) "sin token" else "otro rol"}")
                    assertContains(response.bodyAsText(), outcome.second)
                }
            }

            assertEquals("0", accountsWithEmail(newEmail))
            assertEquals("Luis true", TestDatabase.queryOne(TestDatabase.url,
                "SELECT name || ' ' || is_active FROM users WHERE id = '$workerId'"))
            assertTrue(emails.isEmpty)
        }
    }
}
