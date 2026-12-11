import { Routes } from '@angular/router';
import { adminGuard, guestGuard } from './core/auth/auth-guards';
import { LoginPage } from './login/login-page';
import { PlaceholderPage } from './placeholder-page';

export const routes: Routes = [
  { path: 'login', component: LoginPage, canActivate: [guestGuard] },
  { path: 'trabajadores', component: PlaceholderPage, canActivate: [adminGuard] },
  { path: '**', redirectTo: 'trabajadores' },
];
