package es.ulpgc.pamn.carteleracine.backend.auth

import es.ulpgc.pamn.carteleracine.backend.support.TestClock
import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.Database
import java.time.Duration
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SessionRepositoryTest {

    private companion object {
        val CUSTOMER_ID: UUID = UUID.fromString("e0000000-0000-0000-0000-000000000001")   // cuentas del seed (T2.4)
        val WORKER_ID: UUID = UUID.fromString("e0000000-0000-0000-0000-000000000002")
        val SESSION_DURATION: Duration = Duration.ofDays(30)
        val JUST_UNDER_POSTGRES_PRECISION: Duration = Duration.ofMillis(1)   // timestamptz guarda microsegundos

        val url: String by lazy {
            TestDatabase.createEmptyDatabase("sessions_${System.nanoTime()}")
                .also { testApp(databaseUrl = it) { startApplication() } }   // migraciones + seed
        }
        val database: Database by lazy { Database.connect(url, user = TestDatabase.user, password = TestDatabase.password) }
    }

    @Test
    fun `valid token returns its user and only its fingerprint is stored`() = runBlocking<Unit> {
        val repository = SessionRepository(database, TestClock())
        val token = repository.create(CUSTOMER_ID)

        assertEquals(
            UserPrincipal(CUSTOMER_ID, Role.CUSTOMER, SessionTokens.fingerprintOf(token)),
            repository.findUserByToken(token),
        )
        assertEquals("1", TestDatabase.queryOne(url,
            "SELECT count(*) FROM sessions WHERE token_hash = '${SessionTokens.fingerprintOf(token)}'"))
    }

    @Test
    fun `made up token returns nothing`() = runBlocking<Unit> {
        assertNull(SessionRepository(database, TestClock()).findUserByToken(SessionTokens.generate()))
    }

    @Test
    fun `session stops working exactly 30 days after it was created`() = runBlocking<Unit> {
        val clock = TestClock()
        val repository = SessionRepository(database, clock)
        val token = repository.create(CUSTOMER_ID)

        clock.advance(SESSION_DURATION.minus(JUST_UNDER_POSTGRES_PRECISION))
        assertNotNull(repository.findUserByToken(token))
        clock.advance(JUST_UNDER_POSTGRES_PRECISION)                   // justo en el instante límite
        assertNull(repository.findUserByToken(token))
    }

    @Test
    fun `deleting a session keeps the other sessions of the same user`() = runBlocking<Unit> {
        val repository = SessionRepository(database, TestClock())
        val closed = repository.create(CUSTOMER_ID)
        val stillOpen = repository.create(CUSTOMER_ID)

        repository.delete(SessionTokens.fingerprintOf(closed))

        assertNull(repository.findUserByToken(closed))
        assertNotNull(repository.findUserByToken(stillOpen))
    }

    @Test
    fun `deactivated user is no longer authenticated`() = runBlocking<Unit> {
        val repository = SessionRepository(database, TestClock())
        val token = repository.create(WORKER_ID)
        TestDatabase.execute(url, "UPDATE users SET is_active = false WHERE id = '$WORKER_ID'")

        assertNull(repository.findUserByToken(token))
    }
}
