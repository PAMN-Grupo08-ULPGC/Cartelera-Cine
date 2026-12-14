---
description: Reporta el estado actual de las specs, Gates pendientes y sincroniza MEMORY.md
agent: coordinador
---
# Ejecución de `/sdd-status [SPEC_ID]`

1. Inspecciona `MEMORY.md`, `docs/spec/openapi.yaml`, las carpetas de `specs/backend/<persona>/`, `specs/app/<persona>/` y `specs/admin/<persona>/`, y las HU de `docs/memoria/memoria.tex` que aún no tienen spec en alguna de las capas que necesitan. Si se indica `$SPEC_ID`, limita el informe a esa spec (`<capa>/<persona>/<numero>-<nombre>`).
2. Muestra un resumen claro al usuario con:
   - Fase actual de cada spec (Spec, Clarify, Plan, Tasks, Implement, Validate), separada por capa y por persona. Para cada HU, indica la fase de cada una de sus capas.
   - Puertas de aprobación (Gates) ya superadas y pendientes.
   - Progreso de tareas en cada `tasks.md` y último resultado conocido de tests.
   - Qué specs de la misma funcionalidad están enlazadas entre capas o entre personas.
3. Actualiza `MEMORY.md` si se ha completado un hito o decisión arquitectónica relevante (previa confirmación del usuario). Los avances personales se anotan en el `MEMORY.<persona>.local.md` de cada miembro, no en `MEMORY.md`.
