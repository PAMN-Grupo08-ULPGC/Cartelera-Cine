package es.ulpgc.pamn.carteleracine.backend.auth

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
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
}
