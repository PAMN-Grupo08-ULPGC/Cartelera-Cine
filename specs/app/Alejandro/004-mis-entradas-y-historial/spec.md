# Spec app/Alejandro/004: Mis entradas e historial

> **Estado**: Borrador (fase `/sdd-spec`; pendiente de `/sdd-clarify` y Gate 1)
> **Fecha**: 2026-12-10
> **Trazabilidad**: HU-08; RF-09; RNF-06, RNF-07 y RNF-09; CU-01.
> **Capa**: app · **Persona**: Alejandro
> **Specs relacionadas**: `specs/app/Alejandro/001-estructura-y-navegacion/` (rutas de próximas entradas, historial y detalle de entrada) y `specs/app/Alejandro/002-cartelera-y-seleccion-de-cine/` (caché sin conexión ya existente en la app).
> **Specs de la misma HU en otras capas**: `specs/backend/Joel/004-pago-de-la-reserva/` crea las entradas al pagar. Las rutas de consulta (`GET /me/tickets` y `GET /me/purchases`) están en `docs/spec/openapi.yaml`, pero no tienen spec de backend redactada.
> **Issue de GitHub**: #19

## 1. Resumen y contexto

- **Objetivo**: que un cliente consulte las entradas de sus próximas sesiones con su código QR, también sin conexión si ya las había consultado antes, y repase en un historial todas las compras que ha hecho.
- **Actores**: ACT-02 Cliente. ACT-01 Invitado aparece solo en el desvío al inicio de sesión; ACT-03 Trabajador no usa esta pantalla.
- **Alcance incluido**:
  - Pantalla «Mis entradas» con dos pestañas: «Próximas» e «Historial».
  - Lista de próximas entradas con película, cine, sala, fecha y hora, asiento y estado (válida o usada).
  - Detalle de una entrada con sus datos y su código QR, y el estado de la entrada.
  - Historial de compras de la más reciente a la más antigua, con película, fecha de compra, número de entradas e importe.
  - Acceso al detalle de cada entrada desde las próximas y desde las entradas de una compra del historial.
  - QR visible sin conexión para las entradas consultadas antes.
  - Estados de carga, éxito, vacío, error y sin conexión, con reintentar.
  - Accesibilidad conforme a RNF-09.
- **Fuera de alcance**:
  - Compra, reserva y pago de entradas (specs de HU-06 y HU-07).
  - Compartir una entrada como imagen (HU-13, RF-17) y el aviso previo de la película (HU-10, RF-12); el detalle de entrada deja su sitio, pero se implementan en sus specs.
  - Validación del QR por un trabajador (HU-09, RF-10).
  - Implementación de los endpoints en el backend.
  - Apariencia, disposición visual, librerías y mecanismo de almacenamiento local.

## 2. Requisitos funcionales

- **RF-09 (Mis entradas e historial)**: el cliente consulta las entradas de sus próximas sesiones, cada una con su código QR, y en un historial todas las compras pasadas. Las entradas consultadas antes se muestran también sin conexión, con su QR. Las entradas ya usadas aparecen marcadas como tales. El historial lista las compras de la más reciente a la más antigua, con película, fecha, número de entradas e importe. La pantalla es para clientes autenticados: si no hay sesión iniciada, se aplica el flujo de acceso de la spec 001 (escenario 3).
- **Validaciones y feedback**: mensajes diferenciados para carga, éxito, lista vacía, error de red, error del servidor y sin conexión; nunca se deja la pantalla en blanco. Una lista vacía no es un error. Un error ofrece reintentar. Un `401` devuelve al inicio de sesión; un `403` lleva al inicio del rol. El QR se dibuja a partir del contenido que envía el servidor y la app no lo interpreta ni lo modifica.

## 3. Criterios de aceptación (Gherkin)

### 3.1 Próximas entradas

- **Escenario 1: apertura correcta de Mis entradas**
  - **Dado** que un cliente autenticado tiene entradas de sesiones que aún no han terminado,
  - **Cuando** abre «Mis entradas»,
  - **Entonces** se muestra un indicador de carga y, al terminar, la pestaña «Próximas» con sus entradas ordenadas de la sesión más próxima a la más lejana, cada una con película, cine, sala, fecha y hora, asiento y estado.

- **Escenario 2: entrada ya usada**
  - **Dado** que una entrada tiene estado `USED`,
  - **Cuando** aparece en la lista,
  - **Entonces** se muestra marcada como «Usada», también para el lector de pantalla y no solo por color, sin ocultar sus datos.

- **Escenario 3: detalle de una entrada**
  - **Dado** que el cliente ve una entrada en «Próximas»,
  - **Cuando** la selecciona,
  - **Entonces** se abre el detalle con los datos de la entrada (película, cine, sala, fecha y hora, asiento y estado) y su código QR; si la entrada ya se usó, se indica también cuándo.

- **Escenario 4: QR sin conexión tras consultarlo antes**
  - **Dado** que el cliente consultó sus entradas con conexión en esta sesión de la app o antes,
  - **Cuando** vuelve a abrir «Mis entradas» o el detalle de una entrada sin conexión,
  - **Entonces** se muestran las entradas guardadas con su código QR y un aviso de que los datos pueden no estar actualizados.

### 3.2 Historial

- **Escenario 5: historial de compras**
  - **Dado** que el cliente ha comprado entradas anteriormente,
  - **Cuando** abre la pestaña «Historial»,
  - **Entonces** ve sus compras de la más reciente a la más antigua, cada una con película, fecha de compra, número de entradas e importe total en euros.

- **Escenario 6: entradas de una compra**
  - **Dado** que el cliente ve una compra en el historial,
  - **Cuando** la selecciona,
  - **Entonces** puede ver las entradas de esa compra y abrir el detalle de cualquiera de ellas.

### 3.3 Listas vacías

- **Escenario 7: sin próximas entradas**
  - **Dado** que el cliente no tiene entradas de sesiones futuras,
  - **Cuando** termina la carga,
  - **Entonces** «Próximas» muestra un mensaje de que no hay entradas próximas y una forma de volver a la cartelera, no un error.

- **Escenario 8: sin compras**
  - **Dado** que el cliente todavía no ha comprado nada,
  - **Cuando** abre «Historial»,
  - **Entonces** se muestra un mensaje de que aún no hay compras, no un error.

### 3.4 Acceso

- **Escenario 9: invitado abre Mis entradas**
  - **Dado** que un invitado pulsa «Mis entradas»,
  - **Cuando** la app comprueba el acceso,
  - **Entonces** se aplica el flujo de acceso de la spec 001 (escenario 3); si se autentica como cliente, llega a «Mis entradas», y si se autentica como trabajador, se le bloquea el destino y vuelve a su pantalla inicial.

### 3.5 Errores y sin conexión

- **Escenario 10: fallo de red al cargar**
  - **Dado** que el cliente abre «Mis entradas»,
  - **Cuando** falla la petición por red,
  - **Entonces** la app no se cierra, muestra un mensaje de error con opción de reintentar y, si el reintento funciona, se cargan las entradas.

- **Escenario 11: sin conexión sin datos guardados**
  - **Dado** que el dispositivo no tiene conexión y esas entradas nunca se consultaron antes,
  - **Cuando** el cliente abre «Mis entradas»,
  - **Entonces** se muestra el estado de error con la opción de reintentar cuando vuelva la red.

- **Escenario 12: sesión caducada o sin permisos**
  - **Dado** que la petición responde `401` o `403`,
  - **Cuando** la app recibe la respuesta,
  - **Entonces** un `401` lleva al inicio de sesión y un `403` lleva al inicio del rol, siguiendo la spec 001.

### 3.6 Accesibilidad (RNF-09)

- **Escenario 13: uso con lector de pantalla y fuente máxima**
  - **Dado** que el cliente usa el lector de pantalla o el tamaño de fuente del sistema al máximo,
  - **Cuando** recorre las pestañas, las entradas y el QR,
  - **Entonces** cada entrada y cada pestaña tienen descripción de contenido suficiente (incluido el estado «Usada»), el QR tiene una descripción alternativa que indica qué es, las áreas táctiles miden al menos 48 dp, el contraste es suficiente y no hay texto cortado.

## 4. Contrato asociado

Esta spec no añade ni modifica `docs/spec/openapi.yaml`. Usa:

- `GET /me/tickets` → `200` con una lista de `Ticket` (`id`, `movieTitle`, `posterUrl`, `cinemaName`, `hallName`, `startsAt`, `seat`, `qrCode`, `status` y, si está usada, `usedAt`), `401` y `403` (`ProblemDetail`). Incluye las entradas ya validadas (`USED`) y viene ordenada de la sesión más próxima a la más lejana.
- `GET /me/purchases` → `200` con una lista de `Purchase` (`id`, `purchasedAt`, `movieTitle`, `cinemaName`, `startsAt`, `totalCents` y `tickets[]`), de la más reciente a la más antigua; `401` y `403`.
- `TicketStatus` → `VALID` o `USED`.
- El `qrCode` es el contenido firmado que envía el servidor; la app solo lo dibuja. La validación del QR pertenece a HU-09.

## 5. Casos límite

- Títulos de película o de cine muy largos.
- `posterUrl` vacío o imagen que no carga.
- Muchas entradas próximas o muchas compras en el historial.
- Entrada usada mientras la pantalla está abierta.
- Compra con varias entradas y estados distintos dentro de la misma compra.
- Compra con una sola entrada.
- `qrCode` muy largo o lector de pantalla sobre el QR.
- Sesión que termina justo mientras la lista está abierta.
- Cambio de día o de mes en las fechas y zonas horarias del dispositivo.
- Importe cero o formato del precio.
- Doble toque sobre una entrada o una compra.
- Respuesta lenta y giro de pantalla durante la carga.
- Caché de una consulta anterior con entradas ya caducadas.
- Token caducado (`401`) o rol sin permiso (`403`).

## 6. Verificación

- **App Android**: pruebas unitarias de los estados (carga, éxito, vacío, error, sin conexión), del orden de las listas, del marcado de entradas usadas, del formateo de fecha, hora y precio, del mapeo de `401/403/red`, y de la lectura y escritura de la caché de entradas. Pruebas de interfaz para las pestañas, listas vacías, error con reintento, entrada usada, detalle con QR y QR sin conexión.
- **Accesibilidad (RNF-09)**: áreas táctiles de 48 dp, descripciones de contenido (incluido el QR y el estado «Usada»), contraste y texto legible con la fuente del sistema al máximo.
- **Casos de prueba de la memoria**: CP-07 (consultar las entradas sin conexión tras haberlas visto antes).

## 7. Dudas abiertas para clarificación (`/sdd-clarify`)

1. **Alcance de la caché sin conexión**: RF-09 exige guardar las entradas y sus QR. ¿Se guarda solo «Próximas» (recomendado, es lo que pide el requisito) o también el historial de compras?
2. **Acceso al detalle**: ¿se abre el detalle de una entrada tanto desde «Próximas» como desde las entradas de una compra del historial (recomendado) o solo desde «Próximas»?
3. **Historial**: ¿cada compra muestra solo su resumen (película, fecha, número de entradas, importe) con acceso a sus entradas (recomendado), o se despliegan todas las entradas directamente en la lista?
4. **Pestaña inicial**: ¿«Próximas» es la pestaña que se abre por defecto (recomendado) o se recuerda la última usada?
5. **Entradas usadas en «Próximas»**: el contrato las incluye en la respuesta. ¿Se muestran marcadas (recomendado) o se ocultan de la lista y solo aparecen en el historial?
