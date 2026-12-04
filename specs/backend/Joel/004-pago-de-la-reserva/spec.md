# Spec 004: Pago de la reserva (backend)

> **Estado**: Gate 1 aprobado (2026-12-04). Plan (Gate 2) y tareas (Gate 3) aprobados; implementada y validada (2026-12-04).  
> **Fecha**: 2026-12-04  
> **Trazabilidad**: HU-07 · RF-08 · RNF-03 · RNF-05 · RNF-07 · CU-01 (pasos 6–7 y flujos 6a y 6b) (según `docs/memoria/memoria.tex`) · ADR-016, ADR-017, ADR-021 (`MEMORY.md`)  
> **Capa**: backend · **Persona**: Joel Morera Apaza  
> **Specs de la misma HU en otras capas**: ninguna todavía (la pantalla de pago y la confirmación de la compra irán en `specs/app/Joel/`)  
> **Depende de**: `specs/backend/Joel/002-registro-e-inicio-de-sesion/` (cliente autenticado) y `specs/backend/Joel/003-reserva-de-asientos/` (reserva sin pagar)  
> **Issue de GitHub**: #18 (HU-07)

---

## 1. Resumen y Contexto de Negocio
- **Objetivo**: que el cliente pague su reserva sin pagar antes de que caduque y reciba una entrada con código QR por cada asiento. El pago es simulado: no se envían ni se guardan datos de tarjeta. Es el paso que convierte los asientos bloqueados en vendidos, así que no puede generar entradas dos veces ni vender un asiento que ya se ha liberado.
- **Actores**: ACT-02 Cliente.
- **Alcance incluido**:
  - Confirmar el pago de una reserva sin pagar y vigente: la reserva pasa a pagada y se crea una entrada por asiento, en la misma operación.
  - Devolver la compra con sus entradas, cada una con su código QR firmado por el servidor.
  - Pago repetido (por ejemplo, un reintento tras un fallo de red): devuelve la misma compra sin crear entradas nuevas.
  - Rechazar el pago de una reserva caducada o cancelada.
- **Fuera de alcance**:
  - El formulario de pago y su validación: el pago es simulado y lo valida la app (ADR-012).
  - Consultar las entradas y el historial de compras (HU-08, RF-09), que son de Alejandro.
  - Validar el QR en el acceso (HU-09, RF-10), también de Alejandro. Esta spec solo genera el QR con el formato acordado (ADR-017).
  - El aviso previo a la sesión: se programa en el móvil (RF-12).
  - Devoluciones o anulación de una compra.
  - Las pantallas de la app.

---

## 2. Requisitos Funcionales (RF)
- **RF-08 (Pago simulado)**: el cliente confirma el pago de su reserva. Si la reserva está sin pagar y no ha caducado, en una sola operación pasa a pagada, guarda la hora del pago y se crea una entrada por cada asiento. La respuesta es la compra: su identificador (el mismo que el de la reserva), la hora del pago, la película, el cine, la hora de inicio de la sesión, el importe total y las entradas.
- **Entradas**: cada entrada indica la película, su cartel, el cine, la sala, la hora de inicio, el asiento (fila y número), su código QR y su estado, que al crearse es «válida». El QR identifica la entrada y lleva una firma del servidor, de forma que una entrada alterada o inventada no pasa la validación (RNF-05).
- **Pago repetido (RF-08, CU-01 6b)**: si la reserva ya estaba pagada, se devuelve la misma compra, con las mismas entradas y los mismos QR, y no se crea nada nuevo. La respuesta distingue el primer pago del repetido para que la app sepa si la compra es nueva.
- **Reserva caducada o cancelada (CU-01 6a)**: si han pasado los 8 minutos, aunque la tarea de limpieza aún no la haya marcado, o si la reserva se canceló, el pago se rechaza con un error específico de «reserva caducada», para que la app vuelva al mapa de asientos. No se crea ninguna entrada y los asientos no quedan vendidos.
- **RNF-03 (Concurrencia)**: un pago nunca convive con la liberación de esa misma reserva. Si el pago, la cancelación o la tarea de limpieza llegan a la vez, solo una gana: o la reserva queda pagada con todas sus entradas, o queda caducada o cancelada sin ninguna. Dos pagos simultáneos de la misma reserva crean un único juego de entradas.
- **Acceso**: solo los clientes (`CUSTOMER`) pagan reservas. Sin sesión → `401`; con rol de trabajador o administrador → `403`. Un cliente no puede pagar ni ver la reserva de otro: para él no existe (`404`).
- **Validaciones y feedback**:
  - La petición no lleva cuerpo: no se envían datos de tarjeta.
  - Reserva inexistente, de otro cliente o con un id que no es UUID → `404` `/problems/not-found`.
  - Reserva caducada o cancelada → `410` `/problems/booking-expired`.
- **Sesión ya empezada**: una reserva vigente se puede pagar aunque su sesión haya empezado; la sesión se comprobó al reservar (decisión 2).
- **Estado de las entradas**: la compra devuelve cada entrada con su estado actual; en un pago repetido, una entrada ya validada aparece `USED` (decisión 3).
- **Clave del QR**: se lee de una variable de entorno. Si falta o es demasiado corta, el servidor no arranca y lo explica en el registro, sin escribir la clave (decisión 4).

---

## 3. Criterios de Aceptación (Escenarios Gherkin)

- **Escenario 1: Pago correcto**
  - **Dado** un cliente con una reserva sin pagar y vigente de los asientos A y B,
  - **Cuando** envía `POST /api/v1/bookings/{id}/payment`,
  - **Entonces** responde `201` con la compra (id igual al de la reserva, `purchasedAt`, película, cine, hora de inicio e importe de la reserva) y dos entradas, una por asiento, con estado `VALID` y su código QR; en el mapa, A y B aparecen `SOLD`.

- **Escenario 2: Pago repetido (CU-01 6b)**
  - **Dado** una reserva que su cliente ya ha pagado,
  - **Cuando** vuelve a enviar el pago,
  - **Entonces** responde `200` con la misma compra: mismo id, misma hora de pago y las mismas entradas con los mismos QR y su estado actual; no se crea ninguna entrada nueva.

- **Escenario 3: Reserva caducada (CU-01 6a, CP-06)**
  - **Dado** una reserva sin pagar cuyos 8 minutos ya han pasado, haya pasado o no la tarea de limpieza,
  - **Cuando** su cliente envía el pago,
  - **Entonces** responde `410` `/problems/booking-expired`, no se crea ninguna entrada y sus asientos aparecen `AVAILABLE` en el mapa.

- **Escenario 4: Reserva cancelada**
  - **Dado** una reserva que su cliente canceló o que quedó cancelada al hacer otra,
  - **Cuando** envía el pago,
  - **Entonces** responde `410` `/problems/booking-expired` y no se crea ninguna entrada.

- **Escenario 5: Reserva de otro cliente o inexistente**
  - **Dado** la reserva sin pagar de otro cliente, un id que no existe o un id que no es UUID,
  - **Cuando** el cliente envía el pago,
  - **Entonces** responde `404` `/problems/not-found` y la reserva ajena sigue sin pagar.

- **Escenario 6: Pagos simultáneos de la misma reserva (RNF-03)**
  - **Dado** una reserva sin pagar y vigente de dos asientos,
  - **Cuando** su cliente envía el pago varias veces a la vez,
  - **Entonces** una petición responde `201`, las demás `200` con la misma compra, y la reserva tiene exactamente dos entradas.

- **Escenario 7: Pago y liberación a la vez (RNF-03)**
  - **Dado** una reserva sin pagar a punto de caducar,
  - **Cuando** el pago coincide con la cancelación o con la tarea de limpieza,
  - **Entonces** ninguna petición da `500` y el resultado es coherente: o la reserva queda pagada con todas sus entradas y sus asientos `SOLD`, o queda caducada o cancelada, sin entradas y con sus asientos `AVAILABLE`.

- **Escenario 8: Código QR firmado (RNF-05)**
  - **Dado** las entradas de una compra,
  - **Cuando** se inspecciona su código QR,
  - **Entonces** cada QR identifica su entrada y lleva una firma del servidor; cambiar cualquier carácter del QR hace que la firma ya no coincida, y la clave de la firma no aparece en ninguna respuesta ni en el registro.

- **Escenario 9: Acceso por rol**
  - **Dado** una reserva sin pagar,
  - **Cuando** se envía el pago sin token, o con el token de un trabajador o un administrador,
  - **Entonces** responde `401` `/problems/unauthenticated` sin token y `403` `/problems/forbidden` con los otros roles, y la reserva sigue sin pagar.

---

## 4. Contrato de Interfaz Asociado (Para revisar en `/sdd-plan`)
La ruta ya está en `docs/spec/openapi.yaml` (ADR-012):
- `POST /api/v1/bookings/{bookingId}/payment` (`201 Purchase`, `200 Purchase`, `401`, `404`, `410`).

Ajuste que propondrá el plan (decisión 1): añadir el `403` a esta ruta, igual que en las demás rutas de reservas. Va en un PR propio del contrato, aprobado por los dos.

---

## 5. Casos Límite y Errores Funcionales Esperados
- Pago justo en el instante en que caduca la reserva: a partir de `expiresAt`, incluido, la reserva cuenta como caducada (el mismo criterio que usa la spec 003 para el mapa).
- Reserva vigente de una sesión que ya ha empezado (se reservó justo antes del inicio) → se paga con normalidad (decisión 2).
- Pago repetido de una reserva pagada cuyos 8 minutos ya han pasado → `200` con la compra, porque ya no caduca.
- Una reserva pagada nunca vuelve a estar sin pagar, y la tarea de limpieza nunca la toca.
- La hora del pago (`purchasedAt`) es la del primer pago; un pago repetido no la cambia.
- Un QR nunca se repite entre dos entradas, aunque sean del mismo asiento en sesiones distintas.

---

## 6. Arnés de Verificación (Alto Nivel)
- **Backend**: tests de integración contra PostgreSQL real, uno por escenario, con un `TestClock` para los 8 minutos y la hora de inicio de la sesión. Los escenarios 6 y 7 lanzan las peticiones a la vez y comprueban el estado final en la base de datos (número de entradas y estado de la reserva). Tests unitarios de la firma del QR: un QR correcto se reconoce y uno alterado no.
- **App Android**: no aplica (irá en la spec de la capa `app`).
- **Accesibilidad (RNF-09)**: no aplica.
- **Casos de prueba de la memoria**: CP-06 (pagar tras los 8 minutos) queda cubierto en el servidor por el escenario 3; el CP completo se ejecuta desde la app.

---

## 7. Decisiones de Clarificación (`/sdd-clarify`, 2026-12-04)
*Respuestas a las dudas del borrador; ya están incorporadas en las secciones anteriores.*
1. **`403` al pagar** → sí, igual que en las demás rutas de reservas; se añade al contrato en un PR propio (sección 4, escenario 9).
2. **Sesión ya empezada** → una reserva vigente se puede pagar: la sesión se comprobó al reservar, los asientos son del cliente durante los 8 minutos y el QR se acepta hasta el final de la película (sección 2).
3. **Entradas del pago repetido** → con su estado actual, el mismo que verá en «Mis entradas» (sección 2, escenario 2).
4. **Clave del QR** → si falta o es demasiado corta, el servidor no arranca y lo explica en el registro sin escribir la clave; arrancar sin ella dejaría la compra rota. El `.env.example` trae una clave ficticia para local y los tests usan la suya (sección 2).
