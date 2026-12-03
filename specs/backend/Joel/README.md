# Specs de backend de Joel

Aquí van las specs de backend que trabaje Joel. Cada una en su carpeta `NNN-nombre/`, con `spec.md`, `plan.md` y `tasks.md`.

| Spec | Qué cubre | Estado |
| :--- | :--- | :--- |
| [`001-infraestructura-base/`](001-infraestructura-base/) | Base técnica del backend: configuración, base de datos, errores, validación, contraseñas, sesiones, autorización por rol, administrador inicial, `/health` y registro de peticiones (RNF-01, 03, 04, 05, 07 y 10; issue #58) | Validada; pendiente de fusionar sus PR en `develop` |
| [`002-registro-e-inicio-de-sesion/`](002-registro-e-inicio-de-sesion/) | Registro de clientes, inicio y cierre de sesión y perfil: `/auth/register`, `/auth/login`, `/auth/logout` y `/me` (HU-01, HU-03; issues #12 y #14) | Implementada; pendiente de validar y de fusionar |

Siguientes, según el reparto: reserva de asientos y pago (HU-06, HU-07), recuperación de contraseña (HU-12) y la parte de backend del panel de administración (HU-02).
