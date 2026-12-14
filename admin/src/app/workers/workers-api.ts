import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';
import { API_BASE_URL } from '../core/api/api-config';
import { CreateWorkerRequest, UpdateWorkerRequest, Worker } from '../core/api/api-models';

/** Llamadas de /admin/workers (RF-16). El token lo añade el interceptor. */
@Injectable({ providedIn: 'root' })
export class WorkersApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${API_BASE_URL}/admin/workers`;

  list(): Observable<Worker[]> {
    return this.http.get<Worker[]>(this.baseUrl);
  }

  create(request: CreateWorkerRequest): Observable<Worker> {
    return this.http.post<Worker>(this.baseUrl, request);
  }

  get(workerId: string): Observable<Worker> {
    return this.http.get<Worker>(this.workerUrl(workerId));
  }

  /** Solo se envían los campos de changes. */
  update(workerId: string, changes: UpdateWorkerRequest): Observable<Worker> {
    return this.http.patch<Worker>(this.workerUrl(workerId), changes);
  }

  deactivate(workerId: string): Observable<void> {
    return this.http.delete<unknown>(this.workerUrl(workerId)).pipe(map(() => undefined));
  }

  private workerUrl(workerId: string): string {
    return `${this.baseUrl}/${encodeURIComponent(workerId)}`;
  }
}
