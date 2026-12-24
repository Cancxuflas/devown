import { Component, OnInit, inject, input, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Api } from '../core/api';
import { Opportunity, Organization } from '../core/models';
import { skillValue } from '../core/skills';
import { Ui } from '../core/ui';
import { SkillPicker } from '../shared/skill-picker';
import { KIT, toCents } from '../shared/ui-kit';

@Component({
  selector: 'app-opportunity-form',
  imports: [...KIT, SkillPicker],
  template: `
    <h1>{{ id() ? 'Editar oportunidad' : 'Publicar una oportunidad' }}</h1>
    @if (form(); as f) {
      <form class="card form" (ngSubmit)="save()">
        <ion-input class="wide" label="Título" labelPlacement="stacked" fill="outline" name="title" maxlength="120" [(ngModel)]="f.title" />
        <ion-textarea class="wide" label="Qué necesitas" labelPlacement="stacked" fill="outline" name="description" maxlength="4000" [rows]="5" [autoGrow]="true" [(ngModel)]="f.description" />
        <ion-input label="Sector" labelPlacement="stacked" fill="outline" name="sector" maxlength="60" [(ngModel)]="f.sector" />
        <app-skill-picker class="wide" label="Habilidades que buscas" [max]="15" [(skills)]="f.skills" />
        <ion-input label="Presupuesto total (€)" labelPlacement="stacked" fill="outline" type="number" min="0" step="0.01" name="budget" [(ngModel)]="f.budget" />
        <ion-input label="Plazas" labelPlacement="stacked" fill="outline" type="number" min="1" max="50" name="slots" [(ngModel)]="f.slots" />
        <ion-input label="Fecha límite" labelPlacement="stacked" fill="outline" type="date" name="dueDate" [(ngModel)]="f.dueDate" />
        <ion-input label="Ubicación" labelPlacement="stacked" fill="outline" name="location" maxlength="120" [(ngModel)]="f.location" />
        @if (!id()) {
          <ion-select label="Publicar como" labelPlacement="stacked" fill="outline" interface="popover" name="org" [(ngModel)]="f.organizationId">
            <ion-select-option value="">Profesional independiente</ion-select-option>
            @for (o of orgs(); track o.id) { <ion-select-option [value]="o.id">{{ o.name }}</ion-select-option> }
          </ion-select>
        }
        <ion-select label="Visibilidad" labelPlacement="stacked" fill="outline" interface="popover" name="visibility" [(ngModel)]="f.visibility">
          <ion-select-option value="PUBLIC">Pública</ion-select-option><ion-select-option value="CONTACTS">Solo contactos</ion-select-option>
          @if (f.organizationId) { <ion-select-option value="ORGANIZATION">Solo la organización</ion-select-option> }
        </ion-select>
        <ion-toggle class="wide" name="remote" [(ngModel)]="f.remote" justify="start" labelPlacement="end">Se puede hacer en remoto</ion-toggle>
        <div class="wide row"><ion-button type="submit" [disabled]="busy()">Guardar</ion-button><ion-button fill="outline" [routerLink]="id() ? ['/oportunidades', id()] : '/oportunidades'">Cancelar</ion-button></div>
      </form>
    }`,
})
export class OpportunityFormPage implements OnInit {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly router = inject(Router);
  readonly id = input<string>();
  readonly orgs = signal<Organization[]>([]);
  readonly busy = signal(false);
  readonly form = signal<ReturnType<OpportunityFormPage['empty']> | null>(null);

  ngOnInit(): void {
    this.ui.run(async () => {
      const id = this.id();
      if (id) {
        const o = await this.api.get<Opportunity>(`/opportunities/${id}`);
        this.form.set({
          title: o.title, description: o.description, sector: o.sector ?? '', skills: [...new Set(o.skills.map(skillValue))],
          budget: o.budgetCents === null ? null : o.budgetCents / 100, slots: o.slots, remote: o.remote, location: o.location ?? '',
          dueDate: o.dueDate ?? '', visibility: o.visibility, organizationId: o.organizationId ?? '',
        });
      } else {
        this.form.set(this.empty());
        const orgs = await this.api.get<Organization[]>('/organizations');
        this.orgs.set(orgs.filter((o) => o.myPermissions.includes('OPPORTUNITIES_PUBLISH')));
      }
    });
  }

  async save(): Promise<void> {
    const f = this.form()!;
    const body = {
      title: f.title, description: f.description, sector: f.sector, location: f.location, remote: f.remote, visibility: f.visibility,
      organizationId: f.organizationId || null, dueDate: f.dueDate || null, slots: Number(f.slots), budgetCents: toCents(f.budget),
      skills: f.skills,
    };
    this.busy.set(true);
    await this.ui.run(async () => {
      const id = this.id();
      const saved = await (id ? this.api.put<Opportunity>(`/opportunities/${id}`, body) : this.api.post<Opportunity>('/opportunities', body));
      this.router.navigate(['/oportunidades', saved.id]);
    }, 'Oportunidad guardada');
    this.busy.set(false);
  }

  private empty() {
    return {
      title: '', description: '', sector: '', skills: [] as string[], budget: null as number | null, slots: 1, remote: true, location: '', dueDate: '',
      visibility: 'PUBLIC' as Opportunity['visibility'], organizationId: '',
    };
  }
}
