package es.ulpgc.pamn.carteleracine.backend.auth

import es.ulpgc.pamn.carteleracine.backend.errors.ApiException
import es.ulpgc.pamn.carteleracine.backend.errors.FieldError
import io.ktor.http.HttpStatusCode

const val INVALID_CREDENTIALS = "/problems/invalid-credentials"
const val EMAIL_ALREADY_REGISTERED = "/problems/email-already-registered"
const val RESET_LINK_INVALID = "/problems/reset-link-invalid"

/** Mismo error si el correo no existe, la contraseña no coincide o la cuenta está de baja (RF-02). */
class InvalidCredentialsException :
    ApiException(HttpStatusCode.Unauthorized, INVALID_CREDENTIALS, "Invalid email or password")

/** El contrato pide `errors` en el campo email, para que la app lo marque (RF-01). */
class EmailAlreadyRegisteredException : ApiException(
    HttpStatusCode.Conflict, EMAIL_ALREADY_REGISTERED, "Email already registered",
    errors = listOf(FieldError("email", "Already registered")),
)

/** Mismo error si el código no existe, caducó, ya se usó, fue sustituido o la cuenta está de baja (RF-15). */
class ResetLinkInvalidException :
    ApiException(HttpStatusCode.Gone, RESET_LINK_INVALID, "The reset link has expired or was already used")
