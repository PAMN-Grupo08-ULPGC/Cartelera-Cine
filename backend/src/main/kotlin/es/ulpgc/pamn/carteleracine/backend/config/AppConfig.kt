package es.ulpgc.pamn.carteleracine.backend.config

import io.ktor.server.config.ApplicationConfig
import org.slf4j.LoggerFactory
import java.net.URI

private val logger = LoggerFactory.getLogger("AppConfig")

data class DatabaseConfig(val url: String, val user: String, val password: String, val poolSize: Int) {
    // Sin la contraseña, para que nunca acabe en el registro por accidente
    override fun toString() = "DatabaseConfig(url=$url, user=$user, poolSize=$poolSize)"
}

data class AdminCredentials(val email: String, val password: String) {
    override fun toString() = "AdminCredentials(email=$email)"
}

/** Cuenta de Gmail que envía los correos (ADR-018). Nada de ella sale en el registro. */
data class EmailConfig(val address: String, val appPassword: String) {
    override fun toString() = "EmailConfig(***)"
}

/** 256 bits: el tamaño de la salida de SHA-256, el mínimo del RFC 2104 para la clave de un HMAC. */
const val QR_SECRET_MIN_LENGTH = 32

data class AppConfig(
    val database: DatabaseConfig,
    val isSeedDataEnabled: Boolean,
    val initialAdmin: AdminCredentials?,   // null si falta alguna de las dos variables
    val qrSecret: String,
    val passwordResetUrl: String,   // dirección base del enlace del correo (spec 005, decisión 1)
    val email: EmailConfig?,        // null = sin Gmail: los correos van al registro (decisión 4)
) {
    // Sin la clave del QR, para que nunca acabe en el registro por accidente (RNF-10)
    override fun toString() = "AppConfig(database=$database, isSeedDataEnabled=$isSeedDataEnabled, " +
        "initialAdmin=$initialAdmin, passwordResetUrl=$passwordResetUrl, email=$email)"
}

class InvalidConfigException(message: String) : RuntimeException(message)

/** Lee y valida la configuración; si algo no es válido, el servidor no arranca (INF-02). */
fun ApplicationConfig.toAppConfig(): AppConfig {
    val config = AppConfig(
        database = DatabaseConfig(
            url = requireText("database.url", "DB_URL"),
            user = requireText("database.user", "DB_USER"),
            password = requireText("database.password", "DB_PASSWORD"),
            poolSize = requirePositiveInt("database.poolSize", "DB_POOL_SIZE"),
        ),
        isSeedDataEnabled = requireBoolean("seedData.enabled", "SEED_DATA_ENABLED"),
        initialAdmin = readInitialAdmin(),
        qrSecret = requireQrSecret(),
        passwordResetUrl = requirePasswordResetUrl(),
        email = readEmailConfig(),
    )
    if (config.isSeedDataEnabled) {
        logger.warn("SEED_DATA_ENABLED=true: se cargan datos de prueba. Nunca en producción.")
    }
    if (config.email == null) {
        logger.warn(
            "Correo sin configurar (GMAIL_ADDRESS y GMAIL_APP_PASSWORD): " +
                "los correos solo se escriben en el registro. Nunca en producción.",
        )
    }
    return config
}

private fun ApplicationConfig.requireText(path: String, variable: String): String =
    propertyOrNull(path)?.getString()?.takeIf { it.isNotBlank() }
        ?: throw InvalidConfigException("Falta la variable de entorno $variable")

private fun ApplicationConfig.requirePositiveInt(path: String, variable: String): Int {
    val text = requireText(path, variable)
    return text.toIntOrNull()?.takeIf { it > 0 }
        ?: throw InvalidConfigException("$variable debe ser un entero mayor que 0 (vale \"$text\")")
}

private fun ApplicationConfig.requireBoolean(path: String, variable: String): Boolean =
    when (val text = requireText(path, variable).lowercase()) {
        "true" -> true
        "false" -> false
        else -> throw InvalidConfigException("$variable debe ser true o false (vale \"$text\")")
    }

private fun ApplicationConfig.requireQrSecret(): String {
    val secret = requireText("qr.secret", "QR_SECRET")
    if (secret.length < QR_SECRET_MIN_LENGTH) {
        throw InvalidConfigException("QR_SECRET debe tener al menos $QR_SECRET_MIN_LENGTH caracteres")
    }
    return secret
}

private fun ApplicationConfig.optionalText(path: String): String? =
    propertyOrNull(path)?.getString()?.takeIf { it.isNotBlank() }

/** Tiene que llevar esquema (https://…, o el de la app): el servidor solo le añade el código. */
private fun ApplicationConfig.requirePasswordResetUrl(): String {
    val url = requireText("passwordReset.url", "PASSWORD_RESET_URL")
    val hasScheme = runCatching { URI(url).scheme }.getOrNull() != null
    if (!hasScheme) {
        throw InvalidConfigException("PASSWORD_RESET_URL debe ser una dirección con esquema, como https://… (vale \"$url\")")
    }
    return url
}

/** Las dos variables o ninguna. Google muestra la contraseña de aplicación en grupos de 4 con espacios: se quitan. */
private fun ApplicationConfig.readEmailConfig(): EmailConfig? {
    val address = optionalText("email.gmailAddress")
    val appPassword = optionalText("email.gmailAppPassword")
    return when {
        address != null && appPassword != null -> EmailConfig(address, appPassword.filterNot(Char::isWhitespace))
        address == null && appPassword == null -> null
        address == null -> throw InvalidConfigException("Falta GMAIL_ADDRESS: GMAIL_APP_PASSWORD está definida y van juntas")
        else -> throw InvalidConfigException("Falta GMAIL_APP_PASSWORD: GMAIL_ADDRESS está definida y van juntas")
    }
}

private fun ApplicationConfig.readInitialAdmin(): AdminCredentials? {
    val email = optionalText("admin.email")
    val password = optionalText("admin.password")
    return if (email != null && password != null) AdminCredentials(email, password) else null
}
