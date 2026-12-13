# Spec 001: Cartelera y detalle de película (backend)

> **Estado**: Gate 1 aprobado (2026-12-13)
> **Fecha**: 2026-12-13
> **Trazabilidad**: HU-04 · HU-05 · RF-04 · RF-05 · RF-06 · RF-13 · RNF-02 · RNF-07 · CU-01 (paso 1) (según `docs/memoria/memoria.tex`)
> **Capa**: backend · **Persona**: Alejandro
> **Specs de la misma HU en otras capas**: `specs/app/Alejandro/002-cartelera-y-seleccion-de-cine/` y `specs/app/Alejandro/003-detalle-de-pelicula-y-sesiones/`
> **Depende de**: `specs/backend/Joel/001-infraestructura-base/` (servidor, base de datos, errores) y `specs/backend/Joel/002-registro-e-inicio-de-sesion/` (cliente autenticado)
> **Issues de GitHub**: #15 (HU-04), #16 (HU-05) y #23 (RF-13)

---

## 1. Resumen y Contexto de Negocio
- **Objetivo**: que la app pueda mostrar la cartelera real del servidor: los cines con su ubicación, las películas en cartelera de cada cine y el detalle de una película con sus sesiones futuras, para que el cliente elija qué ver y cuándo.
- **Actores**: ACT-01 Invitado (lista de cines y cartelera) y ACT-02 Cliente (también el detalle de película y sus sesiones).
- **Alcance incluido**:
  - Lista de todos los cines con nombre, dirección y coordenadas (la app calcula el más cercano, RF-13).
  - Cartelera de un cine: películas con al menos una sesión futura.
  - Detalle de una película en un cine: sinopsis, datos y sus sesiones futuras ordenadas, con precio, sala y si están agotadas.
- **Fuera de alcance**:
  - La búsqueda por título y el filtro por género (RF-05): el contrato los deja en la app.
  - El mapa de asientos, la reserva y el pago (specs de Joel).
  - La administración del catálogo (dar de alta cines, películas o sesiones): los datos vienen del seed.
  - Las pantallas de la app.

---

## 2. Requisitos Funcionales (RF)
- **RF-13 (Cines y cine más cercano)**: `GET /api/v1/cinemas` devuelve todos los cines con `id`, `name`, `address`, `latitude` y `longitude`. Es público (no requiere sesión). La ubicación del usuario no se envía al servidor.
- **RF-04 (Cartelera)**: `GET /api/v1/cinemas/{cinemaId}/movies` devuelve las películas que tienen al menos una sesión futura **con asientos disponibles** en ese cine, sin repetir ninguna (aunque tenga varias sesiones), con `id`, `title`, `genre`, `durationMinutes`, `ageRating` y `posterUrl`. Es público. Un cine sin sesiones futuras comprables responde `200` con la lista vacía, no un error: no se ofrecen películas que no se pueden comprar.
- **RF-06 (Detalle de película y sesiones)**: `GET /api/v1/cinemas/{cinemaId}/movies/{movieId}` devuelve los mismos datos de la película más `synopsis` y `showtimes`. Cada sesión trae `id`, `startsAt`, `hallName`, `priceCents` e `isSoldOut`. Solo aparecen sesiones futuras (las que ya han empezado no), ordenadas por fecha y hora de inicio. Una sesión agotada aparece marcada con `isSoldOut: true` y no se puede seleccionar (contrato), no se oculta.
- **Sesión agotada**: `isSoldOut` es verdadero cuando ya no queda ningún asiento libre de la sala, estén vendidos o bloqueados por una reserva sin pagar.
- **Acceso**:
  - La lista de cines y la cartelera son públicas.
  - El detalle de película exige sesión de cliente (`CUSTOMER`): sin sesión `401`, y con rol de trabajador o administrador `403`.
- **Validaciones y feedback**:
  - Cine inexistente → `404` (`/problems/not-found`).
  - Película inexistente o sin sesiones futuras en ese cine → `404`.
  - Parámetros `cinemaId` o `movieId` que no son identificadores válidos → `400` (`/problems/validation-failed`) o `404`, nunca un `500`.
  - Errores de base de datos o inesperados → `500` (`/problems/internal-error`), sin detalles internos.

---

## 3. Criterios de Aceptación (Escenarios Gherkin)

### 3.1 Catálogo público

- **Escenario 1: lista de cines**
  - **Dado** que el seed tiene varios cines con dirección y coordenadas,
  - **Cuando** se pide `GET /api/v1/cinemas` sin sesión,
  - **Entonces** responde `200` con todos los cines y sus cinco campos del contrato.

- **Escenario 2: cartelera de un cine**
  - **Dado** un cine con sesiones futuras de dos películas (una con dos sesiones), una película solo con sesiones pasadas y otra cuya única sesión futura está agotada,
  - **Cuando** se pide `GET /api/v1/cinemas/{id}/movies` sin sesión,
  - **Entonces** responde `200` con las dos películas comprables, cada una una sola vez, sin la de sesiones pasadas ni la agotada.

- **Escenario 3: cine sin cartelera comprable**
  - **Dado** un cine sin sesiones futuras o con todas agotadas,
  - **Cuando** se pide su cartelera,
  - **Entonces** responde `200` con la lista vacía.

- **Escenario 4: cine inexistente**
  - **Dado** un identificador de cine que no existe,
  - **Cuando** se pide su cartelera,
  - **Entonces** responde `404` con `ProblemDetail` de tipo `/problems/not-found`.

### 3.2 Detalle de película

- **Escenario 5: detalle con sesiones futuras**
  - **Dado** un cliente con sesión y una película con dos sesiones futuras (una después de otra) y una pasada,
  - **Cuando** pide `GET /api/v1/cinemas/{cinemaId}/movies/{movieId}`,
  - **Entonces** responde `200` con los datos de la película, su sinopsis y las dos sesiones futuras ordenadas por hora, con sala y precio, y sin la pasada.

- **Escenario 6: sesión agotada**
  - **Dado** que una sesión no tiene ningún asiento libre,
  - **Cuando** aparece en el detalle,
  - **Entonces** se muestra con `isSoldOut: true` y las demás sesiones con su valor real.

- **Escenario 7: película no disponible en ese cine**
  - **Dado** una película que existe pero no tiene sesiones futuras en el cine pedido,
  - **Cuando** el cliente pide su detalle en ese cine,
  - **Entonces** responde `404`.

- **Escenario 8: acceso al detalle**
  - **Dado** el detalle de una película,
  - **Cuando** lo pide un invitado, un trabajador o un administrador,
  - **Entonces** el invitado recibe `401` y los otros roles `403`.

- **Escenario 9: identificadores mal formados**
  - **Dado** un `cinemaId` o `movieId` que no es un UUID,
  - **Cuando** se pide cualquiera de las rutas,
  - **Entonces** responde `400` o `404` con `ProblemDetail`, nunca `500`.

### 3.3 Calidad

- **Escenario 10: no bloquea el servidor**
  - **Dado** una petición en curso a la base de datos,
  - **Cuando** llegan otras peticiones,
  - **Entonces** el servidor sigue atendiendo (RNF-02, todo acceso dentro de `dbQuery`).

---

## 4. Contrato de Interfaz Asociado

Rutas ya definidas en `docs/spec/openapi.yaml` (versión 1.4.0); no se modifican:

- `GET /cinemas` → `200` con `Cinema[]`.
- `GET /cinemas/{cinemaId}/movies` → `200` con `MovieSummary[]`; `404` con `ProblemDetail`.
- `GET /cinemas/{cinemaId}/movies/{movieId}` → `200` con `MovieDetail`; `401`, `403` y `404` con `ProblemDetail`.

---

## 5. Casos Límite y Errores Funcionales Esperados

- Cine con sesiones futuras pero todas agotadas: la cartelera sale vacía y el detalle (si se conoce la película) marca las sesiones con `isSoldOut: true`.
- Sesión que empieza justo ahora: cuenta como pasada (no se ofrece para comprar).
- Dos sesiones de la misma película en la misma hora en salas distintas: se muestran las dos y se distinguen por la sala.
- Película con póster vacío o URL rota: el servidor devuelve el texto tal cual; el sustituto visual lo pone la app.
- Cambio de hora oficial entre la fecha actual y la sesión: el filtro de futuro se calcula sobre el instante, no sobre el texto.
- Varias peticiones simultáneas a la cartelera: solo lectura, sin bloqueos.
- Base de datos caída: `500` sin detalles internos.

---

## 6. Arnés de Verificación (Alto Nivel)

- **Backend**: pruebas de integración con `testApp { }` contra PostgreSQL real (`TestDatabase`) y las cuentas del seed:
  - Cines: todos con sus campos.
  - Cartelera: sesiones futuras sí y pasadas no; sin duplicados; lista vacía; cine inexistente `404`.
  - Cartelera: una película con todas sus sesiones futuras agotadas no aparece; orden alfabético.
  - Detalle: datos y sesiones futuras ordenadas; agotada marcada; `404`; `401` sin sesión; `403` con trabajador; identificadores mal formados.
- **App Android**: no aplica en esta spec (la app ya tiene sus pruebas con una API falsa).
- **Casos de prueba de la memoria**: CP-03 (cartelera sin sesión) y los de detalle de película.

---

## 7. Decisiones de clarificación

Respondidas por Alejandro el 2026-12-13.

1. **Sesión agotada**: `isSoldOut` es verdadero cuando no queda ningún asiento libre (vendido o bloqueado por una reserva sin pagar) (opción A).
2. **Cartelera**: una película no aparece si no tiene ninguna sesión futura con entradas que comprar (decisión propia, no la opción A). En el detalle las sesiones agotadas siguen apareciendo marcadas, como dice el contrato.
3. **Orden de la cartelera**: alfabético por título (opción A).
4. **Cine inexistente en el detalle**: mismo `404` genérico que una película sin sesiones, sin revelar cuál falta (opción A).
