import { Routes } from '@angular/router';
import { authGuard, invitadoGuard, permisoGuard } from './guards/auth.guards';
export const routes: Routes = [
 { path: '', title: 'La Moda te Llama | Streetwear peruano', loadComponent: () => import('./features/home/home').then(m => m.HomeComponent) },
 { path: 'auth/login', title: 'Ingresar | La Moda te Llama', canActivate: [invitadoGuard], loadComponent: () => import('./features/auth/login/login').then(m => m.LoginComponent) },
 { path: 'auth/registro', title: 'Crear cuenta | La Moda te Llama', canActivate: [invitadoGuard], loadComponent: () => import('./features/auth/registro/registro').then(m => m.RegistroComponent) },
 { path: 'auth/logout', title: 'Cerrar sesión | La Moda te Llama', loadComponent: () => import('./features/auth/logout/logout').then(m => m.LogoutComponent) },
 { path: 'auth/google/vincular', title: 'Vincular Google | La Moda te Llama', canActivate: [authGuard], loadComponent: () => import('./features/auth/vincular/vincular').then(m => m.VincularComponent) },
 { path: 'mis-pedidos', title: 'Mis pedidos | La Moda te Llama', canActivate: [authGuard], loadComponent: () => import('./features/mis-pedidos/mis-pedidos').then(m => m.MisPedidosComponent) },
 { path: 'mis-pedidos/:id', title: 'Mi pedido | La Moda te Llama', canActivate: [authGuard], loadComponent: () => import('./features/mis-pedidos/mis-pedidos').then(m => m.MisPedidosComponent) },
 { path: 'admin', canActivate: [permisoGuard('panel.ver')], loadComponent: () => import('./features/admin/admin-layout/admin-layout').then(m => m.AdminLayoutComponent), children: [
   { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
   { path: 'dashboard', title: 'Resumen | Panel LMLL', canActivate: [permisoGuard('panel.ver')], loadComponent: () => import('./features/admin/dashboard/dashboard').then(m => m.AdminDashboardComponent) },
 ] },
 { path: 'acceso-denegado', title: 'Acceso denegado | La Moda te Llama', data: {codigo: '403'}, loadComponent: () => import('./features/estado/estado').then(m => m.EstadoComponent) },
 { path: '**', title: 'Página no encontrada | La Moda te Llama', loadComponent: () => import('./features/estado/estado').then(m => m.EstadoComponent) },
];
