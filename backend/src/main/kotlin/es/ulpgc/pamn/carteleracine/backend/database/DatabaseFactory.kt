package es.ulpgc.pamn.carteleracine.backend.database

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import es.ulpgc.pamn.carteleracine.backend.config.DatabaseConfig
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.v1.jdbc.Database
import org.slf4j.LoggerFactory

private val logger = LoggerFactory.getLogger("DatabaseFactory")
private const val SCHEMA_LOCATION = "classpath:db/migration"
private const val SEED_LOCATION = "classpath:db/seed"
private const val CONNECTION_TIMEOUT_MILLIS = 5_000L

/** Abre el pool, deja el esquema en su última versión y conecta Exposed (INF-01, INF-04). */
fun Application.connectDatabase(config: DatabaseConfig, isSeedDataEnabled: Boolean): Database {
    // Si PostgreSQL no responde, HikariDataSource lanza una excepción y el servidor no llega a arrancar
    val dataSource = try {
        HikariDataSource(HikariConfig().apply {
            jdbcUrl = config.url
            username = config.user
            password = config.password
            maximumPoolSize = config.poolSize
            connectionTimeout = CONNECTION_TIMEOUT_MILLIS
            poolName = "cartelera"
        })
    } catch (e: Exception) {
        // DatabaseConfig.toString() no incluye la contraseña
        logger.error("No se pudo conectar a PostgreSQL con $config: ${e.cause?.message ?: e.message}")
        throw e
    }
    monitor.subscribe(ApplicationStopped) { dataSource.close() }   // devuelve las conexiones al parar

    val locations = if (isSeedDataEnabled) arrayOf(SCHEMA_LOCATION, SEED_LOCATION) else arrayOf(SCHEMA_LOCATION)
    // Flyway abre y cierra sus propias conexiones: así no compite con el pool, sea cual sea DB_POOL_SIZE
    Flyway.configure().dataSource(config.url, config.user, config.password)
        .locations(*locations).load().migrate()

    return Database.connect(dataSource)
}
