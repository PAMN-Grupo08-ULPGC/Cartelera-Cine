import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { Observable } from 'rxjs';
import { UpdateWorkerRequest, Worker } from '../core/api/api-models';
import { fieldErrors, isNetworkError, isProblem, PROBLEM_TYPES } from '../core/api/problem';
import { WorkersApi } from './workers-api';

export const NAME_MAX_LENGTH = 100;
export const EMAIL_MAX_LENGTH = 254;

export interface WorkerFormData {
  /** null para dar de alta; el trabajador para editarlo. */
  worker: Worker | null;
}

export type WorkerFormResult =
  | { kind: 'created'; worker: Worker }
  | { kind: 'updated'; worker: Worker; isNewEmailSent: boolean }
  | { kind: 'not-found' };

/** Alta y edición de un trabajador (escenarios 3 a 6 y 12). Sin cambios se cierra sin resultado. */
@Component({
  selector: 'app-worker-form-dialog',
  imports: [
    ReactiveFormsModule,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
  ],
  templateUrl: './worker-form-dialog.html',
  styles: `
    .worker-form { display: flex; flex-direction: column; }
    .worker-form__intro { margin: 0 0 16px; color: var(--mat-sys-on-surface-variant); }
    .worker-form__error {
      margin: 0 0 16px;
      padding: 12px;
      border-radius: 12px;
      background: var(--mat-sys-error-container);
      color: var(--mat-sys-on-error-container);
    }
  `,
})
export class WorkerFormDialog {
  private readonly workersApi = inject(WorkersApi);
  private readonly dialogRef = inject<MatDialogRef<WorkerFormDialog, WorkerFormResult>>(MatDialogRef);
  protected readonly worker = inject<WorkerFormData>(MAT_DIALOG_DATA).worker;

  protected readonly nameMaxLength = NAME_MAX_LENGTH;
  protected readonly emailMaxLength = EMAIL_MAX_LENGTH;
  protected readonly form = inject(NonNullableFormBuilder).group({
    name: [this.worker?.name ?? '', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(NAME_MAX_LENGTH)]],
    email: [this.worker?.email ?? '', [Validators.required, Validators.email, Validators.maxLength(EMAIL_MAX_LENGTH)]],
  });
  protected readonly isSubmitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);

  protected submit(): void {
    if (this.isSubmitting()) return;
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const name = this.form.controls.name.value.trim();
    const email = this.form.controls.email.value.trim();
    if (this.worker === null) {
      this.send(this.workersApi.create({ name, email }), (worker) => ({ kind: 'created', worker }));
      return;
    }
    const changes = changedFields(this.worker, name, email);
    if (Object.keys(changes).length === 0) {
      this.dialogRef.close();
      return;
    }
    const isNewEmailSent = changes.email !== undefined && this.worker.isActive && !this.worker.hasPassword;
    this.send(this.workersApi.update(this.worker.id, changes), (worker) => ({ kind: 'updated', worker, isNewEmailSent }));
  }

  private send(request: Observable<Worker>, toResult: (worker: Worker) => WorkerFormResult): void {
    this.isSubmitting.set(true);
    this.errorMessage.set(null);
    request.subscribe({
      next: (worker) => this.dialogRef.close(toResult(worker)),
      error: (error: unknown) => {
        this.isSubmitting.set(false);
        if (isProblem(error, PROBLEM_TYPES.notFound)) {
          this.dialogRef.close({ kind: 'not-found' });
        } else if (isProblem(error, PROBLEM_TYPES.emailAlreadyRegistered)) {
          this.form.controls.email.setErrors({ taken: true });
        } else if (isProblem(error, PROBLEM_TYPES.validationFailed)) {
          this.markServerErrors(error);
        } else {
          this.errorMessage.set(
            isNetworkError(error)
              ? 'No se puede conectar con el servidor. Inténtalo de nuevo.'
              : 'Ha ocurrido un error inesperado. Inténtalo de nuevo.',
          );
        }
      },
    });
  }

  private markServerErrors(error: unknown): void {
    const errors = fieldErrors(error);
    for (const field of ['name', 'email'] as const) {
      if (errors[field] !== undefined) this.form.controls[field].setErrors({ server: true });
    }
    this.form.markAllAsTouched();
  }
}

/** Solo lo que ha cambiado; el correo se compara sin distinguir mayúsculas. */
function changedFields(worker: Worker, name: string, email: string): UpdateWorkerRequest {
  const changes: UpdateWorkerRequest = {};
  if (name !== worker.name) changes.name = name;
  if (email.toLowerCase() !== worker.email.toLowerCase()) changes.email = email;
  return changes;
}
