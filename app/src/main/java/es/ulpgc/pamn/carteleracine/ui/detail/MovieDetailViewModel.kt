package es.ulpgc.pamn.carteleracine.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.ulpgc.pamn.carteleracine.CarteleraApplication
import es.ulpgc.pamn.carteleracine.data.detail.MovieDetailError
import es.ulpgc.pamn.carteleracine.data.detail.MovieDetailRepository
import es.ulpgc.pamn.carteleracine.data.detail.MovieDetailResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

/** Detalle de película y sesiones (spec app 003). */
class MovieDetailViewModel(
    private val movieId: String,
    private val repository: MovieDetailRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {
    private val _uiState = MutableStateFlow(MovieDetailUiState())
    val uiState: StateFlow<MovieDetailUiState> = _uiState.asStateFlow()

    init { load() }

    fun retry() = load()

    fun onDaySelected(date: LocalDate) = _uiState.update { it.copy(selectedDate = date) }

    fun onShowtimeSelected(showtimeId: String) {
        val showtime = _uiState.value.selectedDay?.showtimes?.firstOrNull { it.id == showtimeId }
        if (showtime == null || showtime.isSoldOut) return
        _uiState.update { it.copy(navigation = MovieDetailNavigation.SeatMap(showtimeId)) }
    }

    fun consumeNavigation() = _uiState.update { it.copy(navigation = null) }

    private fun load() {
        _uiState.update {
            it.copy(status = MovieDetailStatus.LOADING, error = null, navigation = null)
        }
        viewModelScope.launch { apply(repository.load(movieId)) }
    }

    private fun apply(result: MovieDetailResult) = when (result) {
        is MovieDetailResult.Loaded -> {
            val days = groupShowtimesByDay(
                result.movie.showtimes,
                LocalDate.now(clock),
                clock.zone,
            )
            _uiState.update {
                it.copy(
                    status = if (days.isEmpty()) MovieDetailStatus.EMPTY else MovieDetailStatus.CONTENT,
                    movie = result.movie,
                    fallback = null,
                    cinema = result.cinema,
                    days = days,
                    selectedDate = days.firstOrNull()?.date,
                    zone = clock.zone,
                    error = null,
                )
            }
        }

        is MovieDetailResult.Offline -> _uiState.update {
            it.copy(
                status = MovieDetailStatus.OFFLINE,
                movie = null,
                fallback = result.movie,
                cinema = result.cinema,
                days = emptyList(),
                selectedDate = null,
                error = null,
            )
        }

        is MovieDetailResult.Failed -> _uiState.update {
            when (result.error) {
                MovieDetailError.UNAUTHORIZED -> it.copy(
                    status = MovieDetailStatus.ERROR,
                    navigation = MovieDetailNavigation.Login,
                )
                MovieDetailError.FORBIDDEN -> it.copy(
                    status = MovieDetailStatus.ERROR,
                    navigation = MovieDetailNavigation.RoleHome,
                )
                MovieDetailError.NETWORK -> it.copy(
                    status = MovieDetailStatus.ERROR,
                    error = MovieDetailUiError.NETWORK,
                )
                MovieDetailError.NOT_FOUND -> it.copy(
                    status = MovieDetailStatus.ERROR,
                    error = MovieDetailUiError.NOT_FOUND,
                )
                MovieDetailError.UNEXPECTED -> it.copy(
                    status = MovieDetailStatus.ERROR,
                    error = MovieDetailUiError.UNEXPECTED,
                )
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application =
                    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as CarteleraApplication
                val movieId = checkNotNull(createSavedStateHandle().get<String>("movieId"))
                MovieDetailViewModel(movieId, application.container.movieDetailRepository)
            }
        }
    }
}
