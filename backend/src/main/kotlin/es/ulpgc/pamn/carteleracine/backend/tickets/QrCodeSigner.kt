package es.ulpgc.pamn.carteleracine.backend.tickets

import es.ulpgc.pamn.carteleracine.backend.errors.parseUuid
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

private const val VERSION = "v1"          // permite cambiar la clave o el formato más adelante
private const val ALGORITHM = "HmacSHA256"
private const val PARTS = 3               // versión, id de la entrada y firma

/** Firma y comprueba el QR de las entradas: `v1.<ticketId>.<firma>` (ADR-017, RNF-05). */
class QrCodeSigner(secret: String) {

    private val key = SecretKeySpec(secret.toByteArray(Charsets.UTF_8), ALGORITHM)

    fun sign(ticketId: UUID): String {
        val payload = "$VERSION.$ticketId"
        return "$payload.${signatureOf(payload)}"
    }

    /** El id de la entrada si el QR es auténtico; null si está alterado, es falso o no tiene el formato. */
    fun verify(qrCode: String): UUID? {
        val parts = qrCode.split('.')
        if (parts.size != PARTS || parts[0] != VERSION) return null
        val ticketId = parseUuid(parts[1]) ?: return null
        val expected = signatureOf("$VERSION.${parts[1]}")
        // Tiempo constante: el tiempo de respuesta no revela cuántos caracteres de la firma acertó
        val isAuthentic = MessageDigest.isEqual(expected.toByteArray(), parts[2].toByteArray())
        return if (isAuthentic) ticketId else null
    }

    // Mac no se puede usar desde dos hilos a la vez: uno nuevo por llamada, con la clave ya preparada
    private fun signatureOf(payload: String): String {
        val mac = Mac.getInstance(ALGORITHM).apply { init(key) }
        val signature = mac.doFinal(payload.toByteArray(Charsets.UTF_8))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(signature)
    }

    override fun toString() = "QrCodeSigner"   // nunca la clave
}
