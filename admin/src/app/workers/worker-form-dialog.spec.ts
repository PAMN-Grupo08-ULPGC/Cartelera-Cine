import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { Subject } from 'rxjs';
import { vi } from 'vitest';
import { Worker } from '../core/api/api-models';
import { PROBLEM_TYPES } from '../core/api/problem';
import { WorkerFormDialog } from './worker-form-dialog';
import { WorkersApi } from './workers-api';

const luis: Worker = {
  id: 'w1',
  name: 'Luis Pérez',
  email: 'luis@correo.es',
  isActive: true,
  hasPassword: false,
  createdAt: '2026-12-11T10:00:00Z',
};

function problem(status: number, type: string, errors?: { field: string; message: string }[]) {
  return new HttpErrorResponse({ status, error: { type, title: 'x', status, errors } });
}

describe('WorkerFormDialog', () => {
  let fixture: ComponentFixture<WorkerFormDialog>;
  let page: HTMLElement;
  let response: Subject<Worker>;
  let create: ReturnType<typeof vi.fn>;
  let update: ReturnType<typeof vi.fn>;
  let close: ReturnType<typeof vi.fn>;

  async function render(worker: Worker | null): Promise<void> {
    response = new Subject<Worker>();
    create = vi.fn(() => response);
    update = vi.fn(() => response);
    close = vi.fn();
    TestBed.configureTestingModule({
      imports: [WorkerFormDialog],
      providers: [
        { provide: WorkersApi, useValue: { create, update } },
        { provide: MatDialogRef, useValue: { close } },
        { provide: MAT_DIALOG_DATA, useValue: { worker } },
      ],
    });
    fixture = TestBed.createComponent(WorkerFormDialog);
    page = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
  }

  function type(name: 'name' | 'email', value: string): void {
    const input = page.querySelector<HTMLInputElement>(`input[formcontrolname=${name}]`)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  }

  async function submit(): Promise<void> {
    page.querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
  }

  async function settle(): Promise<void> {
    await fixture.whenStable();
  }

  it('da de alta con los datos sin espacios alrededor (escenario 3)', async () => {
    await render(null);
    type('name', '  Luis Pérez ');
    type('email', ' luis@correo.es ');
    await submit();

    expect(create).toHaveBeenCalledWith({ name: 'Luis Pérez', email: 'luis@correo.es' });
    response.next(luis);
    expect(close).toHaveBeenCalledWith({ kind: 'created', worker: luis });
  });

  it('marca el correo ya registrado y conserva lo escrito (escenario 4)', async () => {
    await render(null);
    type('name', 'Luis Pérez');
    type('email', 'luis@correo.es');
    await submit();
    response.error(problem(409, PROBLEM_TYPES.emailAlreadyRegistered, [{ field: 'email', message: 'taken' }]));
    await settle();

    expect(page.textContent).toContain('Este correo ya está registrado.');
    expect(page.querySelector<HTMLInputElement>('input[formcontrolname=name]')!.value).toBe('Luis Pérez');
    expect(close).not.toHaveBeenCalled();
  });

  it('no envía nada con el nombre en blanco o un correo mal escrito (escenario 5)', async () => {
    await render(null);
    type('name', '   ');
    type('email', 'no-es-un-correo');
    await submit();

    expect(create).not.toHaveBeenCalled();
    expect(page.textContent).toContain('Escribe el nombre.');
    expect(page.textContent).toContain('El correo no tiene un formato válido.');
  });

  it('modifica solo lo que cambia y avisa del correo nuevo (escenario 6)', async () => {
    await render(luis);
    type('name', 'Luis Pérez Gil');
    type('email', 'luis.perez@correo.es');
    await submit();

    expect(update).toHaveBeenCalledWith('w1', { name: 'Luis Pérez Gil', email: 'luis.perez@correo.es' });
    response.next(luis);
    expect(close).toHaveBeenCalledWith({ kind: 'updated', worker: luis, isNewEmailSent: true });
  });

  it('no avisa de correo nuevo si el trabajador ya tiene contraseña', async () => {
    await render({ ...luis, hasPassword: true });
    type('email', 'luis.perez@correo.es');
    await submit();
    response.next(luis);

    expect(close).toHaveBeenCalledWith({ kind: 'updated', worker: luis, isNewEmailSent: false });
  });

  it('sin cambios, o con el mismo correo en mayúsculas, se cierra sin enviar nada', async () => {
    await render(luis);
    type('email', 'LUIS@correo.es');
    await submit();

    expect(update).not.toHaveBeenCalled();
    expect(close).toHaveBeenCalledWith();
  });

  it('se cierra con «ya no existe» si el servidor no encuentra al trabajador (escenario 12)', async () => {
    await render(luis);
    type('name', 'Otro nombre');
    await submit();
    response.error(problem(404, PROBLEM_TYPES.notFound));

    expect(close).toHaveBeenCalledWith({ kind: 'not-found' });
  });

  it('sin conexión avisa y deja reintentar', async () => {
    await render(null);
    type('name', 'Luis Pérez');
    type('email', 'luis@correo.es');
    await submit();
    response.error(new HttpErrorResponse({ status: 0 }));
    await settle();

    expect(page.querySelector('[role=alert]')?.textContent).toContain('No se puede conectar');
    expect(page.querySelector<HTMLButtonElement>('button[type=submit]')!.disabled).toBe(false);
  });

  it('envía una sola petición aunque se pulse dos veces', async () => {
    await render(null);
    type('name', 'Luis Pérez');
    type('email', 'luis@correo.es');
    await submit();
    await submit();

    expect(create).toHaveBeenCalledTimes(1);
  });
});
