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

## Estructura

Librerías en el ADR-025 de `MEMORY.md`.

```
es.ulpgc.pamn.carteleracine
├── CarteleraApplication.kt   crea el AppContainer una sola vez
├── MainActivity.kt           única actividad
├── di/AppContainer.kt        dependencias a mano (Retrofit, SessionStore…)
├── data/
│   ├── remote/               ApiService (Retrofit), AuthInterceptor y dto/ del contrato
│   └── session/              SessionStore: sesión actual (null = invitado)
└── ui/
    ├── theme/                tema de Compose
    ├── state/UiState.kt      Loading / Success / Empty / Error (RNF-07)
    └── <pantalla>/           un paquete por pantalla con su Screen y su ViewModel
```

## Cómo se añade una pantalla con datos

1. **Contrato primero**: la ruta y sus DTO tienen que estar en `docs/spec/openapi.yaml`. Los DTO van en `data/remote/dto/` con `@Serializable` y los mismos nombres de campo que el JSON.
2. **ApiService**: añadir la llamada como función `suspend` (rutas relativas, sin `/` inicial).
3. **ViewModel**: recibe sus dependencias por constructor, expone un `StateFlow<UiState<T>>` y lanza las llamadas en `viewModelScope`. Se crea con un `viewModelFactory` que saca las dependencias de `(application as CarteleraApplication).container`.
4. **Pantalla**: dibuja un contenido distinto para cada caso de `UiState`.

## Backend real o servidor simulado

La app llama a `BuildConfig.API_BASE_URL`. Por defecto es el backend local visto desde el emulador (`http://10.0.2.2:8080/api/v1/`; `10.0.2.2` es el `localhost` del PC). En debug se permite HTTP sin cifrar solo hacia ese host.

Mientras una ruta no esté en el backend de `develop`, se usa el servidor simulado, que responde con los ejemplos del contrato:

1. Arrancarlo desde la raíz del repositorio (necesita Node.js):

   ```powershell
   npx @stoplight/prism-cli mock -h 0.0.0.0 -p 4010 docs/spec/openapi.yaml
   ```

2. Añadir a tu `local.properties` la línea `api.baseUrl=http://10.0.2.2:4010/`. Prism sirve las rutas sin el prefijo `/api/v1`. Para volver al backend real, borra la línea.
3. Sincronizar Gradle y volver a lanzar la app.

Prism siempre devuelve el mismo ejemplo (por ejemplo, el login da siempre un cliente). Comprueba que se envía el token y responde `401` si falta, pero no guarda nada entre peticiones.

## Provisional

- `InMemorySessionStore` pierde la sesión al cerrar la app: el almacenamiento local está por decidir en equipo.
