import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../services/auth.service';
import { ThemeService } from '../../services/theme.service';
import { FocusTrapDirective } from '../ui/focus-trap.directive';

@Component({
  selector: 'app-header', imports: [RouterLink, FocusTrapDirective],
  templateUrl: './app-header.html', styleUrls: ['./app-header.scss', './app-header-menu.scss'],
  host: { '(document:keydown.escape)': 'abierto.set(false)' },
})
export class AppHeader {
  protected readonly auth = inject(AuthService);
  protected readonly theme = inject(ThemeService);
  protected readonly abierto = signal(false);
  constructor() { this.auth.verificarSesion().subscribe({ error: () => undefined }); }
}
