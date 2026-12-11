import { HttpErrorResponse } from '@angular/common/http';
import { registerLocaleData } from '@angular/common';
import localeEs from '@angular/common/locales/es';
import { LOCALE_ID } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { Observable, of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';
import { Worker } from '../core/api/api-models';
import { AuthService } from '../core/auth/auth-service';
import { MatDialog } from '@angular/material/dialog';
import { MatSnackBar } from '@angular/material/snack-bar';
import { WorkerFormDialog, WorkerFormResult } from './worker-form-dialog';
import { WorkersApi } from './workers-api';
import { WORKERS_MESSAGES, WorkersPage } from './workers-page';

registerLocaleData(localeEs);

const luis: Worker = {
  id: 'w1',
  name: 'Luis Pérez',
  email: 'luis@correo.es',
  isActive: true,
  hasPassword: false,
  createdAt: '2026-12-11T10:00:00Z',
};
const marta: Worker = { ...luis, id: 'w2', name: 'Marta Ruiz', email: 'marta@correo.es', isActive: false, hasPassword: true };

describe('WorkersPage', () => {
  let fixture: ComponentFixture<WorkersPage>;
  let page: HTMLElement;
  let list: ReturnType<typeof vi.fn>;
  let logout: ReturnType<typeof vi.fn>;
  let navigate: ReturnType<typeof vi.spyOn>;
  let dialogResult: WorkerFormResult | undefined;
  let openDialog: ReturnType<typeof vi.fn>;
  let openSnackBar: ReturnType<typeof vi.fn>;

  async function render(firstList: () => Observable<Worker[]>): Promise<void> {
    list = vi.fn(firstList);
    logout = vi.fn(() => of(undefined));
    dialogResult = undefined;
    openDialog = vi.fn(() => ({ afterClosed: () => of(dialogResult) }));
    openSnackBar = vi.fn();
    TestBed.configureTestingModule({
      imports: [WorkersPage],
      providers: [
        provideRouter([]),
        { provide: LOCALE_ID, useValue: 'es' },
        { provide: WorkersApi, useValue: { list } },
        { provide: AuthService, useValue: { logout } },
        { provide: MatDialog, useValue: { open: openDialog } },
        { provide: MatSnackBar, useValue: { open: openSnackBar } },
      ],
    });
    navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    fixture = TestBed.createComponent(WorkersPage);
    page = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
  }

  function button(text: string): HTMLButtonElement {
    const found = [...page.querySelectorAll('button')].find((b) => b.textContent?.trim() === text);
    if (!found) throw new Error(`No hay botón «${text}»`);
    return found;
  }

  it('pinta cada trabajador con su estado', async () => {
    await render(() => of([luis, marta]));
    const rows = [...page.querySelectorAll('tr[mat-row]')].map((row) => row.textContent ?? '');

    expect(rows).toHaveLength(2);
    expect(rows[0]).toContain('Luis Pérez');
    expect(rows[0]).toContain('Activo');
    expect(rows[0]).toContain('Pendiente');
    expect(rows[0]).toContain('11/12/2026');
    expect(rows[1]).toContain('De baja');
    expect(rows[1]).toContain('Puesta');
  });

  it('invita a dar de alta el primero si la lista está vacía', async () => {
    await render(() => of([]));
    expect(page.querySelector('[role=status]')?.textContent?.trim()).toBe(WORKERS_MESSAGES.empty);
  });

  it('muestra el error y vuelve a cargar al reintentar (escenario 11)', async () => {
    await render(() => throwError(() => new HttpErrorResponse({ status: 0 })));
    const alert = page.querySelector('[role=alert]')?.textContent ?? '';
    expect(alert).toContain(WORKERS_MESSAGES.loadFailed);
    expect(alert).toContain(WORKERS_MESSAGES.network);

    list.mockImplementation(() => of([luis]));
    button('Reintentar').click();
    await fixture.whenStable();

    expect(list).toHaveBeenCalledTimes(2);
    expect(page.querySelectorAll('tr[mat-row]')).toHaveLength(1);
  });

  it('muestra la carga mientras llega la lista', async () => {
    await render(() => new Subject<Worker[]>());
    expect(page.querySelector('mat-progress-bar')).not.toBeNull();
  });

  it('cierra sesión y vuelve al inicio sin poder ir atrás (escenario 9)', async () => {
    await render(() => of([luis]));
    button('Cerrar sesión').click();

    expect(logout).toHaveBeenCalledTimes(1);
    expect(navigate).toHaveBeenCalledWith(['/login'], { replaceUrl: true });
  });

  it('tras el alta avisa del correo y recarga la lista (escenario 3)', async () => {
    await render(() => of([]));
    dialogResult = { kind: 'created', worker: luis };
    button('Dar de alta trabajador').click();

    expect(openDialog).toHaveBeenCalledWith(WorkerFormDialog, expect.objectContaining({ data: { worker: null } }));
    expect(openSnackBar.mock.calls[0][0]).toContain('Le hemos enviado un correo');
    expect(list).toHaveBeenCalledTimes(2);
  });

  it('abre la edición del trabajador de la fila y avisa del correo nuevo (escenario 6)', async () => {
    await render(() => of([luis]));
    dialogResult = { kind: 'updated', worker: luis, isNewEmailSent: true };
    button('Editar').click();

    expect(openDialog).toHaveBeenCalledWith(WorkerFormDialog, expect.objectContaining({ data: { worker: luis } }));
    expect(openSnackBar.mock.calls[0][0]).toBe(`${WORKERS_MESSAGES.saved} ${WORKERS_MESSAGES.newEmailSent}`);
  });

  it('si el trabajador ya no existe avisa y recarga (escenario 12)', async () => {
    await render(() => of([luis]));
    dialogResult = { kind: 'not-found' };
    button('Editar').click();

    expect(openSnackBar.mock.calls[0][0]).toBe(WORKERS_MESSAGES.notFound);
    expect(list).toHaveBeenCalledTimes(2);
  });

  it('al cancelar el diálogo no avisa ni recarga', async () => {
    await render(() => of([luis]));
    button('Editar').click();

    expect(openSnackBar).not.toHaveBeenCalled();
    expect(list).toHaveBeenCalledTimes(1);
  });
});
