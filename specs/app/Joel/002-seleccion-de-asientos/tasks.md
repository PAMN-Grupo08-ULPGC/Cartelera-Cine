# Tareas app/Joel/002: Selección y reserva de asientos (app)

> **Estado**: Todas las tareas completadas y validadas (2026-12-10).  
> **Fecha**: 2026-12-08  
> **Spec**: [`spec.md`](spec.md) · **Plan**: [`plan.md`](plan.md) · **Issue**: #17  
> **Rama**: `feature/17-reserva-app`, con `develop` ya fusionada.

Reglas para todas las tareas:
- Van en orden, porque cada una depende de las anteriores.
- Una tarea está terminada cuando `.\gradlew.bat test` pasa completo y se cumple su criterio de «Hecho». Entonces se commitea por separado, con Conventional Commits y «Relacionado con #17».

---

### T3.1 Modelos y llamadas de la reserva
- **Archivos**: `data/remote/dto/BookingDtos.kt`, `data/remote/ApiService.kt`, `data/remote/ApiError.kt`, `FakeApiService`.
- **Hecho**: compila y los tests existentes pasan.
- **Commit**: `feat: añadir los modelos y llamadas de la reserva`

### T3.2 Repositorio de reservas
- **Archivos**: `data/booking/BookingRepository.kt`, `di/AppContainer.kt`, `BookingRepositoryTest`.
- **Hecho**: los tests cubren éxito, los dos 409, el 401 que borra la sesión y sin red.
- **Commit**: `feat: añadir el repositorio de reservas`

### T3.3 ViewModel: carga y selección
- **Archivos**: `ui/seats/SeatSelectionViewModel.kt`, `SeatSelectionViewModelTest`.
- **Hecho**: los tests cubren mapa cargado, error y reintento, elegir y quitar, ocupado, máximo y total (escenarios 1, 2, 3 y 7).
- **Commit**: `feat: cargar el mapa y elegir asientos`

### T3.4 ViewModel: reserva
- **Archivos**: los de T3.3.
- **Hecho**: los tests cubren reserva correcta, 409 con recarga, venta cerrada, sin red, doble envío y sesión caducada (escenarios 4 a 9).
- **Commit**: `feat: reservar los asientos elegidos`

### T3.5 Mapa de la sala
- **Archivos**: `ui/seats/SeatMapView.kt`, `res/values/strings.xml`.
- **Hecho**: la preview muestra pasillos y los tres estados; cada asiento tiene descripción y 48 dp.
- **Commit**: `feat: dibujar el mapa de la sala`

### T3.6 Pantalla «Escoger asiento»
- **Archivos**: `ui/seats/SeatSelectionScreen.kt`, `res/values/strings.xml`.
- **Hecho**: compila y las previews muestran cargando, mapa, con selección y error.
- **Commit**: `feat: añadir la pantalla de selección de asientos`

---

## Integración

### T4.1 Navegación y prueba en el emulador ✅
- Ruta de asientos conectada desde el detalle de película, que le pasa el título. El mapa se recarga tras reservar.
- Se conectan también el inicio de sesión y el registro (spec app 001), que seguían como marcadores: sin ellos no se llega a los asientos.
- **Prueba en el emulador (2026-12-10)**, contra el backend local: inicio de sesión, mapa, reserva de un asiento, asiento ya reservado por otro cliente (CP-05), vuelta desde el pago, sin conexión, sesión caducada y acceso al registro.
- El backend todavía no tiene las rutas del catálogo (`/cinemas`…): para la prueba se sirvieron aparte desde los datos de prueba.

### T4.2 Validación ✅
- Revisión frente a la spec: escenarios 1, 2, 4, 5, 7 y 9 comprobados en el emulador y los nueve cubiertos por tests unitarios (el 3, el 6 y el 8 solo por tests).
- Tests unitarios, tests instrumentados y APK de debug en verde.
- No se cambia `docs/spec/openapi.yaml` ni specs de otra persona.
- La revisión la hizo quien implementó: falta la mirada independiente, que llega con la revisión del PR.
