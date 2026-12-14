# Especificaciones del proyecto

Cada funcionalidad se especifica antes de implementarse. Las specs se organizan por **capa**, por **persona** y por **número de spec**:

```text
specs/
  backend/
    Alejandro/
      001-.../
        spec.md
        plan.md
        tasks.md
    Joel/
      001-infraestructura-base/
        spec.md
        plan.md
        tasks.md
  app/
    Alejandro/
      005-pantalla-butacas/
        spec.md
        plan.md
        tasks.md
    Joel/
      ...
  admin/
    Alejandro/
      ...
    Joel/
      ...
  templates/
    SPEC-TEMPLATE.md
```

## Capas

| Carpeta | Qué especifica | Código asociado |
| :--- | :--- | :--- |
| `specs/backend/` | Lo que responde la API Ktor | `backend/` |
| `specs/app/` | Lo que ve y hace el usuario en la app Android | `app/` |
| `specs/admin/` | Lo que ve y hace el administrador en el panel web | `admin/` (cuando exista) |

`app` es la capa de specs de la app Android; el código sigue en `app/`. El panel de administración tiene su propia capa (`admin`) porque es otra interfaz y otro proyecto.

## Personas

- `Alejandro/` y `Joel/` son carpetas personales. Cada uno escribe sus specs en la suya.
- Nadie edita las specs de la otra persona. Si una funcionalidad se reparte entre los dos, cada uno crea su spec en su carpeta y las dos se enlazan.
- Cada persona lleva su propia numeración dentro de cada capa (`001`, `002`, ...). Si una funcionalidad toca varias capas, se recomienda usar el mismo número y nombre en cada capa para encontrarla fácilmente, pero no es obligatorio.
- El `SPEC_ID` de los comandos incluye capa, persona y número: `app/Alejandro/005-pantalla-butacas`.

## Contenido de cada spec

Dentro de `specs/<capa>/<persona>/<numero>-<nombre>/` van siempre los tres archivos:

- `spec.md`: qué hace el sistema, criterios Gherkin y trazabilidad con HU/RF/RNF/CU.
- `plan.md`: cómo se implementa esa capa, decisiones técnicas y, en backend, migración de Flyway.
- `tasks.md`: desglose atómico y ordenado de tareas.

El fichero de tareas se llama `tasks.md` (plural), igual que en los comandos del proyecto.

## Reglas de convivencia

1. **Una persona, una spec.** Solo la persona que crea una spec edita sus tres archivos. La otra persona la revisa en el PR, pero no la modifica en sus ramas.
2. **El contrato es común.** `docs/spec/openapi.yaml` sigue siendo la frontera entre capas. Un cambio de contrato va en un PR propio que aprueban los dos miembros.
3. **Las specs de la misma funcionalidad se enlazan.** En la cabecera de cada `spec.md` se indican las specs de las otras capas (y de la otra persona, si existe).
4. **No hay una carpeta de tema compartida.** El tema vive dentro de la carpeta de la persona que lo trabaja. Si los dos trabajáis en la misma funcionalidad, cada uno tiene su propia carpeta y su propia spec.
5. **Los borradores no son fuente de verdad.** Todo lo que se implemente debe estar en `spec.md`, `plan.md` y `tasks.md`, aprobados en sus Gates.

## Ejemplo

Para la pantalla de butacas de la app Android:

```text
specs/app/Alejandro/005-pantalla-butacas/spec.md
specs/app/Alejandro/005-pantalla-butacas/plan.md
specs/app/Alejandro/005-pantalla-butacas/tasks.md
```

Si esa pantalla necesita datos del backend, la spec de backend va en la carpeta de quien la trabaje, por ejemplo:

```text
specs/backend/Joel/005-pantalla-butacas/spec.md
```

Las dos specs citan la misma HU y los mismos endpoints de `docs/spec/openapi.yaml`.

## Memoria personal

Cada miembro tiene en la raíz del repositorio un `MEMORY.<nombre>.local.md` con su estado, sus tareas y sus rutas. Está excluido de Git por `*.local.md`: es personal, no se sube y no sustituye a `MEMORY.md`, que sigue siendo el estado global del proyecto.
