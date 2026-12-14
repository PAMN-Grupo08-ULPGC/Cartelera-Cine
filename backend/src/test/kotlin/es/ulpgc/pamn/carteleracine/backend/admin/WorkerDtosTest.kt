package es.ulpgc.pamn.carteleracine.backend.admin

import es.ulpgc.pamn.carteleracine.backend.auth.UsersTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Las reglas de los cuerpos del alta y de la modificación (spec 006, sección 2). */
class WorkerDtosTest {

    private fun createErrors(name: String = "Luis Pérez", email: String = "luis@correo.es") =
        CreateWorkerRequest(name, email).validate().map { it.field }

    private fun updateErrors(name: String? = null, email: String? = null, isActive: Boolean? = null) =
        UpdateWorkerRequest(name, email, isActive).validate().map { it.field }

    @Test
    fun `a valid creation has no errors and is normalized`() {
        val request = CreateWorkerRequest("  Luis Pérez ", " Luis@Correo.ES ")
        assertTrue(request.validate().isEmpty())
        assertEquals("Luis Pérez", request.trimmedName)
        assertEquals("luis@correo.es", request.normalizedEmail)
    }

    @Test
    fun `each invalid creation field is reported by name`() {
        assertEquals(listOf("name"), createErrors(name = "   "))
        assertEquals(listOf("name"), createErrors(name = "Luis\u0000"))
        assertEquals(listOf("name"), createErrors(name = "a".repeat(UsersTable.NAME_MAX_LENGTH + 1)))
        assertEquals(listOf("email"), createErrors(email = "luis@correo"))
    }

    @Test
    fun `an update needs at least one field and only accepts reactivating`() {
        assertEquals(listOf("body"), updateErrors())
        assertEquals(listOf("isActive"), updateErrors(isActive = false))
        assertTrue(updateErrors(isActive = true).isEmpty())
        assertTrue(updateErrors(name = "Luis").isEmpty())
        assertTrue(updateErrors(email = "luis@correo.es").isEmpty())
    }

    @Test
    fun `an update validates the fields it sends`() {
        assertEquals(listOf("name"), updateErrors(name = " "))
        assertEquals(listOf("email"), updateErrors(email = "no-es-un-correo"))
        assertEquals("luis@correo.es", UpdateWorkerRequest(email = " LUIS@correo.es").normalizedEmail)
    }

    @Test
    fun `toString shows no personal data`() {
        assertEquals("CreateWorkerRequest(***)", CreateWorkerRequest("Luis", "luis@correo.es").toString())
        assertEquals("UpdateWorkerRequest(***)", UpdateWorkerRequest(email = "luis@correo.es").toString())
    }
}
