# Tareas backend/Alejandro/003: Validación de entradas por QR

> **Estado**: Borrador (Gate 3 pendiente)
> **Spec**: [`spec.md`](spec.md) (Gate 1) · **Plan**: [`plan.md`](plan.md) (Gate 2)
> **Issue**: #20 · **Capa**: backend · **Persona**: Alejandro
> **Rama**: `feature/backend-003-validacion`, desde `develop` (`6b5e849`).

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
- **Qué**: comprobar que `tickets.used_at` y `tickets.validated_by` (V1) bastan para marcar la validación.
- **Hecho**: no hace falta migración nueva.
- **Dependencia**: ninguna.

## T2 · Backend

### T2.1 DTO y errores de validación
- **Qué**: `TicketValidationRequest` (validado) y `TicketValidationResponse`; `TicketInvalidException` (422), `TicketAlreadyUsedException` (409 con `firstUsedAt`) y `TicketOutsideTimeWindowException` (409 con `showtimeStartsAt`).
- **Hecho**: los errores serializan sus campos extra en `ProblemDetail` y el DTO cumple el contrato.
- **Pruebas**: unitaria de serialización del DTO y de los tres errores.
- **Dependencia**: ninguna.

### T2.2 Repositorio de validación
- **Qué**: `TicketValidationRepository.validate(ticketId, workerId, now)` con `FOR UPDATE`, comprobaciones en orden, `UPDATE` y datos de la entrada.
- **Hecho**: marca la entrada una sola vez y lanza el error que corresponde sin modificar nada en los rechazos.
- **Pruebas**: integración con `testApp` y `TicketPurchaseFixtures`.
- **Dependencia**: T1.1 y T2.1.

### T2.3 Servicio y rutas
- **Qué**: `TicketValidationService` (verificación del QR y ventana) y `TicketValidationRoutes` (`POST /ticket-validations` bajo trabajador), registrados en `configureApplication`.
- **Hecho**: `201`, `400`, `401`, `403`, `409` y `422` según la spec.
- **Pruebas**: `ValidateTicketTest`, `TicketValidationRejectionsTest`, `ConcurrentValidationTest` y `TicketValidationAccessTest`.
- **Dependencia**: T2.2.

## T4 · Integración

### T4.1 Prueba de humo con el servidor real
- **Qué**: comprar una entrada con el cliente del seed, validarla con el trabajador, repetir la validación y anotar los resultados en `MEMORY.Alejandro.local.md`.
- **Hecho**: la primera validación da `201` y la segunda `409` con `firstUsedAt`.
- **Dependencia**: T2.3.
