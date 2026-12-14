# Plan técnico backend/Alejandro/004: Consulta de aforo

> **Estado**: Borrador (Gate 2 pendiente)
> **Spec**: [`spec.md`](spec.md) (Gate 1 aprobado el 2026-12-14)
> **Issue**: #50 (cerrada con la app)
> **Arquitectura**: Ktor + Exposed + PostgreSQL, DI a mano (ADR-020) y `dbQuery` en todo acceso (RNF-02). Sin cambios en `docs/spec/openapi.yaml` (1.4.0) ni migraciones.

## 1. Contrato

No se modifica. Se implementan:

- `GET /cinemas/{cinemaId}/showtimes?date` → `CinemaShowtime[]`; `400`, `401`, `403`, `404`.
- `GET /showtimes/{showtimeId}/occupancy` → `Occupancy`; `401`, `403`, `404`.

## 2. Capas (`occupancy/`)

### 2.1 DTO (`OccupancyDtos.kt`)

- `CinemaShowtime(id, movieTitle, hallName, startsAt)`.
- `Occupancy(showtimeId, capacity, soldCount, validatedCount)`.

Con `@Serializable` y los nombres del contrato.

### 2.2 Repositorio (`OccupancyRepository.kt`)

Recibe `Database` y `Clock`. Todo con `dbQuery`:

- `cinemaZone(cinemaId: UUID): ZoneId?`: `cinemas.time_zone`; null si el cine no existe.
- `showtimesBetween(cinemaId, from: Instant, until: Instant): List<ShowtimeRow>`: join `showtimes → movies → halls` con `starts_at >= from` y `< until`, ordenado por hora; trae id, título, sala y hora.
- `occupancyOf(showtimeId): OccupancyInfo?`: sesión con sala y duración; null si no existe. Devuelve capacidad (asientos de la sala), vendidas (entradas de la sesión) y validadas (entradas con `used_at` entre inicio − 30 min y fin de la película).

### 2.3 Servicio (`OccupancyService.kt`)

Recibe `OccupancyRepository` y `Clock`.

- `showtimes(cinemaId: String, date: String?): List<CinemaShowtime>`:
  - valida el UUID del cine (`400` si está mal formado, como en la spec 001);
  - `cinemaZone` null → `404`;
  - `date` null → hoy en la zona del cine; si viene, se interpreta con `LocalDate.parse` y un formato inválido → `400` con el campo `date`;
  - el rango del día es `date.atStartOfDay(zone)` hasta el inicio del día siguiente (correcto con cambio de hora).
- `occupancy(showtimeId: String): Occupancy`: valida el UUID y devuelve `404` si la sesión no existe.

### 2.4 Rutas (`OccupancyRoutes.kt`)

```kotlin
/** Aforo: solo el trabajador consulta sesiones y cifras (RF-14). */
fun Route.occupancyRoutes(occupancy: OccupancyService) {
    authorizedFor(Role.WORKER) {
        get("/cinemas/{cinemaId}/showtimes") {
            call.respond(occupancy.showtimes(call.parameters["cinemaId"]!!, call.request.queryParameters["date"]))
        }
        get("/showtimes/{showtimeId}/occupancy") {
            call.respond(occupancy.occupancy(call.parameters["showtimeId"]!!))
        }
    }
}
```

Se registra en `configureApplication`.

## 3. Estados y errores

| Situación | Respuesta |
| :--- | :--- |
| Día con sesiones | `200` ordenadas. |
| Día sin sesiones | `200` con `[]`. |
| Fecha inválida | `400 validation-failed` con el campo `date`. |
| Cine o sesión inexistente | `404`. |
| Sin sesión / no trabajador | `401` / `403`. |

## 4. Pruebas de integración (`testApp { }` con `TestClock` y PostgreSQL real)

- `ShowtimesOfDayTest`:
  - Hoy por defecto (con el reloj fijo) y un día concreto.
  - Sesiones pasadas incluidas, orden por hora y día vacío.
  - Cine inexistente `404`, fecha `2026-13-45` y texto `400`, id mal formado `400`.
  - Zona del cine: una sesión a las 23:30 UTC de un día de verano pertenece al día siguiente en la zona del cine (Atlantic/Canary, UTC+1).
- `OccupancyTest`:
  - Sala de 96 asientos con entradas pagadas, una validada y una reserva sin pagar: `96/…/1` y la reserva sin pagar no suma a las vendidas.
  - Sesión sin ventas a cero.
  - Validación posterior a la ventana no suma a las validadas.
  - Sesión inexistente `404`.
- `OccupancyAccessTest`: `401` sin sesión, `403` con cliente y con administrador en las dos rutas.

## 5. Verificación

- `.\gradlew.bat test` (Docker Desktop abierto) y `.\gradlew.bat build`.
- Prueba de humo con el servidor real y el trabajador del seed.

## 6. Decisiones que necesitan aprobación (Gate 2)

1. **Dónde va el código**:
   - **Opción A (recomendada)**: un paquete nuevo `occupancy/` con las dos rutas, sus DTO, su repositorio y su servicio: es la sección «staff» del contrato y no se mezcla con el catálogo público.
   - **Opción B**: repartirlo entre `catalog/` (sesiones) y `tickets/` (aforo).
2. **Cálculo del aforo**:
   - **Opción A (recomendada)**: tres consultas simples (capacidad, vendidas, validadas) dentro de una transacción.
   - **Opción B**: una consulta agregada con subconsultas.
3. **Id mal formado**:
   - **Opción A (recomendada)**: `400`, como en la spec 001 de este backend.
   - **Opción B**: `404` genérico, como documenta `parseUuid`.
