---
description: Gestiona cambios evolutivos actualizando primero spec, OpenAPI y tasks antes del código
agent: coordinador
---
# Ejecución de `/sdd-change <SPEC_ID> "<CAMBIO_SOLICITADO>"`

1. **PROHIBIDO modificar código directamente**. Todo cambio funcional debe propagarse primero a los documentos de verdad:
   - Paso A: El **Agente Planificador** actualiza `specs/$SPEC_ID/spec.md`. Si la spec pertenece a la otra persona, no la edites: propón el cambio y coordínalo en un PR.
   - Paso B: Si cambia el contrato, el **Agente Planificador** propone el cambio de `docs/spec/openapi.yaml` (subiendo la versión menor si aplica) en un PR propio que aprueban los dos miembros, y señala las specs de otras capas o de la otra persona afectadas. En specs de backend, añade una migración nueva en `backend/src/main/resources/db/migration/` si cambia la base de datos.
   - Paso C: El **Agente Planificador** añade o ajusta las tareas afectadas en `specs/$SPEC_ID/tasks.md`.
2. Presenta el diff completo de los cambios documentales al usuario para aprobación.
3. Tras el visto bueno, delega en el **Agente Implementador** la actualización del código y en el **Agente Revisor** la validación de regresión.
