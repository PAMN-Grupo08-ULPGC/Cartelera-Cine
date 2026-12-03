package es.ulpgc.pamn.carteleracine.backend

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import es.ulpgc.pamn.carteleracine.backend.auth.Role
import es.ulpgc.pamn.carteleracine.backend.auth.SessionRepository
import es.ulpgc.pamn.carteleracine.backend.auth.SessionTokens
import es.ulpgc.pamn.carteleracine.backend.auth.authorizedFor
import es.ulpgc.pamn.carteleracine.backend.support.TestClock
import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.Database
import org.slf4j.LoggerFactory
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CallLoggingTest {

    private companion object {
        val CUSTOMER_ID: UUID = UUID.fromString("e0000000-0000-0000-0000-000000000001")   // seed (T2.4)
    }

    private fun captureRequestLogs(block: () -> Unit): List<String> {
        val logger = LoggerFactory.getLogger("Requests") as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try { block() } finally { logger.detachAppender(appender) }
        return appender.list.map { it.formattedMessage }
    }

    @Test
    fun `each request writes one line with method, path without query, status and time`() {
        val lines = captureRequestLogs {
            testApp { client.get("/api/v1/health?origen=test"); client.get("/api/v1/no-existe") }
        }
        assertEquals(2, lines.size, "$lines")
        assertTrue(Regex("""^GET /api/v1/health -> 200 \(\d+ ms\)$""").matches(lines[0]), lines[0])
        assertTrue(Regex("""^GET /api/v1/no-existe -> 404 \(\d+ ms\)$""").matches(lines[1]), lines[1])
    }

    @Test
    fun `token of an authenticated request never appears in the log`() {
        val clock = TestClock()
        val database = Database.connect(TestDatabase.url, user = TestDatabase.user, password = TestDatabase.password)
        val token = runBlocking { SessionRepository(database, clock).create(CUSTOMER_ID) }

        val lines = captureRequestLogs {
            testApp(clock = clock, testRoutes = { authorizedFor(Role.CUSTOMER) { get("/test/me") { call.respondText("ok") } } }) {
                assertEquals(HttpStatusCode.OK, client.get("/api/v1/test/me") { bearerAuth(token) }.status)
            }
        }
        assertEquals(1, lines.size, "$lines")
        assertFalse(lines.any { token in it || SessionTokens.fingerprintOf(token) in it })
    }
}
