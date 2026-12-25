import { DOCUMENT } from '@angular/common';
import { Directive, ElementRef, OnDestroy, effect, inject, input } from '@angular/core';

const FOCUSABLES =
  'a[href], button:not([disabled]), input:not([disabled]):not([type="hidden"]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])';

/**
 * Mantiene el foco dentro de un panel mientras está activo (accesibilidad de
 * diálogos): al activarse enfoca el primer elemento ([data-autofocus] si existe),
 * Tab/Shift+Tab circulan dentro, y al desactivarse devuelve el foco al elemento
 * que lo abrió.
 *   <aside class="lm-sheet" [appFocusTrap]="abierto()">…</aside>
 */
@Directive({
  selector: '[appFocusTrap]',
  host: { '(keydown)': 'alPresionarTecla($event)' },
})
export class FocusTrapDirective implements OnDestroy {
  readonly appFocusTrap = input(false);

  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly document = inject(DOCUMENT);
  private anterior: HTMLElement | null = null;

  constructor() {
    effect(() => {
      if (this.appFocusTrap()) {
        this.anterior = this.document.activeElement as HTMLElement | null;
        // Esperar a que el panel sea visible antes de enfocar.
        setTimeout(() => this.enfocarInicial(), 60);
      } else if (this.anterior) {
        const destino = this.anterior;
        this.anterior = null;
        if (this.host.nativeElement.contains(this.document.activeElement)) {
          destino.focus?.();
        }
      }
    });
  }

  /** Si el panel se destruye abierto (p. ej. un modal con @if), devuelve el foco. */
  ngOnDestroy(): void {
    const destino = this.anterior;
    this.anterior = null;
    if (destino && this.document.contains(destino)) setTimeout(() => destino.focus?.(), 0);
  }

  protected alPresionarTecla(evento: KeyboardEvent): void {
    if (!this.appFocusTrap() || evento.key !== 'Tab') return;
    const elementos = this.focusables();
    if (!elementos.length) return;
    const primero = elementos[0];
    const ultimo = elementos[elementos.length - 1];
    const activo = this.document.activeElement;
    if (evento.shiftKey && (activo === primero || !this.host.nativeElement.contains(activo))) {
      evento.preventDefault();
      ultimo.focus();
    } else if (!evento.shiftKey && activo === ultimo) {
      evento.preventDefault();
      primero.focus();
    }
  }

  private enfocarInicial(): void {
    if (!this.appFocusTrap()) return;
    const raiz = this.host.nativeElement;
    const preferido = raiz.querySelector<HTMLElement>('[data-autofocus]');
    (preferido ?? this.focusables()[0] ?? raiz).focus({ preventScroll: true });
  }

  private focusables(): HTMLElement[] {
    return Array.from(this.host.nativeElement.querySelectorAll<HTMLElement>(FOCUSABLES)).filter(
      (el) => el.offsetParent !== null || el === this.document.activeElement,
    );
  }
}
