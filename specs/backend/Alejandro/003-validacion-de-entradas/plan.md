# Plan técnico backend/Alejandro/003: Validación de entradas por QR

> **Estado**: Borrador (Gate 2 pendiente)
> **Spec**: [`spec.md`](spec.md) (Gate 1 aprobado el 2026-12-14)
> **Issue**: #20
> **Arquitectura**: Ktor + Exposed + PostgreSQL, DI a mano (ADR-020), `dbQuery` en todo acceso (RNF-02) y QR firmado con HMAC (ADR-017). Sin cambios en `docs/spec/openapi.yaml` (1.4.0) ni migraciones.

## 1. Contrato

No se modifica. Se implementa `POST /ticket-validations` → `201 TicketValidation`; `400`, `401`, `403`, `409` (`ticket-already-used` con `firstUsedAt`, `ticket-outside-time-window` con `showtimeStartsAt`) y `422` (`ticket-invalid`).

## 2. Capas (`tickets/`)

### 2.1 DTO (`TicketValidationDtos.kt`)

- `TicketValidationRequest(qrCode: String)` con `@Serializable` y `Validatable`: `qrCode` obligatorio, no en blanco y con un máximo razonable (por ejemplo, 500).
- `TicketValidationResponse(ticketId, showtimeId, movieTitle, cinemaName, hallName, startsAt, seat, validatedAt)` con los nombres del contrato.
- `SeatLabel` se reutiliza del paquete de reservas.

### 2.2 Errores (`TicketValidationErrors.kt`)

Subclases de `ApiException` que sobrescriben `toProblemDetail` para añadir sus campos extra:

- `TicketInvalidException`: `422`, `/problems/ticket-invalid`.
- `TicketAlreadyUsedException(firstUsedAt: Instant)`: `409`, `/problems/ticket-already-used`, con `firstUsedAt`.
- `TicketOutsideTimeWindowException(showtimeStartsAt: Instant)`: `409`, `/problems/ticket-outside-time-window`, con `showtimeStartsAt`.

### 2.3 Repositorio (`TicketValidationRepository.kt`)

Recibe `Database`. Un único método dentro de `dbQuery`:

- `validate(ticketId, workerId, now): ValidationInfo`:
  1. `SELECT` de la entrada con su sesión, película, sala, cine y asiento, **`FOR UPDATE`** sobre la fila de `tickets` (bloquea solo esa entrada).
  2. Si no existe → `TicketInvalidException`.
  3. Si `used_at` no es nulo → `TicketAlreadyUsedException`.
  4. Si `now` está fuera de `[inicio − 30 min, inicio + duración]` → `TicketOutsideTimeWindowException`.
  5. `UPDATE tickets SET used_at = now, validated_by = worker WHERE id = ...`.
  6. Devuelve los datos de la entrada para el DTO.

`FOR UPDATE` hace que dos validaciones de la misma entrada vayan en fila: la segunda ve `used_at` ya escrito y recibe `409` (RNF-05).

### 2.4 Servicio (`TicketValidationService.kt`)

Recibe `TicketValidationRepository`, `QrCodeSigner` y `Clock`.

```kotlin
suspend fun validate(qrCode: String, workerId: UUID): TicketValidationResponse {
    val ticketId = signer.verify(qrCode.trim()) ?: throw TicketInvalidException()
    val info = repository.validate(ticketId, workerId, clock.instant())
    return info.toResponse()
}
```

### 2.5 Rutas (`TicketValidationRoutes.kt`)

```kotlin
/** Solo el trabajador valida entradas (RF-10). */
fun Route.ticketValidationRoutes(validation: TicketValidationService) {
    authorizedFor(Role.WORKER) {
        post("/ticket-validations") {
            val request = call.receive<TicketValidationRequest>()
            val workerId = call.principal<UserPrincipal>()!!.userId
            call.respond(HttpStatusCode.Created, validation.validate(request.qrCode, workerId))
        }
    }
}
```

Se registra en `configureApplication` junto a las demás rutas.

## 3. Estados y errores

| Situación | Respuesta |
| :--- | :--- |
| Entrada válida dentro de la ventana | `201` y entrada marcada como usada. |
| Ya usada | `409 ticket-already-used` con `firstUsedAt`; sin cambios. |
| Fuera de horario | `409 ticket-outside-time-window` con `showtimeStartsAt`; sin cambios. |
| QR falso, alterado o de entrada inexistente | `422 ticket-invalid`. |
| `qrCode` vacío o cuerpo incorrecto | `400 validation-failed`. |
| Sin sesión / rol distinto de trabajador | `401` / `403`. |
| Dos validaciones a la vez | Una `201`, la otra `409`. |

## 4. Pruebas de integración (`testApp { }` con `TestClock` y PostgreSQL real)

Se crean entradas pagadas con `TicketPurchaseFixtures` (de la spec 002), que además da horas únicas por compra:

- `ValidateTicketTest`:
  - Entrada válida dentro de la ventana → `201`, con los datos; después se comprueba en la base que `used_at` y `validated_by` están puestos.
  - Límite de 30 minutos antes y fin exacto → `201`; una hora antes y una hora después → `409`.
  - Cualquier trabajador valida entradas de otro cine.
  - Trabajador inactivo ya no tiene sesión (lo cubre la autenticación).
- `TicketValidationRejectionsTest`:
  - Ya usada → `409` con `firstUsedAt` y sin cambios.
  - Fuera de horario → `409` con `showtimeStartsAt`.
  - QR alterado, sin formato y de entrada inexistente → `422`.
  - `qrCode` vacío → `400`.
- `ConcurrentValidationTest`: dos validaciones simultáneas de la misma entrada → exactamente una `201`.
- `TicketValidationAccessTest`: `401` sin sesión, `403` con cliente y con administrador.

## 5. Verificación

- `.\gradlew.bat test` (Docker Desktop abierto) y `.\gradlew.bat build`.
- Prueba de humo con el servidor real, una compra y la validación del QR.

## 6. Decisiones que necesitan aprobación (Gate 2)

1. **Cómo se evita la doble validación**:
   - **Opción A (recomendada)**: `SELECT … FOR UPDATE` de la entrada y después `UPDATE`. Permite leer la hora de la primera validación para el `409` con `firstUsedAt` y es fácil de seguir.
   - **Opción B**: `UPDATE … WHERE used_at IS NULL` y, si no cambia nada, una segunda consulta para decidir entre ya usada y fuera de horario. Menos bloqueos, pero más código y dos pasos.
2. **Dónde va el código de validación**:
   - **Opción A (recomendada)**: un `TicketValidationRepository`, `TicketValidationService` y `TicketValidationRoutes` propios en `tickets/`, separados de los de mis entradas.
   - **Opción B**: ampliar `TicketRepository` y `TicketService` de la spec 002 con un método de validación.
