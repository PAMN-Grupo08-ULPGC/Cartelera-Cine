package es.ulpgc.pamn.carteleracine.backend.catalog

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.java.javaUUID

/** Tabla cinemas de V1: los cines con su ubicación y su zona horaria (RF-13). */
object CinemasTable : Table("cinemas") {
    private const val NAME_MAX_LENGTH = 100
    private const val ADDRESS_MAX_LENGTH = 200

    val id = javaUUID("id")
    val name = varchar("name", NAME_MAX_LENGTH)
    val address = varchar("address", ADDRESS_MAX_LENGTH)
    val latitude = double("latitude")
    val longitude = double("longitude")
    val timeZone = text("time_zone")   // el día del aforo es el local del cine (RF-14)
    override val primaryKey = PrimaryKey(id)
}
