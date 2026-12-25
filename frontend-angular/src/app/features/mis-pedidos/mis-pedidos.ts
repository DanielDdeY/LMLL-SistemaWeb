import { Component, DestroyRef, inject, signal } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { PaginaPedidos, ResumenPedido } from '../../models/interfaz.model';
import { mensajeError } from '../../shared/error-api';
@Component({ selector: 'app-mis-pedidos', imports: [RouterLink, CurrencyPipe, DatePipe], templateUrl: './mis-pedidos.html' })
export class MisPedidosComponent {
 private readonly http = inject(HttpClient);
 protected readonly pagina = signal<PaginaPedidos | null>(null);
 protected readonly detalle = signal<ResumenPedido | null>(null);
 protected readonly error = signal('');
 protected readonly cargando = signal(true);
 protected readonly id = signal<string | null>(null);
 constructor() {
  const destroy = inject(DestroyRef);
  inject(ActivatedRoute).paramMap.pipe(takeUntilDestroyed(destroy)).subscribe(p => { this.id.set(p.get('id')); this.cargar(); });
 }
 protected cargar(numero = 0): void {
  this.cargando.set(true); this.error.set('');
  if (this.id()) {
   this.http.get<ResumenPedido>('/api/pedidos/' + this.id()).subscribe({
    next: p => { this.detalle.set(p); this.cargando.set(false); }, error: e => this.fallo(e),
   });
  } else {
   this.http.get<PaginaPedidos>('/api/pedidos', { params: { pagina: numero, cantidad: 10 } }).subscribe({
    next: p => { this.pagina.set(p); this.cargando.set(false); }, error: e => this.fallo(e),
   });
  }
 }
 private fallo(e: unknown): void { this.cargando.set(false); this.error.set(mensajeError(e)); }
 protected utc(fecha: string | null): string | null { return fecha ? fecha.endsWith('Z') ? fecha : fecha + 'Z' : null; }
}
