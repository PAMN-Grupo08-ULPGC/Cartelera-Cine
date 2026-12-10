package es.ulpgc.pamn.carteleracine.ui.navigation

import java.net.URI

private const val LINK_SCHEME = "cartelera"
private const val LINK_HOST = "restablecer-contrasena"
private const val CODE_PARAMETER = "token="

/**
 * El código del enlace `cartelera://restablecer-contrasena?token=…` del correo.
 * Devuelve `null` si [link] no es ese enlace, y una cadena vacía si lo es pero llega sin código.
 */
fun resetCodeFrom(link: String?): String? {
    val uri = link?.let { runCatching { URI(it) }.getOrNull() } ?: return null
    if (uri.scheme != LINK_SCHEME || uri.host != LINK_HOST) return null
    return uri.query.orEmpty().split('&')
        .firstOrNull { it.startsWith(CODE_PARAMETER) }
        ?.removePrefix(CODE_PARAMETER)
        .orEmpty()
}
