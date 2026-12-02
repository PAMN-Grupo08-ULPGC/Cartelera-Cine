# Spec [capa]/[persona]/[ID]: [Nombre de la Funcionalidad]

> **Estado**: Borrador (Fase `/sdd-spec` — Pendiente de clarificación y aprobación en Gate 1)  
> **Fecha**: [FECHA_ACTUAL]  
> **Trazabilidad**: HU-[xx] · RF-[xx] · RNF-[xx] · CU-[xx] (según `docs/memoria/memoria.tex`)  
> **Capa**: [backend / app / admin] · **Persona**: [Alejandro / Joel]  
> **Specs de la misma HU en otras capas**: [`specs/<capa>/<persona>/<id>/` o «ninguna todavía»]  
> **Issue de GitHub**: #[N]

---

## 1. Resumen y Contexto de Negocio
- **Objetivo**: [Descripción concisa del valor que aporta la funcionalidad].
- **Actores**: [ACT-01 Invitado / ACT-02 Cliente / ACT-03 Trabajador / ACT-04 Servicio externo / ACT-05 Administrador].
- **Alcance incluido**:
  - [Característica o pantalla 1].
  - [Característica o pantalla 2].
- **Fuera de alcance**:
  - [Aspectos explícitamente excluidos en esta entrega para controlar la complejidad].

---

## 2. Requisitos Funcionales (RF)
*(Reutilizar los identificadores de la memoria; si surge un requisito nuevo, añadirlo también a la memoria.)*
- **RF-[xx] ([Título del Requisito])**: [Descripción clara del comportamiento esperado del sistema].
- **RF-[xx] ([Título del Requisito])**: [Descripción clara del comportamiento esperado del sistema].
- **Validaciones y feedback**: [Reglas de validación en la app y en el servidor, mensajes de error esperados].

---

## 3. Criterios de Aceptación (Escenarios Gherkin)
*(Desde el punto de vista de la capa: en backend, lo que responde la API; en app o admin, lo que ve y hace el usuario. No se copian los criterios de la spec de otra capa.)*

- **Escenario 1: [Caso de éxito principal]**
  - **Dado** [contexto inicial previo],
  - **Cuando** [el usuario realiza una acción],
  - **Entonces** [resultado esperado del sistema y respuesta del servidor].

- **Escenario 2: [Caso de validación o datos inválidos]**
  - **Dado** [contexto inicial],
  - **Cuando** [se envía una petición con datos incompletos o inválidos],
  - **Entonces** [el sistema rechaza la operación con código de error RFC 7807 y la app muestra el mensaje junto al campo afectado].

- **Escenario 3: [Caso de error de negocio o conflicto]**
  - **Dado** [contexto donde existe un recurso conflictivo, p. ej. un asiento ya reservado],
  - **Cuando** [se intenta duplicar o violar la regla de negocio],
  - **Entonces** [el sistema responde con el código de estado correspondiente (ej. 409 Conflict) sin corromper el estado].

- **Escenario 4: [Sin conexión o fallo de red]**
  - **Dado** [que el dispositivo no tiene conexión o la petición falla],
  - **Cuando** [el usuario realiza la acción],
  - **Entonces** [la app no se cierra, muestra los datos en caché si aplica y ofrece reintentar (RNF-06, RNF-07)].

---

## 4. Contrato de Interfaz Asociado (Para actualizar en `/sdd-plan`)
- Endpoints previstos en `docs/spec/openapi.yaml`:
  - `[MÉTODO] /api/v1/[recurso]` (`200 OK`, `400 ProblemDetail`, etc.)

---

## 5. Casos Límite y Errores Funcionales Esperados
- [Caso límite 1: espacios en blanco, campos vacíos].
- [Caso límite 2: longitudes máximas o formatos especiales].
- [Caso límite 3: concurrencia o doble envío (RNF-03)].

---

## 6. Arnés de Verificación (Alto Nivel)
- **Backend**: [Pruebas unitarias y de integración necesarias con tests automáticos].
- **App Android**: [Pruebas unitarias de la lógica de presentación y datos; pruebas de interfaz si aplica].
- **Accesibilidad (RNF-09)**: [Descripciones de contenido, áreas táctiles de 48 dp, contraste, tamaño de fuente del sistema al máximo].
- **Casos de prueba de la memoria**: [CP-xx que cubre esta spec].

---

## 7. Dudas Abiertas para Clarificación (`/sdd-clarify`)
*(Espacio para listar las preguntas del Revisor que el usuario debe responder antes de aprobar el Gate 1)*
1. [Pregunta sobre casos límite o diseño].
2. [Pregunta sobre comportamiento visual o técnico].
