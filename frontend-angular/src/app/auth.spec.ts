import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree, convertToParamMap, provideRouter } from '@angular/router';
import { firstValueFrom, Observable } from 'rxjs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthService } from './services/auth.service';
import { PerfilUsuario, perfilValido } from './models/auth.model';
import { authGuard, destinoInterno, invitadoGuard, permisoGuard } from './guards/auth.guards';
import { menuPara, seccionesPara, tienePermiso } from './features/admin/permisos';
import { PuedeDirective } from './shared/puede.directive';

const perfil = (rol: PerfilUsuario['rol'], permisos: string[]): PerfilUsuario => ({
  id: 1, nombre: 'Prueba', email: 'prueba@example.test', telefono: null, direccion: null,
  rol, roles: [rol, 'ROLE_USER'], permisos, expiraEn: new Date(Date.now() + 60000).toISOString(),
});

describe('Seguridad de sesión Angular', () => {
  let http: HttpTestingController;
  let auth: AuthService;
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    localStorage.setItem('jwt_token', 'sesion-anterior');
    localStorage.setItem('auth_user', JSON.stringify(perfil('ROLE_ADMIN', ['ingresos.ver'])));
    localStorage.setItem('carrito', 'conservar');
    auth = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => { http.verify(); vi.useRealTimers(); localStorage.clear(); });

  function guardar(p: PerfilUsuario) {
    auth.verificarSesion().subscribe();
    http.expectOne('/api/auth/me').flush(p);
  }

  it('recupera permisos del servidor y no usa datos previos de localStorage', () => {
    expect(auth.isLoggedIn()).toBe(false);
    guardar(perfil('ROLE_ALMACENERO', ['panel.ver', 'productos.editar']));
    expect(auth.hasPanelAccess()).toBe(true);
    expect(auth.tienePermiso('productos.editar')).toBe(true);
    expect(auth.tienePermiso('ingresos.ver')).toBe(false);
    expect(localStorage.getItem('jwt_token')).toBeNull();
    expect(localStorage.getItem('auth_user')).toBeNull();
    expect(localStorage.getItem('carrito')).toBe('conservar');
  });

  it('obtiene CSRF antes del acceso y acepta únicamente el perfil de respuesta', () => {
    const datos = { username: 'prueba@example.test', password: 'clave-efimera' };
    auth.login(datos).subscribe();
    const previo = http.expectOne('/api/auth/csrf');
    expect(previo.request.method).toBe('GET');
    document.cookie = 'XSRF-TOKEN=csrf-de-prueba; path=/';
    previo.flush({ cookieName: 'XSRF-TOKEN', headerName: 'X-XSRF-TOKEN' });
    const acceso = http.expectOne('/api/auth/login');
    expect(acceso.request.method).toBe('POST');
    expect(acceso.request.body).toEqual(datos);
    expect(acceso.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-de-prueba');
    acceso.flush(perfil('ROLE_CLIENTE', []));
    expect(auth.isLoggedIn()).toBe(true);
    expect(localStorage.getItem('jwt_token')).toBeNull();
    document.cookie = 'XSRF-TOKEN=; max-age=0; path=/';
  });

  it('cierra al vencer y ante 401 del servidor', () => {
    vi.useFakeTimers();
    const p = perfil('ROLE_CLIENTE', []);
    p.expiraEn = new Date(Date.now() + 1000).toISOString();
    guardar(p);
    vi.advanceTimersByTime(1001);
    expect(auth.isLoggedIn()).toBe(false);
    expect(auth.sesionExpirada()).toBe(true);
    auth.verificarSesion().subscribe();
    http.expectOne('/api/auth/me').flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(auth.currentUser()).toBeNull();
  });

  it('confirma la salida en servidor antes de vaciar el perfil', () => {
    guardar(perfil('ROLE_CLIENTE', []));
    auth.logout().subscribe();
    http.expectOne('/api/auth/csrf').flush({});
    const salida = http.expectOne('/api/auth/logout');
    expect(auth.isLoggedIn()).toBe(true);
    salida.flush(null, { status: 204, statusText: 'No Content' });
    expect(auth.isLoggedIn()).toBe(false);
  });

  it('conserva el perfil y propaga el fallo si no pudo cerrar en el servidor', () => {
    guardar(perfil('ROLE_CLIENTE', []));
    let fallo = false;
    auth.logout().subscribe({ error: () => { fallo = true; } });
    http.expectOne('/api/auth/csrf').flush({});
    http.expectOne('/api/auth/logout').flush({}, { status: 503, statusText: 'Unavailable' });
    expect(fallo).toBe(true);
    expect(auth.isLoggedIn()).toBe(true);
  });

  function ejecutar(guard: ReturnType<typeof permisoGuard> | typeof authGuard | typeof invitadoGuard, permisos?: string[]) {
    const ruta = { queryParamMap: convertToParamMap({ volver: '//externo.example.test' }) } as ActivatedRouteSnapshot;
    const estado = { url: '/admin/productos' } as RouterStateSnapshot;
    const resultado = TestBed.runInInjectionContext(() => guard(ruta, estado));
    const pendiente = firstValueFrom(resultado as Observable<boolean | UrlTree>);
    const req = http.expectOne('/api/auth/me');
    if (permisos) req.flush(perfil('ROLE_ALMACENERO', permisos));
    else req.flush({}, { status: 401, statusText: 'Unauthorized' });
    return pendiente;
  }

  it('la guarda pública conduce al acceso si falta sesión', async () => {
    const res = await ejecutar(authGuard);
    expect(TestBed.inject(Router).serializeUrl(res as UrlTree)).toBe('/auth/login?volver=%2Fadmin%2Fproductos');
  });

  it('la guarda de permisos acepta al almacenero autorizado y bloquea finanzas', async () => {
    expect(await ejecutar(permisoGuard('productos.editar'), ['productos.editar'])).toBe(true);
    const res = await ejecutar(permisoGuard('ingresos.ver'), ['productos.editar']);
    expect(TestBed.inject(Router).serializeUrl(res as UrlTree)).toBe('/acceso-denegado');
  });

  it('la guarda de invitados dirige al personal al panel', async () => {
    const res = await ejecutar(invitadoGuard, ['panel.ver']);
    expect(TestBed.inject(Router).serializeUrl(res as UrlTree)).toBe('/admin/dashboard');
  });

  it('los roles retirados nunca abren el panel', () => {
    for (const rol of ['ROLE_VENDEDOR', 'ROLE_REPARTIDOR']) {
      const p = { ...perfil('ROLE_ADMIN', ['panel.ver']), rol, roles: [rol] } as unknown as PerfilUsuario;
      guardar(p);
      expect(auth.hasPanelAccess()).toBe(false);
      expect(seccionesPara(p)).toEqual([]);
    }
  });
});

describe('Menús y acciones', () => {
  it('filtra menús y acciones según los permisos efectivos', () => {
    const almacen = perfil('ROLE_ALMACENERO', ['panel.ver', 'productos.ver', 'productos.editar', 'pedidos.ver', 'inventario.ver']);
    expect(seccionesPara(almacen).map(s => s.id)).toEqual(['dashboard', 'pedidos', 'productos', 'inventario']);
    expect(menuPara(almacen).map(g => g.titulo)).toEqual(['Operación', 'Catálogo']);
    expect(tienePermiso(almacen, 'productos.eliminar')).toBe(false);
    expect(seccionesPara(perfil('ROLE_CLIENTE', ['ingresos.ver']))).toEqual([]);
    expect(perfilValido({ ...almacen, expiraEn: 'inválido' })).toBe(false);
  });

  it('impide destinos externos en la navegación posterior al acceso', () => {
    for (const url of ['//externo.example.test', 'https://externo.example.test', '/\\externo.example.test', '/\r\nexterno']) {
      expect(destinoInterno(url)).toBe('/');
    }
    expect(destinoInterno('/mis-pedidos?pagina=2')).toBe('/mis-pedidos?pagina=2');
  });

  it('la directiva oculta acciones y reacciona al cierre de sesión', () => {
    @Component({
      standalone: true, imports: [PuedeDirective],
      template: '<button *appPuede="\'productos.editar\'">Editar</button><button *appPuede="\'ingresos.ver\'">Ingresos</button>',
    })
    class Pantalla {}
    TestBed.configureTestingModule({ imports: [Pantalla], providers: [provideHttpClient(), provideHttpClientTesting()] });
    const auth = TestBed.inject(AuthService), http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Pantalla);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).not.toContain('Editar');
    auth.verificarSesion().subscribe();
    http.expectOne('/api/auth/me').flush(perfil('ROLE_ALMACENERO', ['productos.editar']));
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Editar');
    expect(fixture.nativeElement.textContent).not.toContain('Ingresos');
    auth.cerrarSesionLocal();
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).not.toContain('Editar');
    http.verify();
  });
});
