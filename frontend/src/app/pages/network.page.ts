import { Component, inject, signal } from '@angular/core';
import { Api } from '../core/api';
import { Collaborator, ContactRequest, Page, Person } from '../core/models';
import { Ui } from '../core/ui';
import { KIT } from '../shared/ui-kit';

type Tab = 'contacts' | 'following' | 'followers' | 'collaborators';

@Component({
  selector: 'app-network',
  imports: [...KIT],
  template: `
    <div class="head"><h1>Mi red</h1><ion-button fill="outline" routerLink="/profesionales">Buscar profesionales</ion-button></div>
    @if (requests().length) {
      <h2>Solicitudes de contacto</h2>
      @for (r of requests(); track r.person.id) {
        <section class="card row between">
          <app-person [person]="r.person" />
          <div class="row">
            @if (r.received) { <ion-button (click)="answer(r, true)">Aceptar</ion-button> }
            <ion-button fill="outline" (click)="answer(r, false)">{{ r.received ? 'Rechazar' : 'Cancelar' }}</ion-button>
          </div>
        </section>
      }
    }
    <ion-segment [scrollable]="true" [value]="tab()" (ionChange)="change($event.detail.value)">
      <ion-segment-button value="contacts"><ion-label>Contactos</ion-label></ion-segment-button>
      <ion-segment-button value="following"><ion-label>Siguiendo</ion-label></ion-segment-button>
      <ion-segment-button value="followers"><ion-label>Seguidores</ion-label></ion-segment-button>
      <ion-segment-button value="collaborators"><ion-label>Colaboradores</ion-label></ion-segment-button>
    </ion-segment>
    @if (tab() === 'collaborators') {
      <p class="muted">Personas con las que ya has terminado algún proyecto.</p>
      <div class="grid">@for (c of collaborators(); track c.person.id) { <section class="card"><app-person [person]="c.person" [detail]="c.projects + (c.projects === 1 ? ' proyecto' : ' proyectos') + ' · ' + c.lastProject" /></section> }</div>
    } @else {
      <div class="grid">@for (p of people(); track p.id) { <section class="card"><app-person [person]="p" /></section> }</div>
    }
    @if (loaded() && !(tab() === 'collaborators' ? collaborators().length : people().length)) { <p class="empty">Todavía no hay nadie aquí.</p> }
    @if (more()) { <ion-button fill="outline" expand="block" (click)="load(page + 1)">Cargar más</ion-button> }`,
})
export class NetworkPage {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  readonly tab = signal<Tab>('contacts');
  readonly requests = signal<ContactRequest[]>([]);
  readonly people = signal<Person[]>([]);
  readonly collaborators = signal<Collaborator[]>([]);
  readonly loaded = signal(false);
  readonly more = signal(false);
  page = 0;

  constructor() {
    this.load(0);
    this.loadRequests();
  }

  change(value: unknown): void {
    this.tab.set(value as Tab);
    this.people.set([]);
    this.loaded.set(false);
    this.load(0);
  }

  load(page: number): void {
    const tab = this.tab();
    this.ui.run(async () => {
      if (tab === 'collaborators') {
        this.collaborators.set(await this.api.get<Collaborator[]>('/collaborators'));
        this.more.set(false);
      } else {
        const result = await this.api.get<Page<Person>>(`/network/${tab}`, { page });
        if (tab !== this.tab()) return;
        this.page = page;
        this.people.update((l) => (page ? [...l, ...result.content] : result.content));
        this.more.set(page + 1 < result.totalPages);
      }
      this.loaded.set(true);
    });
  }

  answer(r: ContactRequest, accept: boolean): void {
    const path = `/network/contacts/${r.person.id}`;
    this.ui.run(async () => {
      await (accept ? this.api.post(`${path}/accept`) : this.api.delete(path));
      this.loadRequests();
      this.load(0);
    });
  }

  private loadRequests(): void {
    this.ui.run(async () => this.requests.set(await this.api.get<ContactRequest[]>('/network/contact-requests')));
  }
}
