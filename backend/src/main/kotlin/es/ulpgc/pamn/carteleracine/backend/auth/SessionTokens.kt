package es.ulpgc.pamn.carteleracine.backend.auth

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.HexFormat

/** El token de sesión que recibe el cliente y la huella que se guarda en la base de datos (INF-06). */
object SessionTokens {
    private const val TOKEN_LENGTH_BYTES = 32
    private val random = SecureRandom()
    private val base64Url = Base64.getUrlEncoder().withoutPadding()

    /** 32 bytes aleatorios en Base64 URL-safe: 43 caracteres. Solo se entrega en claro una vez. */
    fun generate(): String = base64Url.encodeToString(ByteArray(TOKEN_LENGTH_BYTES).also(random::nextBytes))

    /** SHA-256 del token en hexadecimal (64 caracteres): es lo único que se guarda en `sessions`. */
    fun fingerprintOf(token: String): String =
        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8)))
}
