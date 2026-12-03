package es.ulpgc.pamn.carteleracine.backend.auth

import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes
import es.ulpgc.pamn.carteleracine.backend.support.TestClock
import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.auth.principal
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.testing.ApplicationTestBuilder
import org.jetbrains.exposed.v1.jdbc.Database
import java.time.Duration
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class AuthenticationTest {

    private companion object {
        val CUSTOMER_ID: UUID = UUID.fromString("e0000000-0000-0000-0000-000000000001")   // seed (T2.4)
        val WORKER_ID: UUID = UUID.fromString("e0000000-0000-0000-0000-000000000002")
        val DEACTIVATED_WORKER_ID: UUID = UUID.fromString("e0000000-0000-0000-0000-000000000099")
        val SESSION_DURATION: Duration = Duration.ofDays(30)

        val url: String by lazy {
            TestDatabase.createEmptyDatabase("auth_${System.nanoTime()}").also {
                testApp(databaseUrl = it) { startApplication() }   // migraciones + seed
                TestDatabase.execute(it, "INSERT INTO users (id, name, email, role) VALUES " +
                    "('$DEACTIVATED_WORKER_ID', 'Baja', 'baja@cartelera.test', 'WORKER')")
            }
        }
        val database: Database by lazy { Database.connect(url, user = TestDatabase.user, password = TestDatabase.password) }
    }

    private val clock = TestClock()
    private val sessions = SessionRepository(database, clock)
    private val workerOnlyCalls = AtomicInteger()

    private fun Route.authTestRoutes() {
        authorizedFor(Role.WORKER) {
            get("/test/worker-only") {
                workerOnlyCalls.incrementAndGet()
                call.respondText(call.principal<UserPrincipal>()!!.userId.toString())
            }
        }
        get("/test/public") { call.respondText("guest") }
    }

    private fun authApp(block: suspend ApplicationTestBuilder.() -> Unit) =
        testApp(clock = clock, databaseUrl = url, testRoutes = { authTestRoutes() }, block = block)

    private suspend fun ApplicationTestBuilder.callAs(path: String, authorization: String?) =
        client.get("/api/v1$path") { authorization?.let { header(HttpHeaders.Authorization, it) } }

    private suspend fun assertUnauthenticated(response: HttpResponse) {
        assertEquals(HttpStatusCode.Unauthorized, response.status)
        assertEquals("application/problem+json", response.contentType()?.withoutParameters().toString())
        assertEquals("Bearer", response.headers[HttpHeaders.WWWAuthenticate])
        assertContains(response.bodyAsText(), ProblemTypes.UNAUTHENTICATED)
    }

    @Test
    fun `missing, made up or malformed token returns 401`() = authApp {           // escenario 7 y casos límite
        val validToken = sessions.create(WORKER_ID)
        val rejected = listOf(null, "Bearer ${SessionTokens.generate()}",
            "Basic dXNlcjpwYXNz", "Bearer", "Bearer  $validToken")
        for (authorization in rejected) assertUnauthenticated(callAs("/test/worker-only", authorization))
        assertEquals(0, workerOnlyCalls.get())
    }

    @Test
    fun `expired session or deactivated worker returns 401`() = authApp {          // escenario 7
        val customerToken = sessions.create(CUSTOMER_ID)
        val deactivatedToken = sessions.create(DEACTIVATED_WORKER_ID)
        TestDatabase.execute(url, "UPDATE users SET is_active = false WHERE id = '$DEACTIVATED_WORKER_ID'")
        assertUnauthenticated(callAs("/test/worker-only", "Bearer $deactivatedToken"))

        clock.advance(SESSION_DURATION)
        assertUnauthenticated(callAs("/test/worker-only", "Bearer $customerToken"))  // 401, no 403
    }

    @Test
    fun `customer on a worker-only route gets 403 and the operation does not run`() = authApp {   // escenario 8
        val response = callAs("/test/worker-only", "Bearer ${sessions.create(CUSTOMER_ID)}")
        assertEquals(HttpStatusCode.Forbidden, response.status)
        assertEquals("application/problem+json", response.contentType()?.withoutParameters().toString())
        assertContains(response.bodyAsText(), ProblemTypes.FORBIDDEN)
        assertEquals(0, workerOnlyCalls.get())
    }

    @Test
    fun `worker on a worker-only route runs it and knows who called`() = authApp {              // escenario 9
        val response = callAs("/test/worker-only", "Bearer ${sessions.create(WORKER_ID)}")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(WORKER_ID.toString(), response.bodyAsText())
        assertEquals(1, workerOnlyCalls.get())
    }

    @Test
    fun `expired token on a public route is treated as a guest`() = authApp {                   // escenario 9b
        val token = sessions.create(CUSTOMER_ID)
        clock.advance(SESSION_DURATION)
        val response = callAs("/test/public", "Bearer $token")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("guest", response.bodyAsText())
    }
}
