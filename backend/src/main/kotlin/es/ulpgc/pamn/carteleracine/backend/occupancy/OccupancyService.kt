package es.ulpgc.pamn.carteleracine.backend.occupancy

import es.ulpgc.pamn.carteleracine.backend.errors.FieldError
import es.ulpgc.pamn.carteleracine.backend.errors.NotFoundException
import es.ulpgc.pamn.carteleracine.backend.errors.ValidationFailedException
import es.ulpgc.pamn.carteleracine.backend.errors.parseUuid
import java.time.Clock
import java.time.LocalDate
import java.util.UUID

/** Reglas del aforo: el día del cine, la fecha por defecto y los errores de la consulta (RF-14). */
class OccupancyService(private val repository: OccupancyRepository, private val clock: Clock) {

    /** Sesiones del día local del cine; sin fecha, hoy en el cine. */
    suspend fun showtimes(cinemaId: String, date: String?): List<CinemaShowtime> {
        val id = uuid("cinemaId", cinemaId)
        val zone = repository.cinemaZone(id) ?: throw NotFoundException()
        val day = date?.let(::parseDate) ?: LocalDate.now(clock.withZone(zone))
        val from = day.atStartOfDay(zone).toInstant()
        val until = day.plusDays(1).atStartOfDay(zone).toInstant()
        return repository.showtimesBetween(id, from, until).map {
            CinemaShowtime(it.id.toString(), it.movieTitle, it.hallName, it.startsAt.toString())
        }
    }

    suspend fun occupancy(showtimeId: String): Occupancy {
        val id = uuid("showtimeId", showtimeId)
        val info = repository.occupancyOf(id) ?: throw NotFoundException()
        return Occupancy(info.showtimeId.toString(), info.capacity, info.soldCount, info.validatedCount)
    }

    private fun parseDate(text: String): LocalDate =
        runCatching { LocalDate.parse(text) }.getOrNull()
            ?: throw ValidationFailedException(listOf(FieldError("date", "Must be a date (YYYY-MM-DD)")))

    private fun uuid(field: String, text: String): UUID =
        parseUuid(text) ?: throw ValidationFailedException(listOf(FieldError(field, "Must be a valid UUID")))
}
