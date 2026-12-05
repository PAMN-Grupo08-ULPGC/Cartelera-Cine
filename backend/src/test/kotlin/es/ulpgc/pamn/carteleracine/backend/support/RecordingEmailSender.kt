package es.ulpgc.pamn.carteleracine.backend.support

import es.ulpgc.pamn.carteleracine.backend.email.EmailMessage
import es.ulpgc.pamn.carteleracine.backend.email.EmailSender
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.seconds

/** EmailSender de los tests: guarda los correos «enviados» y deja esperar al siguiente. Nunca usa Gmail. */
class RecordingEmailSender : EmailSender {
    private val sent = Channel<EmailMessage>(Channel.UNLIMITED)

    override suspend fun send(message: EmailMessage) {
        sent.send(message)
    }

    /** El siguiente correo enviado. La cola trabaja en segundo plano: se espera como mucho 5 s. */
    suspend fun next(): EmailMessage = withTimeout(MAX_WAIT) { sent.receive() }

    /** No queda ningún correo enviado sin leer. */
    val isEmpty: Boolean get() = sent.isEmpty

    private companion object {
        val MAX_WAIT = 5.seconds
    }
}

/** El código que lleva el enlace de un correo de recuperación. */
fun EmailMessage.resetCode(): String = Regex("""[?&]token=([A-Za-z0-9_-]+)""").find(body)!!.groupValues[1]
