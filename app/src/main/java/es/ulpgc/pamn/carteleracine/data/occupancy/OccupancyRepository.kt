package es.ulpgc.pamn.carteleracine.data.occupancy

import es.ulpgc.pamn.carteleracine.data.catalog.CatalogRepository
import es.ulpgc.pamn.carteleracine.data.remote.ApiService
import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.CinemaShowtime
import es.ulpgc.pamn.carteleracine.data.remote.dto.Occupancy
import retrofit2.HttpException
import java.io.IOException
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException

/** Lo que puede salir mal al consultar el aforo, sin detalles de HTTP. */
enum class OccupancyError { NETWORK, UNAUTHORIZED, FORBIDDEN, NOT_FOUND, UNEXPECTED }

sealed interface CinemasResult {
    data class Loaded(val cinemas: List<Cinema>, val selected: Cinema) : CinemasResult
    data class Failed(val error: OccupancyError) : CinemasResult
}

sealed interface ShowtimesResult {
    data class Loaded(val showtimes: List<CinemaShowtime>) : ShowtimesResult
    data class Failed(val error: OccupancyError) : ShowtimesResult
}

sealed interface OccupancyResult {
    data class Loaded(val occupancy: Occupancy) : OccupancyResult
    data class Failed(val error: OccupancyError) : OccupancyResult
}

class OccupancyRepository(
    private val api: ApiService,
    private val catalog: CatalogRepository,
) {
    /** Cines para el selector: el activo guardado o, si no existe, el primero. */
    suspend fun cinemas(): CinemasResult = try {
        val cinemas = api.getCinemas()
        if (cinemas.isEmpty()) {
            CinemasResult.Failed(OccupancyError.NOT_FOUND)
        } else {
            val active = catalog.activeCinema()
            val selected = cinemas.firstOrNull { it.id == active?.id } ?: cinemas.first()
            CinemasResult.Loaded(cinemas, selected)
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        CinemasResult.Failed(error.toOccupancyError())
    }

    /** Sesiones de un cine en el día elegido; la lista puede venir vacía. */
    suspend fun showtimes(cinemaId: String, date: LocalDate): ShowtimesResult = try {
        ShowtimesResult.Loaded(api.getCinemaShowtimes(cinemaId, date.toString()))
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        ShowtimesResult.Failed(error.toOccupancyError())
    }

    /** Aforo de una sesión. */
    suspend fun occupancy(showtimeId: String): OccupancyResult = try {
        OccupancyResult.Loaded(api.getShowtimeOccupancy(showtimeId))
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        OccupancyResult.Failed(error.toOccupancyError())
    }
}

private fun Throwable.toOccupancyError(): OccupancyError = when (this) {
    is IOException -> OccupancyError.NETWORK
    is HttpException -> when (code()) {
        401 -> OccupancyError.UNAUTHORIZED
        403 -> OccupancyError.FORBIDDEN
        404 -> OccupancyError.NOT_FOUND
        else -> OccupancyError.UNEXPECTED
    }
    else -> OccupancyError.UNEXPECTED
}
