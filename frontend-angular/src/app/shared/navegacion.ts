import { Router } from '@angular/router';
import { destinoInterno } from '../guards/auth.guards';
import { PerfilUsuario, ROLES_PANEL } from '../models/auth.model';
export function irTrasAcceso(router: Router, perfil: PerfilUsuario, volver: string | null): void {
  const destino = destinoInterno(volver);
  if (destino !== '/' && /^\/(productos|carrito|pago)(\/|\?|#|$)/.test(destino)) {
    window.location.assign(destino); return;
  }
  void router.navigateByUrl(destino !== '/' ? destino : ROLES_PANEL.includes(perfil.rol) ? '/admin/dashboard' : '/');
}
