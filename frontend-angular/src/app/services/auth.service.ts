import { isPlatformBrowser } from '@angular/common';
import { DestroyRef, Injectable, computed, inject, signal, PLATFORM_ID } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Observable, catchError, finalize, map, of, shareReplay, switchMap, tap, throwError } from 'rxjs';
import { GoogleAuthConfig, LoginRequest, PerfilUsuario, RegistroRequest, perfilValido, ROLES_PANEL } from '../models/auth.model';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly perfil = signal<PerfilUsuario | null>(null);
  private consulta?: Observable<PerfilUsuario | null>;
  private temporizador?: ReturnType<typeof setTimeout>;
  readonly currentUser = this.perfil.asReadonly();
  readonly isLoggedIn = computed(() => perfilValido(this.perfil()));
  readonly hasPanelAccess = computed(() => perfilValido(this.perfil()) && ROLES_PANEL.includes(this.perfil()!.rol));
  readonly sesionExpirada = signal(false);

  constructor() {
    if (isPlatformBrowser(inject(PLATFORM_ID))) {
      try {
        localStorage.removeItem('jwt_token');
        localStorage.removeItem('auth_user');
      } catch { /* El acceso por cookie funciona aunque el almacenamiento esté bloqueado. */ }
    }
    inject(DestroyRef).onDestroy(() => clearTimeout(this.temporizador));
  }

  verificarSesion(): Observable<PerfilUsuario | null> {
    if (!this.consulta) {
      this.consulta = this.http.get<PerfilUsuario>('/api/auth/me').pipe(
        map(p => this.guardar(p)),
        catchError((e: HttpErrorResponse) => {
          if (e.status === 401) { this.cerrarSesionLocal(this.sesionExpirada() || !!this.currentUser()); return of(null); }
          return throwError(() => e);
        }),
        finalize(() => { this.consulta = undefined; }),
        shareReplay({ bufferSize: 1, refCount: false }),
      );
    }
    return this.consulta;
  }

  private guardar(perfil: PerfilUsuario): PerfilUsuario | null {
    clearTimeout(this.temporizador);
    if (!perfilValido(perfil)) { this.cerrarSesionLocal(true); return null; }
    this.perfil.set(perfil);
    this.sesionExpirada.set(false);
    const restante = Math.min(Date.parse(perfil.expiraEn) - Date.now(), 2147483647);
    this.temporizador = setTimeout(() => this.cerrarSesionLocal(true), restante);
    return perfil;
  }

  private enviar<T>(ruta: string, cuerpo: unknown): Observable<T> {
    return this.http.get('/api/auth/csrf').pipe(switchMap(() => this.http.post<T>(ruta, cuerpo)));
  }

  login(datos: LoginRequest): Observable<PerfilUsuario | null> {
    return this.enviar<PerfilUsuario>('/api/auth/login', datos).pipe(map(p => this.guardar(p)));
  }
  registro(datos: RegistroRequest): Observable<PerfilUsuario | null> {
    return this.enviar<PerfilUsuario>('/api/auth/registro', datos).pipe(map(p => this.guardar(p)));
  }
  obtenerConfigGoogle(): Observable<GoogleAuthConfig> { return this.http.get<GoogleAuthConfig>('/api/auth/google/config'); }
  loginConGoogle(credential: string): Observable<PerfilUsuario | null> {
    return this.enviar<PerfilUsuario>('/api/auth/google', { credential }).pipe(map(p => this.guardar(p)));
  }
  vincularGoogle(credential: string): Observable<void> {
    return this.enviar<void>('/api/auth/google/vincular', { credential });
  }
  logout(): Observable<void> {
    return this.enviar<void>('/api/auth/logout', {}).pipe(tap(() => this.cerrarSesionLocal()));
  }
  cerrarSesionLocal(vencida = false): void {
    clearTimeout(this.temporizador);
    this.perfil.set(null);
    this.sesionExpirada.set(vencida);
  }
  tienePermiso(permiso: string): boolean {
    const perfil = this.perfil();
    return perfilValido(perfil) && ROLES_PANEL.includes(perfil.rol) && perfil.permisos.includes(permiso);
  }
}
