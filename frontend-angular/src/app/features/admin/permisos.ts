import { PerfilUsuario, ROLES_PANEL, perfilValido } from '../../models/auth.model';

export type IdSeccion = 'dashboard' | 'pedidos' | 'productos' | 'inventario' | 'reclamaciones' | 'ingresos';

export interface SeccionPanel {
  id: IdSeccion;
  ruta: string;
  etiqueta: string;
  /** Nombre de Bootstrap Icons sin `bi-`. */
  icono: string;
  grupo: 'Operación' | 'Catálogo' | 'Atención' | 'Finanzas';
  permiso: string;
}

export const SECCIONES: readonly SeccionPanel[] = [
  { id: 'dashboard', ruta: '/admin/dashboard', etiqueta: 'Inicio', icono: 'grid-1x2', grupo: 'Operación', permiso: 'panel.ver' },
  { id: 'pedidos', ruta: '/admin/pedidos', etiqueta: 'Pedidos', icono: 'receipt', grupo: 'Operación', permiso: 'pedidos.ver' },
  { id: 'productos', ruta: '/admin/productos', etiqueta: 'Productos', icono: 'tag', grupo: 'Catálogo', permiso: 'productos.ver' },
  { id: 'inventario', ruta: '/admin/inventario', etiqueta: 'Stock', icono: 'box-seam', grupo: 'Catálogo', permiso: 'inventario.ver' },
  { id: 'reclamaciones', ruta: '/admin/reclamaciones', etiqueta: 'Reclamaciones', icono: 'journal-text', grupo: 'Atención', permiso: 'reclamaciones.gestionar' },
  { id: 'ingresos', ruta: '/admin/ingresos', etiqueta: 'Ingresos', icono: 'graph-up-arrow', grupo: 'Finanzas', permiso: 'ingresos.ver' },
];


export function tienePermiso(perfil: PerfilUsuario | null, permiso: string): boolean {
  return perfilValido(perfil) && ROLES_PANEL.includes(perfil.rol) && perfil.permisos.includes(permiso);
}
export function seccionesPara(perfil: PerfilUsuario | null): SeccionPanel[] {
  return SECCIONES.filter(s => tienePermiso(perfil, s.permiso));
}
export interface GrupoMenu { titulo: SeccionPanel['grupo']; secciones: SeccionPanel[] }
export function menuPara(perfil: PerfilUsuario | null): GrupoMenu[] {
  const grupos: GrupoMenu[] = [];
  for (const seccion of seccionesPara(perfil)) {
    let grupo = grupos.find(g => g.titulo === seccion.grupo);
    if (!grupo) { grupo = { titulo: seccion.grupo, secciones: [] }; grupos.push(grupo); }
    grupo.secciones.push(seccion);
  }
  return grupos;
}
