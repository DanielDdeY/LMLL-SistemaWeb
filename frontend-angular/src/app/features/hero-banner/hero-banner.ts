import { Component, DestroyRef, inject, signal } from '@angular/core';
import { Params } from '@angular/router';

interface Diapositiva {
  imagen: string;
  alt: string;
  /** object-position de la foto para que el recorte no corte a los modelos. */
  foco: string;
  eyebrow: string;
  titulo: string;
  texto: string;
  cta: { texto: string; query?: Params };
  secundario: { texto: string; query?: Params };
}

/**
 * Slider principal del home: crossfade, autoplay de 6 s (pausa al pasar el
 * mouse, al enfocar y con el botón de pausa), flechas, puntos y teclado.
 * Respeta `prefers-reduced-motion` (sin autoplay).
 */
@Component({
  selector: 'app-hero-banner',
  templateUrl: './hero-banner.html',
  styleUrl: './hero-banner.scss',
})
export class HeroBanner {
  protected readonly diapositivas: Diapositiva[] = [
    {
      imagen: '/ui/assets/hero-calle.jpg',
      alt: 'Tres amigas caminando por una calle de Lima con looks de la nueva temporada',
      foco: '60% 30%',
      eyebrow: 'Nueva temporada 2026',
      titulo: 'Estilo que nace en el Perú',
      texto: 'Prendas con historia y cortes del presente, pensadas para tu día a día.',
      cta: { texto: 'Ver colección' },
      secundario: { texto: 'Mujer', query: { genero: 'mujer' } },
    },
    {
      imagen: '/ui/assets/hero-andes.png',
      alt: 'Modelos con chompas y chalinas de inspiración andina frente a las montañas',
      foco: '50% 25%',
      eyebrow: 'Cultura & moda peruana',
      titulo: 'Tejidos con identidad',
      texto: 'Diseños que celebran nuestras raíces, de la sierra a la ciudad.',
      cta: { texto: 'Ver novedades', query: { orden: 'novedades' } },
      secundario: { texto: 'Hombre', query: { genero: 'hombre' } },
    },
    {
      imagen: '/ui/assets/hero-streetwear.jpg',
      alt: 'Modelo de espaldas con una sudadera oversize con parches',
      foco: '50% 20%',
      eyebrow: 'Streetwear LMLL',
      titulo: 'Streetwear para tu día a día',
      texto: 'Sudaderas, polos oversize y accesorios para vestir con carácter.',
      cta: { texto: 'Ver unisex', query: { genero: 'unisex' } },
      secundario: { texto: 'Accesorios', query: { categoria: 'accesorios' } },
    },
  ];

  static readonly DURACION_MS = 6000;

  protected readonly actual = signal(0);
  protected readonly reproduciendo = signal(!this.prefiereMenosMovimiento());
  /** Pausa temporal mientras el mouse está encima o hay foco dentro. */
  protected readonly enPausa = signal(false);
  private temporizador?: ReturnType<typeof setTimeout>;

  constructor() {
    this.programar();
    inject(DestroyRef).onDestroy(() => clearTimeout(this.temporizador));
  }

  protected ir(indice: number): void {
    const total = this.diapositivas.length;
    this.actual.set((indice + total) % total);
    this.programar();
  }

  protected siguiente(): void {
    this.ir(this.actual() + 1);
  }

  protected anterior(): void {
    this.ir(this.actual() - 1);
  }

  protected alternarReproduccion(): void {
    this.reproduciendo.update((v) => !v);
    this.programar();
  }

  protected pausar(pausa: boolean): void {
    this.enPausa.set(pausa);
    this.programar();
  }

  /** Reinicia el conteo hacia la siguiente diapositiva (si corresponde). */
  private programar(): void {
    clearTimeout(this.temporizador);
    if (this.reproduciendo() && !this.enPausa()) {
      this.temporizador = setTimeout(() => this.siguiente(), HeroBanner.DURACION_MS);
    }
  }

  protected alTeclear(evento: KeyboardEvent): void {
    if (evento.key === 'ArrowRight') this.siguiente();
    if (evento.key === 'ArrowLeft') this.anterior();
  }

  private prefiereMenosMovimiento(): boolean {
    return typeof matchMedia === 'function' && matchMedia('(prefers-reduced-motion: reduce)').matches;
  }
}
