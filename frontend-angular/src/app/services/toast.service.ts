import { Injectable, signal } from '@angular/core';

export type TipoToast = 'success' | 'error' | 'info';

export interface AccionToast {
  texto: string;
  ejecutar: () => void;
}

export interface Toast {
  id: number;
  mensaje: string;
  tipo: TipoToast;
  accion?: AccionToast;
}

export interface OpcionesToast {
  accion?: AccionToast;
  /** Milisegundos visibles (por defecto 4 s; errores 6 s). */
  duracionMs?: number;
}

/**
 * Avisos flotantes de la tienda. El contenedor <app-toasts> ya está en app.html.
 *   toast.exito('Agregado a tu bolsa', { accion: { texto: 'Ver bolsa', ejecutar: () => cart.abrir() } });
 *   toast.error('No se pudo validar el cupón');
 */
@Injectable({ providedIn: 'root' })
export class ToastService {
  private static readonly MAXIMO = 3;
  private siguienteId = 1;
  private readonly timers = new Map<number, ReturnType<typeof setTimeout>>();

  readonly toasts = signal<Toast[]>([]);

  mostrar(mensaje: string, tipo: TipoToast = 'info', opciones: OpcionesToast = {}): number {
    const id = this.siguienteId++;
    const toast: Toast = { id, mensaje, tipo, accion: opciones.accion };
    this.toasts.update((lista) => [...lista, toast].slice(-ToastService.MAXIMO));
    const duracion = opciones.duracionMs ?? (tipo === 'error' ? 6000 : 4000);
    this.timers.set(
      id,
      setTimeout(() => this.cerrar(id), duracion),
    );
    return id;
  }

  exito(mensaje: string, opciones?: OpcionesToast): number {
    return this.mostrar(mensaje, 'success', opciones);
  }

  error(mensaje: string, opciones?: OpcionesToast): number {
    return this.mostrar(mensaje, 'error', opciones);
  }

  info(mensaje: string, opciones?: OpcionesToast): number {
    return this.mostrar(mensaje, 'info', opciones);
  }

  cerrar(id: number): void {
    clearTimeout(this.timers.get(id));
    this.timers.delete(id);
    this.toasts.update((lista) => lista.filter((t) => t.id !== id));
  }
}
