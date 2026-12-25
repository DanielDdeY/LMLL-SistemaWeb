import { Component, inject, signal } from '@angular/core';
import { DOCUMENT } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { AppHeader } from './shared/app-header/app-header';
import { AppFooter } from './shared/app-footer/app-footer';
import { ToastsComponent } from './shared/ui/toasts';
import { ThemeService } from './services/theme.service';

@Component({
  selector: 'app-root', imports: [RouterOutlet, AppHeader, AppFooter, ToastsComponent], templateUrl: './app.html',
})
export class App {
  protected readonly theme = inject(ThemeService);
  private readonly document = inject(DOCUMENT);
  protected readonly enPanel = signal(this.document.location.pathname.startsWith('/admin'));
  constructor() {
    inject(Router).events.pipe(filter((e): e is NavigationEnd => e instanceof NavigationEnd), takeUntilDestroyed())
      .subscribe(e => {
        this.enPanel.set(e.urlAfterRedirects.split(/[?#]/)[0].startsWith('/admin'));
        this.document.defaultView?.scrollTo({ top: 0 });
      });
  }
  protected saltar(e: Event): void { e.preventDefault(); this.document.getElementById('contenido')?.focus(); }
}
