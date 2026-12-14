package es.ulpgc.pamn.carteleracine.backend.catalog

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.java.javaUUID

/** Tabla halls de V1, con las columnas que usan las reservas: Alejandro la amplía para la cartelera. */
object HallsTable : Table("halls") {
    private const val NAME_MAX_LENGTH = 50

    val id = javaUUID("id")
    val cinemaId = javaUUID("cinema_id").references(CinemasTable.id)
    val name = varchar("name", NAME_MAX_LENGTH)
    val gridRows = integer("grid_rows")         // filas de la cuadrícula, contando pasillos
    val gridColumns = integer("grid_columns")
    override val primaryKey = PrimaryKey(id)
}
