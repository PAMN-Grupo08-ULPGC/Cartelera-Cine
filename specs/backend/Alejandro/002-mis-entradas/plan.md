# Plan técnico backend/Alejandro/002: Mis entradas e historial

> **Estado**: Borrador (Gate 2 pendiente)
> **Spec**: [`spec.md`](spec.md) (Gate 1 aprobado el 2026-12-13)
> **Issue**: #19
> **Arquitectura**: Ktor + Exposed + PostgreSQL, DI a mano en `configureApplication` (ADR-020) y `dbQuery` en todo acceso (RNF-02). Sin cambios en `docs/spec/openapi.yaml` (1.4.0) ni migraciones: las tablas ya existen.

## 1. Contrato

No se modifica el contrato. Se implementan:

- `GET /me/tickets` → `Ticket[]` (`200`), `401`, `403`.
- `GET /me/purchases` → `Purchase[]` (`200`), `401`, `403`.

Los DTO `TicketResponse` y `PurchaseResponse` ya existen en `tickets/TicketDtos.kt`.

## 2. Capas (`tickets/`)

Todo se añade al paquete `tickets` que ya tiene la tabla, los DTO y el firmador.

### 2.1 Repositorio (`TicketRepository.kt`, backend)

Recibe `Database`. Con `dbQuery`:

- `ticketRows(customerId: UUID): List<TicketRow>`: entrada con lo que necesita el DTO, uniendo `tickets → bookings → showtimes → movies → halls → cinemas → seats`:
  - `ticketId`, `movieTitle`, `posterUrl`, `cinemaName`, `hallName`, `startsAt`, `durationMinutes`, `seatLabel`, `usedAt`.
  - Solo de reservas pagadas (`bookings.status = PAID`) del cliente.
- `purchaseRows(customerId: UUID): List<PurchaseRow>`: compras pagadas del cliente con `bookingId`, `paidAt`, `movieTitle`, `cinemaName`, `startsAt` y `totalCents`, ordenadas por `paidAt` descendente.
- `ticketsOf(bookingIds: List<UUID>): Map<UUID, List<TicketRow>>`: todas las entradas de esas compras en una sola consulta, agrupadas por reserva.

Los tipos de fila (`TicketRow`, `PurchaseRow`) son de dominio, no filas de Exposed.

### 2.2 Servicio (`TicketService.kt`)

Recibe `TicketRepository`, `QrCodeSigner` y `Clock`.

- `upcoming(customerId: UUID): List<TicketResponse>`:
  - filtra las sesiones ya terminadas: `startsAt.plus(Duration.ofMinutes(durationMinutes))` posterior a `clock.instant()` (decisión 1 del Gate 1);
  - ordena por `startsAt` ascendente;
  - incluye las usadas hasta ese momento (decisión 2);
  - monta el DTO con `status = if (usedAt == null) VALID else USED`, `usedAt` solo si existe y `qrCode = signer.sign(ticketId)`.
- `purchases(customerId: UUID): List<PurchaseResponse>`: compras pagadas, todas (también de sesiones futuras, decisión 3), con sus entradas agrupadas.

### 2.3 Rutas (`TicketRoutes.kt`)

```kotlin
/** Mis entradas e historial: solo el cliente ve lo suyo (RF-09). */
fun Route.ticketRoutes(tickets: TicketService) {
    authorizedFor(Role.CUSTOMER) {
        get("/me/tickets") {
            call.respond(tickets.upcoming(call.principal<UserPrincipal>()!!.userId))
        }
        get("/me/purchases") {
            call.respond(tickets.purchases(call.principal<UserPrincipal>()!!.userId))
        }
    }
}
```

Se registra en `configureApplication` con `ticketRoutes(TicketService(TicketRepository(database), QrCodeSigner(config.qrSecret), clock))`. El `UserPrincipal` ya lleva el id del cliente autenticado.

## 3. Estados y errores

| Situación | Respuesta |
| :--- | :--- |
| Con entradas / compras | `200` con la lista ordenada. |
| Sin nada | `200` con `[]`. |
| Sin sesión | `401` (`authorizedFor`). |
| Trabajador o administrador | `403`. |
| Sesión terminada | La entrada no aparece en próximas; sigue en su compra. |
| Base de datos caída | `500` sin detalles. |

## 4. Pruebas de integración (`testApp { }` con PostgreSQL real)

Con un cliente registrado y compras creadas con `BookingFixtures` (reserva + pago por la API) o insertando reservas pagadas y entradas:

- `MyTicketsTest`:
  - Entradas de sesiones futuras ordenadas y con `qrCode` que verifica el firmador.
  - Una sesión terminada (reloj avanzado más allá de inicio + duración) no aparece.
  - Una entrada usada aparece como `USED` con `usedAt`.
  - Lista vacía.
  - Otro cliente no ve las entradas ajenas.
- `MyPurchasesTest`:
  - Compras ordenadas por fecha de pago descendente, con importe y entradas.
  - Las reservas sin pagar o canceladas no aparecen.
  - Lista vacía.
- `TicketsAccessTest`: `401` sin token y `403` con trabajador para las dos rutas.

## 5. Verificación

- `.\gradlew.bat test` (Docker Desktop abierto) y `.\gradlew.bat build`.
- Prueba de humo con `.\gradlew.bat run` y `curl` con el cliente del seed.

## 6. Decisiones que necesitan aprobación (Gate 2)

1. **Dónde se filtra la sesión terminada**:
   - **Opción A (recomendada)**: en Kotlin, en el servicio, con la duración ya leída. Es legible y fácil de probar.
   - **Opción B**: en SQL, con una expresión `starts_at + duration > now`. Menos datos al servicio, pero SQL más complejo.
2. **Entradas de cada compra**:
   - **Opción A (recomendada)**: una sola consulta para todas las compras y agrupar en memoria.
   - **Opción B**: una consulta por compra (como `BookingRepository.findTickets`). Más simple de leer, pero N+1.
3. **Código nuevo**:
   - **Opción A (recomendada)**: `TicketService` y `TicketRepository` propios en `tickets/`, como las demás funcionalidades.
   - **Opción B**: reutilizar `BookingRepository` y sus DTO, mezclando responsabilidades.
