package es.ulpgc.pamn.carteleracine.backend.email

/** Un correo de texto plano. toString() no muestra el destinatario ni el cuerpo, que lleva el código (RNF-05). */
data class EmailMessage(val to: String, val subject: String, val body: String) {
    override fun toString() = "EmailMessage(***)"
}

/** Envía correos (ADR-018). Quien lo usa no sabe si van a Gmail o al registro. */
fun interface EmailSender {
    suspend fun send(message: EmailMessage)
}
