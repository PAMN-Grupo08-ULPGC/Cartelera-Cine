# Tareas app/Joel/003: Pago de la reserva (app)

> **Estado**: Gate 3 aprobado (2026-12-10).  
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

### T4.1 Navegación y prueba en el emulador
- Ruta de pago en `AppNavigation.kt`, con los datos guardados en `CheckoutStore` y la pila limpia tras pagar.
- Prueba contra el backend local: pagar, volver atrás sin pagar, pagar sin conexión y reintentar, y dejar caducar una reserva (CP-06).
- **Commit**: `feat: conectar el pago en la navegación`

### T4.2 Validación
- Revisión frente a los ocho escenarios de la spec; tests unitarios, instrumentados y APK de debug en verde.
- No se cambia `docs/spec/openapi.yaml` ni specs de otra persona.
- **Commit**: `docs: cerrar la spec de app del pago`
