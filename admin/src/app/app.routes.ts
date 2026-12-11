import { Routes } from '@angular/router';
import { adminGuard, guestGuard } from './core/auth/auth-guards';
import { PlaceholderPage } from './placeholder-page';

export const routes: Routes = [
  { path: 'login', component: PlaceholderPage, canActivate: [guestGuard] },
  { path: 'trabajadores', component: PlaceholderPage, canActivate: [adminGuard] },
  { path: '**', redirectTo: 'trabajadores' },
];
