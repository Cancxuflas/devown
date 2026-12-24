import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { IonIcon } from '@ionic/angular';
import { addIcons } from 'ionicons';
import {
  briefcaseOutline, businessOutline, chatbubbleOutline, fileTrayOutline, homeOutline, notificationsOutline, peopleOutline, personOutline, searchOutline,
  settingsOutline, shieldOutline, sparklesOutline,
} from 'ionicons/icons';
import { Realtime } from '../core/realtime';
import { Session } from '../core/session';
import { Avatar } from '../shared/ui-kit';

@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, IonIcon, Avatar],
  template: `
    <aside class="side">
      <a class="brand" routerLink="/inicio" aria-label="Devown, inicio">devown<i class="cursor">_</i></a>
      <nav aria-label="Principal">
        @for (l of links; track l.path) { <a [routerLink]="l.path" routerLinkActive="on"><ion-icon [name]="l.icon" aria-hidden="true" />{{ l.text }}</a> }
        <hr />
        <a routerLink="/perfil" routerLinkActive="on" [routerLinkActiveOptions]="{ exact: true }"><ion-icon name="person-outline" aria-hidden="true" />Mi perfil</a>
        <a routerLink="/configuracion" routerLinkActive="on"><ion-icon name="settings-outline" aria-hidden="true" />Configuración</a>
        @if (session.user()?.role === 'ADMIN') { <a routerLink="/administracion" routerLinkActive="on"><ion-icon name="shield-outline" aria-hidden="true" />Administración</a> }
      </nav>
    </aside>
    <div class="main">
      <header class="top">
        <a class="brand" routerLink="/inicio" aria-label="Devown, inicio">devown<i class="cursor">_</i></a>
        <span class="crumb">Espacio personal / {{ session.user()?.displayName }}</span>
        <nav aria-label="Cuenta">
          <a class="only-mobile tool" routerLink="/solicitudes" aria-label="Solicitudes" title="Solicitudes"><ion-icon name="file-tray-outline" aria-hidden="true" /></a>
          <a class="bell tool" routerLink="/avisos" title="Avisos" [attr.aria-label]="realtime.unread() ? 'Avisos, ' + realtime.unread() + ' sin leer' : 'Avisos'"><ion-icon name="notifications-outline" aria-hidden="true" /><span class="text">Avisos</span>@if (realtime.unread(); as n) { <b class="count">{{ n > 99 ? '99+' : n }}</b> }</a>
          <a routerLink="/perfil" aria-label="Mi perfil" title="Mi perfil"><app-avatar [name]="session.user()?.displayName ?? ''" [person]="session.user()" /></a>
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
    { path: '/inicio', text: 'Inicio', icon: 'home-outline' }, { path: '/oportunidades', text: 'Oportunidades', icon: 'sparkles-outline' },
    { path: '/profesionales', text: 'Profesionales', icon: 'search-outline' }, { path: '/red', text: 'Mi red', icon: 'people-outline' },
    { path: '/mensajes', text: 'Mensajes', icon: 'chatbubble-outline' }, { path: '/proyectos', text: 'Mis proyectos', icon: 'briefcase-outline' },
    { path: '/solicitudes', text: 'Solicitudes', icon: 'file-tray-outline' }, { path: '/organizaciones', text: 'Organizaciones', icon: 'business-outline' },
  ];
  readonly tabs = [
    { path: '/inicio', text: 'Inicio', icon: 'home-outline' }, { path: '/oportunidades', text: 'Explorar', icon: 'search-outline' },
    { path: '/red', text: 'Red', icon: 'people-outline' }, { path: '/mensajes', text: 'Chat', icon: 'chatbubble-outline' },
    { path: '/proyectos', text: 'Proyectos', icon: 'briefcase-outline' },
  ];

  constructor() {
    addIcons({
      briefcaseOutline, businessOutline, chatbubbleOutline, fileTrayOutline, homeOutline, notificationsOutline, peopleOutline, personOutline, searchOutline,
      settingsOutline, shieldOutline, sparklesOutline,
    });
  }
}
