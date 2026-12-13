package es.ulpgc.pamn.carteleracine.backend.catalog

import es.ulpgc.pamn.carteleracine.backend.errors.FieldError
import es.ulpgc.pamn.carteleracine.backend.errors.NotFoundException
import es.ulpgc.pamn.carteleracine.backend.errors.ValidationFailedException
import es.ulpgc.pamn.carteleracine.backend.errors.parseUuid
import java.time.Clock
import java.util.UUID

/** Reglas de la cartelera y el detalle: qué existe, qué está agotado y qué se ofrece (HU-04, HU-05). */
class CatalogService(private val repository: CatalogRepository, private val clock: Clock) {

    suspend fun cinemas(): List<Cinema> = repository.cinemas().map {
        Cinema(it.id.toString(), it.name, it.address, it.latitude, it.longitude)
    }

    /** Solo películas con alguna sesión futura no agotada, una vez cada una y por título. */
    suspend fun billboard(cinemaId: String): List<MovieSummary> {
        val id = uuid("cinemaId", cinemaId)
        if (!repository.cinemaExists(id)) throw NotFoundException()
        val taken = repository.takenSeatsByShowtime(clock.instant())
        return repository.futureShowtimes(id)
            .filter { (taken[it.id] ?: 0) < it.capacity }
            .map { it.movie }
            .distinctBy { it.id }
            .sortedBy { it.title }
            .map {
                MovieSummary(
                    it.id.toString(), it.title, it.genre, it.durationMinutes, it.ageRating, it.posterUrl,
                )
            }
    }

    /** Detalle de la película en el cine con sus sesiones futuras; 404 si no hay ninguna. */
    suspend fun detail(cinemaId: String, movieId: String): MovieDetail {
        val cinema = uuid("cinemaId", cinemaId)
        val movie = uuid("movieId", movieId)
        val info = repository.movieInCinema(cinema, movie) ?: throw NotFoundException()
        val taken = repository.takenSeatsByShowtime(clock.instant())
        val showtimes = repository.futureShowtimes(cinema)
            .filter { it.movie.id == movie }
            .map {
                ShowtimeSummary(
                    id = it.id.toString(),
                    startsAt = it.startsAt.toString(),
                    hallName = it.hallName,
                    priceCents = it.priceCents,
                    isSoldOut = (taken[it.id] ?: 0) >= it.capacity,
                )
            }
        if (showtimes.isEmpty()) throw NotFoundException()
        return MovieDetail(
            id = info.id.toString(),
            title = info.title,
            genre = info.genre,
            durationMinutes = info.durationMinutes,
            ageRating = info.ageRating,
            posterUrl = info.posterUrl,
            synopsis = info.synopsis,
            showtimes = showtimes,
        )
    }

    private fun uuid(field: String, text: String): UUID =
        parseUuid(text) ?: throw ValidationFailedException(listOf(FieldError(field, "Must be a valid UUID")))
}
