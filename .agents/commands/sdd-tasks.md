---
description: Desglosa el plan aprobado en tareas atómicas y ordenadas en specs/<id>/tasks.md (Gate 3)
agent: coordinador
---
# Ejecución de `/sdd-tasks <SPEC_ID>`

1. Verifica que `specs/$SPEC_ID/plan.md` y `docs/spec/openapi.yaml` estén aprobados (**Gate 2**).
2. Solicita al **Agente Planificador** crear `specs/$SPEC_ID/tasks.md` dividiendo el desarrollo en tareas atómicas secuenciales con dependencias claras:
   - `T1 (Persistencia)`: Tablas, restricciones e índices en PostgreSQL y, si aplica, caché local de la app.
   - `T2 (Backend Ktor)`: DTOs, lógica de negocio, endpoints y sus tests, alineados con `docs/spec/openapi.yaml`.
   - `T3 (App Android, MVVM)`: Modelo (datos y acceso a la API), VistaModelo y Vista en Kotlin con sus tests, alineados con `docs/spec/openapi.yaml`. Si la funcionalidad es del panel de administración, `T3 (Panel Angular)` con sus componentes, servicios y tests.
   - `T4 (Integración)`: Verificación extremo a extremo app/panel ↔ backend y casos de prueba `CP-xx` de la memoria.
   - Las capas y herramientas concretas de cada tarea son las acordadas en el plan aprobado (Gate 2).
3. **GATE 3 (Obligatorio)**: Muestra la lista de tareas al usuario y espera su visto bueno antes de iniciar `/sdd-implement`.
