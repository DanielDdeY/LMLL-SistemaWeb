import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../services/auth.service';
import { mensajeError } from '../../../shared/error-api';
import { GoogleSignInComponent } from '../../../shared/google-sign-in/google-sign-in';
import { irTrasAcceso } from '../../../shared/navegacion';
@Component({ selector: 'app-login', imports: [ReactiveFormsModule, RouterLink, GoogleSignInComponent],
 templateUrl: './login.html', styleUrl: '../auth-layout.scss' })
export class LoginComponent {
 protected readonly auth = inject(AuthService);
 private readonly router = inject(Router);
 private readonly ruta = inject(ActivatedRoute);
 protected readonly error = signal(this.ruta.snapshot.queryParamMap.has('error') ? 'Correo o contraseña incorrectos.' : '');
 protected readonly enviando = signal(false);
 protected readonly mostrarClave = signal(false);
 protected readonly registroCorrecto = this.ruta.snapshot.queryParamMap.get('exito') === 'registro';
 protected readonly form = inject(NonNullableFormBuilder).group({
  email: [this.ruta.snapshot.queryParamMap.get('email') ?? '', [Validators.required, Validators.email, Validators.maxLength(150)]],
  password: ['', [Validators.required]],
 });
 protected ingresar(): void {
  if (this.form.invalid || this.enviando()) { this.form.markAllAsTouched(); return; }
  const datos = this.form.getRawValue();
  if (new TextEncoder().encode(datos.password).length > 72) { this.error.set('La contraseña supera el límite de 72 bytes.'); return; }
  this.error.set(''); this.enviando.set(true);
  this.auth.login({ username: datos.email, password: datos.password }).subscribe({
    next: p => { this.enviando.set(false); if (p) irTrasAcceso(this.router, p, this.ruta.snapshot.queryParamMap.get('volver')); },
    error: e => { this.enviando.set(false); this.error.set(mensajeError(e)); },
  });
 }
 protected google(credential: string): void {
  if (this.enviando()) return;
  this.enviando.set(true); this.error.set('');
  this.auth.loginConGoogle(credential).subscribe({
    next: p => { this.enviando.set(false); if (p) irTrasAcceso(this.router, p, this.ruta.snapshot.queryParamMap.get('volver')); },
    error: e => { this.enviando.set(false); this.error.set(mensajeError(e)); },
  });
 }
}
