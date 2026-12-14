package es.ulpgc.pamn.carteleracine.backend.auth

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class SessionTokensTest {

    private val base64Url = Regex("^[A-Za-z0-9_-]{43}$")
    private val sha256Hex = Regex("^[0-9a-f]{64}$")

    @Test
    fun `token has 43 URL-safe characters and is not repeated`() {
        val token = SessionTokens.generate()
        assertTrue(base64Url.matches(token), "token no válido: $token")
        assertNotEquals(token, SessionTokens.generate())
    }

    @Test
    fun `fingerprint is 64 hex characters and stable for the same token`() {
        val token = SessionTokens.generate()
        val fingerprint = SessionTokens.fingerprintOf(token)
        assertTrue(sha256Hex.matches(fingerprint))
        assertEquals(fingerprint, SessionTokens.fingerprintOf(token))
    }
}
