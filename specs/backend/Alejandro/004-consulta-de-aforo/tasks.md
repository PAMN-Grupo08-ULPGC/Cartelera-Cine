# Tareas backend/Alejandro/004: Consulta de aforo

> **Estado**: Borrador (Gate 3 pendiente)
> **Spec**: [`spec.md`](spec.md) (Gate 1) · **Plan**: [`plan.md`](plan.md) (Gate 2)
> **Issue**: #50 · **Capa**: backend · **Persona**: Alejandro
> **Rama**: `feature/backend-004-aforo`, desde `develop` (`d3228d2`).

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

### T1.1 Sin cambios de esquema
- **Qué**: comprobar que `cinemas.time_zone`, `showtimes`, `seats` y `tickets.used_at` de la V1 bastan.
- **Hecho**: no hace falta migración nueva.
- **Dependencia**: ninguna.

## T2 · Backend

### T2.1 DTO y repositorio del aforo
- **Qué**: `occupancy/OccupancyDtos.kt` (`CinemaShowtime`, `Occupancy`) y `occupancy/OccupancyRepository.kt` (`cinemaZone`, `showtimesBetween`, `occupancyOf`).
- **Hecho**: devuelven el día en la zona del cine y las tres cifras del aforo (capacidad, vendidas, validadas en la ventana).
- **Pruebas**: integración con `testApp`, `TestClock` y `TicketPurchaseFixtures`.
- **Dependencia**: T1.1.

### T2.2 Servicio del aforo
- **Qué**: `occupancy/OccupancyService.kt` con la fecha por defecto y su validación, el rango del día, el `404` de cine o sesión y el `400` de identificadores.
- **Hecho**: cumple los escenarios 1 a 8.
- **Dependencia**: T2.1.

### T2.3 Rutas y registro
- **Qué**: `occupancy/OccupancyRoutes.kt` con las dos rutas bajo `authorizedFor(Role.WORKER)` y su registro en `configureApplication`.
- **Hecho**: `200`, `400`, `401`, `403` y `404` según el contrato.
- **Pruebas**: `ShowtimesOfDayTest`, `OccupancyTest` y `OccupancyAccessTest`.
- **Dependencia**: T2.2.

## T4 · Integración

### T4.1 Prueba de humo con el servidor real
- **Qué**: con el servidor y el seed, pedir sesiones de hoy y el aforo de una sesión con el trabajador de prueba; anotarlo en `MEMORY.Alejandro.local.md`.
- **Hecho**: las respuestas coinciden con el contrato.
- **Dependencia**: T2.3.
