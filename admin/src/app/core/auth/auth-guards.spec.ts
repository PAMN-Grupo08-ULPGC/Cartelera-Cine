import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  CanActivateFn,
  provideRouter,
  RouterStateSnapshot,
  UrlTree,
} from '@angular/router';
import { adminGuard, guestGuard } from './auth-guards';
import { SessionStore } from './session-store';

function runGuard(guard: CanActivateFn): unknown {
  return TestBed.runInInjectionContext(() =>
    guard({} as ActivatedRouteSnapshot, {} as RouterStateSnapshot),
  );
}

function redirectOf(result: unknown): string {
  return result instanceof UrlTree ? result.toString() : 'sin redirección';
}

describe('guardas del panel', () => {
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
  });

  it('sin sesión: la lista lleva al inicio de sesión y el inicio de sesión se abre', () => {
    expect(redirectOf(runGuard(adminGuard))).toBe('/login');
    expect(runGuard(guestGuard)).toBe(true);
  });

  it('con sesión: la lista se abre y el inicio de sesión lleva a la lista', () => {
    TestBed.inject(SessionStore).save({
      token: 'token-admin',
      user: { id: 'a1', name: 'Admin', email: 'a@cine.es', role: 'ADMIN' },
    });
    expect(runGuard(adminGuard)).toBe(true);
    expect(redirectOf(runGuard(guestGuard))).toBe('/trabajadores');
  });
});
