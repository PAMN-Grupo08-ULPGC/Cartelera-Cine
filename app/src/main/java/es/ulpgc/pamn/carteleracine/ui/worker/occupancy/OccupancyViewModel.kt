package es.ulpgc.pamn.carteleracine.ui.worker.occupancy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.ulpgc.pamn.carteleracine.CarteleraApplication
import es.ulpgc.pamn.carteleracine.data.occupancy.OccupancyError
import es.ulpgc.pamn.carteleracine.data.occupancy.OccupancyRepository
import es.ulpgc.pamn.carteleracine.data.occupancy.OccupancyResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant

/** Aforo de una sesión con refresco cada 30 s (spec app 006, RF-14). */
class OccupancyViewModel(
    private val showtimeId: String,
    private val repository: OccupancyRepository,
    context: OccupancyContext? = null,
    private val now: () -> Instant = Instant::now,
) : ViewModel() {
    private val _uiState = MutableStateFlow(OccupancyUiState(context = context))
    val uiState: StateFlow<OccupancyUiState> = _uiState.asStateFlow()

    private var requestJob: Job? = null
    private var pollJob: Job? = null

    /** Se llama al entrar en primer plano: actualiza y arranca el ciclo. */
    fun start() {
        if (pollJob?.isActive == true) return
        pollJob = viewModelScope.launch {
            refreshNow()
            while (isActive) {
                delay(REFRESH_INTERVAL_MILLIS)
                refreshNow()
            }
        }
    }

    /** Se llama al salir a segundo plano o al cerrar la pantalla. */
    fun stop() {
        pollJob?.cancel()
        pollJob = null
    }

    fun refresh() = refreshNow()

    fun retry() = refreshNow()

    fun consumeNavigation() = _uiState.update { it.copy(navigation = null) }

    /** Una sola petición a la vez: si hay una en curso, se ignora. */
    private fun refreshNow() {
        if (requestJob?.isActive == true) return
        requestJob = viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            when (val result = repository.occupancy(showtimeId)) {
                is OccupancyResult.Loaded -> _uiState.update {
                    it.copy(
                        status = OccupancyStatus.CONTENT,
                        figures = OccupancyFigures(
                            result.occupancy.capacity,
                            result.occupancy.soldCount,
                            result.occupancy.validatedCount,
                        ),
                        lastUpdatedAt = now(),
                        isRefreshing = false,
                        refreshWarning = false,
                        error = null,
                    )
                }
                is OccupancyResult.Failed -> applyError(result.error)
            }
        }
    }

    private fun applyError(error: OccupancyError) {
        when (error) {
            OccupancyError.UNAUTHORIZED, OccupancyError.FORBIDDEN -> {
                stop()
                val navigation = if (error == OccupancyError.UNAUTHORIZED) {
                    OccupancyNavigation.Login
                } else {
                    OccupancyNavigation.RoleHome
                }
                _uiState.update { it.copy(isRefreshing = false, navigation = navigation) }
            }
            OccupancyError.NOT_FOUND -> {
                stop()
                _uiState.update {
                    it.copy(
                        status = OccupancyStatus.NOT_FOUND,
                        isRefreshing = false,
                        refreshWarning = false,
                    )
                }
            }
            OccupancyError.NETWORK, OccupancyError.UNEXPECTED -> _uiState.update {
                if (it.figures == null) {
                    it.copy(status = OccupancyStatus.ERROR, isRefreshing = false, error = error)
                } else {
                    it.copy(isRefreshing = false, refreshWarning = true)
                }
            }
        }
    }

    override fun onCleared() {
        stop()
        requestJob?.cancel()
        super.onCleared()
    }

    companion object {
        /** Ciclo de refresco automático mientras la pantalla está en primer plano. */
        const val REFRESH_INTERVAL_MILLIS = 30_000L

        fun factory(context: OccupancyContext?) = viewModelFactory {
            initializer {
                val application =
                    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as CarteleraApplication
                val showtimeId = checkNotNull(createSavedStateHandle().get<String>("showtimeId"))
                OccupancyViewModel(showtimeId, application.container.occupancyRepository, context)
            }
        }
    }
}
