import { Component, inject, signal } from '@angular/core';
import { Api } from '../core/api';
import { Opportunity, Page } from '../core/models';
import { Session } from '../core/session';
import { Ui } from '../core/ui';
import { Match } from '../shared/match';
import { SkillPicker } from '../shared/skill-picker';
import { KIT, toCents } from '../shared/ui-kit';

@Component({
  selector: 'app-opportunities',
  imports: [...KIT, Match, SkillPicker],
  template: `
    <div class="head"><h1>Oportunidades</h1><ion-button routerLink="/oportunidades/nueva">Publicar</ion-button></div>
    <ion-segment [value]="tab()" (ionChange)="change($event.detail.value)">
      <ion-segment-button value="explore"><ion-label>Explorar</ion-label></ion-segment-button>
      <ion-segment-button value="mine"><ion-label>Las que gestiono</ion-label></ion-segment-button>
    </ion-segment>
    @if (tab() === 'explore') {
      <form (ngSubmit)="load(0)">
        <div class="row">
          <ion-input class="grow" fill="outline" name="q" aria-label="Buscar" placeholder="Buscar por sector, habilidad o proyecto" [(ngModel)]="q" />
          <ion-button type="submit">Buscar</ion-button>
        </div>
        <app-skill-picker class="filter" label="Que pidan alguna de estas tecnologías" placeholder="Añade tecnologías al filtro" [max]="15" [skills]="skills()" (skillsChange)="skills.set($event); load(0)" />
        <div class="row chips">
          <button type="button" class="chip" [class.on]="!skills().length && !remote()" (click)="skills.set([]); remote.set(false); load(0)">Todos</button>
          <button type="button" class="chip" [class.on]="remote()" (click)="remote.set(!remote()); load(0)">Remoto</button>
          <button type="button" class="chip" [class.on]="budget()" (click)="budget.set(!budget())">Presupuesto</button>
        </div>
        <div class="row chips" role="group" aria-label="Ordenar"><span class="muted">Ordenar:</span>
          <button type="button" class="chip" [class.on]="!bestMatch()" [attr.aria-pressed]="!bestMatch()" (click)="bestMatch.set(false); load(0)">Más recientes</button>
          <button type="button" class="chip" [class.on]="bestMatch()" [attr.aria-pressed]="bestMatch()" (click)="bestMatch.set(true); load(0)">Las que más encajan</button>
        </div>
        @if (budget()) {
          @if (session.pro()) {
            <div class="row chips">
              <ion-input type="number" min="0" fill="outline" label="Mínimo (€)" labelPlacement="stacked" name="min" [(ngModel)]="min" />
              <ion-input type="number" min="0" fill="outline" label="Máximo (€)" labelPlacement="stacked" name="max" [(ngModel)]="max" />
              <ion-button type="submit" fill="outline">Aplicar</ion-button>
            </div>
          } @else { <p class="muted">El filtro por presupuesto es del plan Pro. Puedes probarlo en <a routerLink="/configuracion">Configuración</a>.</p> }
        }
      </form>
    }
    <div class="grid">
      @for (o of list(); track o.id) {
        <article class="card lift">
          <div class="strip" [appPixels]="o.id"></div>
          <h3>{{ o.title }}</h3>
          <small>{{ o.organizationName ?? o.publisher.displayName }}</small>
          <p class="figure">{{ o.budgetCents | euros }}</p>
          <p>{{ o.freeSlots }} {{ o.freeSlots === 1 ? 'plaza' : 'plazas' }}{{ o.remote ? ' · Remoto' : '' }}</p>
          <app-match class="skills" [opportunity]="o" />
          <div class="row between foot">
            <span>@if (o.myApplication) { <ion-badge>Solicitud {{ o.myApplication | label }}</ion-badge> } @else if (o.status !== 'OPEN') { <ion-badge>{{ o.status | label }}</ion-badge> }</span>
            <ion-button [routerLink]="['/oportunidades', o.id]">Ver proyecto</ion-button>
          </div>
        </article>
      }
    </div>
    @if (loaded() && !list().length) { <p class="empty">{{ tab() === 'mine' ? 'Todavía no has publicado ninguna oportunidad.' : 'No hay oportunidades con esos filtros.' }}</p> }
    @if (more()) { <ion-button class="more" fill="outline" expand="block" (click)="load(page + 1)">Cargar más</ion-button> }`,
  styles: `.chips { margin: 12px 0; } .filter { margin-top: 18px; } .skills { display: block; margin: 2px 0 16px; } .figure { margin: 12px 0 0; } .foot { margin-top: auto; } .more { margin-top: 12px; }`,
})
export class OpportunitiesPage {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  readonly session = inject(Session);
  readonly tab = signal<'explore' | 'mine'>('explore');
  readonly list = signal<Opportunity[]>([]);
  readonly loaded = signal(false);
  readonly more = signal(false);
  readonly skills = signal<string[]>([]);
  readonly remote = signal(false);
  readonly budget = signal(false);
  readonly bestMatch = signal(false);
  private request = 0;
  page = 0;
  q = '';
  min: number | null = null;
  max: number | null = null;

  constructor() {
    this.load(0);
  }

  change(value: unknown): void {
    this.tab.set(value as 'explore' | 'mine');
    this.load(0);
  }

  load(page: number): void {
    const request = ++this.request;
    const money = this.budget() && this.session.pro();
    this.ui.run(async () => {
      const result = this.tab() === 'mine'
        ? await this.api.get<Page<Opportunity>>('/opportunities/mine', { page })
        : await this.api.get<Page<Opportunity>>('/opportunities', {
            q: this.q, skill: this.skills().join(','), remote: this.remote() || null, bestMatch: this.bestMatch() || null, page,
            minBudget: money ? toCents(this.min) : null, maxBudget: money ? toCents(this.max) : null,
          });
      if (request !== this.request) return;
      this.page = page;
      this.list.update((l) => (page ? [...l, ...result.content] : result.content));
      this.more.set(page + 1 < result.totalPages);
      this.loaded.set(true);
    });
  }
}
