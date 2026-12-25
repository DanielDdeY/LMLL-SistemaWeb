export type Rol = 'ROLE_ADMIN' | 'ROLE_ALMACENERO' | 'ROLE_CLIENTE';
export const ROLES_PANEL: readonly Rol[] = ['ROLE_ADMIN', 'ROLE_ALMACENERO'];

export interface PerfilUsuario {
  id: number;
  nombre: string;
  email: string;
  telefono: string | null;
  direccion: string | null;
  rol: Rol;
  roles: readonly string[];
  permisos: readonly string[];
  expiraEn: string;
}
export interface LoginRequest { username: string; password: string }
export interface RegistroRequest {
  nombre: string;
  email: string;
  password: string;
  telefono?: string;
  direccion?: string;
}
export interface GoogleAuthConfig { enabled: boolean; clientId: string }

export function perfilValido(valor: PerfilUsuario | null): valor is PerfilUsuario {
  return !!valor && ['ROLE_ADMIN', 'ROLE_ALMACENERO', 'ROLE_CLIENTE'].includes(valor.rol)
    && Array.isArray(valor.roles) && valor.roles.includes(valor.rol) && Number.isFinite(Date.parse(valor.expiraEn))
    && Date.parse(valor.expiraEn) > Date.now() && Array.isArray(valor.permisos);
}
