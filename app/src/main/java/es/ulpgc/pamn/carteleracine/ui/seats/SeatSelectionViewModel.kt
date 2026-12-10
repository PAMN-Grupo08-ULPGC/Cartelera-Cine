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
import es.ulpgc.pamn.carteleracine.data.remote.dto.Booking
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
enum class SeatNotice { MAX_REACHED, SEATS_UNAVAILABLE, SHOWTIME_CLOSED, NOT_FOUND, NETWORK, UNEXPECTED }

data class SeatSelectionUiState(
    /** En [UiState.Error] el mensaje es el nombre de un [SeatNotice]. */
    val map: UiState<SeatMap> = UiState.Loading,
    val selectedIds: Set<String> = emptySet(),      // conserva el orden en que se eligen
    val notice: SeatNotice? = null,
    val isBooking: Boolean = false,
    val booking: Booking? = null,                   // no nulo: la pantalla avisa con onBooked y llama a onBookedHandled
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

    private var isMapOutdated = false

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

    /** Reserva todos los asientos elegidos a la vez (escenarios 4 a 9). */
    fun book() {
        val state = _uiState.value
        if (state.isBooking || state.selectedIds.isEmpty()) return      // doble pulsación (escenario 8)
        _uiState.update { it.copy(isBooking = true, notice = null) }
        viewModelScope.launch {
            when (val result = repository.book(showtimeId, state.selectedIds.toList())) {
                is BookingResult.Success -> _uiState.update { it.copy(isBooking = false, booking = result.data) }
                is BookingResult.Failed -> onBookingFailed(result.error)
            }
        }
    }

    /** Tras avisar de la reserva el mapa queda anticuado; se pedirá otra vez al volver a la pantalla. */
    fun onBookedHandled() {
        isMapOutdated = true
        _uiState.update { it.copy(booking = null, selectedIds = emptySet()) }
    }

    /**
     * La pantalla se vuelve a mostrar. Se recarga aquí y no al reservar porque, al volver del
     * pago, la reserva ya está cancelada y sus asientos tienen que verse libres (spec app 003).
     */
    fun onShown() {
        if (!isMapOutdated) return
        isMapOutdated = false
        load()
    }

    private suspend fun onBookingFailed(error: ApiError) {
        if (error.isUnauthenticated()) {
            _uiState.update { it.copy(isBooking = false, isSessionExpired = true) }
            return
        }
        val notice = error.toNotice()
        // Otro cliente se adelantó: se recarga el mapa sin quitarlo de la pantalla (escenario 5)
        if (notice == SeatNotice.SEATS_UNAVAILABLE) {
            val refreshed = repository.seatMap(showtimeId)
            if (refreshed is BookingResult.Success) _uiState.update { it.withMap(refreshed.data) }
        }
        _uiState.update { it.copy(isBooking = false, notice = notice) }
    }

    fun toggleSeat(seat: Seat) = _uiState.update {
        when {
            it.isBooking -> it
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
    this is ApiError.Problem && type == ProblemTypes.SEATS_UNAVAILABLE -> SeatNotice.SEATS_UNAVAILABLE
    this is ApiError.Problem && type == ProblemTypes.SHOWTIME_CLOSED -> SeatNotice.SHOWTIME_CLOSED
    this is ApiError.Problem && type == ProblemTypes.NOT_FOUND -> SeatNotice.NOT_FOUND
    else -> SeatNotice.UNEXPECTED
}
