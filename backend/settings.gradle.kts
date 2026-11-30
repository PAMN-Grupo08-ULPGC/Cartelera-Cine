plugins {
    // Descarga automáticamente el JDK indicado en jvmToolchain si no está instalado
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

rootProject.name = "cartelera-backend"
