import { DOCUMENT } from '@angular/common';
import { Injectable, computed, effect, inject, signal } from '@angular/core';

export type Tema = 'light' | 'dark';

/**
 * Tema claro/oscuro de la tienda.
 * Escribe `data-theme` (tokens LMLL) y `data-bs-theme` (Bootstrap) en <html>
 * y lo recuerda en localStorage (`lmll_theme`, misma clave que usaba Thymeleaf).
 * index.html aplica el tema guardado antes de arrancar Angular (sin parpadeo).
 */
@Injectable({ providedIn: 'root' })
export class ThemeService {
  static readonly STORAGE_KEY = 'lmll_theme';
  private readonly document = inject(DOCUMENT);

  readonly tema = signal<Tema>(this.leerInicial());
  readonly esOscuro = computed(() => this.tema() === 'dark');
  /** Logo adecuado al fondo del tema actual. */
  readonly logoUrl = computed(() =>
    this.esOscuro() ? '/ui/assets/logo-fondo-oscuro.png' : '/ui/assets/logo-fondo-claro.png',
  );

  constructor() {
    effect(() => this.aplicar(this.tema()));
  }

  alternar(): void {
    this.tema.update((t) => (t === 'dark' ? 'light' : 'dark'));
  }

  establecer(tema: Tema): void {
    this.tema.set(tema);
  }

  private aplicar(tema: Tema): void {
    const html = this.document.documentElement;
    html.setAttribute('data-theme', tema);
    html.setAttribute('data-bs-theme', tema);
    try {
      localStorage.setItem(ThemeService.STORAGE_KEY, tema);
    } catch {
      // localStorage no disponible (modo privado): el tema solo dura la sesión.
    }
  }

  private leerInicial(): Tema {
    const actual = this.document.documentElement.getAttribute('data-theme');
    if (actual === 'dark' || actual === 'light') return actual;
    try {
      return localStorage.getItem(ThemeService.STORAGE_KEY) === 'dark' ? 'dark' : 'light';
    } catch {
      return 'light';
    }
  }
}
