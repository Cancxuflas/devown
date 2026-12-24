import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { IonIcon } from '@ionic/angular';
import { addIcons } from 'ionicons';
import { briefcaseOutline, chatbubbleOutline, homeOutline, peopleOutline, searchOutline } from 'ionicons/icons';
import { Realtime } from '../core/realtime';
import { Session } from '../core/session';

@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, IonIcon],
  template: `
    <aside class="side">
      <a class="brand" routerLink="/inicio">devown_</a>
      <nav aria-label="Principal">
        <p>RED PROFESIONAL</p>
        @for (l of links; track l.path) { <a [routerLink]="l.path" routerLinkActive="on">{{ l.text }}</a> }
        <hr />
        <a routerLink="/perfil" routerLinkActive="on" [routerLinkActiveOptions]="{ exact: true }">Mi perfil</a>
        <a routerLink="/configuracion" routerLinkActive="on">Configuración</a>
        @if (session.user()?.role === 'ADMIN') { <a routerLink="/administracion" routerLinkActive="on">Administración</a> }
      </nav>
    </aside>
    <div class="main">
      <header class="top">
        <a class="brand" routerLink="/inicio">devown_</a>
        <span class="crumb">Espacio personal / {{ session.user()?.displayName }}</span>
        <nav aria-label="Cuenta">
          <a class="only-mobile" routerLink="/solicitudes">Solicitudes</a>
          <a routerLink="/avisos">Avisos @if (realtime.unread()) { <b class="count">{{ realtime.unread() }}</b> }</a>
          <a routerLink="/configuracion">Mi cuenta</a>
        </nav>
      </header>
      <main class="scroll"><div class="page"><router-outlet /></div></main>
      <nav class="bottom" aria-label="Principal">
        @for (t of tabs; track t.path) {
          <a [routerLink]="t.path" routerLinkActive="on"><ion-icon [name]="t.icon" aria-hidden="true" />{{ t.text }}</a>
        }
      </nav>
    </div>`,
  styleUrl: './shell.scss',
})
export class Shell {
  readonly session = inject(Session);
  readonly realtime = inject(Realtime);
  readonly links = [
    { path: '/inicio', text: 'Inicio' }, { path: '/oportunidades', text: 'Oportunidades' }, { path: '/profesionales', text: 'Profesionales' },
    { path: '/red', text: 'Mi red' }, { path: '/mensajes', text: 'Mensajes' }, { path: '/proyectos', text: 'Mis proyectos' },
    { path: '/solicitudes', text: 'Solicitudes' }, { path: '/organizaciones', text: 'Organizaciones' },
  ];
  readonly tabs = [
    { path: '/inicio', text: 'Inicio', icon: 'home-outline' }, { path: '/oportunidades', text: 'Explorar', icon: 'search-outline' },
    { path: '/red', text: 'Red', icon: 'people-outline' }, { path: '/mensajes', text: 'Chat', icon: 'chatbubble-outline' },
    { path: '/proyectos', text: 'Proyectos', icon: 'briefcase-outline' },
  ];

  constructor() {
    addIcons({ briefcaseOutline, chatbubbleOutline, homeOutline, peopleOutline, searchOutline });
  }
}
