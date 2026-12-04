plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)   // convierte data classes en JSON
    alias(libs.plugins.ktor)                   // tareas run, buildFatJar y, más adelante, imagen Docker
}

group = "es.ulpgc.pamn.carteleracine"
version = "0.1.0"

application {
    // Ktor arranca leyendo src/main/resources/application.yaml
    mainClass.set("io.ktor.server.netty.EngineMain")
}

kotlin {
    jvmToolchain(25)
}

dependencies {
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)                 // servidor HTTP
    implementation(libs.ktor.server.config.yaml)           // configuración en YAML
    implementation(libs.ktor.server.content.negotiation)   // elige el formato según la petición
    implementation(libs.ktor.serialization.kotlinx.json)   // ese formato: JSON
    implementation(libs.logback.classic)                   // registros
    implementation(libs.ktor.server.auth)                  // token Bearer (ADR-014)
    implementation(libs.ktor.server.status.pages)          // errores → ProblemDetail (ADR-020)
    implementation(libs.ktor.server.request.validation)    // límites de los DTO (ADR-020)
    implementation(libs.ktor.server.call.logging)          // una línea por petición (INF-12)
    implementation(libs.exposed.core)                      // tablas y consultas (ADR-013)
    implementation(libs.exposed.jdbc)
    implementation(libs.exposed.java.time)                 // timestamptz ↔ java.time.Instant
    implementation(libs.hikaricp)                          // pool de conexiones
    implementation(libs.flyway.core)                       // migraciones al arrancar
    implementation(libs.flyway.database.postgresql)
    implementation(libs.postgresql)                        // driver JDBC
    implementation(libs.password4j)                        // Argon2id (ADR-015)
    implementation(libs.angus.mail)                        // correo por SMTP de Gmail (ADR-018)

    testImplementation(libs.ktor.server.test.host)         // probar rutas sin abrir un puerto
    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.testcontainers.postgresql)     // PostgreSQL real en los tests (ADR-019)
}

// ./gradlew run carga backend/.env, si existe, como variables de entorno del servidor.
// compose.yaml lee el mismo fichero, así que hay una única configuración local.
tasks.named<JavaExec>("run") {
    val envFile = file(".env")
    if (envFile.exists()) {
        envFile.readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && "=" in it }
            .forEach { line ->
                val (name, value) = line.split("=", limit = 2)
                environment(name.trim(), value.trim())
            }
    }
}
