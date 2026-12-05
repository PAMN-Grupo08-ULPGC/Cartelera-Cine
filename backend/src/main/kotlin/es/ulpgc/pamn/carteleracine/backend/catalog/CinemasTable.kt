package es.ulpgc.pamn.carteleracine.backend.catalog

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.java.javaUUID

/** Tabla cinemas de V1, con lo que usa la compra: Alejandro la amplía (dirección, coordenadas, zona horaria). */
object CinemasTable : Table("cinemas") {
    private const val NAME_MAX_LENGTH = 100

    val id = javaUUID("id")
    val name = varchar("name", NAME_MAX_LENGTH)
    override val primaryKey = PrimaryKey(id)
}
