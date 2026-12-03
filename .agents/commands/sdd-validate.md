---
description: Audita la implementación completa frente a spec.md, openapi.yaml y constitution.md
agent: coordinador
---
# Ejecución de `/sdd-validate <SPEC_ID>`

1. Invoca al **Agente Revisor** (`.agents/agents/revisor.md`) de forma independiente.
2. El Revisor debe comprobar:
   - Cumplimiento de todos los Requisitos Funcionales y escenarios Gherkin de `specs/$SPEC_ID/spec.md`.
   - Conformidad byte a byte con `docs/spec/openapi.yaml` (rutas, DTOs, validaciones, códigos HTTP, RFC 7807).
   - Cumplimiento de `docs/constitution.md` y, cuando existan, `app/AGENTS.md`, `backend/AGENTS.md` y `admin/AGENTS.md`.
   - Cumplimiento de los RNF citados en la spec (p. ej. concurrencia RNF-03, sin conexión RNF-06, accesibilidad RNF-09).
   - Que la spec pertenece a la persona que ha implementado y que no se han editado specs de la otra persona.
   - Que las specs enlazadas de otras capas o de la otra persona siguen siendo coherentes con el contrato.
   - Ejecución limpia de todas las suites de pruebas automatizadas.
3. Si el dictamen es **RECHAZADO**, el Coordinador reenvía las observaciones concretas al Implementador para iterar hasta corregir todos los fallos.
4. Si el dictamen es **APROBADO**, presenta la evidencia al usuario para validación final y propone actualizar la tabla de casos de prueba (`CP-xx`) de la memoria.
