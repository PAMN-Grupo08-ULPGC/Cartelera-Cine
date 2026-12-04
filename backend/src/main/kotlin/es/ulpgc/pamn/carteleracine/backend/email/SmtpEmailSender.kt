package es.ulpgc.pamn.carteleracine.backend.email

import es.ulpgc.pamn.carteleracine.backend.config.EmailConfig
import jakarta.mail.Authenticator
import jakarta.mail.Message
import jakarta.mail.PasswordAuthentication
import jakarta.mail.Session
import jakarta.mail.Transport
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Properties

/** Envía los correos por el SMTP de Gmail con una contraseña de aplicación (ADR-018). */
class SmtpEmailSender(private val config: EmailConfig) : EmailSender {

    private val session = Session.getInstance(smtpProperties(), object : Authenticator() {
        override fun getPasswordAuthentication() = PasswordAuthentication(config.address, config.appPassword)
    })

    override suspend fun send(message: EmailMessage) {
        val mime = toMimeMessage(message)
        withContext(Dispatchers.IO) { Transport.send(mime) }   // bloquea mientras habla con Gmail
    }

    /** Separado del envío para probarlo sin conectarse a Gmail. */
    internal fun toMimeMessage(message: EmailMessage) = MimeMessage(session).apply {
        setFrom(InternetAddress(config.address))
        setRecipient(Message.RecipientType.TO, InternetAddress(message.to))
        setSubject(message.subject, UTF_8)
        setText(message.body, UTF_8)
    }

    override fun toString() = "SmtpEmailSender"

    private companion object {
        const val HOST = "smtp.gmail.com"
        const val PORT = 587                 // STARTTLS: la conexión empieza en claro y pasa a cifrada
        const val TIMEOUT_MILLIS = 10_000    // Gmail lento o caído no deja la tarea colgada
        const val UTF_8 = "UTF-8"

        fun smtpProperties() = Properties().apply {
            put("mail.smtp.host", HOST)
            put("mail.smtp.port", PORT.toString())
            put("mail.smtp.auth", "true")
            put("mail.smtp.starttls.enable", "true")
            put("mail.smtp.starttls.required", "true")         // sin cifrado, no se envía nada
            put("mail.smtp.ssl.checkserveridentity", "true")   // el certificado tiene que ser de smtp.gmail.com
            for (key in listOf("connectiontimeout", "timeout", "writetimeout")) {
                put("mail.smtp.$key", TIMEOUT_MILLIS.toString())
            }
        }
    }
}
