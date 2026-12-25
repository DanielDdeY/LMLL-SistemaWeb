import { Directive, ElementRef, inject, input } from '@angular/core';

/** Imagen neutra de la marca para fotos que no cargan. */
export const IMAGEN_PRODUCTO_RESPALDO = '/ui/assets/sin-imagen.svg';

/**
 * Si la imagen falla (URL rota, sin conexión) muestra una imagen de respaldo
 * en lugar del icono de imagen rota del navegador.
 *   <img [src]="p.imagenUrl" appImgFallback alt="..." />
 *   <img [src]="url" [appImgFallback]="'/ui/assets/otra.svg'" alt="..." />
 */
@Directive({
  selector: 'img[appImgFallback]',
  host: { '(error)': 'alFallar()' },
})
export class ImgFallbackDirective {
  readonly appImgFallback = input<string | ''>('');
  private readonly img = inject<ElementRef<HTMLImageElement>>(ElementRef);

  protected alFallar(): void {
    const respaldo = this.appImgFallback() || IMAGEN_PRODUCTO_RESPALDO;
    const el = this.img.nativeElement;
    if (!el.src.endsWith(respaldo)) el.src = respaldo;
  }
}
