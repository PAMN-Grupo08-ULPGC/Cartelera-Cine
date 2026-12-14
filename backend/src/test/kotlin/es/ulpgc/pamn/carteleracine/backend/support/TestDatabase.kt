package es.ulpgc.pamn.carteleracine.backend.support

import org.testcontainers.DockerClientFactory
import org.testcontainers.postgresql.PostgreSQLContainer
import java.sql.DriverManager

/** PostgreSQL real y desechable, compartido por todos los tests de una ejecución (ADR-019). */
object TestDatabase {
    private const val IMAGE = "postgres:18-alpine"

    private val container: PostgreSQLContainer by lazy {
        check(DockerClientFactory.instance().isDockerAvailable) {
            "Los tests de base de datos necesitan Docker: arranca Docker Desktop y vuelve a ejecutarlos."
        }
        PostgreSQLContainer(IMAGE).apply { start() }
    }

    val url: String get() = container.jdbcUrl
    val user: String get() = container.username
    val password: String get() = container.password

    /** Crea otra base de datos vacía en el mismo contenedor, para los tests que deben empezar de cero. */
    fun createEmptyDatabase(name: String): String {
        DriverManager.getConnection(url, user, password).use { connection ->
            connection.createStatement().use { it.execute("CREATE DATABASE $name") }
        }
        return url.substringBeforeLast('/') + "/" + name
    }

    /** Devuelve la primera columna de la primera fila de [sql], como texto. */
    fun queryOne(url: String, sql: String): String =
        DriverManager.getConnection(url, user, password).use { connection ->
            connection.createStatement().executeQuery(sql).use { result -> result.next(); result.getString(1) }
        }

    /** Congela el contenedor: PostgreSQL deja de contestar sin cerrar las conexiones (escenario 11b). */
    fun pause() { container.dockerClient.pauseContainerCmd(container.containerId).exec() }

    fun unpause() { container.dockerClient.unpauseContainerCmd(container.containerId).exec() }

    /** Ejecuta una sentencia sin resultado (INSERT, UPDATE...). */
    fun execute(url: String, sql: String) {
        DriverManager.getConnection(url, user, password).use { connection ->
            connection.createStatement().use { it.execute(sql) }
        }
    }
}
