package es.ulpgc.pamn.carteleracine.ui.seats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.ulpgc.pamn.carteleracine.CarteleraApplication
import es.ulpgc.pamn.carteleracine.data.booking.BookingRepository
import es.ulpgc.pamn.carteleracine.data.booking.BookingResult
import es.ulpgc.pamn.carteleracine.data.remote.ApiError
import es.ulpgc.pamn.carteleracine.data.remote.ProblemTypes
import es.ulpgc.pamn.carteleracine.data.remote.dto.Seat
import es.ulpgc.pamn.carteleracine.data.remote.dto.SeatMap
import es.ulpgc.pamn.carteleracine.data.remote.dto.SeatStatus
import es.ulpgc.pamn.carteleracine.ui.state.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val MAX_SEATS = 8

/** Lo que hay que contarle al usuario; la pantalla elige el texto. */
enum class SeatNotice { MAX_REACHED, NOT_FOUND, NETWORK, UNEXPECTED }

data class SeatSelectionUiState(
    /** En [UiState.Error] el mensaje es el nombre de un [SeatNotice]. */
    val map: UiState<SeatMap> = UiState.Loading,
    val selectedIds: Set<String> = emptySet(),      // conserva el orden en que se eligen
    val notice: SeatNotice? = null,
    val isSessionExpired: Boolean = false,
) {
    val selectedSeats: List<Seat>
        get() = (map as? UiState.Success)?.data?.seats.orEmpty().filter { it.id in selectedIds }
    val totalCents: Int
        get() = ((map as? UiState.Success)?.data?.priceCents ?: 0) * selectedIds.size
}

/** Selección de asientos de una sesión (spec app 002). */
class SeatSelectionViewModel(
    private val showtimeId: String,
    private val repository: BookingRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SeatSelectionUiState())
    val uiState: StateFlow<SeatSelectionUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.update { it.copy(map = UiState.Loading, notice = null) }
        viewModelScope.launch {
            when (val result = repository.seatMap(showtimeId)) {
                is BookingResult.Success -> _uiState.update { it.withMap(result.data) }
                is BookingResult.Failed -> _uiState.update {
                    if (result.error.isUnauthenticated()) it.copy(isSessionExpired = true)
                    else it.copy(map = UiState.Error(result.error.toNotice().name))
                }
            }
        }
    }

    fun toggleSeat(seat: Seat) = _uiState.update {
        when {
            seat.id in it.selectedIds -> it.copy(selectedIds = it.selectedIds - seat.id, notice = null)
            seat.status != SeatStatus.AVAILABLE -> it
            it.selectedIds.size >= MAX_SEATS -> it.copy(notice = SeatNotice.MAX_REACHED)
            else -> it.copy(selectedIds = it.selectedIds + seat.id, notice = null)
        }
    }

    fun onSessionExpiredHandled() = _uiState.update { it.copy(isSessionExpired = false) }

    /** Pone el mapa nuevo y quita de la selección los asientos que ya no estén libres. */
    private fun SeatSelectionUiState.withMap(seatMap: SeatMap): SeatSelectionUiState {
        val available = seatMap.seats.filter { it.status == SeatStatus.AVAILABLE }.map { it.id }.toSet()
        return copy(
            map = if (seatMap.seats.isEmpty()) UiState.Empty else UiState.Success(seatMap),
            selectedIds = selectedIds.filter { it in available }.toSet(),
        )
    }

    companion object {
        fun factory(showtimeId: String) = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as CarteleraApplication
                SeatSelectionViewModel(showtimeId, application.container.bookingRepository)
            }
        }
    }
}

private fun ApiError.isUnauthenticated() = this is ApiError.Problem && type == ProblemTypes.UNAUTHENTICATED

private fun ApiError.toNotice() = when {
    this is ApiError.Network -> SeatNotice.NETWORK
    this is ApiError.Problem && type == ProblemTypes.NOT_FOUND -> SeatNotice.NOT_FOUND
    else -> SeatNotice.UNEXPECTED
}
