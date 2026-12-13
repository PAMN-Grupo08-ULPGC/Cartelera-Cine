# Plan técnico backend/Alejandro/001: Cartelera y detalle de película

> **Estado**: Borrador (Gate 2 pendiente)
> **Spec**: [`spec.md`](spec.md) (Gate 1 aprobado el 2026-12-13)
> **Issues**: #15, #16 y #23
> **Arquitectura**: Ktor + Exposed + PostgreSQL, DI a mano en `configureApplication` (ADR-010, ADR-020) y `dbQuery` en todo acceso a base de datos (RNF-02). Sin cambios en `docs/spec/openapi.yaml` (1.4.0).

## 1. Contrato

No se añade ni modifica ninguna ruta ni DTO en `docs/spec/openapi.yaml`. Se implementan tres rutas ya acordadas:

- `GET /cinemas` → `Cinema[]`.
- `GET /cinemas/{cinemaId}/movies` → `MovieSummary[]` o `404`.
- `GET /cinemas/{cinemaId}/movies/{movieId}` → `MovieDetail` o `401`, `403`, `404`.

## 2. Esquema

No hace falta migración: la `V1__esquema_inicial.sql` ya tiene todas las columnas (`cinemas.address/latitude/longitude/time_zone`, `movies.genre/duration_minutes/age_rating/poster_url/synopsis`, `halls`, `seats`, `showtimes.price_cents`). Solo se **amplían los objetos Exposed** para describirlas:

- `CinemasTable`: `address`, `latitude`, `longitude`, `timeZone`.
- `MoviesTable`: `genre`, `durationMinutes`, `ageRating`, `synopsis` (ya tiene `posterUrl`).

## 3. Capas (`catalog/`)

### 3.1 DTO (`CatalogDtos.kt`)

`@Serializable` con los nombres exactos del contrato:

- `Cinema(id, name, address, latitude, longitude)`.
- `MovieSummary(id, title, genre, durationMinutes, ageRating, posterUrl)`.
- `ShowtimeSummary(id, startsAt, hallName, priceCents, isSoldOut)`.
- `MovieDetail(...campos de MovieSummary..., synopsis, showtimes)`.

`startsAt` se serializa como instante UTC ISO-8601, igual que en las demás respuestas.

### 3.2 Repositorio (`CatalogRepository.kt`)

Recibe `Database` y `Clock`. Todo con `dbQuery` y con tipos de dominio (`CinemaInfo`, `ShowtimeInfo`…), no filas de base de datos.

- `cinemas(): List<CinemaInfo>`: todas las filas ordenadas por nombre.
- `cinemaExists(cinemaId: UUID): Boolean`.
- `movieInCinema(cinemaId, movieId): MovieInfo?`: la película si tiene alguna fila en `showtimes` de ese cine (aunque sea pasada).
- `futureShowtimes(cinemaId, now: Instant): List<ShowtimeInfo>`: join `showtimes → halls → movies` con `starts_at > now`, ordenadas por hora; trae película, sala, precio y la capacidad de la sala (número de asientos de `seats`).
- `takenSeatsByShowtime(showtimeIds, now): Map<UUID, Int>`: asientos ocupados por sesión contando solo reservas vivas (`PAID`, o `PENDING` con `expires_at > now`), en una sola consulta agrupada. Es la misma regla que el mapa de asientos (`seatStatus`), y se reutilizará en el aforo (spec 004).

### 3.3 Servicio (`CatalogService.kt`)

- Recibe `CatalogRepository` y `Clock`.
- `billboard(cinemaId: String): List<MovieSummary>`: valida el UUID, `404` si el cine no existe, y devuelve las películas con alguna sesión futura **no agotada** (capacidad − ocupados > 0), sin duplicados y ordenadas por título.
- `detail(cinemaId, movieId): MovieDetail`: valida los dos UUID, `404` genérico si el cine no existe o la película no tiene sesiones en ese cine, y devuelve las sesiones futuras ordenadas con `isSoldOut = ocupados >= capacidad`.
- `cinemas()`: pasa la lista del repositorio.
- **Agotada**: `isSoldOut` compara asientos ocupados (vendidos o bloqueados por reservas sin pagar vivas) con la capacidad de la sala.

### 3.4 Rutas (`CatalogRoutes.kt`)

```kotlin
fun Route.catalogRoutes(catalog: CatalogService) {
    get("/cinemas") { call.respond(catalog.cinemas()) }
    get("/cinemas/{cinemaId}/movies") { call.respond(catalog.billboard(call.parameters["cinemaId"]!!)) }
    authorizedFor(Role.CUSTOMER) {
        get("/cinemas/{cinemaId}/movies/{movieId}") {
            call.respond(catalog.detail(call.parameters["cinemaId"]!!, call.parameters["movieId"]!!))
        }
    }
}
```

Se registra en `configureApplication` con `catalogRoutes(CatalogService(CatalogRepository(database, clock), clock))`.

### 3.5 Errores

- `cinemaId`/`movieId` que no son UUID → `400` `/problems/validation-failed` (con `fieldRules` o `ValidationFailedException` existente).
- Recurso inexistente → `NotFoundException` (`404` `/problems/not-found`), el mismo para cine y película.
- Sin sesión → `401` y rol distinto de cliente → `403` los pone `authorizedFor`.

## 4. Pruebas (`testApp { }` contra PostgreSQL real)

- `CinemasTest`: todos los cines del seed con sus cinco campos, ordenados por nombre, sin sesión.
- `BillboardTest`:
  - Películas con sesión futura, sin duplicados, ordenadas por título y sin sesión.
  - Sesión pasada no aparece.
  - Película con todas sus sesiones futuras agotadas no aparece; cine con todas agotadas → lista vacía.
  - Cine inexistente → `404`; id mal formado → `400`.
- `MovieDetailTest`:
  - `200` con datos, sinopsis y sesiones futuras ordenadas, sin las pasadas.
  - Sesión agotada marcada; una con hueco no.
  - Película sin sesiones en ese cine → `404`; cine inexistente → `404`.
  - Sin sesión → `401`; trabajador → `403`.
- Datos: las sesiones del seed y reservas de `BookingFixtures` para ocupar una sala entera cuando haga falta (se puede insertar asientos ocupados con las tablas de reservas dentro de una transacción de test).

## 5. Verificación

- `.\gradlew.bat test` (con Docker Desktop abierto para Testcontainers), `.\gradlew.bat build`.
- Prueba de humo con `.\gradlew.bat run` y `curl` a las tres rutas con el seed.

## 6. Decisiones que necesitan aprobación (Gate 2)

1. **Estructura del código**:
   - **Opción A (recomendada)**: `CatalogRoutes → CatalogService → CatalogRepository`, como las reservas. Separa validación de negocio y consultas, y es fácil de probar.
   - **Opción B**: rutas que llaman directamente al repositorio. Menos clases, pero mezcla validación y SQL.
2. **Identificador mal formado**:
   - **Opción A (recomendada)**: `400 /problems/validation-failed`, porque es un error del cliente en la URL.
   - **Opción B**: `404` genérico, como si no existiera.
3. **Cálculo de disponibilidad**:
   - **Opción A (recomendada)**: tres consultas legibles (sesiones, capacidades de sala y asientos ocupados) y la resta en Kotlin. Fácil de probar y reutilizar en el aforo.
   - **Opción B**: una única consulta SQL agregada con subconsultas. Más eficiente con muchos datos, pero más difícil de leer y mantener.
4. **Reutilización para el aforo**:
   - **Opción A (recomendada)**: dejar `takenSeatsByShowtime` en `CatalogRepository` como consulta compartida con la spec 004.
   - **Opción B**: duplicarla en la spec del aforo.
