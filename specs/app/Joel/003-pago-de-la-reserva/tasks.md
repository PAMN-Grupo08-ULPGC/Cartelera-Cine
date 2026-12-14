# Tareas app/Joel/003: Pago de la reserva (app)

> **Estado**: Todas las tareas completadas y validadas (2026-12-10).  
> **Fecha**: 2026-12-10  
> **Spec**: [`spec.md`](spec.md) · **Plan**: [`plan.md`](plan.md) · **Issue**: #18  
> **Rama**: `feature/18-pago-app`.

Reglas para todas las tareas:
- Van en orden, porque cada una depende de las anteriores.
- Una tarea está terminada cuando `.\gradlew.bat test` pasa completo y se cumple su criterio de «Hecho». Entonces se commitea por separado, con Conventional Commits y «Relacionado con #18».

---

### T3.1 Modelos y llamadas del pago
- **Archivos**: `data/remote/dto/TicketDtos.kt`, `data/remote/ApiService.kt`, `data/remote/ApiError.kt`, `FakeApiService`.
- **Hecho**: compila y los tests existentes pasan.
- **Commit**: `feat: añadir los modelos y llamadas del pago`

### T3.2 Pagar y cancelar en el repositorio
- **Archivos**: `data/booking/BookingRepository.kt`, `data/booking/CheckoutStore.kt`, `di/AppContainer.kt`, `BookingRepositoryTest`.
- **Hecho**: los tests cubren pago, `410`, cancelación, sin red y el `401` que borra la sesión.
- **Commit**: `feat: pagar y cancelar la reserva en el repositorio`

### T3.3 ViewModel: resumen y cuenta atrás
- **Archivos**: `ui/payment/PaymentViewModel.kt`, `PaymentViewModelTest`.
- **Hecho**: los tests cubren el resumen, la cuenta atrás, la llegada a cero y los datos que faltan (escenarios 1 y 3).
- **Commit**: `feat: mostrar la cuenta atrás de la reserva`

### T3.4 ViewModel: pago y cancelación
- **Archivos**: los de T3.3.
- **Hecho**: los tests cubren pago correcto, caducada, sin red y reintento (también tras llegar a cero), doble pulsación, volver atrás, `409` al cancelar y sesión caducada (escenarios 2 y 4 a 8).
- **Commit**: `feat: pagar y cancelar desde la pantalla de pago`

### T3.5 Confirmación de la compra
- **Archivos**: `ui/payment/PurchaseConfirmation.kt`, `res/values/strings.xml`.
- **Hecho**: compila y la preview muestra el resumen y los dos botones.
- **Commit**: `feat: añadir la confirmación de la compra`

### T3.6 Pantalla «Pago simulado»
- **Archivos**: `ui/payment/PaymentScreen.kt`, `res/values/strings.xml`.
- **Hecho**: compila y las previews muestran pago, pagando, error y caducada.
- **Commit**: `feat: añadir la pantalla de pago simulado`

### T3.7 Recargar el mapa al volver
- **Archivos**: `ui/seats/SeatSelectionViewModel.kt`, `ui/seats/SeatSelectionScreen.kt`, `SeatSelectionViewModelTest`.
- **Hecho**: el mapa se recarga al volver a la pantalla y no al reservar; `onBooked` entrega la reserva y el mapa.
- **Commit**: `fix: recargar el mapa al volver del pago`

---

## Integración

### T4.1 Navegación y prueba en el emulador ✅
- Ruta de pago en `AppNavigation.kt`, con los datos guardados en `CheckoutStore` y la pila limpia tras pagar.
- Prueba contra el backend local: pagar, volver atrás sin pagar, pagar sin conexión y reintentar, y dejar caducar una reserva (CP-06).
- **Commit**: `feat: conectar el pago en la navegación`
- **Prueba en el emulador (2026-12-10)**, contra el backend local: volver atrás sin pagar (la reserva queda cancelada y los asientos libres), pago completo, fallo de red y reintento sin duplicar entradas, reserva dada por caducada por el servidor (`410`), cuenta atrás hasta cero (CP-06), «Ver mis entradas» y atrás desde la confirmación.
- El backend todavía no tiene las rutas del catálogo (`/cinemas`…): para la prueba se sirvieron aparte desde los datos de prueba.

### T4.2 Validación ✅
- Revisión frente a los ocho escenarios de la spec; tests unitarios, instrumentados y APK de debug en verde.
- No se cambia `docs/spec/openapi.yaml` ni specs de otra persona.
- **Commit**: `docs: cerrar la spec de app del pago`
- Revisión frente a la spec: escenarios 1 a 5 y 7 comprobados en el emulador y los ocho cubiertos por tests unitarios (el 6 y el 8 solo por tests).
- 147 tests unitarios, 17 instrumentados y APK de debug en verde.
- La revisión la hizo quien implementó: falta la mirada independiente, que llega con la revisión del PR.
