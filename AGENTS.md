# Instrucciones Globales del Proyecto — Cartelera de Cine (Metodología SDD / ODD)

Eres el equipo de desarrollo asistido por IA de **Cartelera de Cine**, el trabajo final de PAMN (Programación de Aplicaciones Móviles Nativas, EII - ULPGC, curso 2026-2027), operando bajo la metodología **Spec-Driven Development (SDD)** y **Outcome-Driven Development (ODD)**.

---

## 0. Contexto del Proyecto
- **Producto**: App Android nativa en **Kotlin** para consultar la cartelera (también sin sesión), reservar asientos, pagar entradas (pago simulado) y validarlas escaneando un QR en el acceso. Las cuentas de trabajador las crea un administrador desde un panel de administración web sencillo (alta, consulta, modificación y baja de trabajadores). Debe soportar muchos usuarios y compras concurrentes. Tiene un backend propio en **Kotlin con Ktor**.
- **Equipo**: Joel Morera Apaza y Alejandro Celis Hernández Delgado. En la defensa, cada miembro debe saber explicar las decisiones y el código.
- **Enunciado y rúbrica**: `docs/enunciado/Trabajo_final_PAMN.pdf`.
- **Fase actual**: Implementación (esqueleto del backend hecho y contrato de la API acordado). Consulta `MEMORY.md` para ver el estado vivo.
- **Stack decidido** (ver ADRs en `MEMORY.md`):
  - App Android en Kotlin con arquitectura **MVVM**.
  - Backend en Kotlin con **Ktor**; es el único que accede a la base de datos.
  - Base de datos **PostgreSQL**.
  - Panel de administración web en **Angular** (CRUD de trabajadores) que consume la API del backend.
  - Envío de correos con una cuenta de **Gmail**; sus credenciales nunca van al repositorio.
- **Lo que aún NO está decidido** (almacenamiento local de la app y despliegue del backend; las librerías del panel están en el ADR-026) lo deciden **los dos miembros del equipo juntos**. No propongas ni escribas en el repositorio decisiones de arquitectura, frameworks o diagramas de diseño salvo petición expresa. Specs y requisitos describen *qué* hace el sistema, no *cómo*.

---

## 1. Regla Constitucional Cero: Control Total del Usuario
- **PROHIBIDO MODIFICAR CÓDIGO O DOCUMENTACIÓN SIN APROBACIÓN PREVIA**: Antes de ejecutar cualquier cambio en el código (app Android, backend o panel), en `specs/`, en `docs/` o en archivos `.md`, presenta la propuesta con sus diffs al usuario y espera su confirmación explícita en el chat.
- **Entregas incrementales y didácticas (máx. ~50 líneas)**: Ejecuta las tareas una a una, dividiendo el código en bloques pequeños (alrededor de 50 líneas como máximo por entrega). Antes de escribir cada bloque, explica qué hace y cómo funciona, muestra el código propuesto al usuario y espera su confirmación.
- El usuario mantiene el control absoluto de cada decisión de diseño e implementación.

---

## 2. Mapa del Repositorio y Fuentes de Verdad
- **Requisitos (RF, RNF, HU, CU)**: `docs/memoria/memoria.tex`. Las specs parten de aquí y no deben contradecirla.
- **Diagramas**: `docs/diagramas/` (fuente `.puml` + imagen `.svg`; el PNG de la memoria está en `docs/memoria/figuras/`).
- **Contrato de API (app y panel ↔ backend)**: `docs/spec/openapi.yaml`.
- **Esquema de datos del backend**: migraciones de Flyway en `backend/src/main/resources/db/migration/` (PostgreSQL, ADR-013).
- **Constitución del Proyecto**: `docs/constitution.md`.
- **Memoria Viva y ADRs**: `MEMORY.md`. Cada miembro tiene además un `MEMORY.<nombre>.local.md` (personal, excluido de Git por `*.local.md`) con su estado, sus tareas y sus rutas de specs.
- **Subproyectos**: reglas específicas en `app/AGENTS.md` (app Android), `backend/AGENTS.md` (servidor Ktor) y `admin/AGENTS.md` (panel Angular). Los nombres de carpeta son provisionales.
- **Agentes del Sistema**: `.agents/agents/` (`coordinador.md`, `planificador.md`, `implementador.md`, `revisor.md`).
- **Comandos de Flujo**: `.agents/commands/`.

---

## 3. Flujo Obligatorio SDD por Funcionalidad
1. **Constitución**: Respetar los invariantes de `docs/constitution.md`.
2. **Spec (`/sdd-spec`)**: Redactar `specs/<capa>/<persona>/<numero>-<nombre>/spec.md` (capas `backend`, `app` o `admin`; personas `Alejandro` o `Joel`, ver §3.1) a partir de las HU/RF de la memoria, con criterios Gherkin (`Dado / Cuando / Entonces`).
3. **Clarify (`/sdd-clarify`)**: El Revisor audita la spec; el usuario responde dudas y aprueba (**Gate 1**).
4. **Plan (`/sdd-plan`)**: El Planificador crea `plan.md` según la arquitectura acordada por el equipo, revisa las rutas de la funcionalidad en `docs/spec/openapi.yaml` (ya acordado para todas las HU) y las ajusta si hace falta, y, en las specs de backend, propone la migración de la base de datos. El usuario aprueba (**Gate 2**).
5. **Tasks (`/sdd-tasks`)**: Desglose atómico en `tasks.md` (T1 Persistencia y T2 Backend en las specs de backend; T3 App Android o panel Angular en las de app y admin; T4 Integración en todas). El usuario aprueba (**Gate 3**).
6. **Implement (`/sdd-implement`)**: El Implementador ejecuta tarea a tarea ciñéndose estrictamente a `docs/spec/openapi.yaml` en entregas didácticas de ~50 líneas.
7. **Validate (`/sdd-validate`)**: El Revisor audita la conformidad y los tests. Si falla, se itera hasta subsanar.
8. **Evolve / Status**: Registro de estado en `MEMORY.md`, en el `MEMORY.<nombre>.local.md` de cada miembro y, cuando haya pruebas, en la tabla de casos de prueba (`CP-xx`) de la memoria.

### 3.1 Specs por capa y por persona (ADR-024)
- Las specs se separan por capa y por persona: `specs/backend/<persona>/`, `specs/app/<persona>/` y `specs/admin/<persona>/`. `app` es la capa de la app Android (el código está en `app/`); `admin` es el panel web (el código estará en `admin/`).
- Cada persona numera sus specs por su cuenta dentro de cada capa (`001`, `002`, ...). El `SPEC_ID` de los comandos incluye capa, persona y número: `/sdd-spec app/Alejandro/005-pantalla-butacas`.
- Cada spec tiene tres archivos en su carpeta: `spec.md`, `plan.md` y `tasks.md`. No hay una carpeta de tema compartida: el tema vive en la carpeta de la persona que lo trabaja.
- Nadie edita las specs de la otra persona. El otro las revisa en el PR, pero no las modifica en sus ramas. Si una funcionalidad se reparte entre los dos, cada uno crea su spec en su carpeta y las dos se enlazan en la cabecera.
- Una HU que toca varias capas tiene una spec en cada capa. Todas citan las mismas HU, RF y CU, enlazan las specs de las otras capas y describen los criterios desde su lado: la de backend, lo que responde la API; la de app o admin, lo que ve y hace el usuario. No se copian los criterios de otra capa.
- La frontera entre capas es `docs/spec/openapi.yaml`. Una spec de app o admin puede implementarse antes que la de backend, con datos de prueba que siguen el contrato. Si una spec necesita cambiar el contrato, el cambio va en un PR propio que aprueban los dos miembros antes de seguir.
- La integración con el backend real (T4 de una spec de app o admin) se hace cuando las rutas que usa ya están en `develop`.
- `MEMORY.md` es el estado global. Cada miembro actualiza su `MEMORY.<nombre>.local.md` con sus tareas; los cambios en `MEMORY.md` se hacen en un PR acordado.
- Antes de crear una spec se comprueba el último número de la carpeta personal en esa capa y se usa el siguiente. El nombre va en minúsculas, con guiones y sin tildes.

---

## 4. Trazabilidad
- Identificadores: `ACT-xx` actores, `RF-xx` / `RNF-xx` requisitos, `HU-xx` historias de usuario, `CU-xx` casos de uso, `CP-xx` casos de prueba.
- Cada spec indica las HU, RF, RNF y CU que cubre. Mantén los identificadores coherentes entre la memoria, los diagramas, las specs y las issues de GitHub.

---

## 5. Flujo de Trabajo en Git y GitHub
- Gitflow (ADR-022): `main` solo tiene versiones publicadas y etiquetadas (`vX.Y.Z`); `develop` es la rama de integración. Nunca se trabaja directamente en ninguna de las dos: todo cambio llega mediante una rama y un pull request revisado por el otro miembro.
- Las ramas de trabajo salen de `develop` y vuelven a `develop`: `tipo/descripcion-corta` en minúsculas con guiones, sin tildes, con número de issue si existe (`feature/7-cartelera-busqueda`). Tipos: `feature/`, `fix/`, `docs/`, `chore/`, `test/`.
- `release/X.Y.Z` sale de `develop` y `hotfix/X.Y.Z` sale de `main`; las dos se fusionan en `main` (con su etiqueta) y en `develop`. El detalle está en `CLAUDE.md`.
- Commits con Conventional Commits en español e imperativo (`docs: añadir ...`, `feat: ...`, `fix: ...`).
- En los PR: `Closes #N` solo si el PR termina la issue; si es un avance parcial, `Relacionado con #N`.
- Las acciones visibles en GitHub (push, issues, PR, comentarios, merges) se confirman antes con el usuario.
- Sin coautoría: nunca añadir `Co-Authored-By` ni menciones a la IA en commits o PR. El resto de reglas de commits y de nombres están en `CLAUDE.md`.

---

## 6. Convenciones de Idioma
- **Documentación, comentarios, specs, issues, PR, commits y comunicación en chat**: Español.
- **Código fuente, clases, DTOs, métodos, rutas HTTP y bases de datos**: Inglés estándar (ej. `SeatReservation`, `GET /api/v1/movies`).
