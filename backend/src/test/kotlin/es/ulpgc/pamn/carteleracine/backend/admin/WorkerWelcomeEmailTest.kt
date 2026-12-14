package es.ulpgc.pamn.carteleracine.backend.admin

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** El correo de alta (spec 006, decisión 2). */
class WorkerWelcomeEmailTest {

    @Test
    fun `the welcome email has the name, the link, the code and how to ask for another`() {
        val email = WorkerWelcomeEmail.compose("luis@correo.es", "Luis", "https://x.test/r", "codigo-de-alta")

        assertEquals("luis@correo.es", email.to)
        assertEquals("Tu cuenta de trabajador de Cartelera de Cine", email.subject)
        assertContains(email.body, "Hola, Luis:")
        assertContains(email.body, "te ha dado de alta como trabajador")
        assertContains(email.body, "https://x.test/r?token=codigo-de-alta")
        assertContains(email.body, "\ncodigo-de-alta\n")
        assertContains(email.body, "30 minutos")
        assertContains(email.body, "¿Olvidaste tu contraseña?")
    }
}
