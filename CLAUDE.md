# Cartelera de Cine

Trabajo final de PAMN (Programación de Aplicaciones Móviles Nativas, EII - ULPGC, curso 2026-2027). Equipo de dos personas: Joel Morera Apaza (`YoelRuso`) y Alejandro Celis Hernández Delgado (`alejandrohdelgado`).

App Android nativa en Kotlin: cartelera de cine con compra de entradas (pago simulado), muchos usuarios y compras concurrentes, y una parte para trabajadores que validan las entradas escaneando un QR. Backend propio en Kotlin con Ktor, base de datos PostgreSQL y panel de administración web en Angular para gestionar las cuentas de los trabajadores.

Las reglas del flujo de trabajo con IA (metodología SDD, agentes y comandos) están en `AGENTS.md`, y el estado vivo y las decisiones de arquitectura (ADRs), en `MEMORY.md`.

El enunciado y la rúbrica están en `docs/enunciado/Trabajo_final_PAMN.pdf`. Se evalúan también el proceso en GitHub, la memoria y una defensa en la que cada miembro debe explicar las decisiones y el código.

## Fase actual

Implementación (milestone `M2 - Implementación`): el análisis está cerrado en la memoria, el esqueleto del backend está hecho (issue #11) y el contrato de la API está acordado en `docs/spec/openapi.yaml` (ADR-012). La spec `backend/Joel/001-infraestructura-base` está fusionada en `develop`; las specs `backend/Joel/002-registro-e-inicio-de-sesion` y `backend/Joel/003-reserva-de-asientos` están validadas y en revisión (PR #67 y #68, este encadenado sobre el anterior), igual que `backend/Joel/004-pago-de-la-reserva` (PR #70, encadenado sobre el #68; su ajuste del contrato está en el PR #69). Las specs `backend/Joel/005-recuperacion-de-contrasena` y `backend/Joel/006-cuentas-de-trabajador` están validadas y en revisión (PR #71 y #72, encadenados sobre el #70). Las specs se organizan en `specs/<capa>/<persona>/<numero>-<nombre>/` (ADR-024): los dos miembros trabajan en todas las capas y cada uno escribe en su carpeta.

**Stack decidido** (ver ADRs en `MEMORY.md`): app Android en Kotlin con MVVM, backend Ktor, PostgreSQL (solo accesible desde el backend), panel de administración en Angular y envío de correos con una cuenta de Gmail; las decisiones técnicas del backend (acceso a datos, autenticación, concurrencia, QR, correo, entorno y tests) están en los ADR-013 a ADR-020. **Lo que aún no está decidido** (almacenamiento local de la app y despliegue del backend; las librerías del panel están en el ADR-026) lo deciden los dos miembros del equipo juntos: no propongas ni añadas al repositorio esas decisiones ni diagramas de diseño salvo que se pida expresamente. Los requisitos y casos de uso deben describir *qué* hace el sistema, no *cómo* (sin nombrar frameworks ni librerías).

## Documentación

- `docs/memoria/memoria.tex`: memoria en LaTeX (pdfLaTeX / Overleaf). Contiene actores, RF, RNF, historias de usuario y especificación de casos de uso. Las figuras están en `docs/memoria/figuras/`.
- `docs/diagramas/`: diagramas con fuente editable (`.puml`) e imagen (`.svg`). Si se cambia un diagrama, hay que actualizar también su SVG y el PNG de la memoria.
- Identificadores: `ACT-xx` actores, `RF-xx` / `RNF-xx` requisitos, `HU-xx` historias de usuario, `CU-xx` casos de uso, `CP-xx` casos de prueba. Mantenerlos coherentes entre la memoria, los diagramas y las issues.
- Idioma de la documentación, issues, PR y commits: español.

## Flujo de trabajo en Git y GitHub

- Gitflow (ADR-022): `main` solo tiene versiones publicadas, cada una con su etiqueta `vX.Y.Z` (SemVer); `develop` es la rama de integración y la rama por defecto. Nunca se trabaja directamente en ninguna de las dos: todo cambio llega mediante una rama y un pull request revisado por el otro miembro.
- Ramas de trabajo: salen de `develop` y vuelven a `develop`. Formato `tipo/descripcion-corta` en minúsculas con guiones, sin tildes; con número de issue si existe (`feature/7-cartelera-busqueda`). Tipos: `feature/`, `fix/` (fallo aún no publicado), `docs/`, `chore/`, `test/`.
- `release/X.Y.Z`: sale de `develop` para preparar una versión (subir la versión del backend y de la app y arreglos finales); se fusiona en `main`, se etiqueta `vX.Y.Z` y se vuelve a fusionar en `develop`.
- `hotfix/X.Y.Z`: sale de `main` para un fallo de una versión publicada; se fusiona en `main`, se etiqueta y se vuelve a fusionar en `develop`.
- Fusiones siempre con merge commit (sin squash ni rebase) para conservar en el historial cada rama y cada versión.
- Commits con Conventional Commits en español e imperativo: `docs: añadir ...`, `feat: ...`, `fix: ...`, `chore: ...`.
- Issues para trabajo que hay que planificar o repartir (una por historia de usuario, tareas, bugs). Los cambios pequeños de mantenimiento van en PR sin issue.
- En los PR: `Closes #N` solo si el PR termina la issue; si es un avance parcial, `Relacionado con #N`. El trabajo grande se divide en sub-issues.
- PR con etiqueta, milestone y a Alejandro o Joel como revisor. No hacer merge de un PR propio sin aprobación.
- Las acciones visibles en GitHub (crear issues, PR, comentarios, merges, push) se confirman antes con el usuario.

### Commits

- Sin coautoría: nunca añadir `Co-Authored-By`, "Generated with Claude" ni ninguna mención a Claude o a IA en commits, PR o código. El autor es solo quien commitea.
- Primera línea ≤ 72 caracteres, sin punto final, minúscula inicial. Cuerpo opcional (tras línea en blanco) explicando el *por qué*.
- Un commit = un cambio lógico y atómico; no mezclar contenido, correcciones y formato.
- Revisar `git status` y `git diff --staged` antes de commitear y añadir archivos concretos, no `git add .` a ciegas.
- Hacer commit solo cuando el usuario lo pida.
- Sin permiso explícito, nada de `--no-verify`, `push --force`, `reset --hard` ni `--amend` de commits ya publicados.
- No commitear secretos, claves, `.env`, binarios de compilación ni archivos del IDE.

## Naming

- Nombres descriptivos y en un solo idioma; sin abreviaturas crípticas.
- Seguir la convención del lenguaje (en Kotlin: `camelCase` para variables y funciones, `PascalCase` para clases, `UPPER_SNAKE_CASE` para constantes) y la del código existente.
- Booleanos con prefijo de estado (`estaActivo`, `hayDatos`) y sin números mágicos: constantes con nombre.
- Archivos de documentación y figuras en minúsculas con guiones, sin tildes ni espacios.
