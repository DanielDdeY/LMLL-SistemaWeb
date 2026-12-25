import { DOCUMENT } from '@angular/common';
import { Injectable, inject } from '@angular/core';
interface GoogleId {
 initialize(config: { client_id: string; callback: (r: {credential?: string}) => void; auto_select: boolean }): void;
 renderButton(parent: HTMLElement, options: {theme: string; size: string; text: string; locale: string}): void;
}
declare global { interface Window { google?: { accounts?: { id?: GoogleId } } } }
@Injectable({ providedIn: 'root' })
export class GoogleIdentityService {
 private readonly document = inject(DOCUMENT);
 private cargando?: Promise<GoogleId | null>;
 cargar(): Promise<GoogleId | null> {
  const actual = this.document.defaultView?.google?.accounts?.id;
  if (actual) return Promise.resolve(actual);
  if (this.cargando) return this.cargando;
  this.cargando = new Promise(resolve => {
   const script = this.document.createElement('script');
   const cerrar = (valor: GoogleId | null) => { clearTimeout(tiempo); if (!valor) { script.remove(); this.cargando = undefined; } resolve(valor); };
   const tiempo = setTimeout(() => cerrar(null), 10000);
   script.src = 'https://accounts.google.com/gsi/client'; script.async = true; script.defer = true;
   script.onload = () => cerrar(this.document.defaultView?.google?.accounts?.id ?? null);
   script.onerror = () => cerrar(null);
   this.document.head.append(script);
  });
  return this.cargando;
 }
}
