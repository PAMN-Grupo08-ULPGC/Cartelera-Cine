import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';

/** Raíz del panel: solo pinta la página de la ruta actual. */
@Component({
  selector: 'app-root',
  imports: [RouterOutlet],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {}
