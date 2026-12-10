package es.ulpgc.pamn.carteleracine.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PasswordResetLinkTest {
    @Test fun `saca el codigo del enlace`() {
        assertEquals("Ab-12_cd", resetCodeFrom("cartelera://restablecer-contrasena?token=Ab-12_cd"))
    }

    @Test fun `un enlace sin codigo abre la pantalla vacia`() {
        assertEquals("", resetCodeFrom("cartelera://restablecer-contrasena"))
    }

    @Test fun `ignora otros enlaces`() {
        assertNull(resetCodeFrom(null))
        assertNull(resetCodeFrom("https://restablecer-contrasena?token=abc"))
        assertNull(resetCodeFrom("cartelera://otra-cosa?token=abc"))
        assertNull(resetCodeFrom("esto no es un enlace"))
    }
}
