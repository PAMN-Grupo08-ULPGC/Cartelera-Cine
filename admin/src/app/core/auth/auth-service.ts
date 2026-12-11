import { HttpClient, HttpHeaders } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { catchError, map, Observable, of, switchMap, tap } from 'rxjs';
import { API_BASE_URL } from '../api/api-config';
import { AuthSession, LoginRequest } from '../api/api-models';
import { SessionStore } from './session-store';

export type LoginOutcome = 'logged-in' | 'not-admin';

/** Inicio y cierre de sesión del administrador (RF-02, RF-03). */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly sessionStore = inject(SessionStore);

  /** Los errores (credenciales incorrectas, sin red) llegan a quien llama. */
  login(request: LoginRequest): Observable<LoginOutcome> {
    return this.http.post<AuthSession>(`${API_BASE_URL}/auth/login`, request).pipe(
      switchMap((session) => {
        if (session.user.role === 'ADMIN') {
          this.sessionStore.save(session);
          return of<LoginOutcome>('logged-in');
        }
        // Cuenta sin acceso al panel: se cierra en el servidor la sesión recién abierta.
        return this.revoke(session.token).pipe(map((): LoginOutcome => 'not-admin'));
      }),
    );
  }

  /** Olvida la sesión del navegador aunque el servidor no responda. */
  logout(): Observable<void> {
    const token = this.sessionStore.session()?.token;
    const request = token === undefined ? of(undefined) : this.revoke(token);
    // Se borra antes de emitir, para que quien navegue después ya no tenga sesión.
    return request.pipe(tap(() => this.sessionStore.clear()));
  }

  private revoke(token: string): Observable<void> {
    const headers = new HttpHeaders({ Authorization: `Bearer ${token}` });
    return this.http.post<void>(`${API_BASE_URL}/auth/logout`, null, { headers }).pipe(
      map(() => undefined),
      catchError(() => of(undefined)),
    );
  }
}
