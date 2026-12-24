import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Api } from '../core/api';
import { Me, MyStats, Person } from '../core/models';
import { Session } from '../core/session';
import { Ui } from '../core/ui';
import { KIT } from '../shared/ui-kit';

@Component({
  selector: 'app-settings',
  imports: [...KIT],
  template: `
    <h1>Configuración</h1>
    <p class="muted">{{ session.user()?.email }}</p>
    <section class="card"><ion-toggle justify="space-between" [checked]="ui.dark()" (ionChange)="ui.setDark($event.detail.checked)">Modo oscuro</ion-toggle></section>
    <section class="card row between">
      <div class="grow"><h3>Plan {{ session.pro() ? 'Pro' : 'Free' }}</h3>
        <small>{{ session.pro() ? 'Proyectos sin límite, filtro por presupuesto, cambios de acuerdo y estadísticas.' : 'Hasta 3 oportunidades o proyectos propios activos. Pro (9,99 €/mes orientativos) añade filtros, cambios de acuerdo y estadísticas.' }} En esta versión no se cobra.</small></div>
      <ion-button fill="outline" (click)="plan()">{{ session.pro() ? 'Volver a Free' : 'Probar Pro' }}</ion-button>
    </section>
    @if (stats(); as s) {
      <h2>Mis estadísticas</h2>
      <div class="stats">
        <div class="card"><strong>{{ s.profile.completedProjects }}</strong><small>Proyectos terminados</small></div>
        <div class="card"><strong>{{ s.activeProjects }}</strong><small>Proyectos activos</small></div>
        <div class="card"><strong>{{ s.profile.rating === null ? '—' : (s.profile.rating | number: '1.0-1') }}</strong><small>Nota media</small></div>
        <div class="card"><strong>{{ s.applicationsAccepted }} / {{ s.applicationsSent }}</strong><small>Solicitudes aceptadas</small></div>
        <div class="card"><strong>{{ s.agreedCents | euros }}</strong><small>Remuneración acordada</small></div>
        <div class="card"><strong>{{ s.profile.followers }}</strong><small>Seguidores</small></div>
      </div>
    }
    <h2>Privacidad</h2>
    <section class="card"><p>La visibilidad del perfil y del currículum se cambia en <a routerLink="/perfil">Mi perfil</a>.</p>
      <h3>Usuarios bloqueados</h3>
      @for (p of blocked(); track p.id) { <div class="row between"><span>{{ p.displayName }}</span><button class="link" (click)="unblock(p)">Desbloquear</button></div> }
      @empty { <small>No has bloqueado a nadie.</small> }
    </section>
    <ion-button fill="outline" (click)="logout()">Cerrar sesión</ion-button>`,
  styles: `.stats { display: grid; gap: 12px; grid-template-columns: repeat(auto-fill, minmax(150px, 1fr)); } .stats .card { margin: 0; } .stats strong { display: block; font-size: 1.4rem; font-weight: 500; } ion-toggle { width: 100%; }`,
})
export class SettingsPage {
  private readonly api = inject(Api);
  private readonly router = inject(Router);
  readonly ui = inject(Ui);
  readonly session = inject(Session);
  readonly stats = signal<MyStats | null>(null);
  readonly blocked = signal<Person[]>([]);

  constructor() {
    this.loadStats();
    this.ui.run(async () => this.blocked.set(await this.api.get<Person[]>('/network/blocks')));
  }

  plan(): void {
    this.ui.run(async () => {
      this.session.updateUser(await this.api.put<Me>('/users/me/plan', { plan: this.session.pro() ? 'FREE' : 'PRO' }));
      this.loadStats();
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

  private loadStats(): void {
    if (!this.session.pro()) this.stats.set(null);
    else this.ui.run(async () => this.stats.set(await this.api.get<MyStats>('/stats/me')));
  }
}
