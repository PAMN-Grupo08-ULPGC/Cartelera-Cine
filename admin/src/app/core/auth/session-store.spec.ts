import { TestBed } from '@angular/core/testing';
import { AuthSession } from '../api/api-models';
import { SESSION_STORAGE_KEY, SessionStore } from './session-store';

const adminSession: AuthSession = {
  token: 'token-admin',
  user: { id: 'a1', name: 'Admin', email: 'admin@cine.es', role: 'ADMIN' },
};

/** Una instancia nueva equivale a recargar la página. */
function freshStore(): SessionStore {
  TestBed.resetTestingModule();
  return TestBed.inject(SessionStore);
}

describe('SessionStore', () => {
  beforeEach(() => localStorage.clear());

  it('empieza sin sesión', () => {
    expect(freshStore().isLoggedIn()).toBe(false);
  });

  it('guarda la sesión y la recupera al recargar', () => {
    freshStore().save(adminSession);
    const reloaded = freshStore();
    expect(reloaded.isLoggedIn()).toBe(true);
    expect(reloaded.session()).toEqual(adminSession);
  });

  it('borra la sesión', () => {
    const store = freshStore();
    store.save(adminSession);
    store.clear();
    expect(store.isLoggedIn()).toBe(false);
    expect(localStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();
  });

  it('descarta un JSON roto o una sesión que no es de administrador', () => {
    localStorage.setItem(SESSION_STORAGE_KEY, '{roto');
    expect(freshStore().isLoggedIn()).toBe(false);

    const worker = { ...adminSession, user: { ...adminSession.user, role: 'WORKER' } };
    localStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(worker));
    expect(freshStore().isLoggedIn()).toBe(false);
    expect(localStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();
  });
});
