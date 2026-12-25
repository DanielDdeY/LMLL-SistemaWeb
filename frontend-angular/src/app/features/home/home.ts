import { Component, computed, inject, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { HeroBanner } from '../hero-banner/hero-banner';
import { SummaryPanel } from '../summary-panel/summary-panel';
import { ImgFallbackDirective } from '../../shared/ui/img-fallback.directive';
import { Inicio } from '../../models/interfaz.model';
import { mensajeError } from '../../shared/error-api';
@Component({ selector: 'app-home', imports: [HeroBanner, SummaryPanel, CurrencyPipe, ImgFallbackDirective],
 templateUrl: './home.html', styleUrl: './home.scss' })
export class HomeComponent {
 private readonly http = inject(HttpClient);
 protected readonly datos = signal<Inicio>({ productos: [], categorias: [] });
 protected readonly cargando = signal(true);
 protected readonly error = signal('');
 protected readonly bolsa = signal(this.contarBolsa());
 private contarBolsa(): number {
  try {
   const datos: unknown = JSON.parse(localStorage.getItem('carritoLlama') ?? '[]');
   return Array.isArray(datos) ? datos.reduce((n, p) => n + (typeof p?.cantidad === 'number' && p.cantidad > 0 ? p.cantidad : 0), 0) : 0;
  } catch { return 0; }
 }
 protected readonly disponibles = computed(() => this.datos().productos.filter(p => p.disponibilidad));
 protected readonly novedades = computed(() => this.disponibles().slice().sort((a,b) => b.id-a.id).slice(0,8));
 constructor() { this.cargar(); }
 protected cargar(): void {
  this.cargando.set(true); this.error.set('');
  this.http.get<Inicio>('/api/interfaz/inicio').subscribe({
    next: datos => { this.datos.set(datos); this.cargando.set(false); },
    error: e => { this.error.set(mensajeError(e)); this.cargando.set(false); },
  });
 }
}
