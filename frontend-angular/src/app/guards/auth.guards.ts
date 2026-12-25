import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, map, of } from 'rxjs';
import { AuthService } from '../services/auth.service';
import { perfilValido } from '../models/auth.model';

export function destinoInterno(valor: string | null): string {
  return valor && /^\/(?!\/)/.test(valor) && !/[\\\r\n]/.test(valor) ? valor : '/';
}

export const authGuard: CanActivateFn = (_ruta, estado) => {
  const auth = inject(AuthService), router = inject(Router);
  return auth.verificarSesion().pipe(
    map(p => !!p || router.createUrlTree(['/auth/login'], { queryParams: { volver: estado.url } })),
    catchError(() => of(router.createUrlTree(['/auth/login']))),
  );
};

export function permisoGuard(permiso: string): CanActivateFn {
  return (_ruta, estado) => {
    const auth = inject(AuthService), router = inject(Router);
    return auth.verificarSesion().pipe(map(p => {
      if (!p) return router.createUrlTree(['/auth/login'], { queryParams: { volver: estado.url } });
      return auth.tienePermiso(permiso) || router.createUrlTree(['/acceso-denegado']);
    }), catchError(() => of(router.createUrlTree(['/auth/login']))));
  };
}

export const invitadoGuard: CanActivateFn = (ruta) => {
  const auth = inject(AuthService), router = inject(Router);
  return auth.verificarSesion().pipe(map(p => {
    if (!perfilValido(p)) return true;
    return router.parseUrl(auth.hasPanelAccess() ? '/admin/dashboard' : destinoInterno(ruta.queryParamMap.get('volver')));
  }), catchError(() => of(true)));
};
