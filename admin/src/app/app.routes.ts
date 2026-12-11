import { Routes } from '@angular/router';
import { adminGuard, guestGuard } from './core/auth/auth-guards';

/** Cada página se descarga al visitarla, para que la carga inicial sea pequeña. */
export const routes: Routes = [
  {
    path: 'login',
    loadComponent: () => import('./login/login-page').then((m) => m.LoginPage),
    canActivate: [guestGuard],
  },
  {
    path: 'trabajadores',
    loadComponent: () => import('./workers/workers-page').then((m) => m.WorkersPage),
    canActivate: [adminGuard],
  },
  { path: '**', redirectTo: 'trabajadores' },
];
