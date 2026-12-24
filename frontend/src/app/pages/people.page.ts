import { Component, inject, input, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Api } from '../core/api';
import { Page, Profile } from '../core/models';
import { Session } from '../core/session';
import { Ui } from '../core/ui';
import { SkillName, SkillPicker } from '../shared/skill-picker';
import { KIT, toCents } from '../shared/ui-kit';

@Component({
  selector: 'app-people',
  imports: [...KIT, SkillName, SkillPicker],
  template: `
    <h1>Profesionales</h1>
    @if (oportunidad()) { <p class="muted">Elige a quién quieres invitar a tu oportunidad.</p> }
    <form class="row search" (ngSubmit)="load(0)">
      <ion-input class="grow" fill="outline" name="q" aria-label="Nombre o especialidad" placeholder="Nombre o especialidad" [(ngModel)]="q" />
      <app-skill-picker class="grow" label="Que tengan todas estas habilidades" placeholder="Añade habilidades" [max]="15" [skills]="skills" (skillsChange)="skills = $event; load(0)" />
      <ion-button type="submit">Buscar</ion-button>
    </form>
    <div class="grid">
      @for (p of list(); track p.id) {
        <article class="card lift">
          <div class="strip" [appPixels]="p.id"></div>
          <app-person [person]="p" />
          <p class="muted loc">{{ p.location }}</p>
          <div class="row">@for (s of p.skills; track s) { <span class="chip">{{ s | skill }}</span> }</div>
          @if (oportunidad() && p.id !== session.userId) { <ion-button class="invite" (click)="target.set(p)">Invitar</ion-button> }
        </article>
      }
    </div>
    @if (target(); as t) {
      <form class="card form panel" (ngSubmit)="invite(t)">
        <h3 class="wide">Invitar a {{ t.displayName }}</h3>
        <ion-textarea class="wide" label="Mensaje" labelPlacement="stacked" fill="outline" name="message" maxlength="2000" [(ngModel)]="message" />
        <ion-input label="Función" labelPlacement="stacked" fill="outline" name="role" maxlength="80" [(ngModel)]="role" />
        <ion-input label="Remuneración (€)" labelPlacement="stacked" fill="outline" type="number" min="0" step="0.01" name="amount" [(ngModel)]="amount" />
        <ion-textarea class="wide" label="Condiciones" labelPlacement="stacked" fill="outline" name="terms" maxlength="2000" [(ngModel)]="terms" />
        <div class="wide row"><ion-button type="submit">Enviar invitación</ion-button><ion-button fill="outline" (click)="target.set(null)">Cancelar</ion-button></div>
      </form>
    }
    @if (loaded() && !list().length) { <p class="empty">No hay profesionales con esos criterios.</p> }
    @if (more()) { <ion-button class="invite" fill="outline" expand="block" (click)="load(page + 1)">Cargar más</ion-button> }`,
  styles: `.search { margin: 14px 0; } .loc { margin: 10px 0 8px; } .invite { margin-top: 12px; } .panel { margin-top: 14px; position: sticky; bottom: 0; z-index: 2; box-shadow: 0 -4px 16px #0002; }`,
})
export class PeoplePage {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly router = inject(Router);
  readonly session = inject(Session);
  /** Llega en la URL cuando se busca a quién invitar. */
  readonly oportunidad = input<string>();
  readonly list = signal<Profile[]>([]);
  readonly loaded = signal(false);
  readonly more = signal(false);
  readonly target = signal<Profile | null>(null);
  page = 0;
  q = '';
  skills: string[] = [];
  private request = 0;
  message = '';
  role = '';
  terms = '';
  amount: number | null = null;

  constructor() {
    this.load(0);
  }

  load(page: number): void {
    const request = ++this.request;
    this.ui.run(async () => {
      const result = await this.api.get<Page<Profile>>('/users', { q: this.q, skill: this.skills.join(','), page });
      if (request !== this.request) return; // llega tarde: el filtro ya ha cambiado
      this.page = page;
      this.list.update((l) => (page ? [...l, ...result.content] : result.content));
      this.more.set(page + 1 < result.totalPages);
      this.loaded.set(true);
    });
  }

  invite(p: Profile): void {
    const body = { userId: p.id, message: this.message, roleTitle: this.role, amountCents: toCents(this.amount), terms: this.terms || null };
    this.ui.run(async () => {
      await this.api.post(`/opportunities/${this.oportunidad()}/invitations`, body);
      this.router.navigate(['/oportunidades', this.oportunidad()]);
    }, 'Invitación enviada');
  }
}
