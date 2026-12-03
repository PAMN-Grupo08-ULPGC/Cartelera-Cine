# Reglas del subproyecto app Android

Este documento concreta para `app/` las reglas generales de `AGENTS.md`. Se aplica a cualquier persona que toque la app Android.

## Specs y propiedad

- Las specs de la app viven en `specs/app/<persona>/<numero>-<nombre>/`.
- Cada persona escribe en su carpeta y no edita las specs de la otra. Si necesitas un cambio en una spec ajena, propónlo y coordínalo en un PR.
- `docs/spec/openapi.yaml` es el contrato común. No inventes rutas, DTOs ni códigos de estado fuera del contrato.
- Anota tus tareas y avances en tu `MEMORY.<persona>.local.md`.

## Comandos

Ejecuta los comandos desde la raíz del repositorio:

```powershell
.\gradlew.bat test                        # tests unitarios de la app
.\gradlew.bat assembleDebug               # genera el APK de debug
.\gradlew.bat connectedAndroidTest        # tests instrumentados, con emulador o móvil
```

El SDK de Android se configura en Android Studio o en `local.properties` (ignorado por Git). Si `ANDROID_HOME` está vacío y no hay `local.properties`, Gradle no puede compilar la app.

## Código

- Arquitectura MVVM (ADR-008): la Vista muestra el estado y envía acciones; el VistaModelo no conoce la Vista; las pantallas no acceden directamente a la red ni a la base de datos.
- Toda pantalla con datos asíncronos contempla carga, éxito, vacío y error (RNF-07), y el funcionamiento sin conexión cuando aplique (RNF-06).
- Los modelos reflejan los esquemas de `docs/spec/openapi.yaml`; no uses tipos opacos para transportar datos del contrato.
- Respeta la accesibilidad (RNF-09): contraste, áreas táctiles de 48 dp, descripciones de contenido y tamaño de fuente del sistema.
- No subas secretos, credenciales ni `local.properties`.
- Las tareas se entregan en bloques de ~50 líneas, con explicación previa y tests.
