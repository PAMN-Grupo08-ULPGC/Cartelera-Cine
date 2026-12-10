package es.ulpgc.pamn.carteleracine.ui.detail

import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieDetail
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieSummary
import java.time.LocalDate
import java.time.ZoneId

enum class MovieDetailStatus { LOADING, CONTENT, OFFLINE, EMPTY, ERROR }
enum class MovieDetailUiError { NETWORK, NOT_FOUND, UNEXPECTED }

/** Navegación de un solo uso que pide el ViewModel. */
sealed interface MovieDetailNavigation {
    data class SeatMap(val showtimeId: String) : MovieDetailNavigation
    data object Login : MovieDetailNavigation
    data object RoleHome : MovieDetailNavigation
}

data class MovieDetailUiState(
    val status: MovieDetailStatus = MovieDetailStatus.LOADING,
    val movie: MovieDetail? = null,
    val fallback: MovieSummary? = null,
    val cinema: Cinema? = null,
    val days: List<ShowtimeDay> = emptyList(),
    val selectedDate: LocalDate? = null,
    val zone: ZoneId = ZoneId.systemDefault(),
    val error: MovieDetailUiError? = null,
    val navigation: MovieDetailNavigation? = null,
) {
    val selectedDay: ShowtimeDay?
        get() = days.firstOrNull { it.date == selectedDate } ?: days.firstOrNull()
}
