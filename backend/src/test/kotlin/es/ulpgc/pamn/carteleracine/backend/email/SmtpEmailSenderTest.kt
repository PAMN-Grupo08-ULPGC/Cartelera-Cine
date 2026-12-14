package es.ulpgc.pamn.carteleracine.backend.email

import es.ulpgc.pamn.carteleracine.backend.config.EmailConfig
import jakarta.mail.Message
import jakarta.mail.internet.InternetAddress
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** El mensaje que se enviaría a Gmail, construido sin conectarse (ADR-018). */
class SmtpEmailSenderTest {

    private val sender = SmtpEmailSender(EmailConfig(FROM, "clavedeaplicacion"))
    private val message = EmailMessage(TO, "Restablece tu contraseña", "Hola, Begoña:\nEste es tu código: ñandú-áéíóú")

    @Test
    fun `builds a plain text message from the Gmail account to the recipient`() {
        val mime = sender.toMimeMessage(message).apply { saveChanges() }   // saveChanges escribe las cabeceras

        assertEquals(listOf(InternetAddress(FROM)), mime.from.toList())
        assertEquals(listOf(InternetAddress(TO)), mime.getRecipients(Message.RecipientType.TO).toList())
        assertEquals(message.subject, mime.subject)       // tildes y eñes se leen igual que se escribieron
        assertEquals(message.body, mime.content)
        assertContains(mime.contentType.lowercase(), "text/plain")
        assertContains(mime.contentType.lowercase(), "charset=utf-8")
    }

    @Test
    fun `the session requires encryption and checks the server identity`() {
        val properties = sender.toMimeMessage(message).session.properties
        assertEquals("smtp.gmail.com", properties["mail.smtp.host"])
        assertEquals("true", properties["mail.smtp.starttls.required"])
        assertEquals("true", properties["mail.smtp.ssl.checkserveridentity"])
        assertEquals("true", properties["mail.smtp.auth"])
    }

    @Test
    fun `toString does not show the account`() {
        assertEquals("SmtpEmailSender", sender.toString())
    }

    private companion object {
        const val FROM = "cuenta-de-prueba@gmail.com"
        const val TO = "begona@correo.es"
    }
}
