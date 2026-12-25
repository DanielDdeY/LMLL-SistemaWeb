import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../services/auth.service';
import { mensajeError } from '../../../shared/error-api';
import { irTrasAcceso } from '../../../shared/navegacion';
@Component({ selector: 'app-registro', imports: [ReactiveFormsModule, RouterLink], templateUrl: './registro.html', styleUrl: '../auth-layout.scss' })
export class RegistroComponent {
 private readonly auth = inject(AuthService);
 private readonly router = inject(Router);
 private readonly ruta = inject(ActivatedRoute);
 protected readonly error = signal('');
 protected readonly enviando = signal(false);
 protected readonly form = inject(NonNullableFormBuilder).group({
  nombre: ['', [Validators.required, Validators.maxLength(120)]],
  email: ['', [Validators.required, Validators.email, Validators.maxLength(150)]],
  telefono: ['', Validators.maxLength(20)], direccion: ['', Validators.maxLength(255)],
  password: ['', [Validators.required, Validators.minLength(6)]], confirmar: ['', Validators.required],
 });
 protected crearCuenta(): void {
  if (this.form.invalid || this.enviando()) { this.form.markAllAsTouched(); return; }
  const d = this.form.getRawValue();
  if (d.password !== d.confirmar) { this.error.set('Las contraseñas no coinciden.'); return; }
  if (new TextEncoder().encode(d.password).length > 72) { this.error.set('La contraseña admite hasta 72 bytes.'); return; }
  this.error.set(''); this.enviando.set(true);
  this.auth.registro({ nombre: d.nombre, email: d.email, telefono: d.telefono, direccion: d.direccion, password: d.password }).subscribe({
   next: p => { this.enviando.set(false); if (p) irTrasAcceso(this.router, p, this.ruta.snapshot.queryParamMap.get('volver')); },
   error: e => { this.enviando.set(false); this.error.set(mensajeError(e)); },
  });
 }
}
