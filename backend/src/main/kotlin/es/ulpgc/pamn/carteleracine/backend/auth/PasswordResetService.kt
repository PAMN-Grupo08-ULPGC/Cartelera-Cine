package es.ulpgc.pamn.carteleracine.backend.auth

import es.ulpgc.pamn.carteleracine.backend.database.dbQuery
import es.ulpgc.pamn.carteleracine.backend.email.EmailSender
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.jdbc.Database
import java.time.Clock
import java.time.temporal.ChronoUnit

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

    /**
     * RF-15: todo o nada en una transacción. Orden de bloqueo: código → cuenta → sesiones.
     * Inventado, usado, sustituido, caducado o de una cuenta de baja: el mismo 410, sin tocar nada.
     */
    suspend fun resetPassword(request: PasswordReset) {
        // Argon2id es trabajo de CPU: se calcula antes, sin tener una conexión del pool ocupada
        val passwordHash = withContext(Dispatchers.Default) { PasswordHasher.hash(request.newPassword) }
        val fingerprint = SessionTokens.fingerprintOf(request.token)
        database.dbQuery {
            val code = resets.lockUnusedCode(fingerprint) ?: throw ResetLinkInvalidException()
            val now = clock.instant().truncatedTo(ChronoUnit.MILLIS)   // después del bloqueo, como en el pago
            if (!now.isBefore(code.expiresAt)) throw ResetLinkInvalidException()   // desde expiresAt, incluido
            resets.markUsed(fingerprint, now)
            // La excepción deshace también markUsed: el código de una cuenta de baja no se gasta
            if (!resets.changePassword(code.userId, passwordHash, now)) throw ResetLinkInvalidException()
            resets.closeAllSessions(code.userId)
        }
    }
}
