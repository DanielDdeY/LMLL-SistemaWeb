import { Component, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../services/auth.service';
import { mensajeError } from '../../../shared/error-api';
@Component({ selector: 'app-logout', imports: [RouterLink], templateUrl: './logout.html', styleUrl: '../auth-layout.scss' })
export class LogoutComponent {
 protected readonly auth = inject(AuthService);
 private readonly router = inject(Router);
 protected readonly error = signal('');
 protected readonly enviando = signal(false);
 protected salir(): void {
  if (this.enviando()) return;
  this.enviando.set(true); this.error.set('');
  this.auth.logout().subscribe({ next: () => { void this.router.navigateByUrl('/'); },
   error: e => { this.enviando.set(false); this.error.set(mensajeError(e)); } });
 }
}
