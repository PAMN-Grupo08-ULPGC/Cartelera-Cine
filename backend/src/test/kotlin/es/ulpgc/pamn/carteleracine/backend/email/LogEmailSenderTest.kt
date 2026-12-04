package es.ulpgc.pamn.carteleracine.backend.email

import es.ulpgc.pamn.carteleracine.backend.support.captureLogs
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** El envío de desarrollo (decisión 4) y lo que EmailMessage deja ver de sí mismo. */
class LogEmailSenderTest {

    private val message = EmailMessage("ana@correo.es", "Restablece tu contraseña", "Tu enlace: https://cartelera.test/x?token=abc")

    @Test
    fun `writes the whole email in the log`() {
        val events = captureLogs("DevelopmentEmail") { runBlocking { LogEmailSender.send(message) } }

        val text = events.single().formattedMessage
        assertContains(text, "[correo de desarrollo]")
        assertContains(text, message.to)
        assertContains(text, message.subject)
        assertContains(text, message.body)
    }

    @Test
    fun `an email message never shows its recipient or body in toString`() {
        assertEquals("EmailMessage(***)", message.toString())
        assertFalse(message.to in message.toString())
        assertFalse("token" in message.toString())
    }
}
