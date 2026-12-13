# Spec 002: Mis entradas e historial (backend)

> **Estado**: Borrador (Gate 1 pendiente)
> **Fecha**: 2026-12-13
> **Trazabilidad**: HU-08 · RF-09 · RNF-02 · RNF-05 · RNF-07 · CU-01 (según `docs/memoria/memoria.tex`)
> **Capa**: backend · **Persona**: Alejandro
> **Specs de la misma HU en otras capas**: `specs/app/Alejandro/004-mis-entradas-y-historial/`
> **Depende de**: `specs/backend/Joel/001-infraestructura-base/`, `specs/backend/Joel/002-registro-e-inicio-de-sesion/` (cliente autenticado), `specs/backend/Joel/003-reserva-de-asientos/` y `specs/backend/Joel/004-pago-de-la-reserva/` (las entradas se crean al pagar)
> **Issue de GitHub**: #19

---

## 1. Resumen y Contexto de Negocio
- **Objetivo**: que el cliente vea desde la app sus entradas para las próximas sesiones (con su QR) y el historial de todas sus compras, para entrar al cine y para recordar qué compró.
- **Actores**: ACT-02 Cliente.
- **Alcance incluido**:
  - `GET /api/v1/me/tickets`: entradas del cliente de sesiones que aún no han terminado, ordenadas de la más próxima a la más lejana, incluidas las ya validadas.
  - `GET /api/v1/me/purchases`: todas sus compras, de la más reciente a la más antigua, cada una con sus entradas.
- **Fuera de alcance**:
  - La validación de entradas (spec 003 de backend).
  - La descarga o compartición de la entrada (spec app 008).
  - El detalle de una entrada concreta (la app ya lo resuelve con estas dos listas).
  - El aviso previo (spec app 007): no hay nada que guardar en el servidor.
  - Las pantallas de la app.

---

## 2. Requisitos Funcionales (RF)
- **RF-09 (Mis entradas)**: `GET /api/v1/me/tickets` devuelve las entradas del cliente autenticado cuyas sesiones **aún no han terminado** (inicio más la duración de la película posterior al instante actual), ordenadas por hora de inicio ascendente. Cada entrada trae `id`, `movieTitle`, `posterUrl`, `cinemaName`, `hallName`, `startsAt`, `seat` (fila y número), `qrCode`, `status` (`VALID` o `USED`) y `usedAt` solo si se usó.
- **RF-09 (Historial)**: `GET /api/v1/me/purchases` devuelve todas las compras pagadas del cliente, de la más reciente a la más antigua por fecha de pago, cada una con `id`, `purchasedAt`, `movieTitle`, `cinemaName`, `startsAt`, `totalCents` y sus `tickets` (con la misma forma que en la otra ruta).
- **Aislamiento**: cada cliente ve solo lo suyo. Las entradas de otro cliente no aparecen en ninguna de las dos listas.
- **Acceso**: solo `CUSTOMER`. Sin sesión → `401`; con rol de trabajador o administrador → `403`.
- **Validaciones y feedback**:
  - Lista vacía → `200` con `[]`, no un error.
  - `qrCode` siempre es el código firmado de la entrada (nunca un texto inventado por el cliente).
  - Errores inesperados → `500` (`/problems/internal-error`), sin detalles internos.

---

## 3. Criterios de Aceptación (Escenarios Gherkin)

### 3.1 Próximas entradas

- **Escenario 1: entradas de las próximas sesiones**
  - **Dado** un cliente con entradas de tres sesiones futuras en horas desordenadas,
  - **Cuando** pide `GET /api/v1/me/tickets`,
  - **Entonces** responde `200` con las tres, ordenadas de la más próxima a la más lejana, cada una con su QR y su estado.

- **Escenario 2: una sesión terminada desaparece**
  - **Dado** un cliente con una entrada cuya sesión ya ha terminado y otra que aún no,
  - **Cuando** pide sus entradas,
  - **Entonces** solo recibe la que aún no ha terminado.

- **Escenario 3: entrada ya usada**
  - **Dado** un cliente cuya entrada se validó antes de que terminara la sesión,
  - **Cuando** pide sus entradas,
  - **Entonces** aparece con `status: USED` y `usedAt`, y no se ha perdido.

- **Escenario 4: sin entradas**
  - **Dado** un cliente sin entradas próximas,
  - **Cuando** pide sus entradas,
  - **Entonces** responde `200` con la lista vacía.

- **Escenario 5: no se ven las de otro cliente**
  - **Dado** dos clientes con entradas,
  - **Cuando** uno pide sus entradas,
  - **Entonces** no aparece ninguna del otro.

### 3.2 Historial

- **Escenario 6: todas las compras, de la más reciente a la más antigua**
  - **Dado** un cliente con varias compras pagadas en fechas distintas (una de ellas ya pasada),
  - **Cuando** pide `GET /api/v1/me/purchases`,
  - **Entonces** responde `200` con todas, ordenadas por fecha de pago descendente, cada una con su importe y sus entradas.

- **Escenario 7: historial vacío**
  - **Dado** un cliente que aún no ha comprado,
  - **Cuando** pide su historial,
  - **Entonces** responde `200` con la lista vacía.

- **Escenario 8: reservas sin pagar o canceladas**
  - **Dado** un cliente con una reserva sin pagar y una cancelada,
  - **Cuando** pide su historial,
  - **Entonces** solo aparecen las compras pagadas.

### 3.3 Acceso y errores

- **Escenario 9: acceso**
  - **Dado** las dos rutas,
  - **Cuando** las pide un invitado, un trabajador o un administrador,
  - **Entonces** el invitado recibe `401` y los otros roles `403`.

- **Escenario 10: la entrada se valida entre dos consultas**
  - **Dado** que la entrada se valida después de una consulta,
  - **Cuando** el cliente vuelve a pedir sus entradas,
  - **Entonces** aparece ya como `USED`.

---

## 4. Contrato de Interfaz Asociado

Rutas ya definidas en `docs/spec/openapi.yaml` (1.4.0); no se modifican:

- `GET /me/tickets` → `200` con `Ticket[]`; `401` y `403` con `ProblemDetail`.
- `GET /me/purchases` → `200` con `Purchase[]`; `401` y `403` con `ProblemDetail`.

`Ticket` y `Purchase` ya existen como esquemas del contrato y sus DTO (`TicketResponse`, `PurchaseResponse`) ya están en el código.

---

## 5. Casos Límite y Errores Funcionales Esperados

- Sesión que termina justo ahora: deja de aparecer (se compara con el instante actual).
- Entrada comprada para una sesión ya empezada pero no terminada: sigue en la lista.
- Varias entradas de la misma compra: todas aparecen y en el historial cuelgan de la misma compra.
- Compra con una sola entrada o con el máximo de 8.
- QR de una entrada usada: se sigue devolviendo el mismo código, aunque ya no sirva.
- Reloj del servidor: todas las horas salen del `Clock` inyectado.
- Base de datos caída: `500` sin detalles internos.

---

## 6. Arnés de Verificación (Alto Nivel)

- **Backend**: pruebas de integración con `testApp { }` contra PostgreSQL real, con un cliente registrado y compras creadas con las reservas y el pago de las specs 003 y 004:
  - Próximas: orden, sesión terminada fuera, usada incluida, lista vacía y aislamiento entre clientes.
  - Historial: orden por fecha de pago, solo pagadas, lista vacía y entradas de cada compra.
  - Acceso: `401` y `403`.
- **App Android**: no aplica (la app ya probó estas pantallas con una API falsa).
- **Casos de prueba de la memoria**: CP-07 (entradas sin conexión en la app) y los de mis entradas.

---

## 7. Dudas Abiertas para Clarificación (`/sdd-clarify`)

1. **Hasta cuándo aparece una entrada en «próximas»**: ¿hasta el inicio de la sesión o hasta su fin (inicio + duración de la película)?
2. **Entradas usadas**: ¿siguen en «próximas» hasta que termina la sesión (el contrato dice que sí) o se retiran al usarse?
3. **Historial**: ¿incluye también las compras cuyas sesiones aún no han pasado, o solo las pasadas?
