package es.ulpgc.pamn.carteleracine.backend.auth

import es.ulpgc.pamn.carteleracine.backend.database.dbQuery
import es.ulpgc.pamn.carteleracine.backend.email.EmailSender
import org.jetbrains.exposed.v1.jdbc.Database
import java.time.Clock

/** Recuperación de contraseña (HU-12, RF-15): las rutas solo reciben y responden. */
class PasswordResetService(
    private val database: Database,
    private val resets: PasswordResetRepository,
    private val emailSender: EmailSender,
    private val passwordResetUrl: String,
    private val clock: Clock,
) {
    /** El trabajo de fondo de la petición del correo (RF-15): nada de esto llega a la respuesta. */
    suspend fun sendResetEmail(email: String) {
        val code = SessionTokens.generate()   // 32 bytes aleatorios, como un token de sesión (ADR-014)
        val recipient = database.dbQuery {
            resets.findActiveAccount(email)
                ?.also { resets.replaceUnusedCodes(it.userId, SessionTokens.fingerprintOf(code), clock.instant()) }
        } ?: return                            // sin cuenta activa: no se envía nada
        // Después del commit: el envío a Gmail no tiene ocupada una conexión del pool
        emailSender.send(PasswordResetEmail.compose(recipient.email, recipient.name, passwordResetUrl, code))
    }
}
