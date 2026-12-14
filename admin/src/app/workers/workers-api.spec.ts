import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { Worker } from '../core/api/api-models';
import { WorkersApi } from './workers-api';

const luis: Worker = {
  id: '11111111-1111-1111-1111-111111111111',
  name: 'Luis Pérez',
  email: 'luis@correo.es',
  isActive: true,
  hasPassword: false,
  createdAt: '2026-12-11T10:00:00Z',
};
const luisUrl = `/api/v1/admin/workers/${luis.id}`;

describe('WorkersApi', () => {
  let api: WorkersApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    api = TestBed.inject(WorkersApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lista los trabajadores', async () => {
    const result = firstValueFrom(api.list());
    const request = http.expectOne('/api/v1/admin/workers');
    expect(request.request.method).toBe('GET');
    request.flush([luis]);
    expect(await result).toEqual([luis]);
  });

  it('da de alta un trabajador', async () => {
    const result = firstValueFrom(api.create({ name: 'Luis Pérez', email: 'luis@correo.es' }));
    const request = http.expectOne('/api/v1/admin/workers');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ name: 'Luis Pérez', email: 'luis@correo.es' });
    request.flush(luis, { status: 201, statusText: 'Created' });
    expect(await result).toEqual(luis);
  });

  it('consulta un trabajador', async () => {
    const result = firstValueFrom(api.get(luis.id));
    const request = http.expectOne(luisUrl);
    expect(request.request.method).toBe('GET');
    request.flush(luis);
    expect(await result).toEqual(luis);
  });

  it('modifica solo los campos recibidos', async () => {
    const result = firstValueFrom(api.update(luis.id, { isActive: true }));
    const request = http.expectOne(luisUrl);
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ isActive: true });
    request.flush(luis);
    expect(await result).toEqual(luis);
  });

  it('da de baja un trabajador', async () => {
    const result = firstValueFrom(api.deactivate(luis.id));
    const request = http.expectOne(luisUrl);
    expect(request.request.method).toBe('DELETE');
    request.flush(null, { status: 204, statusText: 'No Content' });
    expect(await result).toBeUndefined();
  });

  it('codifica el id en la ruta', () => {
    api.get('a/b').subscribe();
    http.expectOne('/api/v1/admin/workers/a%2Fb').flush(luis);
  });
});
