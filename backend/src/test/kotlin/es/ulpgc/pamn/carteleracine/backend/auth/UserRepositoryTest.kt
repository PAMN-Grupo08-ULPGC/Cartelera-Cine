package es.ulpgc.pamn.carteleracine.backend.auth

import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class UserRepositoryTest {

    private companion object {
        const val PASSWORD_HASH = "hash-de-prueba"   // el repositorio no comprueba el formato del hash

        val url: String by lazy {
            TestDatabase.createEmptyDatabase("users_${System.nanoTime()}")
                .also { testApp(databaseUrl = it) { startApplication() } }   // migraciones + seed
        }
        val database: Database by lazy { Database.connect(url, user = TestDatabase.user, password = TestDatabase.password) }
    }

    private val users = UserRepository(database)

    private fun uniqueEmail() = "user-${UUID.randomUUID()}@example.com"

    private fun insert(email: String) = transaction(database) { users.insertCustomer("Ana", email, PASSWORD_HASH) }

    @Test
    fun `inserted customer is found by email and by id`() = runBlocking<Unit> {
        val email = uniqueEmail()
        val user = assertNotNull(insert(email))

        assertEquals(UserCredentials(user, PASSWORD_HASH, isActive = true), users.findCredentialsByEmail(email))
        assertEquals(User(user.id, "Ana", email, Role.CUSTOMER), users.findById(user.id))
    }

    @Test
    fun `same email twice returns null and keeps a single row`() {
        val email = uniqueEmail()
        assertNotNull(insert(email))

        assertNull(insert(email))
        assertEquals("1", TestDatabase.queryOne(url, "SELECT count(*) FROM users WHERE email = '$email'"))
    }

    @Test
    fun `unknown email or id returns null`() = runBlocking<Unit> {
        assertNull(users.findCredentialsByEmail(uniqueEmail()))
        assertNull(users.findById(UUID.randomUUID()))
    }
}
