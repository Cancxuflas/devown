import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Api } from '../core/api';
import { Me, Person } from '../core/models';
import { Session } from '../core/session';
import { Ui } from '../core/ui';
import { KIT } from '../shared/ui-kit';

@Component({
  selector: 'app-settings',
  imports: [...KIT],
  template: `
    <div class="head"><h1>Configuración</h1><ion-button fill="outline" routerLink="/perfil">Volver</ion-button></div>
    <p class="muted">{{ session.user()?.email }}</p>
    <section class="card"><ion-toggle justify="space-between" [checked]="ui.dark()" (ionChange)="ui.setDark($event.detail.checked)">Modo oscuro</ion-toggle></section>
    <section class="card row between">
      <div class="grow"><h3>Plan {{ session.pro() ? 'Pro' : 'Free' }}</h3>
        <small>{{ session.pro() ? 'Proyectos sin límite, filtro por presupuesto, cambios de acuerdo y estadísticas.' : 'Hasta 3 oportunidades o proyectos propios activos. Pro (9,99 €/mes orientativos) añade filtros, cambios de acuerdo y estadísticas.' }} En esta versión no se cobra.</small></div>
      <ion-button fill="outline" (click)="plan()">{{ session.pro() ? 'Volver a Free' : 'Probar Pro' }}</ion-button>
    </section>
    <h2>Privacidad</h2>
    <section class="card"><p>La visibilidad del perfil y del currículum se cambia en <a routerLink="/perfil/editar">Editar perfil</a>.</p>
      <h3>Usuarios bloqueados</h3>
      @for (p of blocked(); track p.id) { <div class="row between"><span>{{ p.displayName }}</span><button class="link" (click)="unblock(p)">Desbloquear</button></div> }
      @empty { <small>No has bloqueado a nadie.</small> }
    </section>
    <ion-button fill="outline" (click)="logout()">Cerrar sesión</ion-button>`,
  styles: `ion-toggle { width: 100%; }`,
})
export class SettingsPage {
  private readonly api = inject(Api);
  private readonly router = inject(Router);
  readonly ui = inject(Ui);
  readonly session = inject(Session);
  readonly blocked = signal<Person[]>([]);

  constructor() {
    this.ui.run(async () => this.blocked.set(await this.api.get<Person[]>('/network/blocks')));
  }

  plan(): void {
    this.ui.run(async () => {
      this.session.updateUser(await this.api.put<Me>('/users/me/plan', { plan: this.session.pro() ? 'FREE' : 'PRO' }));
    }, 'Plan actualizado, sin cobro');
  }

  unblock(p: Person): void {
    this.ui.run(async () => {
      await this.api.delete(`/network/blocks/${p.id}`);
      this.blocked.update((l) => l.filter((x) => x.id !== p.id));
    });
  }

  async logout(): Promise<void> {
    await this.session.logout();
    this.router.navigateByUrl('/acceso');
  }
}
