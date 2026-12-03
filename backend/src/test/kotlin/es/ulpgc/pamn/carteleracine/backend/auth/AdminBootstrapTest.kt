package es.ulpgc.pamn.carteleracine.backend.auth

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import es.ulpgc.pamn.carteleracine.backend.config.AdminCredentials
import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import org.slf4j.LoggerFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AdminBootstrapTest {

    private companion object {
        const val ADMIN_EMAIL = "admin@cartelera.test"
        const val FIRST_PASSWORD = "primera-clave"
        const val SECOND_PASSWORD = "segunda-clave"
    }

    private fun freshDatabase() = TestDatabase.createEmptyDatabase("admin_${System.nanoTime()}")

    private fun countAdmins(url: String) =
        TestDatabase.queryOne(url, "SELECT count(*) FROM users WHERE role = 'ADMIN'").toInt()

    private fun start(url: String, admin: AdminCredentials?) =
        testApp(databaseUrl = url, initialAdmin = admin) { startApplication() }

    /** Los mensajes que AdminBootstrap escribe en el registro mientras se ejecuta [block]. */
    private fun captureLogs(block: () -> Unit): List<String> {
        val logger = LoggerFactory.getLogger("AdminBootstrap") as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try { block() } finally { logger.detachAppender(appender) }
        return appender.list.map { it.formattedMessage }
    }

    @Test
    fun `starting twice keeps a single admin with the first password`() {           // escenario 10
        val url = freshDatabase()
        start(url, AdminCredentials(ADMIN_EMAIL, FIRST_PASSWORD))
        start(url, AdminCredentials(ADMIN_EMAIL, SECOND_PASSWORD))

        assertEquals(1, countAdmins(url))
        val hash = TestDatabase.queryOne(url, "SELECT password_hash FROM users WHERE role = 'ADMIN'")
        assertTrue(hash.startsWith("\$argon2id\$"))                                    // no está en claro
        assertTrue(PasswordHasher.verify(FIRST_PASSWORD, hash))
        assertFalse(PasswordHasher.verify(SECOND_PASSWORD, hash))
    }

    @Test
    fun `email with capitals is stored in lowercase`() {
        val url = freshDatabase()
        start(url, AdminCredentials("Admin@Cartelera.TEST", FIRST_PASSWORD))
        assertEquals(ADMIN_EMAIL, TestDatabase.queryOne(url, "SELECT email FROM users WHERE role = 'ADMIN'"))
    }

    @Test
    fun `too short password does not create the admin and says so`() {
        val url = freshDatabase()
        val tooShort = "a".repeat(MIN_PASSWORD_LENGTH - 1)
        val logs = captureLogs { start(url, AdminCredentials(ADMIN_EMAIL, tooShort)) }

        assertEquals(0, countAdmins(url))
        assertTrue(logs.any { "ADMIN_PASSWORD" in it })
        assertFalse(logs.any { tooShort in it })                                       // RNF-05
    }

    @Test
    fun `missing variables start the server anyway with a warning`() {
        val url = freshDatabase()
        val logs = captureLogs {
            testApp(databaseUrl = url) { assertEquals(HttpStatusCode.OK, client.get("/api/v1/health").status) }
        }
        assertEquals(0, countAdmins(url))
        assertTrue(logs.any { "ADMIN_EMAIL" in it })
    }
}
