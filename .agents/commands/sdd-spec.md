---
description: Redacta una nueva especificación funcional en specs/<capa>/<persona>/<id>/spec.md a partir de la plantilla canónica
agent: coordinador
---
# Ejecución de `/sdd-spec <SPEC_ID> "<DESCRIPCION>"`

1. Verifica `docs/constitution.md` y usa como base `specs/templates/SPEC-TEMPLATE.md`. `$SPEC_ID` incluye capa, persona y número (`backend/Joel/001-infraestructura-base`, `app/Alejandro/005-pantalla-butacas`): usa el siguiente número libre de la carpeta personal de quien lanza el comando en esa capa y no escribas en la carpeta de la otra persona (`AGENTS.md` §3.1). Capas: `backend`, `app` (la app Android) o `admin` (el panel Angular).
2. Crea la carpeta `specs/$SPEC_ID/` si no existe y solicita al **Agente Planificador** (`.agents/agents/planificador.md`) redactar el borrador de `specs/$SPEC_ID/spec.md` incluyendo:
   - Resumen y objetivos de negocio.
   - Trazabilidad con las HU, RF, RNF y CU de `docs/memoria/memoria.tex` en los que se basa, y enlaces a las specs de la misma HU en otras capas o en la carpeta de la otra persona, si existen.
   - Requisitos funcionales numerados (`RF-01`, `RF-02`, ...), reutilizando los identificadores de la memoria.
   - Criterios de aceptación en formato Gherkin (`Dado / Cuando / Entonces`) desde el punto de vista de la capa: en backend, lo que responde la API; en app o admin, lo que ve y hace el usuario.
   - Casos límite y errores funcionales esperados.
3. **Nota**: En esta fase todavía NO se diseña el código ni se modifica `docs/spec/openapi.yaml`. La spec describe *qué* hace el sistema, sin nombrar frameworks ni librerías.
4. Presenta el borrador al usuario para su revisión o paso directo a `/sdd-clarify`.
