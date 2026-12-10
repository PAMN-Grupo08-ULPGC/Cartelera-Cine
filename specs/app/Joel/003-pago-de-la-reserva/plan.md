# Plan técnico app/Joel/003: Pago de la reserva (app)

> **Estado**: Gate 2 aprobado (2026-12-10).  
> **Spec**: `specs/app/Joel/003-pago-de-la-reserva/spec.md`  
> **Arquitectura**: MVVM (ADR-008) con las librerías del ADR-025 y la estructura de `app/AGENTS.md`.

---

## 1. Contrato

No cambia `docs/spec/openapi.yaml`. Se usan `POST /bookings/{bookingId}/payment` y `DELETE /bookings/{bookingId}`, ya disponibles en `develop`. No hay dependencias nuevas.

---

## 2. Capa de datos (`data/`)

| Archivo | Contenido |
|---|---|
| `remote/dto/TicketDtos.kt` | `Purchase`, `Ticket` y `TicketStatus`, como en el contrato. Servirán también para «Mis entradas». |
| `remote/ApiService.kt` | `payBooking(bookingId)` y `cancelBooking(bookingId)`. |
| `remote/ApiError.kt` | Nuevos tipos: `booking-expired` y `booking-already-paid`. |
| `booking/BookingRepository.kt` | `pay(bookingId)` y `cancel(bookingId)`, con el mismo manejo de errores y de sesión caducada que ahora. |
| `booking/CheckoutStore.kt` | Guarda en memoria la reserva que se está pagando: `Booking`, título, sala, hora y precio. |

**Por qué `CheckoutStore`.** La ruta de pago solo lleva el `bookingId` y el contrato no permite consultar una reserva. La navegación deja los datos ahí al reservar y la pantalla de pago los lee.

---

## 3. Capa de interfaz (`ui/payment/`)

| Archivo | Contenido |
|---|---|
| `PaymentViewModel.kt` | Cuenta atrás, pago y cancelación. |
| `PaymentScreen.kt` | Aviso de prueba, resumen, tarjeta, cuenta atrás y botón; aviso de caducidad. |
| `PurchaseConfirmation.kt` | La confirmación de la compra. |

**Estado.** `StateFlow` con el resumen, `remainingSeconds`, una fase (`READY`, `PAYING`, `CANCELLING`, `EXPIRED`, `PAID`, `UNAVAILABLE`), un aviso (`NETWORK`, `UNEXPECTED`) y la compra cuando se ha pagado. `UNAVAILABLE` es cuando ya no están los datos de la reserva.

**Cuenta atrás.** Cada segundo se calcula `expiresAt - ahora`, en vez de restar uno a un contador, así es correcta al volver de segundo plano. El reloj entra por constructor para probarla sin esperar. Usa la hora del móvil: si está mal, la cuenta se verá mal, pero quien decide si ha caducado es el servidor.

**Pago.** `201` y `200` llevan a `PAID`; `410` a `EXPIRED`; sin red, aviso con «Reintentar». Después de un fallo de red se puede reintentar aunque la cuenta llegue a cero, porque el primer intento pudo llegar al servidor y entonces devuelve la compra.

**Volver atrás.** Se envía la cancelación y se vuelve al terminar, haya ido bien o no. Si responde `409 booking-already-paid`, se pide el pago otra vez para recuperar la compra y mostrar la confirmación.

---

## 4. Cambios en lo ya hecho

| Archivo | Cambio |
|---|---|
| `ui/seats/SeatSelectionScreen.kt` | `onBooked` entrega la reserva y el mapa. |
| `ui/seats/SeatSelectionViewModel.kt` | El mapa se recarga al **volver** a la pantalla, no justo al reservar; si no, tras cancelar los asientos seguirían viéndose ocupados. |
| `ui/navigation/AppNavigation.kt` | La ruta de pago sustituye al marcador. «Ver mis entradas» y «Volver a la cartelera» limpian la pila para no volver al formulario. |
| `di/AppContainer.kt` | Añade `CheckoutStore`. |

---

## 5. Tests (`app/src/test`)

- `BookingRepositoryTest`: pago, `410`, cancelación, sin red y `401`.
- `PaymentViewModelTest`: escenarios 1 a 8, el reintento tras caducar y el `409` al cancelar.
- `SeatSelectionViewModelTest`: la recarga al volver.

La revisión visual se hace con `@Preview` (pago, pagando, error, caducada y confirmación).

---

## 6. Integración

Prueba en el emulador contra el backend local: pagar, volver atrás sin pagar, pagar sin conexión y reintentar, y dejar caducar una reserva (CP-06).
