package es.ulpgc.pamn.carteleracine.backend.auth

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RegisterRequestTest {

    private fun errorFields(name: String = "Ana", email: String = "ana@example.com", password: String = "12345678") =
        RegisterRequest(name, email, password).validate().map { it.field }

    @Test
    fun `valid request has no errors`() = assertTrue(errorFields().isEmpty())

    @Test
    fun `each invalid field is reported by name`() {
        assertEquals(listOf("name"), errorFields(name = "   "))
        assertEquals(listOf("email"), errorFields(email = "ana@example"))
        assertEquals(listOf("password"), errorFields(password = "1234567"))
    }

    @Test
    fun `email is trimmed and lowercased before validating`() {
        val request = RegisterRequest(" Ana ", "  Ana@Example.COM ", "12345678")
        assertEquals("ana@example.com", request.normalizedEmail)
        assertEquals("Ana", request.trimmedName)
        assertTrue(request.validate().isEmpty())
    }

    @Test
    fun `toString does not reveal the password or the email`() {
        val text = RegisterRequest("Ana", "ana@example.com", "secreto-de-prueba").toString()
        assertTrue("secreto" !in text && "ana@" !in text, text)
    }

    @Test
    fun `password spaces count toward the minimum`() = assertTrue(errorFields(password = "  123456").isEmpty())
}
