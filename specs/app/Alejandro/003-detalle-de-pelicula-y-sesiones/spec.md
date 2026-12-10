# Spec app/Alejandro/003: Detalle de película y sesiones

> **Estado**: Gate 1 aprobado (2026-12-10)
> **Fecha**: 2026-12-10
> **Trazabilidad**: HU-05; RF-06; RNF-06, RNF-07 y RNF-09; CU-01.
> **Capa**: app · **Persona**: Alejandro
> **Specs relacionadas**: `specs/app/Alejandro/001-estructura-y-navegacion/` (acceso y rutas) y `specs/app/Alejandro/002-cartelera-y-seleccion-de-cine/` (de ahí vienen el cine activo y la película elegida).
> **Specs de la misma HU en otras capas**: ninguna todavía. La ruta está definida en `docs/spec/openapi.yaml`, pero no tiene spec de backend redactada.
> **Issue de GitHub**: #16

## 1. Resumen y contexto

- **Objetivo**: que un cliente vea toda la información de una película del cine activo y sus sesiones futuras, y elija una sesión para pasar a la selección de asientos.
- **Actores**: ACT-02 Cliente. ACT-01 Invitado aparece solo en el desvío al inicio de sesión; ACT-03 Trabajador no usa esta pantalla.
- **Alcance incluido**:
  - Carga del detalle de la película y sus sesiones del cine activo.
  - Ficha con póster, título, género, duración, clasificación por edad y sinopsis.
  - Nombre del cine activo en la cabecera, para saber a qué cine pertenecen las sesiones.
  - Sesiones futuras agrupadas por día y ordenadas por fecha y hora, con hora, sala y precio.
  - Sesiones agotadas marcadas y no seleccionables.
  - Estados de carga, éxito, vacío, error y sin conexión, con reintentar.
  - Accesibilidad conforme a RNF-09.
  - Navegación a la selección de asientos de la sesión elegida (ruta de la spec 001).
- **Fuera de alcance**:
  - Mapa de asientos, reserva, pago y entradas.
  - Implementación del endpoint en el backend.
  - Apariencia, disposición visual, librerías o mecanismo de caché.
  - Gestión del permiso de ubicación (spec 002) y de la sesión de usuario (spec 001 y specs de Joel).

## 2. Requisitos funcionales

- **RF-06 (Detalle de película y sesiones)**: al abrir una película desde la cartelera del cine activo, se muestra su ficha completa y las sesiones futuras de esa película en ese cine. Las sesiones se ordenan por fecha y hora y se agrupan por día. Cada sesión muestra su hora, sala y precio. Las sesiones completas se muestran marcadas como agotadas y no se pueden seleccionar. Al elegir una sesión disponible se abre la selección de asientos de esa sesión. La pantalla es para clientes autenticados: si no hay sesión iniciada, se aplica el flujo de acceso de la spec 001 (escenario 3) y, tras autenticarse como cliente, se continúa con el detalle.
- **Validaciones y feedback**: mensajes diferenciados para carga, éxito, película sin sesiones, sesión agotada, error de red, error del servidor y sin conexión; nunca se deja la pantalla en blanco. Un error ofrece reintentar. Un 401 devuelve al inicio de sesión; un 403 lleva al inicio del rol; un 404 informa de que la película no está disponible en ese cine y ofrece volver a la cartelera.

## 3. Criterios de aceptación (Gherkin)

### 3.1 Carga y contenido

- **Escenario 1: apertura correcta del detalle**
  - **Dado** que un cliente autenticado está en la cartelera del cine activo,
  - **Cuando** selecciona una película,
  - **Entonces** se muestra un indicador de carga y, al terminar, la ficha con póster, título, género, duración, clasificación por edad y sinopsis, y sus sesiones futuras ordenadas por fecha y hora.

- **Escenario 2: sesiones agrupadas por día**
  - **Dado** que la película tiene sesiones en varios días,
  - **Cuando** se muestra el detalle,
  - **Entonces** las sesiones aparecen en pestañas por día, etiquetadas como «Hoy», «Mañana» o el día de la semana con su fecha, y dentro de cada día por hora, con la hora en formato de 24 h, la sala y el precio en euros.

- **Escenario 3: sesión agotada**
  - **Dado** que una sesión aparece con `isSoldOut` verdadero,
  - **Cuando** el cliente intenta seleccionarla,
  - **Entonces** no se abre la selección de asientos y la sesión se muestra marcada como «Agotada», también para el lector de pantalla y no solo por color.

- **Escenario 4: selección de una sesión disponible**
  - **Dado** que el detalle muestra una sesión con asientos disponibles,
  - **Cuando** el cliente la selecciona,
  - **Entonces** se abre la pantalla de selección de asientos de esa sesión (ruta de la spec 001).

- **Escenario 5: película sin sesiones futuras**
  - **Dado** que la película existe en el cine pero no tiene sesiones futuras,
  - **Cuando** termina la carga,
  - **Entonces** se muestra la ficha de la película con un mensaje de «No hay sesiones disponibles» y no un error.

### 3.2 Acceso

- **Escenario 6: invitado abre una película**
  - **Dado** que un invitado está en la cartelera,
  - **Cuando** selecciona una película,
  - **Entonces** se aplica el flujo de acceso de la spec 001 (escenario 3); si se autentica como cliente, continúa con el detalle, y si se autentica como trabajador, se le bloquea el destino y vuelve a su pantalla inicial.

### 3.3 Errores y sin conexión

- **Escenario 7: fallo de red al cargar**
  - **Dado** que el cliente abre el detalle,
  - **Cuando** falla la petición por red,
  - **Entonces** la app no se cierra, muestra un mensaje de error con opción de reintentar y, si el reintento funciona, se carga el detalle.

- **Escenario 8: sin conexión**
  - **Dado** que el dispositivo no tiene conexión,
  - **Cuando** el cliente abre el detalle de una película,
  - **Entonces** se muestran los datos básicos de esa película que ya estaban en la cartelera guardada, con el aviso de que las sesiones no se pueden cargar sin conexión y la opción de reintentar cuando vuelva la red; si no había datos guardados de esa película, se muestra el estado de error con reintentar.

- **Escenario 9: película no disponible en el cine**
  - **Dado** que el cine o la película ya no existe, o la película no tiene sesiones en ese cine (`404`),
  - **Cuando** termina la petición,
  - **Entonces** se muestra un mensaje de que la película no está disponible en ese cine y se ofrece volver a la cartelera.

- **Escenario 10: sesión caducada o sin permisos**
  - **Dado** que la petición responde `401` o `403`,
  - **Cuando** la app recibe la respuesta,
  - **Entonces** un `401` lleva al inicio de sesión y un `403` lleva al inicio del rol, siguiendo la spec 001.

### 3.4 Accesibilidad (RNF-09)

- **Escenario 11: uso con lector de pantalla y fuente máxima**
  - **Dado** que el cliente usa el lector de pantalla o el tamaño de fuente del sistema al máximo,
  - **Cuando** recorre el detalle,
  - **Entonces** el póster, el botón de volver, los días y cada sesión tienen descripción de contenido suficiente (incluida «Agotada»), las áreas táctiles miden al menos 48 dp, el contraste es suficiente y no hay texto cortado.

## 4. Contrato asociado

Esta spec no añade ni modifica `docs/spec/openapi.yaml`. Usa:

- `GET /cinemas/{cinemaId}/movies/{movieId}` → `200` con `MovieDetail` (`MovieSummary` + `synopsis` + `showtimes[]`), `401`, `403` y `404` (`ProblemDetail`).
- `ShowtimeSummary` → `id`, `startsAt`, `hallName`, `priceCents` e `isSoldOut`.
- La selección de asientos (`GET /showtimes/{showtimeId}/seats`) pertenece a la spec de esa pantalla; aquí solo se navega a ella con el `id` de la sesión.

## 5. Casos límite

- Sinopsis muy larga o título largo.
- `posterUrl` vacío o imagen que no carga.
- Muchas sesiones en un día o muchos días.
- Sesiones justo en el cambio de día o de mes.
- Todas las sesiones agotadas.
- Precio cero o formato de precio.
- Sesión agotada mientras la pantalla está abierta.
- Doble toque sobre una sesión.
- Respuesta lenta y giro de pantalla durante la carga.
- `cinemaId` o `movieId` incoherentes entre la ruta y la cartelera.
- Token caducado (`401`) o rol sin permiso (`403`).

## 6. Verificación

- **App Android**: pruebas unitarias de los estados del detalle (carga, éxito, vacío, error, sin conexión), del agrupado y ordenación de sesiones, del bloqueo de sesiones agotadas, del formateo de fecha y precio y del mapeo de `401/403/404/red`. Pruebas de interfaz para carga, contenido, vacío, error con reintento, sesión agotada y navegación con el id de la sesión.
- **Accesibilidad (RNF-09)**: áreas táctiles de 48 dp, descripciones de contenido, contraste y texto legible con la fuente del sistema al máximo.
- **Casos de prueba de la memoria**: CP-03 (invitado selecciona película y va al inicio de sesión). Si hace falta un caso de prueba del detalle completo, se propone un `CP-xx` nuevo acordado con Joel.

## 7. Decisiones de clarificación

Respondidas por Alejandro el 2026-12-10 y aprobadas en el Gate 1.

1. **Sin conexión**: se reutilizan los datos básicos de la cartelera guardada y se avisa de que las sesiones no se pueden cargar, con reintentar. No se guarda el detalle completo: las sesiones son datos muy volátiles y RNF-06 solo exige la cartelera y las entradas.
2. **Sesiones agotadas**: se muestran marcadas «Agotada» y deshabilitadas, como indica el contrato (`isSoldOut`) y el mockup; no se ocultan.
3. **Fechas y precios**: pestañas por día con «Hoy», «Mañana» o día de la semana y fecha, hora en 24 h, zona horaria del dispositivo y precio en euros con formato `7,50 €`.
4. **Película sin sesiones**: se muestra la ficha con «No hay sesiones disponibles»; una lista vacía no es un error.
5. **`404`**: mensaje «Esta película ya no está disponible en este cine» y botón para volver a la cartelera.
6. **Nombre del cine**: se muestra en la cabecera para saber a qué cine pertenecen las sesiones.
