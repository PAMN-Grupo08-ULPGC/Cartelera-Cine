---
description: Redacta una nueva especificación funcional en specs/<capa>/<id>/spec.md a partir de la plantilla canónica
agent: coordinador
---
# Ejecución de `/sdd-spec <SPEC_ID> "<DESCRIPCION>"`

1. Verifica `docs/constitution.md` y usa como base `specs/templates/SPEC-TEMPLATE.md`. `$SPEC_ID` incluye la capa (`backend/002-registro-y-sesion`, `app/002-registro-y-sesion`): usa el siguiente número libre de esa capa y comprueba que es la capa asignada a quien lanza el comando (`AGENTS.md` §3.1).
2. Solicita al **Agente Planificador** (`.agents/agents/planificador.md`) redactar el borrador de `specs/$SPEC_ID/spec.md` incluyendo:
   - Resumen y objetivos de negocio.
   - Trazabilidad con las HU, RF, RNF y CU de `docs/memoria/memoria.tex` en los que se basa, y enlaces a las specs de la misma HU en otras capas, si existen.
   - Requisitos funcionales numerados (`RF-01`, `RF-02`, ...), reutilizando los identificadores de la memoria.
   - Criterios de aceptación en formato Gherkin (`Dado / Cuando / Entonces`) desde el punto de vista de la capa: en backend, lo que responde la API; en app o admin, lo que ve y hace el usuario.
   - Casos límite y errores funcionales esperados.
3. **Nota**: En esta fase todavía NO se diseña el código ni se modifica `docs/spec/openapi.yaml`. La spec describe *qué* hace el sistema, sin nombrar frameworks ni librerías.
4. Presenta el borrador al usuario para su revisión o paso directo a `/sdd-clarify`.
