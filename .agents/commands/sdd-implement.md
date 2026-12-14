---
description: Implementa una tarea atómica concreta ciñéndose estrictamente al contrato OpenAPI y a AGENTS.md
agent: coordinador
---
# Ejecución de `/sdd-implement <SPEC_ID> <TAREA_ID>`

1. Verifica que `specs/$SPEC_ID/tasks.md` esté aprobado (**Gate 3**) y que la tarea `$TAREA_ID` sea la siguiente en orden de dependencia dentro de esa spec. Si es la `T4` de una spec de app o admin, comprueba además que las rutas que usa ya están en `develop`. Si la spec pertenece a la otra persona, detente: no implementes ni edites su carpeta.
2. Invoca al **Agente Implementador** (`.agents/agents/implementador.md`) pasándole:
   - La definición exacta de `$TAREA_ID` en `specs/$SPEC_ID/tasks.md`.
   - El contrato `docs/spec/openapi.yaml`.
   - El archivo de reglas de la capa de la spec (`app/AGENTS.md` para `app`, `backend/AGENTS.md` o `admin/AGENTS.md`).
3. Exige al Implementador escribir pruebas automatizadas junto al código y ejecutar la verificación (en la app Android, `.\gradlew.bat test` y, si hay tests instrumentados, `.\gradlew.bat connectedAndroidTest`; en el backend Ktor, `.\gradlew.bat test` desde su carpeta, con tests de endpoints sobre `testApplication`; en el panel Angular, `npx ng test --watch=false`).
4. Si los tests fallan, no marques la tarea como completada; ordena corregir hasta quedar en verde.
5. Presenta el resumen de archivos y resultados de tests al usuario y recuerda actualizar el `MEMORY.<persona>.local.md` de quien haya hecho la tarea.
