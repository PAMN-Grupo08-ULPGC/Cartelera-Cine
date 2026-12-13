package es.ulpgc.pamn.carteleracine.ui.worker.occupancy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.ulpgc.pamn.carteleracine.CarteleraApplication
import es.ulpgc.pamn.carteleracine.data.occupancy.CinemasResult
import es.ulpgc.pamn.carteleracine.data.occupancy.OccupancyError
import es.ulpgc.pamn.carteleracine.data.occupancy.OccupancyRepository
import es.ulpgc.pamn.carteleracine.data.occupancy.ShowtimesResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

/** Consulta de sesiones por cine y día para el aforo (spec app 006, RF-14). */
class OccupancySessionsViewModel(
    private val repository: OccupancyRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        OccupancySessionsUiState(
            selectedDate = LocalDate.now(clock),
            today = LocalDate.now(clock),
            zone = clock.zone,
        ),
    )
    val uiState: StateFlow<OccupancySessionsUiState> = _uiState.asStateFlow()

    private var sessionsJob: Job? = null

    init { load() }

    fun retry() {
        if (_uiState.value.cinemas.isEmpty()) load() else reloadSessions()
    }

    fun consumeNavigation() = _uiState.update { it.copy(navigation = null) }

    /** Cambia de cine sin perder el día; no repite `GET /cinemas`. */
    fun onCinemaSelected(cinemaId: String) {
        val current = _uiState.value
        val cinema = current.cinemas.firstOrNull { it.id == cinemaId } ?: return
        if (cinema.id == current.selectedCinema?.id) return
        _uiState.update { it.copy(selectedCinema = cinema) }
        reloadSessions()
    }

    fun onPreviousDay() = changeDay(-1)

    fun onNextDay() = changeDay(1)

    private fun changeDay(days: Long) {
        _uiState.update { it.copy(selectedDate = it.selectedDate.plusDays(days)) }
        reloadSessions()
    }

    private fun load() {
        _uiState.update { it.copy(status = OccupancySessionsStatus.LOADING, error = null) }
        viewModelScope.launch {
            when (val result = repository.cinemas()) {
                is CinemasResult.Loaded -> {
                    _uiState.update {
                        it.copy(cinemas = result.cinemas, selectedCinema = result.selected)
                    }
                    loadSessions()
                }
                is CinemasResult.Failed -> applyError(result.error)
            }
        }
    }

    private fun reloadSessions() {
        _uiState.update { it.copy(isRefreshing = true, error = null) }
        loadSessions()
    }

    /** Una sola carga de sesiones a la vez: cancela la anterior si sigue en vuelo. */
    private fun loadSessions() {
        val cinema = _uiState.value.selectedCinema ?: return
        val date = _uiState.value.selectedDate
        sessionsJob?.cancel()
        sessionsJob = viewModelScope.launch {
            when (val result = repository.showtimes(cinema.id, date)) {
                is ShowtimesResult.Loaded -> _uiState.update {
                    val showtimes = result.showtimes.sortedBy { showtime -> sortKey(showtime.startsAt) }
                    it.copy(
                        status = if (showtimes.isEmpty()) {
                            OccupancySessionsStatus.EMPTY
                        } else {
                            OccupancySessionsStatus.CONTENT
                        },
                        sessions = showtimes,
                        isRefreshing = false,
                        error = null,
                    )
                }
                is ShowtimesResult.Failed -> {
                    _uiState.update { it.copy(isRefreshing = false) }
                    applyError(result.error)
                }
            }
        }
    }

    private fun applyError(error: OccupancyError) = _uiState.update {
        when (error) {
            OccupancyError.UNAUTHORIZED -> it.copy(
                isRefreshing = false,
                navigation = SessionsNavigation.Login,
            )
            OccupancyError.FORBIDDEN -> it.copy(
                isRefreshing = false,
                navigation = SessionsNavigation.RoleHome,
            )
            else -> it.copy(
                status = OccupancySessionsStatus.ERROR,
                isRefreshing = false,
                error = error,
            )
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application =
                    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as CarteleraApplication
                OccupancySessionsViewModel(application.container.occupancyRepository)
            }
        }
    }
}

/** Clave de orden por instante real; una fecha ilegible va al final. */
private fun sortKey(startsAt: String): Instant =
    runCatching { Instant.parse(startsAt) }.getOrNull() ?: Instant.MAX
