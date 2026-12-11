import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { ActivatedRoute, Router } from '@angular/router';
import { isNetworkError, isProblem, PROBLEM_TYPES } from '../core/api/problem';
import { AuthService } from '../core/auth/auth-service';

export const LOGIN_MESSAGES = {
  notAdmin: 'Esta cuenta no tiene acceso al panel.',
  invalidCredentials: 'Correo o contraseña incorrectos.',
  network: 'No se puede conectar con el servidor. Inténtalo de nuevo.',
  unexpected: 'Ha ocurrido un error inesperado.',
  expired: 'Tu sesión ha caducado. Vuelve a iniciar sesión.',
} as const;

/** Inicio de sesión del administrador (escenarios 1, 2 y 10). */
@Component({
  selector: 'app-login-page',
  imports: [
    ReactiveFormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressSpinnerModule,
  ],
  templateUrl: './login-page.html',
  styleUrl: './login-page.css',
})
export class LoginPage {
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly form = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
  });
  protected readonly messages = LOGIN_MESSAGES;
  protected readonly isSubmitting = signal(false);
  protected readonly isPasswordVisible = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly isSessionExpired =
    inject(ActivatedRoute).snapshot.queryParamMap.get('caducada') === '1';

  protected submit(): void {
    if (this.isSubmitting()) return;
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.isSubmitting.set(true);
    this.errorMessage.set(null);
    this.authService.login(this.form.getRawValue()).subscribe({
      next: (outcome) => {
        if (outcome === 'logged-in') {
          void this.router.navigate(['/trabajadores'], { replaceUrl: true });
          return;
        }
        this.fail(LOGIN_MESSAGES.notAdmin);
      },
      error: (error: unknown) => {
        if (isProblem(error, PROBLEM_TYPES.invalidCredentials)) {
          this.form.controls.password.reset();
          this.fail(LOGIN_MESSAGES.invalidCredentials);
        } else {
          this.fail(isNetworkError(error) ? LOGIN_MESSAGES.network : LOGIN_MESSAGES.unexpected);
        }
      },
    });
  }

  private fail(message: string): void {
    this.errorMessage.set(message);
    this.isSubmitting.set(false);
  }
}
