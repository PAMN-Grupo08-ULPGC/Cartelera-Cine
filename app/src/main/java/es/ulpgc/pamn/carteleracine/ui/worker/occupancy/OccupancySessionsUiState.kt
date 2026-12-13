package es.ulpgc.pamn.carteleracine.ui.worker.occupancy

import es.ulpgc.pamn.carteleracine.data.occupancy.OccupancyError
import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.CinemaShowtime
import java.time.LocalDate
import java.time.ZoneId

enum class OccupancySessionsStatus { LOADING, CONTENT, EMPTY, ERROR }

/** Navegación de un solo uso que pide el ViewModel. */
sealed interface SessionsNavigation {
    data object Login : SessionsNavigation
    data object RoleHome : SessionsNavigation
}

data class OccupancySessionsUiState(
    val status: OccupancySessionsStatus = OccupancySessionsStatus.LOADING,
    val cinemas: List<Cinema> = emptyList(),
    val selectedCinema: Cinema? = null,
    val selectedDate: LocalDate = LocalDate.now(),
    val today: LocalDate = LocalDate.now(),
    val zone: ZoneId = ZoneId.systemDefault(),
    val sessions: List<CinemaShowtime> = emptyList(),
    val isRefreshing: Boolean = false,
    val error: OccupancyError? = null,
    val navigation: SessionsNavigation? = null,
)
