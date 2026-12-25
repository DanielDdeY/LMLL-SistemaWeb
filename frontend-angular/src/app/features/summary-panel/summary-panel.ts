import { Component, input } from '@angular/core';

/**
 * "LMLL en números" (Laboratorio 11: panel de métricas con @Input).
 * Se muestra en el home con datos reales del catálogo y de la bolsa.
 */
@Component({
  selector: 'app-summary-panel',
  templateUrl: './summary-panel.html',
  styleUrl: './summary-panel.scss',
})
export class SummaryPanel {
  readonly totalProductos = input(0);
  readonly totalDisponibles = input(0);
  readonly totalCategorias = input(0);
  readonly articulosEnBolsa = input(0);
}
