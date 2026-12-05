package es.ulpgc.pamn.carteleracine.backend.config

import io.ktor.server.config.ApplicationConfig
import org.slf4j.LoggerFactory

private val logger = LoggerFactory.getLogger("AppConfig")

data class DatabaseConfig(val url: String, val user: String, val password: String, val poolSize: Int) {
    // Sin la contraseña, para que nunca acabe en el registro por accidente
    override fun toString() = "DatabaseConfig(url=$url, user=$user, poolSize=$poolSize)"
}

data class AdminCredentials(val email: String, val password: String) {
    override fun toString() = "AdminCredentials(email=$email)"
}

/** 256 bits: el tamaño de la salida de SHA-256, el mínimo del RFC 2104 para la clave de un HMAC. */
const val QR_SECRET_MIN_LENGTH = 32

data class AppConfig(
    val database: DatabaseConfig,
    val isSeedDataEnabled: Boolean,
    val initialAdmin: AdminCredentials?,   // null si falta alguna de las dos variables
    val qrSecret: String,
) {
    // Sin la clave del QR, para que nunca acabe en el registro por accidente (RNF-10)
    override fun toString() =
        "AppConfig(database=$database, isSeedDataEnabled=$isSeedDataEnabled, initialAdmin=$initialAdmin)"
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
    )
    if (config.isSeedDataEnabled) {
        logger.warn("SEED_DATA_ENABLED=true: se cargan datos de prueba. Nunca en producción.")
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

private fun ApplicationConfig.readInitialAdmin(): AdminCredentials? {
    val email = propertyOrNull("admin.email")?.getString()?.takeIf { it.isNotBlank() }
    val password = propertyOrNull("admin.password")?.getString()?.takeIf { it.isNotBlank() }
    return if (email != null && password != null) AdminCredentials(email, password) else null
}
