import { Component, DestroyRef, ElementRef, afterNextRender, inject, input, output, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AuthService } from '../../services/auth.service';
import { GoogleIdentityService } from '../../services/google-identity.service';
@Component({ selector: 'app-google-sign-in', templateUrl: './google-sign-in.html' })
export class GoogleSignInComponent {
 private readonly auth = inject(AuthService);
 private readonly google = inject(GoogleIdentityService);
 private readonly destroyRef = inject(DestroyRef);
 private readonly boton = viewChild.required<ElementRef<HTMLElement>>('boton');
 readonly credential = output<string>();
 readonly habilitado = signal(false);
 readonly consultando = signal(true);
 readonly avisarNoDisponible = input(false);
 readonly error = signal('');
 constructor() {
  afterNextRender(() => {
   this.auth.obtenerConfigGoogle().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
    next: async cfg => {
      this.consultando.set(false);
      if (!cfg.enabled || !cfg.clientId) return;
      this.habilitado.set(true);
      const google = await this.google.cargar();
      if (this.destroyRef.destroyed) return;
      if (!google) { this.error.set('No se pudo conectar con Google. Inténtalo de nuevo más tarde.'); return; }
      google.initialize({ client_id: cfg.clientId, auto_select: false, callback: r => {
        if (!this.destroyRef.destroyed && r.credential) this.credential.emit(r.credential);
      } });
      google.renderButton(this.boton().nativeElement, { theme: 'outline', size: 'large', text: 'continue_with', locale: 'es' });
    },
    error: () => this.consultando.set(false),
   });
  });
 }
}
