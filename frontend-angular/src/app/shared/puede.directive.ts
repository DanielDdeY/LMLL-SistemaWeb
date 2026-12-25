import { Directive, TemplateRef, ViewContainerRef, effect, inject, signal } from '@angular/core';
import { AuthService } from '../services/auth.service';

@Directive({ selector: '[appPuede]', standalone: true, inputs: ['appPuede'] })
export class PuedeDirective {
  private readonly permiso = signal('');
  set appPuede(valor: string) { this.permiso.set(valor); }
  private readonly auth = inject(AuthService);
  private readonly plantilla = inject(TemplateRef<unknown>);
  private readonly vista = inject(ViewContainerRef);
  private visible = false;

  constructor() {
    effect(() => {
      const mostrar = this.auth.tienePermiso(this.permiso());
      if (mostrar === this.visible) return;
      this.vista.clear();
      if (mostrar) this.vista.createEmbeddedView(this.plantilla);
      this.visible = mostrar;
    });
  }
}
