package es.ulpgc.pamn.carteleracine.ui.auth

/** Por qué un campo del formulario no es válido; la pantalla elige el texto. */
enum class InputError {
    REQUIRED, TOO_LONG, INVALID_EMAIL, TOO_SHORT,
    MISMATCH,       // las dos contraseñas no coinciden
    EMAIL_TAKEN,    // del servidor: 409 email-already-registered
    INVALID,        // del servidor: 400 con el campo rechazado, sin más detalle
}

/** Comprobaciones previas al envío (spec app 001, RF-01). La validación estricta es la del servidor. */
object AuthValidation {
    const val NAME_MAX_LENGTH = 100
    const val PASSWORD_MIN_LENGTH = 8
    const val PASSWORD_MAX_LENGTH = 128

    // Formato sencillo: texto, @, texto, punto, texto, sin espacios (spec, decisión 5)
    private val EMAIL_FORMAT = Regex("""^[^@\s]+@[^@\s]+\.[^@\s]+$""")

    fun validateName(name: String): InputError? = when {
        name.isBlank() -> InputError.REQUIRED
        name.trim().length > NAME_MAX_LENGTH -> InputError.TOO_LONG
        else -> null
    }

    fun validateEmail(email: String): InputError? = when {
        email.isBlank() -> InputError.REQUIRED
        !EMAIL_FORMAT.matches(email.trim()) -> InputError.INVALID_EMAIL
        else -> null
    }

    /** Contraseña de una cuenta nueva: de 8 a 128 caracteres, sin recortar espacios. */
    fun validateNewPassword(password: String): InputError? = when {
        password.isEmpty() -> InputError.REQUIRED
        password.length < PASSWORD_MIN_LENGTH -> InputError.TOO_SHORT
        password.length > PASSWORD_MAX_LENGTH -> InputError.TOO_LONG
        else -> null
    }

    /** La contraseña nueva se escribe dos veces: una errata dejaría al usuario sin acceso (spec app 004). */
    fun validateRepeatedPassword(password: String, repeated: String): InputError? = when {
        repeated.isEmpty() -> InputError.REQUIRED
        repeated != password -> InputError.MISMATCH
        else -> null
    }

    /** Al iniciar sesión solo se exige que no esté vacía: si es incorrecta, lo dice el servidor. */
    fun validateLoginPassword(password: String): InputError? =
        if (password.isEmpty()) InputError.REQUIRED else null
}
