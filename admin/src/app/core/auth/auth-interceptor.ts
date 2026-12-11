import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { MatDialog } from '@angular/material/dialog';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { API_BASE_URL } from '../api/api-config';
import { SessionStore } from './session-store';

/** Rutas cuyo 401 no significa «sesión caducada». */
const ROUTES_WITHOUT_SESSION = [`${API_BASE_URL}/auth/login`, `${API_BASE_URL}/auth/logout`];

/** Añade el token a las llamadas a la API y trata la sesión caducada (escenario 10). */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  if (!request.url.startsWith(API_BASE_URL)) return next(request);

  const sessionStore = inject(SessionStore);
  const router = inject(Router);
  const dialog = inject(MatDialog);
  const token = sessionStore.session()?.token;
  const withToken =
    token !== undefined && !request.headers.has('Authorization')
      ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
      : request;

  return next(withToken).pipe(
    catchError((error: unknown) => {
      const isExpiredSession =
        error instanceof HttpErrorResponse &&
        error.status === 401 &&
        !ROUTES_WITHOUT_SESSION.includes(request.url);
      if (isExpiredSession) {
        sessionStore.clear();
        // Un diálogo abierto no se cierra solo al navegar: se quedaría sobre el inicio de sesión.
        dialog.closeAll();
        void router.navigate(['/login'], { queryParams: { caducada: 1 } });
      }
      return throwError(() => error);
    }),
  );
};
