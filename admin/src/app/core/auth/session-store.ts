import { computed, Injectable, signal } from '@angular/core';
import { AuthSession } from '../api/api-models';

export const SESSION_STORAGE_KEY = 'cartelera-admin.session';

/** Sesión del administrador: un signal que se refleja en localStorage. */
@Injectable({ providedIn: 'root' })
export class SessionStore {
  private readonly current = signal<AuthSession | null>(readStoredSession());

  readonly session = this.current.asReadonly();
  readonly isLoggedIn = computed(() => this.current() !== null);

  save(session: AuthSession): void {
    localStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(session));
    this.current.set(session);
  }

  clear(): void {
    localStorage.removeItem(SESSION_STORAGE_KEY);
    this.current.set(null);
  }
}

/** Descarta lo guardado si está roto o no es una sesión de administrador. */
function readStoredSession(): AuthSession | null {
  const stored = localStorage.getItem(SESSION_STORAGE_KEY);
  if (stored === null) return null;
  try {
    const session = JSON.parse(stored) as Partial<AuthSession>;
    if (typeof session.token === 'string' && session.user?.role === 'ADMIN') {
      return session as AuthSession;
    }
  } catch {
    // JSON roto: se trata como si no hubiera sesión.
  }
  localStorage.removeItem(SESSION_STORAGE_KEY);
  return null;
}
