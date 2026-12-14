package es.ulpgc.pamn.carteleracine.backend.auth

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Las reglas de los dos cuerpos de la recuperación (spec 005, sección 2). */
class PasswordResetDtosTest {

    private fun requestErrors(email: String) = PasswordResetRequest(email).validate().map { it.field }

    private fun resetErrors(token: String = "codigo", newPassword: String = "12345678") =
        PasswordReset(token, newPassword).validate().map { it.field }

    @Test
    fun `valid bodies have no errors`() {
        assertTrue(requestErrors("ana@correo.es").isEmpty())
        assertTrue(resetErrors().isEmpty())
    }

    @Test
    fun `the email is normalized before validating`() {
        val request = PasswordResetRequest("  Ana@Correo.ES ")
        assertEquals("ana@correo.es", request.normalizedEmail)
        assertTrue(request.validate().isEmpty())
    }

    @Test
    fun `a malformed or too long email is rejected`() {
        assertEquals(listOf("email"), requestErrors("ana@correo"))
        assertEquals(listOf("email"), requestErrors(""))
        val tooLong = "a".repeat(UsersTable.EMAIL_MAX_LENGTH - "@correo.es".length + 1) + "@correo.es"
        assertEquals(listOf("email"), requestErrors(tooLong))
    }

    @Test
    fun `a blank code or a password out of limits is rejected by field`() {
        assertEquals(listOf("token"), resetErrors(token = "  "))
        assertEquals(listOf("newPassword"), resetErrors(newPassword = "1234567"))
        assertEquals(listOf("newPassword"), resetErrors(newPassword = "a".repeat(MAX_PASSWORD_LENGTH + 1)))
        assertTrue(resetErrors(newPassword = "a".repeat(MAX_PASSWORD_LENGTH)).isEmpty())
    }

    @Test
    fun `toString shows neither the email, the code nor the password`() {
        assertEquals("PasswordResetRequest(***)", PasswordResetRequest("ana@correo.es").toString())
        assertEquals("PasswordReset(***)", PasswordReset("codigo-secreto", "clave-secreta").toString())
    }
}
