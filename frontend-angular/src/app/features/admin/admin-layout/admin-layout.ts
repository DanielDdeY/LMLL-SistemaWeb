import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ViewEncapsulation,
  computed,
  inject,
  signal,
} from '@angular/core';
import { DOCUMENT } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { AuthService } from '../../../services/auth.service';
import { ThemeService } from '../../../services/theme.service';
import { FocusTrapDirective } from '../../../shared/ui/focus-trap.directive';
import { SECCIONES, menuPara } from '../permisos';

/**
 * Layout del panel: barra lateral con las secciones que permite el rol, cabecera con el
 * usuario y "Volver a la tienda". En móvil (< 992 px) la barra lateral es un panel que se
 * abre con el botón de menú.
 * Sin encapsulación: también publica las clases `adm-*` que usan todas las páginas del panel
 * (admin-ui.scss), que se cargan solo al entrar a /admin.
 */
@Component({
  selector: 'app-admin-layout',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, FocusTrapDirective],
  templateUrl: './admin-layout.html',
  styleUrls: ['./admin-layout.scss', '../admin-ui.scss'],
  encapsulation: ViewEncapsulation.None,
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'adm', '(document:keydown.escape)': 'cerrarMenu()' },
})
export class AdminLayoutComponent {
  protected readonly auth = inject(AuthService);
  protected readonly theme = inject(ThemeService);
  private readonly router = inject(Router);
  private readonly document = inject(DOCUMENT);

  protected readonly usuario = this.auth.currentUser;
  protected readonly menu = computed(() => menuPara(this.usuario()).map(g => ({ ...g, secciones: g.secciones.filter(s => ['dashboard', 'productos', 'ingresos'].includes(s.id)) })).filter(g => g.secciones.length > 0));
  protected readonly rol = computed(() => {
    return this.usuario()?.rol === 'ROLE_ADMIN' ? 'Administrador' : 'Almacén';
  });
  /** Nombre visible: si el backend solo dio el correo, se muestra la parte antes de la @. */
  protected readonly nombre = computed(() => {
    const u = this.usuario();
    const nombre = (u?.nombre || u?.email || '').trim();
    return nombre.includes('@') ? nombre.split('@')[0] : nombre;
  });
  protected readonly iniciales = computed(() =>
    this.nombre()
      .split(/[\s._-]+/)
      .filter(Boolean)
      .slice(0, 2)
      .map((p) => p[0]!.toUpperCase())
      .join(''),
  );

  protected readonly rutaActual = signal(this.router.url);
  protected readonly seccionActual = computed(() => {
    const ruta = this.rutaActual().split(/[?#]/)[0];
    return SECCIONES.find((s) => ruta === s.ruta || ruta.startsWith(s.ruta + '/')) ?? null;
  });

  protected readonly menuAbierto = signal(false);
  /** true en escritorio (barra lateral fija); en móvil el menú se abre y cierra. */
  protected readonly escritorio = signal(true);

  constructor() {
    this.router.events
      .pipe(
        filter((e): e is NavigationEnd => e instanceof NavigationEnd),
        takeUntilDestroyed(),
      )
      .subscribe((e) => {
        this.rutaActual.set(e.urlAfterRedirects);
        this.cerrarMenu();
      });

    const consulta = this.document.defaultView?.matchMedia?.('(min-width: 992px)');
    if (consulta) {
      this.escritorio.set(consulta.matches);
      const alCambiar = (ev: MediaQueryListEvent) => {
        this.escritorio.set(ev.matches);
        if (ev.matches) this.cerrarMenu();
      };
      consulta.addEventListener('change', alCambiar);
      inject(DestroyRef).onDestroy(() => consulta.removeEventListener('change', alCambiar));
    }
  }

  protected abrirMenu(): void {
    this.menuAbierto.set(true);
  }

  protected cerrarMenu(): void {
    this.menuAbierto.set(false);
  }
}
