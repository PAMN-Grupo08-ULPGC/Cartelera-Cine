# Tareas backend/Alejandro/001: Cartelera y detalle de película

> **Estado**: Borrador (Gate 3 pendiente)
> **Spec**: [`spec.md`](spec.md) (Gate 1) · **Plan**: [`plan.md`](plan.md) (Gate 2)
> **Issues**: #15, #16 y #23 · **Capa**: backend · **Persona**: Alejandro
> **Rama**: `feature/backend-001-catalogo`, desde `develop` (`8e51cdf`).

Reglas para todas las tareas:
- Se hacen en orden y se explican antes de implementar cada bloque de unas 50
  líneas como máximo; no se modifica código sin aprobación explícita.
- Cada tarea termina cuando su criterio «Hecho» se cumple y pasan sus pruebas.
  Entonces se hace un commit propio en esta rama.
- Conventional Commits en español e imperativo, sin coautoría.
- No se toca `docs/spec/openapi.yaml` (1.4.0) ni las specs de Joel.
- Los tests de integración necesitan Docker Desktop abierto (Testcontainers).

---

## T1 · Persistencia

### T1.1 Describir las columnas del catálogo en Exposed
- **Qué**: ampliar `CinemasTable` (dirección, coordenadas y zona horaria) y
  `MoviesTable` (género, duración, clasificación y sinopsis) con las columnas
  que ya existen en la V1. Sin migración.
- **Hecho**: los objetos describen todas las columnas que usan las consultas y
  `CatalogTablesTest` sigue pasando.
- **Pruebas**: `.\gradlew.bat test --tests "*CatalogTablesTest*"`.
- **Dependencia**: ninguna.
- **Límite**: solo los dos objetos de tabla.

## T2 · Backend

### T2.1 DTOs del catálogo
- **Qué**: `catalog/CatalogDtos.kt` con `Cinema`, `MovieSummary`,
  `ShowtimeSummary` y `MovieDetail`, `@Serializable` y con los nombres del
  contrato.
- **Hecho**: se serializan y deserializan con `AppJson` y tienen los campos
  exactos del contrato.
- **Pruebas**: unitaria de serialización con `AppJson`.
- **Dependencia**: ninguna.

### T2.2 Repositorio del catálogo
- **Qué**: `catalog/CatalogRepository.kt` con `cinemas()`, `cinemaExists`,
  `movieInCinema`, `futureShowtimes` y `takenSeatsByShowtime`, todo en
  `dbQuery` y devolviendo tipos de dominio.
- **Hecho**: con el seed devuelve los cines, las sesiones futuras del cine con
  su capacidad y los asientos ocupados por sesión (solo reservas vivas).
- **Pruebas**: integración con `testApp` y `TestDatabase`.
- **Dependencia**: T1.1.

### T2.3 Servicio del catálogo
- **Qué**: `catalog/CatalogService.kt` con `cinemas()`, `billboard(cinemaId)` y
  `detail(cinemaId, movieId)`: valida UUID (`400`), `404` genérico, filtro de
  agotadas en la cartelera, orden y `isSoldOut`.
- **Hecho**: cumple los escenarios 2 a 9 de la spec.
- **Pruebas**: unitarias con un repositorio falso (filtro, orden, cálculo de
  agotada y 404) y de integración.
- **Dependencia**: T2.1 y T2.2.

### T2.4 Rutas y registro
- **Qué**: `catalog/CatalogRoutes.kt` (públicas las dos primeras, la del
  detalle bajo `authorizedFor(Role.CUSTOMER)`) y su registro en
  `configureApplication`.
- **Hecho**: las tres rutas responden según el contrato, con `401` y `403`
  donde toca.
- **Pruebas**: integración de acceso.
- **Dependencia**: T2.3.

### T2.5 Pruebas completas de integración
- **Qué**: `CinemasTest`, `BillboardTest` y `MovieDetailTest` con el seed y
  reservas que agoten una sala.
- **Hecho**: `.\gradlew.bat test` en verde con todos los escenarios de la spec.
- **Dependencia**: T2.4.

## T4 · Integración

### T4.1 Prueba de humo con el servidor real
- **Qué**: arrancar el servidor con el seed y pedir con `curl` las tres rutas
  (sin sesión, con cliente y con trabajador), y anotar los resultados en
  `MEMORY.Alejandro.local.md`.
- **Hecho**: las respuestas coinciden con el contrato.
- **Dependencia**: T2.5.
