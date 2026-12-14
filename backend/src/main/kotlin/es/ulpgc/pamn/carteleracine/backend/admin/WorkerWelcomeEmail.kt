package es.ulpgc.pamn.carteleracine.backend.admin

import es.ulpgc.pamn.carteleracine.backend.auth.PASSWORD_RESET_VALIDITY
import es.ulpgc.pamn.carteleracine.backend.auth.PasswordResetEmail
import es.ulpgc.pamn.carteleracine.backend.email.EmailMessage

/** El correo de alta de un trabajador (spec 006, decisión 2): el enlace y el código de la recuperación de contraseña. */
object WorkerWelcomeEmail {
    const val SUBJECT = "Tu cuenta de trabajador de Cartelera de Cine"

    fun compose(to: String, name: String, baseUrl: String, code: String) = EmailMessage(
        to = to,
        subject = SUBJECT,
        body = """
            Hola, $name:

            El administrador de Cartelera de Cine te ha dado de alta como trabajador.
            Para elegir tu contraseña, abre este enlace:

            ${PasswordResetEmail.linkFor(baseUrl, code)}

            Si el enlace no abre la aplicación, escribe este código en la pantalla de la nueva contraseña:

            $code

            El enlace y el código caducan en ${PASSWORD_RESET_VALIDITY.toMinutes()} minutos y solo sirven una vez.
            Si caducan, pide otro con «¿Olvidaste tu contraseña?» en el inicio de sesión, con este mismo correo.
        """.trimIndent(),
    )
}
