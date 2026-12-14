package es.ulpgc.pamn.carteleracine.backend.auth

import es.ulpgc.pamn.carteleracine.backend.config.AdminCredentials
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.slf4j.LoggerFactory
import java.util.UUID

private val logger = LoggerFactory.getLogger("AdminBootstrap")
const val MIN_PASSWORD_LENGTH = 8          // el mismo mínimo que el registro de clientes
private const val INITIAL_ADMIN_NAME = "Administrador"

/**
 * Crea el primer ADMIN con las variables de entorno si todavía no hay ninguno (INF-09).
 * Si ya existe alguno no cambia nada, aunque las variables sean otras. Se llama una vez, al arrancar.
 */
fun createInitialAdminIfMissing(database: Database, credentials: AdminCredentials?) = transaction(database) {
    val hasAdmin = UsersTable.select(UsersTable.id).where { UsersTable.role eq Role.ADMIN }.limit(1).any()
    when {
        hasAdmin -> Unit
        credentials == null ->
            logger.warn("No hay ninguna cuenta ADMIN y faltan ADMIN_EMAIL o ADMIN_PASSWORD: no se crea ninguna")
        credentials.password.length < MIN_PASSWORD_LENGTH ->
            logger.warn("ADMIN_PASSWORD tiene menos de $MIN_PASSWORD_LENGTH caracteres: no se crea la cuenta ADMIN")
        else -> {
            UsersTable.insert {
                it[id] = UUID.randomUUID()
                it[name] = INITIAL_ADMIN_NAME
                it[email] = credentials.email.lowercase()      // el esquema exige minúsculas
                it[passwordHash] = PasswordHasher.hash(credentials.password)
                it[role] = Role.ADMIN
                it[isActive] = true
            }
            logger.info("Cuenta ADMIN inicial creada")
        }
    }
}
