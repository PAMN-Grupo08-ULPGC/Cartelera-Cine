package es.ulpgc.pamn.carteleracine.backend.email

import org.slf4j.LoggerFactory

private val logger = LoggerFactory.getLogger("DevelopmentEmail")

/** Envío de desarrollo (decisión 4): escribe el correo completo en el registro, enlace incluido. Solo para local. */
object LogEmailSender : EmailSender {
    override suspend fun send(message: EmailMessage) {
        logger.info("[correo de desarrollo] Para: {} · Asunto: {}\n{}", message.to, message.subject, message.body)
    }
}
