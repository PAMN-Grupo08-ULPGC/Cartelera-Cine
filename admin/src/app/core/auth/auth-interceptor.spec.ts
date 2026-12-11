import { HttpClient, HttpHeaders, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { MatDialog } from '@angular/material/dialog';
import { firstValueFrom } from 'rxjs';
import { vi } from 'vitest';
import { authInterceptor } from './auth-interceptor';
import { SessionStore } from './session-store';

const unauthorized = { status: 401, statusText: 'Unauthorized' };

describe('authInterceptor', () => {
  let client: HttpClient;
  let http: HttpTestingController;
  let store: SessionStore;
  let navigate: ReturnType<typeof vi.spyOn>;
  let closeAllDialogs: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    localStorage.clear();
    closeAllDialogs = vi.fn();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: MatDialog, useValue: { closeAll: closeAllDialogs } },
      ],
    });
    client = TestBed.inject(HttpClient);
    http = TestBed.inject(HttpTestingController);
    store = TestBed.inject(SessionStore);
    navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    store.save({ token: 'token-admin', user: { id: 'a1', name: 'Admin', email: 'a@cine.es', role: 'ADMIN' } });
  });

  afterEach(() => http.verify());

  it('añade el token solo a las llamadas a la API', () => {
    client.get('/api/v1/admin/workers').subscribe();
    client.get('/assets/logo.svg').subscribe();

    expect(http.expectOne('/api/v1/admin/workers').request.headers.get('Authorization')).toBe(
      'Bearer token-admin',
    );
    expect(http.expectOne('/assets/logo.svg').request.headers.has('Authorization')).toBe(false);
  });

  it('respeta el token que ya trae la petición', () => {
    const headers = new HttpHeaders({ Authorization: 'Bearer otro' });
    client.post('/api/v1/auth/logout', null, { headers }).subscribe();

    expect(http.expectOne('/api/v1/auth/logout').request.headers.get('Authorization')).toBe('Bearer otro');
  });

  it('con un 401 borra la sesión y lleva al inicio de sesión', async () => {
    const result = firstValueFrom(client.get('/api/v1/admin/workers'));
    http.expectOne('/api/v1/admin/workers').flush(null, unauthorized);

    await expect(result).rejects.toMatchObject({ status: 401 });
    expect(store.isLoggedIn()).toBe(false);
    expect(navigate).toHaveBeenCalledWith(['/login'], { queryParams: { caducada: 1 } });
    expect(closeAllDialogs).toHaveBeenCalledTimes(1);
  });

  it('el 401 del inicio de sesión no cuenta como sesión caducada', async () => {
    const result = firstValueFrom(client.post('/api/v1/auth/login', {}));
    http.expectOne('/api/v1/auth/login').flush(null, unauthorized);

    await expect(result).rejects.toMatchObject({ status: 401 });
    expect(store.isLoggedIn()).toBe(true);
    expect(navigate).not.toHaveBeenCalled();
  });
});
