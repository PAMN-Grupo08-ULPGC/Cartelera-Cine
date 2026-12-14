# Spec app/Joel/003: Pago de la reserva (app)

> **Estado**: Implementada y validada (2026-12-10).  
> **Fecha**: 2026-12-10  
> **Trazabilidad**: HU-07 · RF-08 · RF-11 · RNF-03 · RNF-07 · RNF-09 · CU-01 (pasos 6–7 y flujos 6a y 6b) · CP-06 (según `docs/memoria/memoria.tex`)  
> **Capa**: app · **Persona**: Joel Morera Apaza  
> **Specs de la misma HU en otras capas**: `specs/backend/Joel/004-pago-de-la-reserva/`  
> **Depende de**: `specs/app/Joel/002-seleccion-de-asientos/`, que entrega la reserva  
> **Issue de GitHub**: #18

---

## 1. Resumen y Contexto de Negocio
- **Objetivo**: que el cliente pague su reserva antes de que caduque y obtenga sus entradas.
- **Actores**: ACT-02 Cliente.
- **Alcance incluido**:
  - Pantalla «Pago simulado» (prototipo `07-pago-simulado`): aviso de modo de prueba, resumen de la compra, tarjeta de prueba, cuenta atrás y «Simular pago».
  - Confirmación de la compra.
  - Cancelación de la reserva al volver atrás.
- **Fuera de alcance**:
  - «Mis entradas», el historial y el QR (HU-08).
  - La barra inferior.
  - Recuperar una reserva sin pagar después de cerrar la app.

---

## 2. Requisitos Funcionales (RF)
- **RF-08 (Resumen)**: la pantalla muestra la película, la sesión, la sala, los asientos, el número de entradas y el total.
- **RF-08 (Formulario simulado)**: la tarjeta de prueba aparece rellena y no se puede editar. Ningún dato de tarjeta sale del móvil.
- **RF-08 (Pago)**: «Simular pago» confirma la reserva. Repetirlo no genera entradas nuevas.
- **RF-08 (Confirmación)**: resumen de la compra (película, cine, hora, asientos y total) con «Ver mis entradas» y «Volver a la cartelera».
- **RF-11 (Cuenta atrás)**: se ve el tiempo que queda de los 8 minutos. Al llegar a cero, el pago se desactiva al momento, se informa y se ofrece volver a los asientos.
- **Volver atrás**: antes de pagar, cancela la reserva para que sus asientos vuelvan a verse libres. Después de pagar, no se vuelve al formulario.

---

## 3. Criterios de Aceptación

- **Escenario 1: Resumen y cuenta atrás**
  - **Dado** un cliente que acaba de reservar,
  - **Cuando** llega al pago,
  - **Entonces** ve el resumen, la tarjeta de prueba y el tiempo restante, que va bajando.

- **Escenario 2: Pago correcto**
  - **Dado** una reserva vigente,
  - **Cuando** pulsa «Simular pago»,
  - **Entonces** ve la confirmación de su compra.

- **Escenario 3: La cuenta atrás llega a cero (CU-01 6a, CP-06)**
  - **Dado** que está en la pantalla de pago,
  - **Cuando** pasan los 8 minutos,
  - **Entonces** ve que la reserva ha caducado, no puede pagar y puede volver al mapa de asientos.

- **Escenario 4: El servidor dice que caducó**
  - **Dado** una reserva que el servidor ya ha liberado,
  - **Cuando** pulsa «Simular pago»,
  - **Entonces** ve el mismo aviso que en el escenario 3.

- **Escenario 5: Fallo de red al pagar (CU-01 6b)**
  - **Dado** que se pierde la conexión al pagar,
  - **Cuando** pulsa «Reintentar»,
  - **Entonces** ve la confirmación y no se duplican las entradas, aunque el primer intento llegara al servidor.

- **Escenario 6: Doble pulsación**
  - **Dado** un pago en curso,
  - **Cuando** vuelve a pulsar,
  - **Entonces** el botón está desactivado y solo se envía una petición.

- **Escenario 7: Volver atrás**
  - **Dado** una reserva sin pagar,
  - **Cuando** vuelve atrás,
  - **Entonces** la reserva se cancela y ve sus asientos libres en el mapa.

- **Escenario 8: Sesión de usuario caducada**
  - **Dado** que el servidor ya no reconoce la sesión,
  - **Cuando** paga,
  - **Entonces** la app borra la sesión y le lleva a iniciarla.

---

## 4. Contrato de Interfaz Asociado
Rutas ya acordadas en `docs/spec/openapi.yaml` y disponibles en `develop`:
- `POST /bookings/{bookingId}/payment`, sin cuerpo (`201` o `200 Purchase`, `401`, `403`, `404`, `410 booking-expired`).
- `DELETE /bookings/{bookingId}` (`204`, `401`, `403`, `404`, `409 booking-already-paid`).

El contrato no tiene una ruta para consultar una reserva, así que la pantalla de pago usa los datos recibidos al reservar.

---

## 5. Casos Límite
- Falla la cancelación al volver atrás (sin red): se vuelve igualmente; el servidor libera los asientos al caducar.
- La cuenta atrás llega a cero con un pago en curso: manda la respuesta del servidor.
- La app pasa a segundo plano: al volver, la cuenta atrás refleja el tiempo real.
- La app ya no tiene los datos de la reserva (el sistema la cerró): avisa y ofrece volver a la cartelera.

---

## 6. Arnés de Verificación
- Tests unitarios de la lógica de la pantalla: cuenta atrás, pago correcto, caducada, sin red y reintento, doble envío, cancelación y sesión cerrada.
- Vistas previas: pago, pagando, error, caducada y confirmación.
- Accesibilidad (RNF-09): áreas táctiles de 48 dp, avisos legibles por el lector de pantalla y textos que respetan el tamaño del sistema.
- Casos de prueba de la memoria: CP-06.

---

## 7. Dudas Resueltas en la Clarificación (Gate 1, 2026-12-10)
1. **Tarjeta de prueba**: rellena y de solo lectura, como indica el prototipo.
2. **Después de pagar**: confirmación propia, porque «Mis entradas» es otra historia.
3. **Caducidad en pantalla**: se avisa en cuanto la cuenta atrás llega a cero, sin esperar a que pulse.
4. **Volver desde el pago**: cancela la reserva (decidido en la spec app 002).
