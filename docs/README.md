# Documentación

```
docs/
├── enunciado/        → enunciado oficial del trabajo final (PDF)
├── datos-reales/     → script para recoger la cartelera real de Las Palmas como datos de prueba (los datos generados no se suben)
├── diagramas/        → diagramas: fuente editable + imagen SVG
├── memoria/          → memoria en LaTeX (memoria.tex) y figuras PNG que usa (mockups/ = prototipos de Figma)
├── spec/             → contratos globales: API (openapi.yaml) y esquema de datos (database-schema.sql)
└── constitution.md   → leyes inmutables del flujo SDD
```

## Memoria

[memoria/memoria.tex](memoria/memoria.tex) compila con pdfLaTeX (Overleaf o MiKTeX/TeX Live). Las figuras se cargan desde `memoria/figuras/`.

Para usarla en Overleaf, subid `memoria.tex` y la carpeta `figuras/` manteniendo la misma estructura.

## Contratos (`spec/`)

- [spec/openapi.yaml](spec/openapi.yaml): contrato único entre la app, el panel y el backend, acordado para todas las HU. Cada `/sdd-plan` lo ajusta si hace falta.
- [spec/database-schema.sql](spec/database-schema.sql): esquema de datos del backend en PostgreSQL.

Las especificaciones de cada funcionalidad no van aquí, sino en `specs/` en la raíz del repositorio.

## Diagramas

| Diagrama | Fuente editable | Imagen |
|---|---|---|
| Casos de uso (provisional) | [casos-de-uso.puml](diagramas/casos-de-uso.puml) (PlantUML) | [casos-de-uso.svg](diagramas/casos-de-uso.svg) |

### Casos de uso

![Casos de uso](diagramas/casos-de-uso.svg)

## Cómo editar los diagramas

- **PlantUML (`.puml`)**: plugin *PlantUML Integration* de Android Studio, o pegar el contenido en <https://www.plantuml.com/plantuml>.
- **Mermaid (bloques en `.md`)**: GitHub los renderiza automáticamente; para editar con vista previa, <https://mermaid.live>.
- Cuando cambie un diagrama, actualizad también su imagen (SVG) y el PNG de `memoria/figuras/` para que el README y la memoria coincidan.
