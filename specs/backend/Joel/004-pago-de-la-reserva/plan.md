# Plan 004: Pago de la reserva (backend)

> **Estado**: Aprobado en Gate 2 (2026-12-04). Pendiente de las tareas (Gate 3).  
> **Fecha**: 2026-12-04  
> **Spec**: [`spec.md`](spec.md) (aprobada en Gate 1) · **Issue**: #18  
> **Capa**: backend · **Persona**: Joel Morera Apaza  
> **Decisiones en las que se basa**: ADR-012, ADR-016, ADR-017, ADR-019, ADR-020, ADR-021 (`MEMORY.md`), las specs 001 a 003 y los avisos para el pago de `specs/backend/Joel/003-reserva-de-asientos/tasks.md` (T4.2)

Todo lo de este plan está en `backend/`, salvo el pequeño cambio del contrato de la sección 5. No toca la app ni el panel.

---

## 1. Dependencias nuevas

Ninguna. La firma del QR usa HMAC-SHA256 del JDK (`javax.crypto.Mac`), como fija el ADR-017.

---

## 2. Estructura de paquetes

```
src/main/kotlin/.../backend/
├── Application.kt                  ✎ crea el firmador del QR y se lo pasa al servicio de reservas; monta la ruta del pago
├── config/AppConfig.kt             ✎ lee QR_SECRET y no arranca si falta o es corta
├── catalog/
│   ├── CinemasTable.kt             ✚ id y name (solo lo que usa la compra)
│   ├── MoviesTable.kt              ✚ id, title y poster_url (solo lo que usa la compra)
│   ├── HallsTable.kt               ✎ añade cinema_id
│   └── ShowtimesTable.kt           ✎ movie_id ya referencia MoviesTable
├── tickets/                        ✚ lo comparte con «Mis entradas» y la validación por QR (Alejandro)
│   ├── TicketsTable.kt             ✚ describe la tabla tickets de V1
│   ├── TicketDtos.kt               ✚ PurchaseResponse, TicketResponse y TicketStatus
│   └── QrCodeSigner.kt             ✚ firma y comprueba el QR (ADR-017)
└── bookings/
    ├── BookingErrors.kt            ✎ BookingExpiredException (410)
    ├── BookingRepository.kt        ✎ marcar como pagada, crear las entradas y leer la compra
    ├── BookingService.kt           ✎ pay(customerId, bookingId)
    └── BookingRoutes.kt            ✎ POST /bookings/{bookingId}/payment
```

- **`catalog/` y `tickets/`**: igual que en la spec 003, las tablas se crean solo con las columnas que usa el pago. Alejandro las amplía para la cartelera (HU-04, HU-05), «Mis entradas» (HU-08) y la validación (HU-09) en lugar de duplicarlas. `QrCodeSigner` incluye ya la comprobación del QR, que es lo que necesitará la validación. Lo comento en el PR para coordinarlo.
- Siguiendo el ADR-020, `configureApplication` crea `QrCodeSigner(config.qrSecret)` y se lo pasa a `BookingService`.

---

## 3. Diseño por requisito

### Pago (`POST /bookings/{bookingId}/payment`), en **una sola transacción** (ADR-016)
1. Un id que no es UUID → `404`, sin abrir la transacción.
2. **Bloquea la reserva** por id **y** cliente con `FOR UPDATE` (`findOwnBookingForUpdate`, el mismo de la cancelación). No existe, o es de otro cliente → `404`. «Ahora» se toma después del bloqueo y en milisegundos, como al reservar.
3. Según su estado:
   - `PAID` → lee la compra y responde `200` (pago repetido). No escribe nada.
   - `CANCELLED` o `EXPIRED` → `410 booking-expired`.
   - `PENDING` con `expires_at <= ahora` → `410 booking-expired`. No se marca como caducada aquí: la excepción deshace la transacción, y no hace falta, porque sus asientos ya cuentan como libres en el mapa y al reservar, y la limpieza la cerrará en menos de un minuto.
   - `PENDING` vigente → pasos 4 a 6.
4. **Marca la reserva como pagada**: `UPDATE bookings SET status = 'PAID', paid_at = ahora WHERE id = ? AND status = 'PENDING'`. La condición sobra con el bloqueo, pero es la que pide el ADR-016 y deja la regla escrita en la propia sentencia.
5. **Crea las entradas** con un solo `INSERT INTO tickets (booking_id, showtime_id, seat_id) SELECT … FROM booking_seats WHERE booking_id = ?`: una por asiento de la reserva. Las claves `UNIQUE (showtime_id, seat_id)` y la clave foránea a `booking_seats` de V1 garantizan que no hay dos entradas del mismo asiento y que cada entrada es de un asiento reservado.
6. **Lee la compra** (igual que en el paso 3) y responde `201`.

La sesión no se vuelve a comprobar: una reserva vigente se paga aunque su sesión haya empezado (decisión 2).

**Por qué es seguro (RNF-03)**:
- **Dos pagos a la vez** (escenario 6): el segundo espera en el `FOR UPDATE` del paso 2. Cuando el primero confirma, el segundo ve la reserva `PAID` y devuelve la misma compra con `200`. Solo el primero llega al paso 5.
- **Pago y cancelación, o pago y limpieza** (escenario 7): los tres bloquean primero la reserva (`FOR UPDATE`). Quien llega primero gana y el otro, al despertar, ve el estado nuevo: la cancelación de una reserva pagada da `409 booking-already-paid`, la limpieza solo toca reservas que siguen `PENDING`, y un pago de una reserva ya cancelada o caducada da `410`.
- **Pago y reserva nueva del mismo cliente**: la reserva nueva cierra la anterior en `closeBlockingBookings`, que bloquea con `FOR UPDATE` y solo cierra las que siguen `PENDING`. Si el pago gana, la reserva pagada no se toca.
- **Orden de bloqueo**: el pago solo bloquea `bookings` y, al insertar entradas, la clave foránea comprueba filas de `booking_seats`. Respeta el orden global `users` → `showtimes` → `bookings` → `booking_seats` (`backend/AGENTS.md`) y no bloquea `users` ni `showtimes` después de `bookings`, como pedían los avisos de la spec 003. Ninguna transacción borra los asientos de una reserva pagada.

### Lectura de la compra
Dos consultas dentro de la misma transacción:
- La reserva con su sesión, película, sala y cine (`bookings` → `showtimes` → `movies`, `halls` → `cinemas`): id, `paid_at`, título, cartel, cine, sala, hora de inicio e importe.
- Sus entradas con su asiento (`tickets` → `seats`), ordenadas por fila y número.

El estado de cada entrada se calcula: `USED` si tiene `used_at` (y entonces se devuelve `usedAt`) y `VALID` si no (decisión 3). El QR tampoco se guarda (ADR-021): se firma al leer, así que la compra repetida da los mismos QR.

### Código QR (`QrCodeSigner`, ADR-017)
- **Formato**: `v1.<ticketId>.<firma>`, donde la firma es HMAC-SHA256 de `v1.<ticketId>` con la clave de `QR_SECRET`, en Base64 URL sin relleno (43 caracteres, sin signos que molesten en un QR).
- `sign(ticketId): String` y `verify(qrCode): UUID?`. `verify` separa las tres partes, comprueba el prefijo `v1` y compara la firma con `MessageDigest.isEqual` (tiempo constante). Si algo no cuadra, devuelve `null` sin consultar la base de datos. El pago solo usa `sign`; `verify` es para la validación de Alejandro y para el test del escenario 8.
- Un objeto `Mac` no se puede usar desde dos hilos a la vez: el firmador crea uno por llamada a partir de la clave ya preparada.
- La clave nunca se escribe en el registro ni en un `toString()`.

### Configuración (`QR_SECRET`, decisión 4)
- `application.yaml`: `qr.secret: "$?QR_SECRET"` (opcional en el YAML, para poder dar un error claro).
- `toAppConfig()` la exige con al menos 32 caracteres (256 bits: el tamaño de la salida de SHA-256, el mínimo que recomienda el RFC 2104 para la clave de un HMAC). Si falta o es más corta, lanza `InvalidConfigException` y el servidor no arranca, igual que con las variables de la base de datos. El mensaje dice qué variable falla, nunca su valor.
- `.env.example` añade `QR_SECRET` con un valor ficticio de 32 caracteres o más y una nota para generar uno de verdad. `testApp` pasa su propia clave.
- El README del backend y `backend/AGENTS.md` mencionan la variable nueva.

### Acceso
La ruta va dentro del `authorizedFor(Role.CUSTOMER)` que ya tienen las demás rutas de reservas: sin token `401` y con otro rol `403` (decisión 1).

### Respuestas (DTO)
`PurchaseResponse(id, purchasedAt, movieTitle, cinemaName, startsAt, totalCents, tickets)` y `TicketResponse(id, movieTitle, posterUrl, cinemaName, hallName, startsAt, seat: SeatLabel, qrCode, status, usedAt?)`, con los nombres y tipos del contrato y las horas en ISO-8601 UTC. `usedAt` no se serializa cuando es nulo. `SeatLabel` se reutiliza de las reservas. El servicio devuelve la compra y si es nueva, y la ruta elige `201` o `200`.

---

## 4. Tests (arnés de la spec, sección 6)

Con `testApp { }` contra PostgreSQL real y `BookingFixtures` (cada test con su reloj y su sesión). Las reservas se crean con `POST /bookings`, como haría la app.

| Clase | Escenarios |
|---|---|
| `PayBookingTest` | 1, 2 (también con una entrada marcada como usada con un `UPDATE` directo, decisión 3), 3 (antes y después de `releaseExpired()`), 4, 5; los casos límite del instante exacto de caducidad, de la sesión ya empezada y del pago repetido pasados los 8 minutos |
| `ConcurrentPaymentTest` | 6: varios pagos a la vez → un `201`, el resto `200` y exactamente una entrada por asiento; 7: pago contra cancelación y pago contra `releaseExpired()` a la vez, sin `500` y con un estado final coherente en la base de datos |
| `QrCodeSignerTest` | 8: un QR firmado se comprueba y devuelve su id; cambiar cualquier carácter, otro prefijo, otra clave o un texto sin tres partes → `null` |
| `BookingAccessTest` | 9: añade la ruta del pago (sin token `401`; trabajador y administrador `403`) |
| `AppConfigTest` | `QR_SECRET` ausente o corta → el servidor no arranca y el mensaje no contiene la clave |
| `SeatMapTest` | el estado `SOLD` pasa a obtenerse con un pago real en lugar del `UPDATE` directo |

---

## 5. Cambios en el contrato (`docs/spec/openapi.yaml`, versión 1.2.0 → 1.3.0)

Un solo cambio, en un **PR propio** desde `develop` que tiene que aprobar Alejandro (AGENTS §3.1). Mientras tanto, la implementación sigue como si estuviera aprobado, igual que con el PR #66:
- `POST /bookings/{bookingId}/payment`: añade `'403': { $ref: '#/components/responses/Forbidden' }` (decisión 1).

## 6. Base de datos

No hay migración nueva. La V1 ya tiene todo lo que necesita el pago: `bookings.paid_at` con su `CHECK` frente al estado, la tabla `tickets` con `UNIQUE (showtime_id, seat_id)` y su clave foránea a `booking_seats`, e `idx_tickets_booking_id` para leer las entradas de una compra.

---

## 7. Riesgos y cómo se mitigan

| Riesgo | Mitigación |
|---|---|
| Entradas duplicadas por un reintento o por dos pagos a la vez | Bloqueo de la reserva con `FOR UPDATE` y respuesta `200` si ya está `PAID`; además, `UNIQUE (showtime_id, seat_id)` en `tickets`. Lo comprueba el escenario 6 |
| Vender un asiento ya liberado | El pago comprueba `PENDING` y `expires_at` con el `Clock` después del bloqueo; la limpieza y la cancelación bloquean la misma fila. Lo comprueba el escenario 7 |
| Bloqueos mutuos con la reserva y la limpieza | El pago solo bloquea una reserva y no vuelve a `users` ni `showtimes`: respeta el orden global |
| Exposed reintenta la transacción si salta una excepción SQL | Ningún caso esperado la provoca: los conflictos se resuelven con el bloqueo antes de escribir |
| La clave del QR acaba en el registro o en el repositorio | Solo se lee del entorno; ni la configuración ni el firmador la muestran en `toString()`; `.env.example` lleva un valor ficticio (RNF-10). Lo comprueba `AppConfigTest` |
| Alejandro crea otras tablas de catálogo o de entradas | Tablas mínimas en `catalog/` y `tickets/`, comentadas en el PR para que las amplíe |
