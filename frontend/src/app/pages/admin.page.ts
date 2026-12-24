import { Component, inject, signal } from '@angular/core';
import { Api } from '../core/api';
import { Activity, AdminUser, Page, Report } from '../core/models';
import { Ui } from '../core/ui';
import { KIT } from '../shared/ui-kit';

type Tab = 'reports' | 'users' | 'audit';

@Component({
  selector: 'app-admin',
  imports: [...KIT],
  template: `
    <h1>Administración</h1>
    <ion-segment [value]="tab()" (ionChange)="change($event.detail.value)">
      <ion-segment-button value="reports"><ion-label>Denuncias</ion-label></ion-segment-button>
      <ion-segment-button value="users"><ion-label>Cuentas</ion-label></ion-segment-button>
      <ion-segment-button value="audit"><ion-label>Registro</ion-label></ion-segment-button>
    </ion-segment>
    @switch (tab()) {
      @case ('reports') {
        @for (r of reports(); track r.id) {
          <section class="card">
            <div class="row between"><h3>{{ r.targetType | label }} de {{ r.targetOwner.displayName }}</h3><small>{{ r.createdAt | date: 'd MMM, HH:mm' }}</small></div>
            <blockquote class="pre">{{ r.excerpt }}</blockquote>
            <p><strong>{{ r.reporter.displayName }}:</strong> {{ r.reason }}</p>
            <div class="row">
              @if (r.targetType !== 'USER') { <ion-button (click)="resolve(r, true, false)">Retirar contenido</ion-button> }
              <ion-button fill="outline" (click)="resolve(r, r.targetType !== 'USER', true)">{{ r.targetType === 'USER' ? 'Suspender cuenta' : 'Retirar y suspender' }}</ion-button>
              <ion-button fill="outline" (click)="resolve(r, false, false)">Desestimar</ion-button>
            </div>
          </section>
        } @empty { <p class="empty">No hay denuncias pendientes.</p> }
      }
      @case ('users') {
        <form class="row search" (ngSubmit)="load()"><ion-input class="grow" fill="outline" name="q" aria-label="Buscar cuenta" placeholder="Nombre o email" [(ngModel)]="q" /><ion-button type="submit">Buscar</ion-button></form>
        @for (u of users(); track u.id) {
          <section class="card row between"><div><h3>{{ u.displayName }}</h3><small>{{ u.email }}</small></div>
            <div class="row"><ion-badge [class.good]="u.status === 'ACTIVE'">{{ u.status === 'ACTIVE' ? 'Activa' : 'Suspendida' }}</ion-badge>
              @if (u.role !== 'ADMIN') { <ion-button fill="outline" (click)="toggle(u)">{{ u.status === 'ACTIVE' ? 'Suspender' : 'Reactivar' }}</ion-button> }</div></section>
        }
      }
      @case ('audit') { <section class="card">@for (a of audit(); track a.id) { <p><small>{{ a.createdAt | date: 'd MMM, HH:mm' }}</small> <strong>{{ a.actor.displayName }}</strong> · {{ a.detail }}</p> }</section> }
    }`,
  styles: `blockquote { margin: 10px 0; padding-left: 12px; border-left: 3px solid var(--line); } .search { margin-bottom: 12px; }`,
})
export class AdminPage {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  readonly tab = signal<Tab>('reports');
  readonly reports = signal<Report[]>([]);
  readonly users = signal<AdminUser[]>([]);
  readonly audit = signal<Activity[]>([]);
  q = '';

  constructor() {
    this.load();
  }

  change(value: unknown): void {
    this.tab.set(value as Tab);
    this.load();
  }

  load(): void {
    this.ui.run(async () => {
      if (this.tab() === 'reports') this.reports.set((await this.api.get<Page<Report>>('/admin/reports', { size: 50 })).content);
      if (this.tab() === 'users') this.users.set((await this.api.get<Page<AdminUser>>('/admin/users', { q: this.q, size: 50 })).content);
      if (this.tab() === 'audit') this.audit.set((await this.api.get<Page<Activity>>('/admin/audit', { size: 50 })).content);
    });
  }

  async resolve(r: Report, removeContent: boolean, suspendUser: boolean): Promise<void> {
    if (suspendUser && !(await this.ui.confirm('Suspender cuenta', `${r.targetOwner.displayName} perderá el acceso al momento.`, 'Suspender'))) return;
    if (await this.ui.run(() => this.api.post(`/admin/reports/${r.id}/resolve`, { removeContent, suspendUser }), 'Denuncia resuelta')) this.load();
  }

  async toggle(u: AdminUser): Promise<void> {
    const status = u.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE';
    if (await this.ui.run(() => this.api.patch(`/admin/users/${u.id}/status`, { status }))) this.load();
  }
}
