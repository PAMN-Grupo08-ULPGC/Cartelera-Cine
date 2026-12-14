# Tareas backend/Alejandro/002: Mis entradas e historial

> **Estado**: Borrador (Gate 3 pendiente)
> **Spec**: [`spec.md`](spec.md) (Gate 1) · **Plan**: [`plan.md`](plan.md) (Gate 2)
> **Issue**: #19 · **Capa**: backend · **Persona**: Alejandro
> **Rama**: `feature/backend-002-mis-entradas`, desde `develop` (`68da648`).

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
- **Qué**: las tablas de entradas, reservas, sesiones, películas, salas, cines y asientos ya existen en la V1; se comprueba que los objetos de Exposed que usan las consultas (`TicketsTable`, `BookingsTable`, `ShowtimesTable`, `MoviesTable`, `HallsTable`, `CinemasTable`, `SeatsTable`) describen las columnas necesarias.
- **Hecho**: no hace falta migración nueva y las consultas de T2.1 compilan.
- **Dependencia**: ninguna.

## T2 · Backend

### T2.1 Repositorio de entradas del cliente
- **Qué**: `tickets/TicketRepository.kt` (backend) con `ticketRows(customerId)`, `purchaseRows(customerId)` y `ticketsOf(bookingIds)`, en `dbQuery` y con tipos de dominio.
- **Hecho**: devuelven solo reservas pagadas del cliente, con los datos del DTO y las compras ordenadas por fecha de pago.
- **Pruebas**: integración con `testApp` y `TestDatabase`.
- **Dependencia**: T1.1.

### T2.2 Servicio de entradas
- **Qué**: `tickets/TicketService.kt` con `upcoming(customerId)` (filtro de sesión terminada, orden, estado y QR firmado) y `purchases(customerId)`.
- **Hecho**: cumple los escenarios 1 a 8 de la spec.
- **Pruebas**: integración a través de las rutas de T2.3.
- **Dependencia**: T2.1.

### T2.3 Rutas y registro
- **Qué**: `tickets/TicketRoutes.kt` con las dos rutas bajo `authorizedFor(Role.CUSTOMER)` y su registro en `configureApplication`.
- **Hecho**: `200` con listas, `401` sin sesión y `403` con trabajador.
- **Pruebas**: `MyTicketsTest`, `MyPurchasesTest` y `TicketsAccessTest`.
- **Dependencia**: T2.2.

## T4 · Integración

### T4.1 Prueba de humo con el servidor real
- **Qué**: arrancar el servidor con el seed, pagar una entrada con el cliente de prueba y pedir con `curl` las dos rutas; anotar los resultados en `MEMORY.Alejandro.local.md`.
- **Hecho**: las respuestas coinciden con el contrato.
- **Dependencia**: T2.3.
