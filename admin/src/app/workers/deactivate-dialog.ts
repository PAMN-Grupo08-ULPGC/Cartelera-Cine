import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { Worker } from '../core/api/api-models';

export interface DeactivateDialogData {
  worker: Worker;
}

/** Confirmación de la baja (escenario 7). Se cierra con true solo al confirmar. */
@Component({
  selector: 'app-deactivate-dialog',
  imports: [MatButtonModule, MatDialogModule],
  template: `
    <h2 mat-dialog-title>Dar de baja</h2>
    <mat-dialog-content>
      <p>¿Dar de baja a {{ worker.name }}? No podrá iniciar sesión desde este momento.</p>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-stroked-button type="button" [mat-dialog-close]="false">Cancelar</button>
      <button mat-flat-button type="button" [mat-dialog-close]="true">Dar de baja</button>
    </mat-dialog-actions>
  `,
})
export class DeactivateDialog {
  protected readonly worker = inject<DeactivateDialogData>(MAT_DIALOG_DATA).worker;
}
