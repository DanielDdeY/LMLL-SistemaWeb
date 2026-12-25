import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { Toast, ToastService } from '../../services/toast.service';

/** Contenedor de avisos flotantes (montado una vez en app.html). */
@Component({
  selector: 'app-toasts',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="lm-toasts" role="status" aria-live="polite" aria-atomic="false">
      @for (t of toastService.toasts(); track t.id) {
        <div class="lm-toast" [class]="'lm-toast--' + t.tipo">
          <i class="bi lm-toast__icon" [class]="icono(t)" aria-hidden="true"></i>
          <p class="lm-toast__msg m-0">{{ t.mensaje }}</p>
          @if (t.accion; as accion) {
            <button type="button" class="lm-toast__action" (click)="ejecutar(t)">{{ accion.texto }}</button>
          }
          <button type="button" class="lm-toast__close" (click)="toastService.cerrar(t.id)" aria-label="Cerrar aviso">
            <i class="bi bi-x-lg" aria-hidden="true"></i>
          </button>
        </div>
      }
    </div>
  `,
})
export class ToastsComponent {
  protected readonly toastService = inject(ToastService);

  protected icono(t: Toast): string {
    return t.tipo === 'success'
      ? 'bi-check-circle-fill'
      : t.tipo === 'error'
        ? 'bi-exclamation-circle-fill'
        : 'bi-info-circle-fill';
  }

  protected ejecutar(t: Toast): void {
    t.accion?.ejecutar();
    this.toastService.cerrar(t.id);
  }
}
