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

    testImplementation(libs.ktor.server.test.host)         // probar rutas sin abrir un puerto
    testImplementation(libs.kotlin.test.junit)
}
