import { HttpErrorResponse } from '@angular/common/http';
export function mensajeError(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    const valor = error.error;
    if (valor && typeof valor === 'object' && typeof valor.mensaje === 'string') return valor.mensaje;
    if (error.status === 0) return 'No se pudo conectar. Revisa tu conexión e inténtalo de nuevo.';
    if (error.status === 401) return 'Inicia sesión para continuar.';
    if (error.status === 403) return 'No tienes permiso para esta operación.';
    if (error.status === 404) return 'No se encontró el recurso solicitado.';
  }
  return 'No se pudo completar la operación. Inténtalo de nuevo.';
}
