import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTableModule } from '@angular/material/table';
import { MatToolbarModule } from '@angular/material/toolbar';
import { Router } from '@angular/router';
import { Worker } from '../core/api/api-models';
import { Observable } from 'rxjs';
import { isNetworkError, isProblem, PROBLEM_TYPES } from '../core/api/problem';
import { AuthService } from '../core/auth/auth-service';
import { DeactivateDialog, DeactivateDialogData } from './deactivate-dialog';
import { WorkerFormData, WorkerFormDialog, WorkerFormResult } from './worker-form-dialog';
import { WorkersApi } from './workers-api';

export const WORKERS_MESSAGES = {
  loadFailed: 'No se ha podido cargar la lista de trabajadores.',
  network: 'No se puede conectar con el servidor.',
  empty: 'Todavía no hay trabajadores. Da de alta el primero.',
  saved: 'Cambios guardados.',
  newEmailSent: 'Hemos enviado un correo nuevo a la dirección nueva.',
  notFound: 'Ese trabajador ya no existe.',
  actionFailed: 'No se ha podido completar la operación. Inténtalo de nuevo.',
} as const;

const SNACKBAR_DURATION_MS = 6000;

type PageStatus = 'loading' | 'error' | 'ready';

export function formResultMessage(result: WorkerFormResult): string {
  switch (result.kind) {
    case 'created':
      return `Se ha dado de alta a ${result.worker.name}. Le hemos enviado un correo para que ponga su contraseña.`;
    case 'updated':
      return result.isNewEmailSent
        ? `${WORKERS_MESSAGES.saved} ${WORKERS_MESSAGES.newEmailSent}`
        : WORKERS_MESSAGES.saved;
    case 'not-found':
      return WORKERS_MESSAGES.notFound;
  }
}

/** Lista de trabajadores del panel (RF-16). */
@Component({
  selector: 'app-workers-page',
  imports: [DatePipe, MatButtonModule, MatProgressBarModule, MatTableModule, MatToolbarModule],
  templateUrl: './workers-page.html',
  styleUrl: './workers-page.css',
})
export class WorkersPage implements OnInit {
  private readonly workersApi = inject(WorkersApi);
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);
  private readonly dialog = inject(MatDialog);
  private readonly snackBar = inject(MatSnackBar);

  protected readonly messages = WORKERS_MESSAGES;
  protected readonly columns = ['name', 'email', 'status', 'password', 'createdAt', 'actions'];
  protected readonly workers = signal<Worker[]>([]);
  protected readonly status = signal<PageStatus>('loading');
  protected readonly errorDetail = signal<string | null>(null);
  protected readonly isLoggingOut = signal(false);
  /** Fila con una baja o reactivación en curso; sus botones se desactivan. */
  protected readonly busyWorkerId = signal<string | null>(null);

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.status.set('loading');
    this.workersApi.list().subscribe({
      next: (workers) => {
        this.workers.set(workers);
        this.status.set('ready');
      },
      error: (error: unknown) => {
        this.errorDetail.set(isNetworkError(error) ? WORKERS_MESSAGES.network : null);
        this.status.set('error');
      },
    });
  }

  /** Abre el alta (sin trabajador) o la edición, y al cerrar avisa y recarga. */
  protected openForm(worker: Worker | null): void {
    const data: WorkerFormData = { worker };
    this.dialog
      .open<WorkerFormDialog, WorkerFormData, WorkerFormResult>(WorkerFormDialog, { data, width: '480px' })
      .afterClosed()
      .subscribe((result) => {
        if (result === undefined) return;
        this.notify(formResultMessage(result));
        this.load();
      });
  }

  /** Baja con confirmación (escenario 7). */
  protected confirmDeactivate(worker: Worker): void {
    const data: DeactivateDialogData = { worker };
    this.dialog
      .open<DeactivateDialog, DeactivateDialogData, boolean>(DeactivateDialog, { data })
      .afterClosed()
      .subscribe((isConfirmed) => {
        if (isConfirmed !== true) return;
        this.runRowAction(worker, this.workersApi.deactivate(worker.id), `${worker.name} ya no puede iniciar sesión.`);
      });
  }

  /** Reactivación sin confirmación, porque no quita acceso a nadie (escenario 8). */
  protected reactivate(worker: Worker): void {
    this.runRowAction(worker, this.workersApi.update(worker.id, { isActive: true }), `${worker.name} vuelve a estar activo.`);
  }

  private runRowAction(worker: Worker, request: Observable<unknown>, successMessage: string): void {
    if (this.busyWorkerId() !== null) return;
    this.busyWorkerId.set(worker.id);
    request.subscribe({
      next: () => {
        this.busyWorkerId.set(null);
        this.notify(successMessage);
        this.load();
      },
      error: (error: unknown) => {
        this.busyWorkerId.set(null);
        if (isProblem(error, PROBLEM_TYPES.notFound)) {
          this.notify(WORKERS_MESSAGES.notFound);
          this.load();
        } else {
          this.notify(WORKERS_MESSAGES.actionFailed);
        }
      },
    });
  }

  private notify(message: string): void {
    this.snackBar.open(message, 'Cerrar', { duration: SNACKBAR_DURATION_MS });
  }

  protected logout(): void {
    if (this.isLoggingOut()) return;
    this.isLoggingOut.set(true);
    this.authService.logout().subscribe(() => {
      void this.router.navigate(['/login'], { replaceUrl: true });
    });
  }
}
