---
description: Audita la especificación buscando ambigüedades y solicita aprobación humana (Gate 1)
agent: coordinador
---
# Ejecución de `/sdd-clarify <SPEC_ID>`

1. Solicita al **Agente Revisor** (`.agents/agents/revisor.md`) inspeccionar `specs/$SPEC_ID/spec.md` con mentalidad de QA buscando vacíos, contradicciones o casos límite sin definir (ej. borrado lógico vs físico, validaciones límite, códigos de error). Si `$SPEC_ID` no incluye capa, persona y número, detente y pide que se complete.
2. Traslada las preguntas concretas al usuario de forma ordenada.
3. Con las respuestas del usuario, pide al **Agente Planificador** refinar `specs/$SPEC_ID/spec.md`.
4. **GATE 1 (Obligatorio)**: Detén el flujo hasta que el usuario apruebe explícitamente `specs/$SPEC_ID/spec.md` antes de pasar a `/sdd-plan`.
