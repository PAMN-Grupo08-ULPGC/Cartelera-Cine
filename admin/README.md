# Panel de administración

Panel web en Angular para que el administrador gestione las cuentas de los trabajadores (HU-02, RF-16). Usa la API del backend descrita en `docs/spec/openapi.yaml`.

## Requisitos

- Node 24 y npm.
- El backend en local, en `http://localhost:8080` (ver `backend/`).

## Comandos

Desde esta carpeta:

```powershell
npm ci
npx ng serve
```

El panel queda en `http://localhost:4200`. El servidor de desarrollo reenvía `/api` al backend (`proxy.conf.json`), así que el navegador no necesita CORS.

```powershell
npx ng test --watch=false
npx ng build
```
