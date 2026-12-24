import { Component, inject, input, output, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Api } from '../core/api';
import { Application } from '../core/models';
import { Ui } from '../core/ui';
import { KIT, toCents } from './ui-kit';

@Component({
  selector: 'app-application',
  imports: [...KIT],
  template: `
    @let a = application();
    <article class="card">
      <div class="row between">
        <app-person [person]="a.person" />
        <span class="row"><ion-badge>{{ a.kind === 'REQUEST' ? 'Solicitud' : 'Invitación' }}</ion-badge><ion-badge [class.good]="a.state === 'ACCEPTED'">{{ a.state | label }}</ion-badge></span>
      </div>
      <p class="top"><a [routerLink]="['/oportunidades', a.opportunityId]"><strong>{{ a.opportunityTitle }}</strong></a> <small>{{ a.createdAt | date: 'd MMM y' }}</small></p>
      <p class="pre">{{ a.message }}</p>
      <p class="muted">{{ a.roleTitle || 'Sin función definida' }} · {{ a.amountCents | euros }}@if (a.portfolioUrl) { · <a [href]="a.portfolioUrl" target="_blank" rel="noopener noreferrer">Portfolio</a> }</p>
      @if (a.terms) { <p class="muted pre">Condiciones: {{ a.terms }}</p> }
      @if (accepting()) {
        <form class="form" (ngSubmit)="accept()">
          <p class="wide">Propón las condiciones. La otra persona tendrá que aceptarlas para entrar en el proyecto.</p>
          <ion-input label="Función" labelPlacement="stacked" fill="outline" name="role" maxlength="80" [(ngModel)]="role" />
          <ion-input label="Remuneración (€)" labelPlacement="stacked" fill="outline" type="number" min="0" step="0.01" name="amount" [(ngModel)]="amount" />
          <ion-textarea class="wide" label="Condiciones" labelPlacement="stacked" fill="outline" name="terms" maxlength="2000" [(ngModel)]="terms" />
          <div class="wide row"><ion-button type="submit">Aceptar y proponer</ion-button><ion-button fill="outline" (click)="accepting.set(false)">Volver</ion-button></div>
        </form>
      } @else {
        <div class="row">
          @if (a.canRespond) {
            <ion-button (click)="a.kind === 'REQUEST' ? prepare() : accept()">{{ a.kind === 'REQUEST' ? 'Aceptar' : 'Aceptar condiciones' }}</ion-button>
            <ion-button fill="outline" (click)="act('reject')">Rechazar</ion-button>
          }
          @if (a.canCancel) { <ion-button fill="outline" (click)="act('cancel')">Cancelar</ion-button> }
          @if (a.projectId) { <ion-button fill="outline" [routerLink]="['/proyectos', a.projectId]">Abrir proyecto</ion-button> }
        </div>
      }
    </article>`,
  styles: `.top { margin-top: 12px; }`,
})
export class ApplicationCard {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly router = inject(Router);
  readonly application = input.required<Application>();
  readonly changed = output<void>();
  readonly accepting = signal(false);
  role = '';
  amount: number | null = null;
  terms = '';

  prepare(): void {
    const a = this.application();
    this.role = a.roleTitle ?? '';
    this.amount = a.amountCents === null ? null : a.amountCents / 100;
    this.accepting.set(true);
  }

  async accept(): Promise<void> {
    const body = this.accepting() ? { roleTitle: this.role || null, amountCents: toCents(this.amount), terms: this.terms || null } : null;
    await this.ui.run(async () => {
      const a = await this.api.post<Application>(`/applications/${this.application().id}/accept`, body);
      this.router.navigate(['/proyectos', a.projectId]);
    }, 'Aceptada');
  }

  async act(action: 'reject' | 'cancel'): Promise<void> {
    if (await this.ui.run(() => this.api.post(`/applications/${this.application().id}/${action}`))) this.changed.emit();
  }
}
