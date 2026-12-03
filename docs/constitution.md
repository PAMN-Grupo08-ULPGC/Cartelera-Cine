# Constitución del Proyecto: Cartelera de Cine

Este documento establece las leyes inmutables de desarrollo para el proyecto. Ningún agente ni desarrollador tiene autorización para violar estas reglas. Solo se modifican con el acuerdo de los dos miembros del equipo (`/sdd-constitution`).

---

## 1. Invariante Contract-First (OpenAPI como Única Fuente de Verdad)
- Toda comunicación de la app Android y del panel de administración (Angular) con el backend (Ktor) está estrictamente gobernada por el archivo global único `docs/spec/openapi.yaml`.
- Queda terminantemente prohibido implementar un endpoint en el backend o una llamada de red en la app sin que su ruta, DTOs, parámetros y códigos de estado estén previamente definidos y aprobados en `docs/spec/openapi.yaml`.

---

## 2. Invariante de Control Humano (Human-in-the-Loop)
El flujo de desarrollo requiere aprobación explícita del usuario en el chat en tres puertas infranqueables (Gates):
- **Gate 1 (`/sdd-clarify`)**: Aprobación de los requisitos de la funcionalidad en `specs/<capa>/<persona>/NNN/spec.md`.
- **Gate 2 (`/sdd-plan`)**: Aprobación del diseño técnico, esquema de datos y cambios en el contrato `docs/spec/openapi.yaml`.
- **Gate 3 (`/sdd-tasks`)**: Aprobación del desglose atómico de tareas secuenciales en `specs/<capa>/<persona>/NNN/tasks.md`.

Las decisiones de arquitectura y tecnología las toman los dos miembros del equipo juntos; ningún agente las decide por su cuenta. Cada spec pertenece a la persona que la crea: nadie edita las specs de la otra persona, y los cambios que afecten a las dos se acuerdan en el PR. El `MEMORY.<persona>.local.md` es personal y no se versiona.

---

## 3. Invariante de Trazabilidad con la Memoria
- Toda spec parte de historias de usuario (`HU-xx`) y requisitos (`RF-xx`, `RNF-xx`) de `docs/memoria/memoria.tex` y los cita explícitamente.
- Si una spec necesita cambiar un requisito, el cambio se refleja también en la memoria.

---

## 4. Invariante de Aislamiento de Persistencia
- Solo el backend accede a la base de datos PostgreSQL; ni la app ni el panel se conectan a ella directamente ni contienen sus credenciales.
- Las entidades de base de datos (en el backend y en la caché local de la app) pertenecen en exclusiva a la capa de persistencia.
- Jamás se expondrá una entidad interna de base de datos directamente en los endpoints de la API ni en la interfaz de la app. Toda entrada y salida de la API debe ser un DTO inmutable validado.

---

## 5. Invariante de Estándar de Errores (RFC 7807)
- Todos los errores HTTP 4xx y 5xx deben responder bajo el estándar `application/problem+json` (`ProblemDetail`), garantizando que la app reciba mensajes estructurados y predecibles.

---

## 6. Invariante de Estados de Interfaz y Tipado Estricto
- Toda pantalla con datos asíncronos contempla los estados de carga, éxito, vacío y error, y las operaciones de red o base de datos nunca bloquean el hilo principal (RNF-02, RNF-07).
- Los modelos de datos de la app, del backend y del panel reflejan fielmente los esquemas del OpenAPI; prohibido usar tipos opacos (`Any` en Kotlin, `any` en TypeScript, mapas genéricos) para transportar datos del contrato.

---

## 7. Invariante de Seguridad
- Ninguna clave, secreto o credencial real se sube al repositorio (RNF-10); solo ficheros de ejemplo.
- Las contraseñas nunca se almacenan en claro y los códigos QR no pueden falsificarse (RNF-05).

---

## 8. Invariante de Calidad y Verificación Empírica
- Ninguna tarea se considera finalizada si la suite de pruebas unitarias o de integración presenta fallos o regresiones.
- Las pruebas manuales relevantes se registran como casos de prueba (`CP-xx`) en la memoria.
