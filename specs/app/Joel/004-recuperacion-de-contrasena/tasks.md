# Tareas app/Joel/004: Recuperación de contraseña (app)

> **Estado**: Todas las tareas completadas y validadas (2026-12-10).  
> **Fecha**: 2026-12-10  
> **Spec**: [`spec.md`](spec.md) · **Plan**: [`plan.md`](plan.md) · **Issue**: #51  
> **Rama**: `feature/51-recuperacion-app`.

Reglas para todas las tareas:
- Van en orden, porque cada una depende de las anteriores.
- Una tarea está terminada cuando `.\gradlew.bat test` pasa completo y se cumple su criterio de «Hecho». Entonces se commitea por separado, con Conventional Commits y «Relacionado con #51».

---

### T3.1 Modelos y llamadas de la recuperación
- **Archivos**: `data/remote/dto/AuthDtos.kt`, `data/remote/ApiService.kt`, `data/remote/ApiError.kt`, `FakeApiService`.
- **Hecho**: compila, los tests existentes pasan y `toString` no muestra el código ni la contraseña.
- **Commit**: `feat: añadir las llamadas de recuperación de contraseña`

### T3.2 Pedir el correo y cambiar la contraseña en el repositorio
- **Archivos**: `data/auth/AuthRepository.kt`, `AuthRepositoryTest`.
- **Hecho**: los tests cubren las dos operaciones, `410`, sin red y el borrado de la sesión al cambiarla.
- **Commit**: `feat: recuperar la contraseña desde el repositorio`

### T3.3 Pantalla para pedir el correo
- **Archivos**: `ui/passwordreset/RequestResetViewModel.kt`, `ui/passwordreset/RequestResetScreen.kt`, `res/values/strings.xml`, `RequestResetViewModelTest`.
- **Hecho**: los tests cubren los escenarios 1, 2, 7 y 8 y las previews muestran sus estados.
- **Commit**: `feat: añadir la pantalla para pedir el correo de recuperación`

### T3.4 ViewModel de la contraseña nueva
- **Archivos**: `ui/passwordreset/NewPasswordViewModel.kt`, `ui/auth/AuthValidation.kt`, `ui/auth/AuthFields.kt`, `NewPasswordViewModelTest`.
- **Hecho**: los tests cubren los escenarios 4 a 8 y el código pegado con espacios.
- **Commit**: `feat: cambiar la contraseña con el código del correo`

### T3.5 Pantalla de la contraseña nueva
- **Archivos**: `ui/passwordreset/NewPasswordScreen.kt`, `res/values/strings.xml`.
- **Hecho**: compila y las previews muestran vacía, con errores, enviando y código no válido.
- **Commit**: `feat: añadir la pantalla de la contraseña nueva`

---

## Integración

### T4.1 Navegación y aviso en el inicio de sesión
- **Archivos**: `ui/navigation/AppRoute.kt`, `NavigationAccess.kt`, `AppNavigation.kt`, `ui/login/LoginScreen.kt`, `NavigationAccessTest`.
- **Hecho**: se llega a las dos pantallas desde el inicio de sesión y, al cambiar la contraseña, se vuelve a él con el aviso.
- **Commit**: `feat: conectar la recuperación de contraseña en la navegación`

### T4.2 Abrir la app desde el enlace
- **Archivos**: `AndroidManifest.xml`, `MainActivity.kt`, `AppNavigation.kt`, `backend/.env.example`.
- **Hecho**: el enlace abre la contraseña nueva con el código puesto, con la app cerrada y abierta (escenario 3).
- **Commit**: `feat: abrir la app desde el enlace de recuperación`

### T4.3 Prueba en el emulador y validación
- Prueba contra el backend local: pedir el correo, abrir el enlace, escribir el código a mano, cambiar la contraseña, entrar con la nueva y reutilizar el código (CP-14).
- Revisión frente a los ocho escenarios; tests y APK de debug en verde.
- **Commit**: `docs: cerrar la spec de app de recuperación de contraseña`

---

## Resultado de la prueba y la validación (2026-12-10)

Prueba en el emulador contra el backend local, con el correo escrito en el registro del servidor:

| Escenario | Resultado |
|---|---|
| 1. Pedir el correo | Correcto; un correo sin cuenta recibe la misma respuesta (`202`). |
| 2. Correo mal escrito | Correcto: error bajo el campo. |
| 3. Abrir el enlace | Correcto con la app abierta y cerrada; sin código, el campo queda vacío. |
| 4. Cambio correcto (CP-14) | Correcto, con y sin sesión iniciada; se entra con la contraseña nueva. |
| 5. Contraseñas distintas | Correcto: error bajo el campo. |
| 6. Código usado o erróneo | Correcto: aviso y «Pedir otro correo». |
| 7. Sin conexión | Correcto: aviso y se conserva lo escrito. |
| 8. Doble pulsación | Cubierto solo por tests unitarios. |

- 168 tests unitarios, los instrumentados y el APK de debug en verde.
- No se cambia `docs/spec/openapi.yaml` ni specs de otra persona.
- Cada `.env` local necesita `PASSWORD_RESET_URL=cartelera://restablecer-contrasena`.
- La revisión la hizo quien implementó: falta la mirada independiente, que llega con la revisión del PR.
