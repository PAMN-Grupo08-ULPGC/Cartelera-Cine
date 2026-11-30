---
description: Redacta una nueva especificación funcional en specs/<id>/spec.md a partir de la plantilla canónica
agent: coordinador
---
# Ejecución de `/sdd-spec <SPEC_ID> "<DESCRIPCION>"`

1. Verifica `docs/constitution.md` y usa como base `specs/templates/SPEC-TEMPLATE.md`.
2. Solicita al **Agente Planificador** (`.agents/agents/planificador.md`) redactar el borrador de `specs/$SPEC_ID/spec.md` incluyendo:
   - Resumen y objetivos de negocio.
   - Trazabilidad con las HU, RF, RNF y CU de `docs/memoria/memoria.tex` en los que se basa.
   - Requisitos funcionales numerados (`RF-01`, `RF-02`, ...), reutilizando los identificadores de la memoria.
   - Criterios de aceptación en formato Gherkin (`Dado / Cuando / Entonces`).
   - Casos límite y errores funcionales esperados.
3. **Nota**: En esta fase todavía NO se diseña el código ni se modifica `docs/spec/openapi.yaml`. La spec describe *qué* hace el sistema, sin nombrar frameworks ni librerías.
4. Presenta el borrador al usuario para su revisión o paso directo a `/sdd-clarify`.
