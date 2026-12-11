import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { MatToolbarModule } from '@angular/material/toolbar';
import { Router } from '@angular/router';
import { Worker } from '../core/api/api-models';
import { isNetworkError } from '../core/api/problem';
import { AuthService } from '../core/auth/auth-service';
import { WorkersApi } from './workers-api';

export const WORKERS_MESSAGES = {
  loadFailed: 'No se ha podido cargar la lista de trabajadores.',
  network: 'No se puede conectar con el servidor.',
  empty: 'Todavía no hay trabajadores. Da de alta el primero.',
} as const;

type PageStatus = 'loading' | 'error' | 'ready';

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

  protected readonly messages = WORKERS_MESSAGES;
  protected readonly columns = ['name', 'email', 'status', 'password', 'createdAt', 'actions'];
  protected readonly workers = signal<Worker[]>([]);
  protected readonly status = signal<PageStatus>('loading');
  protected readonly errorDetail = signal<string | null>(null);
  protected readonly isLoggingOut = signal(false);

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

  protected logout(): void {
    if (this.isLoggingOut()) return;
    this.isLoggingOut.set(true);
    this.authService.logout().subscribe(() => {
      void this.router.navigate(['/login'], { replaceUrl: true });
    });
  }
}
