import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Api } from '../core/api';
import { OrgInvitation, Organization } from '../core/models';
import { Ui } from '../core/ui';
import { KIT } from '../shared/ui-kit';

@Component({
  selector: 'app-organizations',
  imports: [...KIT],
  template: `
    <div class="head"><h1>Organizaciones</h1><ion-button (click)="creating.set(!creating())">Nueva organización</ion-button></div>
    @if (creating()) {
      <form class="card form" (ngSubmit)="create()">
        <ion-input label="Nombre" labelPlacement="stacked" fill="outline" name="name" maxlength="80" [(ngModel)]="name" />
        <ion-input label="Descripción" labelPlacement="stacked" fill="outline" name="description" maxlength="500" [(ngModel)]="description" />
        <div class="wide"><ion-button type="submit">Crear</ion-button></div>
      </form>
    }
    @for (i of invitations(); track i.organizationId) {
      <section class="card row between"><span><strong>{{ i.organizationName }}</strong> te invita como {{ i.roleName | label }}</span>
        <div class="row"><ion-button (click)="answer(i, 'accept')">Aceptar</ion-button><ion-button fill="outline" (click)="answer(i, 'decline')">Rechazar</ion-button></div></section>
    }
    <div class="grid">
      @for (o of list(); track o.id) { <a class="card lift" [routerLink]="['/organizaciones', o.id]"><div class="strip" [appPixels]="o.id"></div><h3>{{ o.name }}</h3><small>{{ o.myRoleName | label }} · Plan {{ o.plan }}</small><p class="d">{{ o.description }}</p></a> }
    </div>
    @if (loaded() && !list().length) { <p class="empty">No perteneces a ninguna organización.</p> }`,
  styles: `a.card { text-decoration: none; } .d { margin: 10px 0 0; }`,
})
export class OrganizationsPage {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly router = inject(Router);
  readonly list = signal<Organization[]>([]);
  readonly invitations = signal<OrgInvitation[]>([]);
  readonly loaded = signal(false);
  readonly creating = signal(false);
  name = '';
  description = '';

  constructor() {
    this.load();
  }

  load(): void {
    this.ui.run(async () => {
      this.list.set(await this.api.get<Organization[]>('/organizations'));
      this.invitations.set(await this.api.get<OrgInvitation[]>('/organizations/invitations'));
      this.loaded.set(true);
    });
  }

  create(): void {
    this.ui.run(async () => {
      const o = await this.api.post<Organization>('/organizations', { name: this.name, description: this.description || null });
      this.router.navigate(['/organizaciones', o.id]);
    });
  }

  async answer(i: OrgInvitation, action: 'accept' | 'decline'): Promise<void> {
    if (await this.ui.run(() => this.api.post(`/organizations/${i.organizationId}/invitations/${action}`))) this.load();
  }
}
