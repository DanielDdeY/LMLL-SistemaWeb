import { Component, inject, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Panel } from '../../../models/interfaz.model';
import { mensajeError } from '../../../shared/error-api';
@Component({ selector: 'app-admin-dashboard', imports: [CurrencyPipe], templateUrl: './dashboard.html', styleUrl: './dashboard.scss' })
export class AdminDashboardComponent {
 private readonly http = inject(HttpClient);
 protected readonly datos = signal<Panel | null>(null);
 protected readonly error = signal('');
 constructor() { this.cargar(); }
 protected cargar(): void {
  this.error.set('');
  this.http.get<Panel>('/api/interfaz/panel').subscribe({ next: p => this.datos.set(p), error: e => this.error.set(mensajeError(e)) });
 }
}
