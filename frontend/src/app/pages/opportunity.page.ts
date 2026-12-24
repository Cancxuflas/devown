import { Component, effect, inject, input, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Api } from '../core/api';
import { Application, Conversation, Opportunity, Page } from '../core/models';
import { Ui } from '../core/ui';
import { ApplicationCard } from '../shared/application-card';
import { KIT, toCents } from '../shared/ui-kit';

@Component({
  selector: 'app-opportunity',
  imports: [...KIT, ApplicationCard],
  template: `
    @if (item(); as o) {
      <div class="banner" [appPixels]="o.id"></div>
      <div class="head">
        <div><h1>{{ o.title }}</h1><p class="muted">{{ o.organizationName ?? 'Profesional independiente' }}</p></div>
        <ion-badge [class.good]="o.status === 'OPEN'">{{ o.status | label }}</ion-badge>
      </div>
      <section class="card">
        <app-person [person]="o.publisher" />
        <p class="pre body">{{ o.description }}</p>
        <div class="row">@for (s of o.skills; track s) { <span class="chip">{{ s }}</span> }</div>
        <dl class="facts">
          <div><dt>Presupuesto</dt><dd>{{ o.budgetCents | euros }}</dd></div>
          <div><dt>Plazas libres</dt><dd>{{ o.freeSlots }} de {{ o.slots }}</dd></div>
          <div><dt>Lugar</dt><dd>{{ o.remote ? 'Remoto' : (o.location ?? 'Presencial') }}</dd></div>
          @if (o.dueDate) { <div><dt>Hasta el</dt><dd>{{ o.dueDate | date: 'd/MM/y' }}</dd></div> }
        </dl>
        <div class="row">
          @if (o.projectId) { <ion-button [routerLink]="['/proyectos', o.projectId]">Abrir proyecto</ion-button> }
          @if (o.canManage) {
            @if (o.status !== 'CLOSED') {
              <ion-button fill="outline" [routerLink]="['/oportunidades', o.id, 'editar']">Editar</ion-button>
              <ion-button fill="outline" (click)="close(o)">Cerrar</ion-button>
            }
            @if (o.status === 'OPEN') { <ion-button fill="outline" routerLink="/profesionales" [queryParams]="{ oportunidad: o.id }">Buscar e invitar</ion-button> }
          } @else {
            @if (o.myApplication) { <ion-badge>Tu solicitud: {{ o.myApplication | label }}</ion-badge> <a class="link" routerLink="/solicitudes">Ver solicitud</a> }
            @else if (o.status === 'OPEN' && !applying()) { <ion-button (click)="applying.set(true)">Solicitar participar</ion-button> }
            <ion-button fill="outline" (click)="message(o)">Mensaje</ion-button>
            <button class="link" (click)="report(o)">Denunciar</button>
          }
        </div>
      </section>
      @if (applying()) {
        <form class="card form" (ngSubmit)="apply(o)">
          <ion-textarea class="wide" label="Preséntate" labelPlacement="stacked" fill="outline" name="message" maxlength="2000" [rows]="4" [(ngModel)]="text" />
          <ion-input label="Función" labelPlacement="stacked" fill="outline" name="role" maxlength="80" [(ngModel)]="role" />
          <ion-input label="Remuneración propuesta (€)" labelPlacement="stacked" fill="outline" type="number" min="0" step="0.01" name="amount" [(ngModel)]="amount" />
          <ion-input class="wide" label="Enlace a tu portfolio" labelPlacement="stacked" fill="outline" type="url" name="url" [(ngModel)]="url" />
          <div class="wide row"><ion-button type="submit">Enviar solicitud</ion-button><ion-button fill="outline" (click)="applying.set(false)">Cancelar</ion-button></div>
        </form>
      }
      @if (o.canManage) {
        <h2>Solicitudes e invitaciones</h2>
        @for (a of applications(); track a.id) { <app-application [application]="a" (changed)="load(o.id)" /> }
        @empty { <p class="empty">Todavía no hay solicitudes.</p> }
      }
    } @else if (error()) { <p class="empty">{{ error() }}</p> } @else { <p class="empty"><ion-spinner /></p> }`,
  styles: `.body { margin: 14px 0; font-size: 1.06rem; } .facts { display: flex; flex-wrap: wrap; gap: 14px 36px; margin: 20px 0; } dt { color: var(--muted); font-size: .84rem; } dd { margin: 0; font-family: var(--display); font-size: 1.9rem; line-height: 1.1; }`,
})
export class OpportunityPage {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly router = inject(Router);
  readonly id = input.required<string>();
  readonly item = signal<Opportunity | null>(null);
  readonly error = signal('');
  readonly applications = signal<Application[]>([]);
  readonly applying = signal(false);
  text = '';
  role = '';
  url = '';
  amount: number | null = null;

  constructor() {
    effect(() => void this.load(this.id()));
  }

  async load(id: string): Promise<void> {
    try {
      const o = await this.api.get<Opportunity>(`/opportunities/${id}`);
      this.item.set(o);
      if (o.canManage) this.applications.set((await this.api.get<Page<Application>>(`/opportunities/${id}/applications`, { size: 50 })).content);
    } catch (e) {
      this.error.set(this.ui.message(e));
    }
  }

  async apply(o: Opportunity): Promise<void> {
    const body = { message: this.text, roleTitle: this.role || null, portfolioUrl: this.url || null, amountCents: toCents(this.amount) };
    if (await this.ui.run(() => this.api.post(`/opportunities/${o.id}/applications`, body), 'Solicitud enviada')) {
      this.applying.set(false);
      this.load(o.id);
    }
  }

  async close(o: Opportunity): Promise<void> {
    if (!(await this.ui.confirm('Cerrar oportunidad', 'Dejará de admitir solicitudes. El proyecto y su equipo se mantienen.', 'Cerrar'))) return;
    this.ui.run(async () => this.item.set(await this.api.post<Opportunity>(`/opportunities/${o.id}/close`)));
  }

  async message(o: Opportunity): Promise<void> {
    const content = await this.ui.prompt(`Mensaje para ${o.publisher.displayName}`, 'Escribe tu mensaje');
    if (!content) return;
    this.ui.run(async () => {
      const c = await this.api.post<Conversation>('/conversations', { userId: o.publisher.id, content });
      this.router.navigate(['/mensajes', c.id]);
    });
  }

  async report(o: Opportunity): Promise<void> {
    const reason = await this.ui.prompt('Denunciar oportunidad', '¿Qué ocurre?', 'Denunciar');
    if (reason) this.ui.run(() => this.api.post('/reports', { targetType: 'OPPORTUNITY', targetId: o.id, reason }), 'Gracias, lo revisaremos');
  }
}
