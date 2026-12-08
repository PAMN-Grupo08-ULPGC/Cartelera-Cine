# Tareas app/Joel/002: Selección y reserva de asientos (app)

> **Estado**: Gate 3 aprobado (2026-12-08). T3.1–T3.6 completadas (50 tests en verde y APK compilado); previews y emulador sin revisar. T4.1 bloqueada por el #10 y el #16.  
> **Fecha**: 2026-12-08  
> **Spec**: [`spec.md`](spec.md) · **Plan**: [`plan.md`](plan.md) · **Issue**: #17  
> **Rama**: `feature/17-reserva-app`, encadenada sobre `feature/14-acceso-app` (PR #73).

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

### T4.1 Navegación y prueba en el emulador
- **Bloqueada** hasta que el #10 y el #16 estén en `develop`.
- Al volver del pago hay que recargar el mapa (`load()`).

### T4.2 Validación
- `/sdd-validate` del Revisor y estado de la spec actualizado.
