import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { Subject } from 'rxjs';
import { vi } from 'vitest';
import { PROBLEM_TYPES } from '../core/api/problem';
import { AuthService, LoginOutcome } from '../core/auth/auth-service';
import { LOGIN_MESSAGES, LoginPage } from './login-page';

describe('LoginPage', () => {
  let fixture: ComponentFixture<LoginPage>;
  let page: HTMLElement;
  let loginResult: Subject<LoginOutcome>;
  let login: ReturnType<typeof vi.fn>;
  let navigate: ReturnType<typeof vi.spyOn>;

  async function render(queryParams: Record<string, string> = {}): Promise<void> {
    loginResult = new Subject<LoginOutcome>();
    login = vi.fn(() => loginResult);
    TestBed.configureTestingModule({
      imports: [LoginPage],
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: { login } },
        { provide: ActivatedRoute, useValue: { snapshot: { queryParamMap: convertToParamMap(queryParams) } } },
      ],
    });
    navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    fixture = TestBed.createComponent(LoginPage);
    page = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
  }

  function type(selector: string, value: string): void {
    const input = page.querySelector<HTMLInputElement>(selector)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  }

  async function submit(): Promise<void> {
    page.querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
  }

  async function fillAndSubmit(): Promise<void> {
    type('input[type=email]', 'admin@cine.es');
    type('input[type=password]', 'secreta123');
    await submit();
  }

  const alertText = () => page.querySelector('[role=alert]')?.textContent?.trim();

  it('no envía nada con el formulario vacío o un correo mal escrito', async () => {
    await render();
    await submit();
    type('input[type=email]', 'no-es-un-correo');
    await submit();

    expect(login).not.toHaveBeenCalled();
    expect(page.textContent).toContain('El correo no tiene un formato válido.');
  });

  it('entra y va a la lista de trabajadores (escenario 1)', async () => {
    await render();
    await fillAndSubmit();
    expect(login).toHaveBeenCalledWith({ email: 'admin@cine.es', password: 'secreta123' });

    loginResult.next('logged-in');
    expect(navigate).toHaveBeenCalledWith(['/trabajadores'], { replaceUrl: true });
  });

  it('avisa de credenciales incorrectas y borra la contraseña (escenario 2)', async () => {
    await render();
    await fillAndSubmit();
    const problem = { type: PROBLEM_TYPES.invalidCredentials, title: 'Invalid', status: 401 };
    loginResult.error(new HttpErrorResponse({ status: 401, error: problem }));
    await fixture.whenStable();

    expect(alertText()).toBe(LOGIN_MESSAGES.invalidCredentials);
    expect(page.querySelector<HTMLInputElement>('input[type=password]')!.value).toBe('');
    expect(page.querySelector<HTMLInputElement>('input[type=email]')!.value).toBe('admin@cine.es');
  });

  it('avisa de que la cuenta no tiene acceso (escenario 2)', async () => {
    await render();
    await fillAndSubmit();
    loginResult.next('not-admin');
    await fixture.whenStable();

    expect(alertText()).toBe(LOGIN_MESSAGES.notAdmin);
    expect(navigate).not.toHaveBeenCalled();
  });

  it('avisa si no hay conexión', async () => {
    await render();
    await fillAndSubmit();
    loginResult.error(new HttpErrorResponse({ status: 0 }));
    await fixture.whenStable();

    expect(alertText()).toBe(LOGIN_MESSAGES.network);
  });

  it('muestra el aviso de sesión caducada', async () => {
    await render({ caducada: '1' });
    expect(page.querySelector('[role=status]')?.textContent?.trim()).toBe(LOGIN_MESSAGES.expired);
  });

  it('muestra y oculta la contraseña', async () => {
    await render();
    const toggle = page.querySelector<HTMLButtonElement>('button[aria-pressed]')!;
    toggle.click();
    await fixture.whenStable();

    expect(page.querySelector<HTMLInputElement>('#login-password')!.type).toBe('text');
    expect(toggle.getAttribute('aria-label')).toBe('Ocultar la contraseña');
    toggle.click();
    await fixture.whenStable();
    expect(page.querySelector<HTMLInputElement>('#login-password')!.type).toBe('password');
  });

  it('envía una sola petición aunque se pulse dos veces', async () => {
    await render();
    await fillAndSubmit();
    await submit();

    expect(login).toHaveBeenCalledTimes(1);
    expect(page.querySelector<HTMLButtonElement>('button[type=submit]')!.disabled).toBe(true);
  });
});
