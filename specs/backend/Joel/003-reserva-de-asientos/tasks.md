# Tareas 003: Selección y reserva de asientos (backend)

> **Estado**: Aprobado en Gate 3 (2026-12-03). Implementada y validada (T2.1–T4.2, 2026-12-04).  
> **Fecha**: 2026-12-03  
> **Spec**: [`spec.md`](spec.md) (Gate 1) · **Plan**: [`plan.md`](plan.md) (Gate 2) · **Issues**: #17 y #22  
> **Capa**: backend · **Persona**: Joel Morera Apaza  
> **Rama**: `feature/17-reserva-asientos`, que sale de `feature/14-autenticacion-backend` (spec 002), que a su vez sale de `feature/58-admin-health-registro` (spec 001). Cuando las anteriores estén en `develop`, se actualiza contra `develop` y el PR va a `develop`.

Reglas para todas las tareas:
- Van en orden, porque cada una depende de las anteriores.
- Se entregan en bloques de unas 50 líneas como máximo: primero la explicación y el código propuesto, y después de vuestra aprobación se escribe.
- Una tarea está terminada cuando `./gradlew test` pasa completo y se ha cumplido su criterio de «Hecho». Entonces se commitea por separado, con Conventional Commits y «Relacionado con #17» (o «#22» en la limpieza).
- Para los tests con base de datos, Docker Desktop tiene que estar abierto.
- Cada test crea su propia sesión de cine en una sala del seed, con una hora futura respecto al `TestClock`, y sus propios clientes con el registro de la spec 002.

> **Progreso**: T2.1–T4.2 completadas (107 tests en verde). Pendiente: el PR a `develop`, cuando las specs 001 y 002 estén fusionadas.

---

## T1 · Persistencia

Sin tareas: la V1 ya tiene `halls`, `seats`, `showtimes`, `bookings` y `booking_seats` con la clave primaria y los índices que necesita esta spec (plan, sección 6).

---

## T2 · Backend Ktor

### T2.1 Tablas del catálogo y regla `uuid`
- **Archivos**: `catalog/HallsTable.kt`, `catalog/SeatsTable.kt`, `catalog/ShowtimesTable.kt`, `errors/Validation.kt`, `FieldRulesTest`.
- **Qué**: las tres tablas con las columnas de V1 (solo describen el esquema, no lo crean) y la regla `uuid` en `FieldRules`.
- **Hecho**: los tests unitarios aceptan un UUID válido y rechazan texto, un UUID incompleto y uno con espacios; un test contra PostgreSQL lee una sala y sus asientos del seed con las tablas nuevas.
- **Commit**: `feat: añadir las tablas del catálogo y la regla de UUID`

### T2.2 Tablas, DTO y errores de las reservas
- **Archivos**: `bookings/BookingTables.kt`, `bookings/BookingDtos.kt`, `bookings/BookingErrors.kt`, `CreateBookingRequestTest` (unitario).
- **Qué**: `BookingsTable` y `BookingSeatsTable`; `CreateBookingRequest` con `validate()` (UUID, entre 1 y 8, sin repetidos), `BookingResponse`, `SeatLabel`, `SeatMapResponse`, `SeatResponse` y `SeatStatus`; `SeatsUnavailableException`, `ShowtimeClosedException` y `BookingAlreadyPaidException` (`409`, con sus `type`).
- **Hecho**: los tests unitarios dan un error en su campo con 0 y 9 asientos, un asiento repetido y un id que no es UUID, y aceptan 1 y 8 asientos.
- **Spec**: escenario 5 (validación de datos).
- **Commit**: `feat: añadir los DTO y los errores de las reservas`

### T2.3 Mapa de asientos (`GET /showtimes/{id}/seats`)
- **Archivos**: `bookings/BookingRepository.kt` (mapa), `bookings/BookingService.kt`, `bookings/BookingRoutes.kt`, `Application.kt`, `SeatMapTest`.
- **Qué**: la sesión con su sala y los asientos con su estado calculado con la hora del `Clock`; montar `bookingRoutes` dentro de `authorizedFor(Role.CUSTOMER)`.
- **Hecho**: pasan el escenario 1 y los estados `HELD`, `SOLD` y el de una reserva caducada que cuenta como `AVAILABLE` (las reservas se crean con consultas directas en el test); una sesión ya empezada devuelve su mapa y una inexistente da `404`.
- **Spec**: RF-07 (mapa), escenarios 1 y 6 (mapa).
- **Commit**: `feat: consultar el mapa de asientos de una sesión`

### T2.4 Reserva (`POST /bookings`)
- **Archivos**: `bookings/BookingRepository.kt` (pasos 1 a 7 del plan), `bookings/BookingService.kt`, `bookings/BookingRoutes.kt`, `CreateBookingTest`.
- **Qué**: la reserva en una sola transacción: bloqueo del cliente, comprobación de la sesión y de la sala, cancelación de la reserva anterior, liberación de los asientos caducados, alta de la reserva e inserción de los asientos ordenados con `ON CONFLICT DO NOTHING`.
- **Hecho**: pasan los escenarios 2, 3, 5 (asiento de otra sala), 6 y 7, y los casos límite de la sección 5 de la spec: hora de inicio exacta, `expiresAt` exacto, el mismo asiento en la nueva reserva del mismo cliente y dos reservas a la vez del mismo cliente (ninguna da `500` y queda como mucho una sin pagar).
- **Spec**: RF-07 (reserva), RNF-03.
- **Commit**: `feat: reservar asientos de una sesión`

### T2.5 Concurrencia (RNF-03)
- **Archivos**: `TestApp.kt` (parámetro para el tamaño del pool), `ConcurrentBookingTest`.
- **Qué**: `testApp` admite un pool mayor sin cambiar el de los demás tests; el test lanza a la vez 50 reservas del mismo asiento con 50 clientes y un pool de 10.
- **Hecho**: exactamente un `201` y 49 `409` `seats-unavailable`, una sola fila en `booking_seats` para ese asiento y ningún `500`. Una prueba de mutación (no lanzar el `409` cuando se insertan menos asientos de los pedidos) confirma que el test detecta el fallo.
- **Spec**: escenario 4, RNF-03, CP-05 (parte del servidor).
- **Commit**: `test: comprobar 50 reservas simultáneas del mismo asiento`

### T2.6 Cancelación y acceso (`DELETE /bookings/{id}`)
- **Archivos**: `bookings/BookingRepository.kt` (cancelar), `bookings/BookingService.kt`, `bookings/BookingRoutes.kt`, `CancelBookingTest`, `BookingAccessTest`.
- **Qué**: buscar la reserva por id y cliente con `FOR UPDATE` y aplicar la tabla del plan; un id que no es UUID da `404`.
- **Hecho**: pasan los escenarios 9, 10 (la reserva ajena no cambia), 11 (la pagada se marca con una consulta directa) y 12 en las tres rutas.
- **Spec**: cancelación, acceso.
- **Commit**: `feat: cancelar una reserva sin pagar`

### T2.7 Liberación de reservas caducadas (RF-11)
- **Archivos**: `bookings/BookingRepository.kt` (`releaseExpired`), `bookings/BookingService.kt`, `bookings/ExpiredBookingsJob.kt`, `Application.kt`, `ExpiredBookingsTest`.
- **Qué**: marcar como `EXPIRED` las reservas `PENDING` caducadas y borrar sus asientos en una transacción; la corrutina que la llama cada 60 segundos, registra los errores y sigue.
- **Hecho**: pasa el escenario 8 y `releaseExpired()` no toca reservas vigentes, pagadas ni canceladas; un test de la tarea con un intervalo corto comprueba que un fallo en una pasada no detiene las siguientes.
- **Spec**: RF-11, escenario 8.
- **Commit**: `feat: liberar las reservas caducadas cada minuto` (con «Relacionado con #22»)
- **Resultado**: además del plan, `release()` actualiza primero la reserva y después borra sus asientos, el mismo orden que la limpieza. Con el orden contrario, el test de limpieza y reservas a la vez dio `deadlock detected` en 4 de 5 rondas (prueba de mutación).

---

## T3 · Contrato

### T3.1 Ajustes de `openapi.yaml` (1.1.0 → 1.2.0)
- **Rama**: `docs/contrato-reservas`, desde `develop`, con su propio PR que revisa Alejandro (plan, sección 5).
- **Qué**: añadir el `403` a `DELETE /bookings/{bookingId}` y precisar en el `400` de `POST /bookings` que incluye un asiento de otra sala.
- **Hecho**: el mock de Prism arranca con el contrato nuevo y el PR está abierto. Push y PR, con vuestro permiso.
- **Commit**: `docs: añadir el 403 al cancelar una reserva en el contrato`
- **Resultado (2026-12-04)**: rama `docs/contrato-reservas` y PR #66 a `develop`, pendiente de la revisión de Alejandro. El YAML se carga sin errores; el mock de Prism no se arrancó porque habría que descargarlo.

---

## T4 · Integración

### T4.1 Prueba de punta a punta y documentación
- **Archivos**: `backend/AGENTS.md` (paquetes `catalog/` y `bookings/`), `README.md` (estado), `specs/backend/Joel/README.md`.
- **Qué**: con el servidor arrancado en local, recorrer a mano registro → mapa → reserva → mapa (`HELD`) → otra reserva del mismo asiento con otro cliente (`409`) → cancelación → mapa (`AVAILABLE`). Anotar el resultado y actualizar la documentación.
- **Hecho**: el recorrido funciona contra el servidor real y la documentación refleja las rutas nuevas. CP-05 completo queda pendiente de la app.
- **Resultado (2026-12-04)**: con el servidor local y la base de datos de Docker, sobre una sesión del seed: mapa → `200` (Sala 1, 8 × 13, 96 asientos); reserva de A1 y A2 → `201` con total 1500 y caducidad a los 8 minutos; mapa → `HELD`; otro cliente pide A1 → `409` `seats-unavailable`; reserva en una sesión empezada → `409` `showtime-closed`; otro cliente cancela la reserva → `404`; la dueña cancela → `204` y los asientos vuelven a `AVAILABLE`; cancelar otra vez → `204`; el otro cliente reserva el asiento liberado → `201`; mapa sin token → `401`. El registro del servidor no muestra correos, contraseñas ni tokens.
  El recorrido destapó que, con el reloj real, `expiresAt` salía con nanosegundos y PostgreSQL guarda microsegundos: se redondea a milisegundos (commit `fix: redondear a milisegundos la hora de las reservas`, con su test).
- **Commit**: `docs: actualizar el estado tras la spec 003`

### T4.2 Validación
- **Qué**: `/sdd-validate`: el Revisor comprueba cada escenario de la spec contra los tests y el código.
- **Hecho**: dictamen «Aprobado» y la spec marcada como validada.
- **Primera validación (2026-12-04)**: RECHAZADO por un Revisor independiente, con 104 tests en verde y una sola observación bloqueante. Se corrigió todo (commits `51770e7` y `e6ebd05`):
  1. **Bloqueante**: una reserva nueva podía cerrar varias reservas (la anterior del cliente y las caducadas de sus asientos) en un orden distinto al de la limpieza, y las dos podían esperarse en círculo. Ahora todas se bloquean juntas y por id (`ORDER BY id FOR UPDATE`). Un test fuerza el cruce con una transacción auxiliar: con el código anterior daba `deadlock detected` en todas las rondas.
  2. El cliente se bloquea con `FOR NO KEY UPDATE`, que no frena abrir una sesión.
  3. Los asientos repetidos se comparan sin distinguir mayúsculas.
  4. La inserción de asientos para en el primer conflicto.
  5. Más tests por HTTP: 9 asientos, repetidos, id no UUID, `404` con su `type`, nada reservado tras `showtime-closed` y reserva anterior en otra sesión.
  6. Al parar el servidor, se espera a la pasada de limpieza en curso antes de cerrar el pool.

  No se cambió: las claves foráneas compuestas entre `booking_seats` y `bookings` (lo garantiza el código; sería una V2) ni un test de que `configureApplication` arranca la tarea (es una línea y probarla exigiría esperar un minuto o configurar el intervalo).
- **Segunda validación (2026-12-04)**: RECHAZADO por otro Revisor independiente, con una observación bloqueante. Se corrigió todo:
  1. **Bloqueante**: el `DELETE` de `booking_seats` de una reserva y el `INSERT … ON CONFLICT` de otra en la misma sesión podían esperarse en círculo (dos clientes que se intercambian asientos). Ahora quien toca asientos de una sesión bloquea antes esa sesión (`FOR NO KEY UPDATE`, por id), y el orden global queda `users` → `showtimes` → `bookings` → `booking_seats`. Un test de intercambio de asientos daba `deadlock detected` en 3 de 3 ejecuciones antes del arreglo.
  2. El test determinista crea las reservas con ids ordenados, en lugar de depender del orden de creación.
  3. Tests por HTTP de un `showtimeId` que no es UUID y de los `id` de los asientos en la respuesta.
  4. `plan.md` y `backend/AGENTS.md` describen el orden de bloqueo actual.
- **Tercera validación (2026-12-04)**: APROBADO por otro Revisor independiente, con 107 tests en verde y sin observaciones bloqueantes. Revisó los 12 escenarios contra el contrato 1.2.0 y cada par de transacciones (reservar, cancelar y limpiar) con el orden real de sus sentencias. Observaciones no bloqueantes:
  1. La regla de bloqueo de `backend/AGENTS.md` se precisó: bloquea la sesión quien inserta asientos; cancelar y limpiar solo borran los de reservas que ya tienen bloqueadas.
  2. El aislamiento READ COMMITTED, del que depende que PostgreSQL vuelva a comprobar las filas tras esperar un bloqueo, es el valor por defecto pero no está fijado en la configuración. Queda para una spec de infraestructura.
  3. Falta un test de cancelar y reservar a la vez el mismo asiento (seguro según el análisis).
  4. Si un usuario se borrara entre autenticarse y reservar, `lockCustomer` daría `500`. Hoy no se borran usuarios.
- **Avisos para la spec 004 (pago)**: bloquear la reserva con `FOR UPDATE` y comprobar `PENDING` y `expiresAt` con el `Clock`; respetar el orden global `users` → `showtimes` → `bookings` → `booking_seats` (no bloquear `users` ni `showtimes` después de `bookings`); crear las entradas en la misma transacción que marca la reserva como `PAID`.
- **Commit**: `docs: marcar la spec 003 como validada`
