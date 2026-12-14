---
description: Genera el plan técnico local, revisa el contrato global OpenAPI y propone las migraciones de la base de datos (Gate 2)
agent: coordinador
---
# Ejecución de `/sdd-plan <SPEC_ID>`

1. Verifica que `specs/$SPEC_ID/spec.md` cuente con la aprobación explícita del usuario (**Gate 1**) y que `$SPEC_ID` incluya capa, persona y número (`app/Alejandro/005-pantalla-butacas`). Si la spec pertenece a la otra persona, detente: no edites su carpeta.
2. Entrega al **Agente Planificador** (`.agents/agents/planificador.md`):
   - `docs/constitution.md`
   - `specs/$SPEC_ID/spec.md`
   - `docs/spec/openapi.yaml`
   - En specs de backend, las migraciones existentes en `backend/src/main/resources/db/migration/`
   - Las decisiones de arquitectura ya registradas en `MEMORY.md` (ADRs).
3. Ordena al Planificador:
   - Redactar `specs/$SPEC_ID/plan.md` detallando el diseño de la capa de la spec (backend Ktor, app Android con capas MVVM o panel Angular) **según la arquitectura acordada por el equipo en `MEMORY.md`**. Si una decisión de arquitectura o tecnología necesaria aún no está tomada, detente y plantéala al usuario como pregunta abierta en lugar de decidirla.
   - Revisar en el contrato global `docs/spec/openapi.yaml`, ya acordado para todas las HU, las rutas, esquemas y errores RFC 7807 de la funcionalidad, y ajustarlos solo si la spec lo requiere. Ese ajuste se propone aparte, en un PR propio que aprueban los dos miembros, y el plan no avanza hasta que esté aprobado.
   - Solo en specs de backend: proponer una migración nueva de Flyway (`V<n>__<descripcion>.sql`) con las tablas, restricciones e índices requeridos.
4. **GATE 2 (Obligatorio)**: Presenta el plan y el diff de `openapi.yaml` y la migración al usuario. **NO avances** hasta recibir aprobación explícita.
