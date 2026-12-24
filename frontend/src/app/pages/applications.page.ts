import { Component, inject, signal } from '@angular/core';
import { Api } from '../core/api';
import { Application, Page } from '../core/models';
import { Ui } from '../core/ui';
import { ApplicationCard } from '../shared/application-card';
import { KIT } from '../shared/ui-kit';

@Component({
  selector: 'app-applications',
  imports: [...KIT, ApplicationCard],
  template: `
    <h1>Solicitudes</h1>
    <p class="muted">Las rechazadas y canceladas se conservan como historial.</p>
    <ion-segment [value]="tab()" (ionChange)="change($event.detail.value)">
      <ion-segment-button value="mine"><ion-label>Como colaborador</ion-label></ion-segment-button>
      <ion-segment-button value="managed"><ion-label>En mis oportunidades</ion-label></ion-segment-button>
    </ion-segment>
    @for (a of list(); track a.id) { <app-application [application]="a" (changed)="load(0)" /> }
    @empty { @if (loaded()) { <p class="empty">No hay solicitudes ni invitaciones.</p> } }
    @if (more()) { <ion-button fill="outline" expand="block" (click)="load(page + 1)">Cargar más</ion-button> }`,
})
export class ApplicationsPage {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  readonly tab = signal<'mine' | 'managed'>('mine');
  readonly list = signal<Application[]>([]);
  readonly loaded = signal(false);
  readonly more = signal(false);
  page = 0;

  constructor() {
    this.load(0);
  }

  change(value: unknown): void {
    this.tab.set(value as 'mine' | 'managed');
    this.list.set([]);
    this.load(0);
  }

  load(page: number): void {
    const tab = this.tab();
    this.ui.run(async () => {
      const result = await this.api.get<Page<Application>>(`/applications/${tab}`, { page });
      if (tab !== this.tab()) return;
      this.page = page;
      this.list.update((l) => (page ? [...l, ...result.content] : result.content));
      this.more.set(page + 1 < result.totalPages);
      this.loaded.set(true);
    });
  }
}
