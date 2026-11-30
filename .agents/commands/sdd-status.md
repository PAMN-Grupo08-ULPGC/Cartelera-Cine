---
description: Reporta el estado actual de las specs, Gates pendientes y sincroniza MEMORY.md
agent: coordinador
---
# Ejecución de `/sdd-status [SPEC_ID]`

1. Inspecciona `MEMORY.md`, `docs/spec/openapi.yaml`, las carpetas en `specs/` y las HU de `docs/memoria/memoria.tex` que aún no tienen spec.
2. Muestra un resumen claro al usuario con:
   - Fase actual de la spec (Spec, Clarify, Plan, Tasks, Implement, Validate).
   - Puertas de aprobación (Gates) ya superadas y pendientes.
   - Progreso de tareas en `tasks.md` y último resultado conocido de tests.
3. Actualiza `MEMORY.md` si se ha completado un hito o decisión arquitectónica relevante (previa confirmación del usuario).
