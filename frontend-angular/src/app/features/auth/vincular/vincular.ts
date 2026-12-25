import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../../services/auth.service';
import { GoogleSignInComponent } from '../../../shared/google-sign-in/google-sign-in';
import { mensajeError } from '../../../shared/error-api';
@Component({ selector: 'app-vincular', imports: [RouterLink, GoogleSignInComponent], templateUrl: './vincular.html', styleUrl: '../auth-layout.scss' })
export class VincularComponent {
 protected readonly auth = inject(AuthService);
 protected readonly error = signal('');
 protected readonly correcto = signal(false);
 protected google(credential: string): void {
  this.error.set('');
  this.auth.vincularGoogle(credential).subscribe({ next: () => this.correcto.set(true), error: e => this.error.set(mensajeError(e)) });
 }
}
