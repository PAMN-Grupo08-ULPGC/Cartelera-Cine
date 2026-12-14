package es.ulpgc.pamn.carteleracine.ui.auth

import es.ulpgc.pamn.carteleracine.ui.auth.AuthValidation.validateEmail
import es.ulpgc.pamn.carteleracine.ui.auth.AuthValidation.validateLoginPassword
import es.ulpgc.pamn.carteleracine.ui.auth.AuthValidation.validateName
import es.ulpgc.pamn.carteleracine.ui.auth.AuthValidation.validateNewPassword
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthValidationTest {

    @Test fun `nombre vacio o de espacios es obligatorio`() {
        assertEquals(InputError.REQUIRED, validateName(""))
        assertEquals(InputError.REQUIRED, validateName("   "))
    }

    @Test fun `nombre de 100 caracteres vale y de 101 no`() {
        assertNull(validateName("a".repeat(100)))
        assertEquals(InputError.TOO_LONG, validateName("a".repeat(101)))
    }

    @Test fun `los espacios alrededor del nombre no cuentan`() = assertNull(validateName("  Ana  "))

    @Test fun `correos validos`() {
        assertNull(validateEmail("ana@correo.com"))
        assertNull(validateEmail(" ana@correo.com "))
    }

    @Test fun `correos sin formato valido`() {
        listOf("ana", "ana@correo", "ana @correo.com", "@correo.com").forEach {
            assertEquals(it, InputError.INVALID_EMAIL, validateEmail(it))
        }
        assertEquals(InputError.REQUIRED, validateEmail(""))
    }

    @Test fun `limites de la contrasena nueva`() {
        assertEquals(InputError.REQUIRED, validateNewPassword(""))
        assertEquals(InputError.TOO_SHORT, validateNewPassword("a".repeat(7)))
        assertNull(validateNewPassword("a".repeat(8)))
        assertNull(validateNewPassword("a".repeat(128)))
        assertEquals(InputError.TOO_LONG, validateNewPassword("a".repeat(129)))
    }

    @Test fun `contrasena del login solo obligatoria`() {
        assertEquals(InputError.REQUIRED, validateLoginPassword(""))
        assertNull(validateLoginPassword("x"))
    }
}
