import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { SessionStore } from './session-store';

/** Solo con sesión de administrador; si no, al inicio de sesión. */
export const adminGuard: CanActivateFn = () =>
  inject(SessionStore).isLoggedIn() || inject(Router).createUrlTree(['/login']);

/** Solo sin sesión; con ella, a la lista de trabajadores. */
export const guestGuard: CanActivateFn = () =>
  !inject(SessionStore).isLoggedIn() || inject(Router).createUrlTree(['/trabajadores']);
