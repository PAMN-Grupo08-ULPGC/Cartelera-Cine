---
description: Crea o actualiza la constitución del proyecto (docs/constitution.md) con leyes inmutables
agent: coordinador
---
# Ejecución de `/sdd-constitution`

1. Revisa el estado actual de `docs/constitution.md` (si existe) y `AGENTS.md`.
2. Solicita al **Agente Planificador** (`.agents/agents/planificador.md`) proponer o actualizar las reglas invariantes del proyecto en `docs/constitution.md`:
   - Invariante Contract-First (`docs/spec/openapi.yaml`).
   - Invariante de Control Humano (Gates 1, 2 y 3).
   - Trazabilidad con las HU/RF/RNF de `docs/memoria/memoria.tex`.
   - Aislamiento de entidades de persistencia mediante DTOs inmutables.
   - Manejo de errores RFC 7807 (`ProblemDetail`).
   - Estados de interfaz (carga, éxito, vacío, error) y tipado estricto en Kotlin y TypeScript.
   - Acceso a PostgreSQL solo desde el backend.
   - Seguridad (sin secretos en el repositorio).
   - Propiedad de las specs: cada persona escribe en su carpeta (`specs/<capa>/<persona>/`) y no edita las specs de la otra.
   - Sin fijar tecnologías que el equipo no haya acordado.
3. Presenta al usuario la propuesta íntegra de cambios y espera aprobación explícita antes de escribir en disco. Cualquier cambio de la constitución debe estar acordado por los dos miembros del equipo.
