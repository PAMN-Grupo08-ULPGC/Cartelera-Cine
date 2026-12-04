package es.ulpgc.pamn.carteleracine.backend.auth

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** El enlace y el texto del correo de recuperación (decisiones 1 y 5). */
class PasswordResetEmailTest {

    @Test
    fun `the link adds the code as the only parameter`() {
        assertEquals("https://x.test/r?token=abc_-1", PasswordResetEmail.linkFor("https://x.test/r", "abc_-1"))
    }

    @Test
    fun `the link keeps the parameters the base address already has`() {
        assertEquals("https://x.test/r?app=1&token=abc", PasswordResetEmail.linkFor("https://x.test/r?app=1", "abc"))
    }

    @Test
    fun `the email has the name, the link, the code and the expiration`() {
        val email = PasswordResetEmail.compose("ana@correo.es", "Ana", "https://x.test/r", "codigo-de-prueba")

        assertEquals("ana@correo.es", email.to)
        assertEquals("Restablece tu contraseña de Cartelera de Cine", email.subject)
        assertContains(email.body, "Hola, Ana:")
        assertContains(email.body, "https://x.test/r?token=codigo-de-prueba")
        assertContains(email.body, "\ncodigo-de-prueba\n")     // el código también va solo, en su propia línea
        assertContains(email.body, "30 minutos")
        assertContains(email.body, "ignora este correo")
    }
}
