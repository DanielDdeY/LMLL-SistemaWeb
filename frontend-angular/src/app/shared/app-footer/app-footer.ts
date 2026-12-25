import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ThemeService } from '../../services/theme.service';
@Component({ selector: 'app-footer', imports: [RouterLink], templateUrl: './app-footer.html', styleUrl: './app-footer.scss' })
export class AppFooter { protected readonly theme = inject(ThemeService); protected readonly ano = new Date().getFullYear(); }
