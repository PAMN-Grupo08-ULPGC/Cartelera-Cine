# Despliegue con capa gratuita

Cómo publicar el sistema para la demo sin pagar nada (ADR-027):

| Pieza | Servicio | Fichero del repositorio |
| :--- | :--- | :--- |
| Base de datos PostgreSQL | [Neon](https://neon.tech) | — |
| Backend Ktor | [Render](https://render.com) (Web Service con Docker) | `backend/Dockerfile`, `render.yaml` |
| Panel de administración Angular | [Netlify](https://www.netlify.com) | `netlify.toml` |
| App Android | APK instalado en el móvil | `local.properties` (no se sube) |

Las tres webs permiten entrar con la cuenta de GitHub y no piden tarjeta. Hay que seguir este
orden, porque cada pieza necesita la dirección de la anterior.

## 1. Base de datos en Neon

1. Crea un proyecto en Neon (por ejemplo, `cartelera`) en la región **AWS Europe Central 1
   (Frankfurt)**, la misma que el backend en Render.
2. En **Connect**, desactiva *Connection pooling* para ver la conexión directa y apunta el host
   (`ep-....eu-central-1.aws.neon.tech`), la base de datos (`neondb`), el usuario y la contraseña.
3. Con eso, la URL para el backend es:
   `jdbc:postgresql://<host>/neondb?sslmode=require`
   Tiene que empezar por `jdbc:`: la cadena `postgresql://...` que muestra Neon no sirve tal cual.

No hace falta crear tablas: el backend las crea con Flyway al arrancar.

## 2. Backend en Render

1. En Render: **New → Blueprint**, elige el repositorio y la rama que quieras publicar
   (`develop` mientras no haya versión en `main`). Render lee `render.yaml` y crea el servicio
   `cartelera-cine-api` con Docker en el plan gratuito.
2. Rellena las variables que pide:
   - `DB_URL`, `DB_USER` y `DB_PASSWORD`: los datos de Neon del paso anterior.
   - `ADMIN_EMAIL` y `ADMIN_PASSWORD`: la cuenta de administrador del panel. Usa una contraseña
     de verdad (al menos 8 caracteres), no la de `.env.example`.
   - `QR_SECRET` la genera Render.
3. Cuando termine de desplegar, comprueba `https://cartelera-cine-api.onrender.com/api/v1/health`:
   debe responder `{"status":"UP"}`. Si Render ha dado otra dirección al servicio, apúntala:
   hará falta en los pasos 3 y 4.

`SEED_DATA_ENABLED` está a `true` para tener cines, películas, sesiones y las cuentas de prueba
(`cliente@cartelera.test` / `cliente-de-prueba` y `trabajador@cartelera.test` /
`trabajador-de-prueba`). Es un entorno de demostración, no de producción.

**Correo.** El plan gratuito de Render no permite enviar correo por SMTP, así que no se configuran
`GMAIL_ADDRESS` ni `GMAIL_APP_PASSWORD`: los correos (recuperación de contraseña y alta de
trabajadores) se escriben en los *Logs* del servicio, y desde ahí se puede copiar el código.

## 3. Panel de administración en Netlify

1. Si en el paso 2 la dirección del backend no es `cartelera-cine-api.onrender.com`, cámbiala en
   `netlify.toml` antes de seguir.
2. En Netlify: **Add new project → Import an existing project**, elige el repositorio y la misma
   rama. Netlify lee `netlify.toml` (carpeta `admin`, comando de build y carpeta de salida), así
   que no hay que cambiar nada.
3. Abre la dirección que da Netlify (`https://<nombre>.netlify.app`) y entra con
   `ADMIN_EMAIL` / `ADMIN_PASSWORD`.

El panel llama a `/api/v1` con una ruta relativa y Netlify la reenvía al backend, así que el
navegador solo ve un dominio y el backend no necesita CORS.

## 4. App Android

1. En `local.properties` (no se sube al repositorio):
   `api.baseUrl=https://cartelera-cine-api.onrender.com/api/v1/`
2. Genera el APK: `./gradlew :app:assembleDebug`. Queda en
   `app/build/outputs/apk/debug/app-debug.apk`.
3. Instálalo en el móvil: por cable con `./gradlew :app:installDebug`, o pasando el APK al móvil y
   abriéndolo (hay que permitir instalar aplicaciones de origen desconocido).

Como va por HTTPS, funciona con wifi o con datos, sin cable ni `adb reverse`.

## Antes de la demo

- **Despertar el backend.** En el plan gratuito, Render lo duerme tras unos 15 minutos sin uso y
  tarda alrededor de un minuto en volver. Abre `/api/v1/health` un par de minutos antes.
- **Neon** también suspende la base de datos sin uso; la primera petición la despierta en un
  segundo.
- **Validación de entradas.** Un QR solo se valida desde 30 minutos antes de su sesión, y las
  sesiones de prueba son a las 16:00, 19:00 y 22:00.
- Los límites de las capas gratuitas cambian: revísalos en la web de cada servicio.
