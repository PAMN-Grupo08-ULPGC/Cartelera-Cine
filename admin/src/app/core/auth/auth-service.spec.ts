import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { AuthSession } from '../api/api-models';
import { PROBLEM_TYPES } from '../api/problem';
import { AuthService } from './auth-service';
import { SessionStore } from './session-store';

const credentials = { email: 'admin@cine.es', password: 'secreta123' };

function sessionWithRole(role: AuthSession['user']['role']): AuthSession {
  return { token: `token-${role}`, user: { id: 'u1', name: 'Ana', email: credentials.email, role } };
}

describe('AuthService', () => {
  let service: AuthService;
  let store: SessionStore;
  let http: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(AuthService);
    store = TestBed.inject(SessionStore);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('guarda la sesión de un administrador', async () => {
    const outcome = firstValueFrom(service.login(credentials));
    const request = http.expectOne('/api/v1/auth/login');
    expect(request.request.body).toEqual(credentials);
    request.flush(sessionWithRole('ADMIN'));

    expect(await outcome).toBe('logged-in');
    expect(store.session()?.token).toBe('token-ADMIN');
  });

  it('pasa el error de credenciales incorrectas a quien llama', async () => {
    const outcome = firstValueFrom(service.login(credentials));
    http.expectOne('/api/v1/auth/login').flush(
      { type: PROBLEM_TYPES.invalidCredentials, title: 'Invalid credentials', status: 401 },
      { status: 401, statusText: 'Unauthorized' },
    );

    await expect(outcome).rejects.toMatchObject({ status: 401 });
    expect(store.isLoggedIn()).toBe(false);
  });

  it('cierra en el servidor la sesión de una cuenta sin acceso', async () => {
    const outcome = firstValueFrom(service.login(credentials));
    http.expectOne('/api/v1/auth/login').flush(sessionWithRole('WORKER'));
    const logout = http.expectOne('/api/v1/auth/logout');
    expect(logout.request.headers.get('Authorization')).toBe('Bearer token-WORKER');
    logout.flush(null, { status: 204, statusText: 'No Content' });

    expect(await outcome).toBe('not-admin');
    expect(store.isLoggedIn()).toBe(false);
  });

  it('olvida la sesión al cerrarla aunque no haya conexión', async () => {
    store.save(sessionWithRole('ADMIN'));
    const done = firstValueFrom(service.logout());
    const logout = http.expectOne('/api/v1/auth/logout');
    expect(logout.request.headers.get('Authorization')).toBe('Bearer token-ADMIN');
    logout.error(new ProgressEvent('error'));

    await done;
    expect(store.isLoggedIn()).toBe(false);
  });
});
