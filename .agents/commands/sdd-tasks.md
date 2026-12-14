---
description: Desglosa el plan aprobado en tareas atómicas y ordenadas en specs/<capa>/<persona>/<id>/tasks.md (Gate 3)
agent: coordinador
---
# Ejecución de `/sdd-tasks <SPEC_ID>`

1. Verifica que `specs/$SPEC_ID/plan.md` y `docs/spec/openapi.yaml` estén aprobados (**Gate 2**) y que `$SPEC_ID` incluya capa, persona y número. Si la spec pertenece a la otra persona, detente: no edites su carpeta.
2. Solicita al **Agente Planificador** crear `specs/$SPEC_ID/tasks.md` dividiendo el desarrollo de su capa en tareas atómicas secuenciales con dependencias claras:
   - Specs de backend:
     - `T1 (Persistencia)`: Tablas, restricciones e índices en PostgreSQL.
     - `T2 (Backend Ktor)`: DTOs, lógica de negocio, endpoints y sus tests, alineados con `docs/spec/openapi.yaml`.
     - `T4 (Integración)`: Prueba de punta a punta de la API y casos de prueba `CP-xx` de la memoria.
   - Specs de app o admin:
     - `T3 (App Android, MVVM)`: Modelo (datos, acceso a la API y, si aplica, caché local), VistaModelo y Vista en Kotlin con sus tests, alineados con `docs/spec/openapi.yaml`, usando datos de prueba que siguen el contrato mientras el backend no esté en `develop`. Si la funcionalidad es del panel de administración, `T3 (Panel Angular)` con sus componentes, servicios y tests.
     - `T4 (Integración)`: Conexión con el backend real cuando sus rutas estén en `develop`, verificación de punta a punta y casos de prueba `CP-xx` de la memoria.
   - Las tareas de una capa no dependen de las de otra salvo a través de `docs/spec/openapi.yaml`.
   - Las capas y herramientas concretas de cada tarea son las acordadas en el plan aprobado (Gate 2).
3. **GATE 3 (Obligatorio)**: Muestra la lista de tareas al usuario y espera su visto bueno antes de iniciar `/sdd-implement`.
