import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
@Component({ selector: 'app-estado', imports: [RouterLink], templateUrl: './estado.html' })
export class EstadoComponent { readonly codigo = input('404'); }
