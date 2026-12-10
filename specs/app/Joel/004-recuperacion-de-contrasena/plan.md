# Plan técnico app/Joel/004: Recuperación de contraseña (app)

> **Estado**: Gate 2 aprobado (2026-12-10).  
> **Spec**: `specs/app/Joel/004-recuperacion-de-contrasena/spec.md`  
> **Arquitectura**: MVVM (ADR-008) con las librerías del ADR-025 y la estructura de `app/AGENTS.md`.

---

## 1. Contrato

No cambia `docs/spec/openapi.yaml`. Se usan `POST /auth/password-reset-requests` y `POST /auth/password-resets`, ya disponibles en `develop`. No hay dependencias nuevas.

---

## 2. El enlace del correo

La dirección es `cartelera://restablecer-contrasena?token=<código>`: un esquema propio de la app, porque no hay dominio web. El backend ya admite cualquier esquema; solo hay que poner `PASSWORD_RESET_URL=cartelera://restablecer-contrasena` en el `.env` y en `backend/.env.example`.

- `AndroidManifest.xml`: un `intent-filter` para esa dirección y `launchMode="singleTask"`, para que el enlace use la app ya abierta en vez de abrir otra copia.
- `MainActivity`: lee el código del enlace al arrancar (`onCreate`, solo la primera vez, para no repetirlo al girar la pantalla) y con la app abierta (`onNewIntent`), y se lo pasa a la navegación.

El código viaja en memoria, no como argumento de la ruta, porque los argumentos se guardan en el estado de la actividad (RNF-05).

---

## 3. Capa de datos (`data/`)

| Archivo | Contenido |
|---|---|
| `remote/dto/AuthDtos.kt` | `PasswordResetRequest` y `PasswordReset`, con el código y la contraseña ocultos en `toString`. |
| `remote/ApiService.kt` | `requestPasswordReset(...)` y `resetPassword(...)`. |
| `remote/ApiError.kt` | Nuevo tipo: `reset-link-invalid`. |
| `auth/AuthRepository.kt` | Las dos operaciones. Al cambiar la contraseña borra la sesión del dispositivo, porque el servidor cierra todas. |

---

## 4. Capa de interfaz (`ui/passwordreset/`)

| Archivo | Contenido |
|---|---|
| `RequestResetViewModel.kt` y `RequestResetScreen.kt` | Correo, botón de envío, mensaje neutro y «Tengo un código». |
| `NewPasswordViewModel.kt` y `NewPasswordScreen.kt` | Código, contraseña nueva dos veces y botón de guardar. |

**Estado.** Un `StateFlow` por pantalla con los campos, el error de cada uno, `isSubmitting` (evita la doble pulsación), un aviso (`NETWORK`, `UNEXPECTED`, `INVALID_CODE`) y si ya ha terminado.

**Errores.** `410` muestra que el código no es válido, con un botón para pedir otro correo. `400` marca el campo que rechaza el servidor. Sin red se conserva lo escrito.

---

## 5. Cambios en lo ya hecho

| Archivo | Cambio |
|---|---|
| `ui/auth/AuthValidation.kt` | Nuevo error: las contraseñas no coinciden. |
| `ui/auth/AuthFields.kt` | `PasswordField` admite otra etiqueta, para «Contraseña nueva» y «Repite la contraseña». |
| `ui/navigation/AppRoute.kt` y `NavigationAccess.kt` | Nueva ruta pública para la contraseña nueva. |
| `ui/navigation/AppNavigation.kt` | Las dos pantallas sustituyen al marcador y se abre la segunda cuando llega un enlace. |
| `ui/login/LoginScreen.kt` | Muestra el aviso «Contraseña cambiada». |

---

## 6. Tests (`app/src/test`)

- `AuthRepositoryTest`: las dos operaciones, `410`, sin red y el cierre de la sesión.
- `RequestResetViewModelTest`: escenarios 1, 2, 7 y 8.
- `NewPasswordViewModelTest`: escenarios 3 a 8 y el código pegado con espacios.
- `NavigationAccessTest`: la ruta nueva es pública.

La revisión visual se hace con `@Preview` de cada estado.

---

## 7. Integración

Prueba en el emulador contra el backend local (CP-14), con el correo escrito en el registro del servidor. El enlace se abre con:

```powershell
adb shell am start -a android.intent.action.VIEW -d "cartelera://restablecer-contrasena?token=CODIGO"
```
