# Plan técnico app/Joel/002: Selección y reserva de asientos (app)

> **Estado**: Gate 2 aprobado (2026-12-08). Pendiente de las tareas (Gate 3).  
> **Spec**: `specs/app/Joel/002-seleccion-de-asientos/spec.md`  
> **Arquitectura**: MVVM (ADR-008) con las librerías del ADR-025 y la estructura de `app/AGENTS.md`.

---

## 1. Contrato

No cambia `docs/spec/openapi.yaml`. Se usan `GET /showtimes/{showtimeId}/seats` y `POST /bookings`, ya disponibles en `develop`. No hay dependencias nuevas.

---

## 2. Capa de datos (`data/`)

| Archivo | Contenido |
|---|---|
| `remote/dto/BookingDtos.kt` | `SeatMap`, `Seat`, `SeatStatus`, `SeatLabel`, `CreateBookingRequest` y `Booking`, como en el contrato. Las fechas llegan como texto. |
| `remote/ApiService.kt` | `getSeatMap(showtimeId)` y `createBooking(request)`. |
| `remote/ApiError.kt` | Nuevos tipos: `seats-unavailable`, `showtime-closed`, `not-found` y `unauthenticated`. |
| `booking/BookingRepository.kt` | `seatMap(showtimeId)` y `book(showtimeId, seatIds)`. Devuelve éxito o un `ApiError`, sin lanzar excepciones. Si el error es `unauthenticated`, borra la sesión (escenario 9). |

Se añade `BookingRepository` al `AppContainer`.

---

## 3. Capa de interfaz (`ui/seats/`)

| Archivo | Contenido |
|---|---|
| `SeatSelectionViewModel.kt` | Recibe `showtimeId` y el repositorio por constructor. Carga el mapa y gestiona la selección y la reserva. |
| `SeatSelectionScreen.kt` | Cabecera, resumen de la selección, total y botón; contenido según el estado. |
| `SeatMapView.kt` | La cuadrícula de la sala. |

**Estado.** `StateFlow` con `map: UiState<SeatMap>`, `selectedIds`, `isBooking`, un aviso (`MAX_REACHED`, `SEATS_UNAVAILABLE`, `SHOWTIME_CLOSED`, `NETWORK`, `UNEXPECTED`) y el resultado (reserva hecha o sesión caducada). El total se calcula a partir del mapa y la selección. `UiState.Error` lleva un texto, así que el ViewModel guarda una clave y la pantalla elige el texto, sin depender de `Context`.

**Tras un 409 `seats-unavailable`**, se recarga el mapa sin quitarlo de la pantalla y se dejan seleccionados solo los que sigan libres (escenario 5).

**Mapa.** Filas de `gridRows` × `gridColumns` celdas de 48 dp; las celdas sin asiento quedan vacías, así salen los pasillos. Desplazamiento horizontal y vertical. Libre: cuadrado relleno; seleccionado: marca ✓; ocupado: borde y ✕. Cada asiento tiene una descripción («Fila E, asiento 7, libre»).

**Parámetros y callbacks.** La pantalla recibe `showtimeId` y `movieTitle`, y los callbacks `onBooked(booking)`, `onBack()` y `onSessionExpired()`. No navega y `MainActivity` no se toca.

**Hora y precio.** La hora se muestra en la zona horaria del dispositivo y el precio en euros a partir de los céntimos.

---

## 4. Tests (`app/src/test`)

- `BookingRepositoryTest`: éxito, 409 de los dos tipos, 401 que borra la sesión y sin red.
- `SeatSelectionViewModelTest`, con el `FakeApiService` ampliado: escenarios 1 a 9.

La revisión visual se hace con `@Preview` (cargando, mapa, con selección y error).

---

## 5. Integración

Cuando estén el #10 y el #16: ruta en el `NavHost` desde la lista de sesiones, callbacks conectados y prueba en el emulador contra el backend local, con dos clientes para CP-05.
