import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient, HttpErrorResponse } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';
import { beforeEach, afterEach, describe, expect, it, vi } from 'vitest';
import { LoginComponent } from './features/auth/login/login';
import { RegistroComponent } from './features/auth/registro/registro';
import { LogoutComponent } from './features/auth/logout/logout';
import { ThemeService } from './services/theme.service';
import { mensajeError } from './shared/error-api';
import { routes } from './app.routes';

describe('Pantallas de acceso integradas', () => {
 let http: HttpTestingController;
 let router: Router;
 beforeEach(() => {
  TestBed.configureTestingModule({
   providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
  });
  http = TestBed.inject(HttpTestingController);
  router = TestBed.inject(Router);
  vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
 });
 afterEach(() => http.verify());

 function escribir<T>(fixture: ComponentFixture<T>, id: string, valor: string): void {
  const input = fixture.nativeElement.querySelector('#' + id) as HTMLInputElement;
  input.value = valor; input.dispatchEvent(new Event('input', { bubbles: true }));
 }
 function enviar<T>(fixture: ComponentFixture<T>): void {
  fixture.nativeElement.querySelector('form').dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
  fixture.detectChanges();
 }
 function googleDesactivado(): void {
  http.match('/api/auth/google/config').forEach(r => r.flush({ enabled: false, clientId: '' }));
 }

 it('valida el formulario de acceso antes de enviar credenciales', () => {
  const fixture = TestBed.createComponent(LoginComponent);
  fixture.detectChanges(); googleDesactivado();
  enviar(fixture);
  expect(fixture.nativeElement.textContent).toContain('Ingresa un correo válido');
  http.expectNone('/api/auth/login');
 });

 it('muestra el error de acceso y conserva los datos escritos', () => {
  const fixture = TestBed.createComponent(LoginComponent);
  fixture.detectChanges(); googleDesactivado();
  escribir(fixture, 'login-email', 'prueba@example.test');
  escribir(fixture, 'login-password', 'clave-efimera');
  enviar(fixture);
  http.expectOne('/api/auth/csrf').flush({});
  http.expectOne('/api/auth/login').flush({ codigo: 'CREDENCIALES_INVALIDAS', mensaje: 'Correo o contraseña incorrectos' },
   { status: 401, statusText: 'Unauthorized' });
  fixture.detectChanges();
  expect(fixture.nativeElement.querySelector('[role="alert"]').textContent).toContain('Correo o contraseña incorrectos');
  expect((fixture.nativeElement.querySelector('#login-email') as HTMLInputElement).value).toBe('prueba@example.test');
 });

 it('envía el registro conservando nombre, teléfono y dirección de V1', () => {
  const fixture = TestBed.createComponent(RegistroComponent);
  fixture.detectChanges();
  for (const [id,valor] of [
   ['reg-nombre','Ana de prueba'], ['reg-email','ana@example.test'], ['reg-telefono','900000000'],
   ['reg-direccion','Dirección ficticia'], ['reg-password','clave-efimera'], ['reg-confirmar','clave-efimera'],
  ]) escribir(fixture,id,valor);
  enviar(fixture);
  http.expectOne('/api/auth/csrf').flush({});
  const req = http.expectOne('/api/auth/registro');
  expect(req.request.body).toEqual({ nombre: 'Ana de prueba', email: 'ana@example.test', telefono:'900000000',
   direccion:'Dirección ficticia', password:'clave-efimera' });
  req.flush({ codigo: 'CORREO_REGISTRADO', mensaje: 'Ya existe una cuenta con ese correo' }, {status:409,statusText:'Conflict'});
  fixture.detectChanges();
  expect(fixture.nativeElement.querySelector('[role="alert"]').textContent).toContain('Ya existe una cuenta');
 });

 it('no cierra sesión al abrir la pantalla y requiere la confirmación del usuario', () => {
  const fixture = TestBed.createComponent(LogoutComponent);
  fixture.detectChanges();
  http.expectNone('/api/auth/logout');
  fixture.nativeElement.querySelector('button').click();
  http.expectOne('/api/auth/csrf').flush({});
  http.expectOne('/api/auth/logout').flush(null, { status:204, statusText:'No Content' });
  expect(router.navigateByUrl).toHaveBeenCalledWith('/');
 });
});

describe('Navegación, temas y errores', () => {
 afterEach(() => { localStorage.removeItem('lmll_theme'); document.documentElement.setAttribute('data-theme','light'); });
 it('conserva las rutas públicas de acceso y el panel con sus guardas', () => {
  expect(routes.find(r => r.path === 'auth/login')?.canActivate).toHaveLength(1);
  expect(routes.find(r => r.path === 'auth/registro')?.canActivate).toHaveLength(1);
  expect(routes.find(r => r.path === 'admin')?.canActivate).toHaveLength(1);
  expect(routes.find(r => r.path === 'mis-pedidos')?.canActivate).toHaveLength(1);
  expect(routes.find(r => r.path === '**')?.redirectTo).toBeUndefined();
 });
 it('aplica ambos temas con los logos locales de V2', () => {
  TestBed.configureTestingModule({});
  const theme = TestBed.inject(ThemeService);
  theme.establecer('dark'); TestBed.tick();
  expect(document.documentElement.getAttribute('data-theme')).toBe('dark');
  expect(theme.logoUrl()).toBe('/ui/assets/logo-fondo-oscuro.png');
  theme.establecer('light'); TestBed.tick();
  expect(localStorage.getItem('lmll_theme')).toBe('light');
  expect(theme.logoUrl()).toBe('/ui/assets/logo-fondo-claro.png');
 });
 it('presenta mensajes controlados y nunca muestra una página HTML como error de API', () => {
  expect(mensajeError(new HttpErrorResponse({ status:502,error:'<html>detalle interno</html>' }))).not.toContain('html');
  expect(mensajeError(new HttpErrorResponse({ status:403,error:{codigo:'CSRF_INVALIDO',mensaje:'Actualiza la protección CSRF'} })))
   .toBe('Actualiza la protección CSRF');
 });
});
