import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { vi } from 'vitest';
import { Worker } from '../core/api/api-models';
import { DeactivateDialog } from './deactivate-dialog';

const luis: Worker = {
  id: 'w1',
  name: 'Luis Pérez',
  email: 'luis@correo.es',
  isActive: true,
  hasPassword: true,
  createdAt: '2026-12-11T10:00:00Z',
};

describe('DeactivateDialog', () => {
  async function render(): Promise<{ page: HTMLElement; close: ReturnType<typeof vi.fn> }> {
    const close = vi.fn();
    TestBed.configureTestingModule({
      imports: [DeactivateDialog],
      providers: [
        { provide: MatDialogRef, useValue: { close } },
        { provide: MAT_DIALOG_DATA, useValue: { worker: luis } },
      ],
    });
    const fixture = TestBed.createComponent(DeactivateDialog);
    await fixture.whenStable();
    return { page: fixture.nativeElement as HTMLElement, close };
  }

  function button(page: HTMLElement, text: string): HTMLButtonElement {
    return [...page.querySelectorAll('button')].find((b) => b.textContent?.trim() === text)!;
  }

  it('nombra al trabajador y avisa de que no podrá iniciar sesión', async () => {
    const { page } = await render();
    expect(page.textContent).toContain('¿Dar de baja a Luis Pérez? No podrá iniciar sesión desde este momento.');
  });

  it('se cierra con true al confirmar y con false al cancelar', async () => {
    const { page, close } = await render();
    button(page, 'Dar de baja').click();
    button(page, 'Cancelar').click();

    expect(close.mock.calls.map((call) => call[0])).toEqual([true, false]);
  });
});
