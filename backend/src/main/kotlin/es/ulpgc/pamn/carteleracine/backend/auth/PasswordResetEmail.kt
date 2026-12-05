package es.ulpgc.pamn.carteleracine.backend.auth

import es.ulpgc.pamn.carteleracine.backend.email.EmailMessage
import java.time.Duration

/** Validez del código del correo (RF-15). */
val PASSWORD_RESET_VALIDITY: Duration = Duration.ofMinutes(30)

/** El correo de recuperación (decisiones 1 y 5): en español y en texto plano. */
object PasswordResetEmail {
    const val SUBJECT = "Restablece tu contraseña de Cartelera de Cine"

    /** La dirección base más el código; con `&` si la base ya lleva parámetros. Base64 URL no necesita escaparse. */
    fun linkFor(baseUrl: String, code: String): String {
        val separator = if ('?' in baseUrl) '&' else '?'
        return "$baseUrl${separator}token=$code"
    }

    fun compose(to: String, name: String, baseUrl: String, code: String) = EmailMessage(
        to = to,
        subject = SUBJECT,
        body = """
            Hola, $name:

            Hemos recibido una petición para restablecer la contraseña de tu cuenta de Cartelera de Cine.
            Para elegir una nueva, abre este enlace:

            ${linkFor(baseUrl, code)}

            Si el enlace no abre la aplicación, escribe este código en la pantalla de la nueva contraseña:

            $code

            El enlace y el código caducan en ${PASSWORD_RESET_VALIDITY.toMinutes()} minutos y solo sirven una vez.

            Si no has pedido este cambio, ignora este correo: tu contraseña no cambia.
        """.trimIndent(),
    )
}
