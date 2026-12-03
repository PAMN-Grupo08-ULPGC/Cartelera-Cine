package es.ulpgc.pamn.carteleracine.backend.auth

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PasswordHasherTest {

    private val password = "contraseña-de-prueba"

    @Test
    fun `hash uses Argon2id with the OWASP parameters`() {
        assertTrue(PasswordHasher.hash(password).startsWith("\$argon2id\$v=19\$m=19456,t=2,p=1\$"))
    }

    @Test
    fun `correct password verifies and a wrong one does not`() {
        val hash = PasswordHasher.hash(password)
        assertTrue(PasswordHasher.verify(password, hash))
        assertFalse(PasswordHasher.verify("otra-contraseña", hash))
    }

    @Test
    fun `same password gives different hashes because of the salt`() {
        assertNotEquals(PasswordHasher.hash(password), PasswordHasher.hash(password))
    }

    @Test
    fun `seed account hashes match the passwords documented in env example`() {
        val documented = Regex("""#\s+(\S+@cartelera\.test) → (\S+)""")
            .findAll(File(".env.example").readText()).associate { it.groupValues[1] to it.groupValues[2] }
        val seed = javaClass.getResource("/db/seed/afterMigrate.sql")!!.readText()

        assertEquals(setOf("cliente@cartelera.test", "trabajador@cartelera.test"), documented.keys)
        for ((email, password) in documented) {
            val hash = Regex("""'$email',\s*'([^']+)'""").find(seed)?.groupValues?.get(1)
            assertNotNull(hash, "no hay hash en el seed para $email")
            assertTrue(PasswordHasher.verify(password, hash), "la contraseña de $email no coincide con su hash")
        }
    }
}
