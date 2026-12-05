# Plan 003: Selección y reserva de asientos (backend)

> **Estado**: Aprobado en Gate 2 (2026-12-03). Tareas aprobadas en Gate 3.  
> **Fecha**: 2026-12-03  
> **Spec**: [`spec.md`](spec.md) (aprobada en Gate 1) · **Issues**: #17 y #22  
> **Capa**: backend · **Persona**: Joel Morera Apaza  
> **Decisiones en las que se basa**: ADR-010, ADR-012, ADR-016, ADR-019, ADR-020, ADR-021 (`MEMORY.md`) y las specs 001 y 002

Todo lo de este plan está en `backend/`, salvo el pequeño cambio del contrato de la sección 5. No toca la app ni el panel.

---

## 1. Dependencias nuevas

Ninguna. La tarea periódica usa corrutinas de Kotlin, que ya vienen con Ktor.

---

## 2. Estructura de paquetes

```
src/main/kotlin/.../backend/
├── Application.kt                  ✎ crea el repositorio y el servicio de reservas, monta las rutas y arranca la limpieza
├── errors/Validation.kt            ✎ regla nueva: uuid
├── catalog/                        ✚ tablas del catálogo que necesitan las reservas
│   ├── HallsTable.kt               ✚
│   ├── SeatsTable.kt               ✚
│   └── ShowtimesTable.kt           ✚
└── bookings/                       ✚
    ├── BookingTables.kt            ✚ BookingsTable y BookingSeatsTable (solo describen V1)
    ├── BookingDtos.kt              ✚ CreateBookingRequest, BookingResponse, SeatMapResponse, SeatResponse, SeatLabel, SeatStatus
    ├── BookingErrors.kt            ✚ SeatsUnavailable, ShowtimeClosed, BookingAlreadyPaid y NotFound
    ├── BookingRepository.kt        ✚ consultas y escrituras, todas dentro de la transacción que abre el servicio
    ├── BookingService.kt           ✚ mapa, reservar, cancelar y liberar caducadas
    ├── BookingRoutes.kt            ✚ GET /showtimes/{id}/seats, POST /bookings, DELETE /bookings/{id}
    └── ExpiredBookingsJob.kt       ✚ tarea periódica de RF-11
```

- **`catalog/`**: las tablas de salas, asientos y sesiones también las necesitará Alejandro para la cartelera (HU-04, HU-05). Se crean en un paquete común y solo con las columnas de V1, para que él las amplíe en lugar de duplicarlas. Lo comento en el PR para coordinarlo.
- Siguiendo el ADR-020, `configureApplication` crea `BookingRepository()` y `BookingService(database, repository, clock)` y se los pasa a `bookingRoutes(...)` y a la tarea periódica.

---

## 3. Diseño por requisito

### Estado de un asiento (RF-07)
El estado no se guarda: se calcula al consultar (ADR-021). Para cada asiento de la sala se mira si tiene fila en `booking_seats` para esa sesión y en qué estado está su reserva:

| Reserva del asiento | Estado |
|---|---|
| ninguna | `AVAILABLE` |
| `PAID` | `SOLD` |
| `PENDING` con `expires_at > ahora` | `HELD` |
| `PENDING` con `expires_at <= ahora` | `AVAILABLE` (caducada aunque la limpieza no haya pasado) |

«Ahora» sale siempre del `Clock` y se pasa como parámetro a la consulta: nunca `now()` de PostgreSQL (`backend/AGENTS.md`), así los tests controlan los 8 minutos.

### Mapa (`GET /showtimes/{id}/seats`)
Una transacción de solo lectura con dos consultas: la sesión con su sala (`404` si no existe) y los asientos de la sala con un `LEFT JOIN` a `booking_seats` y `bookings`. Los asientos se devuelven ordenados por `grid_row` y `grid_column`.

### Reserva (`POST /bookings`), todo en **una sola transacción** (ADR-016)
1. **Bloquea la fila del cliente** (`SELECT … FROM users WHERE id = ? FOR NO KEY UPDATE`). Así, dos reservas simultáneas del mismo cliente van una detrás de otra y nunca chocan con el índice de «una reserva sin pagar por cliente».
2. **Bloquea la sesión pedida** y la de la reserva sin pagar anterior del cliente, si es otra (`FOR NO KEY UPDATE`, por id). Las reservas de una misma sesión van en fila: sin esto, borrar e insertar en `booking_seats` a la vez podía dejar a dos reservas esperándose (lo encontró la segunda validación). «Ahora» se toma después de los bloqueos y en milisegundos. Después comprueba la sesión: si no existe → `404`; si `starts_at <= ahora` → `409 showtime-closed`.
3. **Comprueba los asientos**: cuenta cuántos de los pedidos son de la sala de la sesión. Si no son todos → `400 validation-failed` en `seatIds`.
4. y 5. **Cierra las reservas que estorban**, todas juntas y bloqueadas por id (`ORDER BY id FOR UPDATE`, igual que la limpieza): la reserva sin pagar anterior del cliente, si la hay (`CANCELLED`, o `EXPIRED` si ya caducó), y las caducadas que tienen alguno de los asientos pedidos (`EXPIRED`). De cada una se actualiza primero la reserva y después se borran sus filas de `booking_seats`. Es lo mismo que hace la limpieza, pero solo para estos asientos y sin esperarla.
6. **Crea la reserva** `PENDING` con `expires_at = ahora + 8 minutos` y `total_cents = precio × asientos`.
7. **Inserta los asientos** en `booking_seats` con `INSERT … ON CONFLICT DO NOTHING`, **ordenados por id**. Si se insertan menos filas que asientos pedidos, alguno ya era de otra reserva viva: se lanza `SeatsUnavailableException` (`409`) y la transacción se deshace entera, también los pasos 4 a 6 (todo o nada).

**Por qué es seguro con 50 clientes a la vez (RNF-03)**: la clave primaria `(showtime_id, seat_id)` de `booking_seats` solo deja una fila por asiento y sesión. Si dos transacciones insertan el mismo asiento, PostgreSQL hace esperar a la segunda hasta que la primera termina. Si la primera confirma, la segunda inserta 0 filas y da `409`; si la primera se deshace, la segunda lo consigue. La decisión la toma la base de datos, no el código.

**Por qué `ON CONFLICT DO NOTHING` y orden por id**:
- Igual que en el registro (spec 002), no se provoca una excepción SQL en un caso esperado: Exposed reintentaría la transacción.
- Insertar siempre en el mismo orden evita que dos reservas de varios asientos se bloqueen mutuamente (*deadlock*).

### Cancelación (`DELETE /bookings/{id}`)
En una transacción, busca la reserva por id **y** cliente con `FOR UPDATE` (una sola reserva: no puede cruzarse con otra en círculo):
- no existe, o es de otro cliente → `404` (no se revela que exista);
- `PAID` → `409 booking-already-paid`;
- `PENDING` → pasa a `CANCELLED` (o a `EXPIRED` si ya había caducado) y se borran sus asientos de `booking_seats`;
- `CANCELLED` o `EXPIRED` → no hace nada.

En los tres últimos casos sin error responde `204`. Un id que no es un UUID → `404`.

### Liberación periódica (RF-11, `ExpiredBookingsJob`)
- `BookingService.releaseExpired()` bloquea por id las reservas `PENDING` con `expires_at <= ahora` (`ORDER BY id FOR UPDATE`, con el índice parcial `idx_bookings_pending_expires_at` de V1), las marca como `EXPIRED` y después borra sus filas de `booking_seats`. Al bloquearlas en el mismo orden que la reserva, las dos nunca se esperan en círculo.
- La tarea es una corrutina lanzada en el ámbito de la aplicación al arrancar: llama a `releaseExpired()` cada 60 segundos y se para sola cuando se para el servidor. Un error en una pasada se registra y no detiene las siguientes.
- Los tests llaman a `releaseExpired()` directamente con el reloj adelantado, sin esperar un minuto.

### Validación de la petición (`CreateBookingRequest`)
`showtimeId: String` y `seatIds: List<String>`, con `Validatable`:
- `showtimeId` y cada `seatIds[i]`: regla nueva `uuid` (si no, `400`);
- `seatIds`: entre 1 y 8 elementos y sin repetidos.

Los id se reciben como texto y se convierten a `UUID` después de validar. Así un id mal escrito da `400` con su campo, en lugar del error genérico de deserialización.

### Acceso
Las tres rutas van dentro de `authorizedFor(Role.CUSTOMER)`: sin token `401` y con otro rol `403` (spec 001).

### Respuestas (DTO)
`SeatMapResponse`, `SeatResponse`, `SeatStatus`, `BookingResponse` y `SeatLabel`, con los nombres y tipos del contrato (`priceCents`, `gridRows`, `expiresAt` en ISO-8601 UTC…). Ninguna expone una tabla.

---

## 4. Tests (arnés de la spec, sección 6)

Con `testApp { }` contra PostgreSQL real. Cada test crea **su propia sesión** en una sala del seed, con una hora futura respecto al `TestClock` y distinta en cada test, para no depender de las sesiones del seed (que usan la hora real) ni de otros tests. Los clientes se crean con el registro de la spec 002.

| Clase | Escenarios |
|---|---|
| `SeatMapTest` | 1, el estado `HELD`, `SOLD` (reserva marcada como pagada con un `UPDATE` directo, porque el pago es la spec 004) y el asiento caducado que cuenta como libre |
| `CreateBookingTest` | 2, 3, 5, 6 y 7; los casos límite de la hora de inicio y del mismo cliente con dos reservas a la vez |
| `ConcurrentBookingTest` | 4: 50 clientes, el mismo asiento, 50 peticiones a la vez → un `201` y 49 `409`, y una sola fila en `booking_seats`; y clientes que se intercambian los asientos a la vez sin bloqueos mutuos |
| `CancelBookingTest` | 9, 10 y 11 |
| `ExpiredBookingsTest` | 8: tras 8 minutos el asiento está libre en el mapa y otro cliente lo reserva; `releaseExpired()` marca la reserva como `EXPIRED`, le quita los asientos y no toca reservas pagadas ni canceladas |
| `BookingAccessTest` | 12: sin token `401`; con trabajador y administrador `403`, en las tres rutas |
| `FieldRulesTest` | la regla `uuid` |

---

## 5. Cambios en el contrato (`docs/spec/openapi.yaml`, versión 1.1.0 → 1.2.0)

Dos cambios pequeños, en un **PR propio** desde `develop` que tiene que aprobar Alejandro (AGENTS §3.1). Mientras tanto, la implementación sigue como si estuviera aprobado, igual que las ramas encadenadas:
- `DELETE /bookings/{bookingId}`: añade `'403': { $ref: '#/components/responses/Forbidden' }` (decisión 4).
- `POST /bookings`: la descripción del `400` precisa que también se da cuando algún asiento no es de la sala de la sesión (decisión 1).

## 6. Base de datos

No hay migración nueva. La V1 ya tiene todo lo que necesita esta spec: la clave primaria de `booking_seats`, el índice único parcial de una reserva `PENDING` por cliente y el índice parcial de caducadas.

---

## 7. Riesgos y cómo se mitigan

| Riesgo | Mitigación |
|---|---|
| Bloqueos mutuos entre reservas y con la limpieza | Orden global `users` → `showtimes` → `bookings` → `booking_seats` (`backend/AGENTS.md`); reservas bloqueadas por id y asientos insertados por id. Tests deterministas y de intercambio de asientos lo comprueban |
| Exposed reintenta la transacción si salta una excepción SQL | Ningún caso esperado lanza una: `ON CONFLICT DO NOTHING` para los asientos y `FOR UPDATE` en el cliente para el índice de una reserva sin pagar |
| El test de 50 reservas tarda o se queda sin conexiones | El pool de los tests es de 2 conexiones; el test usa uno mayor (10) para que haya concurrencia real en la base de datos |
| La tarea periódica falla y se para | Cada pasada captura y registra su error; además, el mapa y la reserva ya tratan como libres los asientos caducados |
| Alejandro crea otras tablas de catálogo | Paquete `catalog/` común, comentado en el PR |
