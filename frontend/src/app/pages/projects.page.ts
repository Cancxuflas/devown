import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Api } from '../core/api';
import { Project, ProjectSummary } from '../core/models';
import { Ui } from '../core/ui';
import { KIT } from '../shared/ui-kit';

@Component({
  selector: 'app-projects',
  imports: [...KIT],
  template: `
    <div class="head"><h1>Mis proyectos</h1><ion-button (click)="creating.set(!creating())">Nuevo proyecto</ion-button></div>
    @if (creating()) {
      <form class="card form" (ngSubmit)="create()">
        <ion-input label="Nombre" labelPlacement="stacked" fill="outline" name="name" maxlength="120" [(ngModel)]="name" />
        <ion-input label="Fecha de entrega" labelPlacement="stacked" fill="outline" type="date" name="due" [(ngModel)]="due" />
        <ion-textarea class="wide" label="Descripción" labelPlacement="stacked" fill="outline" name="description" maxlength="4000" [(ngModel)]="description" />
        <div class="wide"><ion-button type="submit">Crear</ion-button></div>
      </form>
    }
    <div class="grid">
      @for (p of list(); track p.id) {
        <a class="card lift" [routerLink]="['/proyectos', p.id]">
          <div class="strip" [appPixels]="p.id"></div>
          <div class="row between"><h3>{{ p.name }}</h3><ion-badge [class.good]="p.status === 'FINISHED'">{{ p.status | label }}</ion-badge></div>
          <small>{{ p.memberCount }} {{ p.memberCount === 1 ? 'miembro' : 'miembros' }}@if (p.dueDate) { · Entrega {{ p.dueDate | date: 'dd/MM' }} }</small>
          @if (p.myStatus === 'PENDING') { <p class="pending"><strong>Tienes condiciones por aceptar</strong></p> }
          @else { <div class="bar"><i [style.width.%]="p.totalTasks ? (100 * p.doneTasks) / p.totalTasks : 0"></i></div><small>{{ p.doneTasks }} de {{ p.totalTasks }} tareas completadas</small> }
        </a>
      }
    </div>
    @if (loaded() && !list().length) { <p class="empty">Aquí aparecerán los proyectos en los que participes.</p> }`,
  styles: `a.card { text-decoration: none; } .pending { margin: 12px 0 0; }`,
})
export class ProjectsPage {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly router = inject(Router);
  readonly list = signal<ProjectSummary[]>([]);
  readonly loaded = signal(false);
  readonly creating = signal(false);
  name = '';
  due = '';
  description = '';

  constructor() {
    this.ui.run(async () => {
      this.list.set(await this.api.get<ProjectSummary[]>('/projects'));
      this.loaded.set(true);
    });
  }

  create(): void {
    this.ui.run(async () => {
      const p = await this.api.post<Project>('/projects', { name: this.name, description: this.description || null, dueDate: this.due || null });
      this.router.navigate(['/proyectos', p.id]);
    });
  }
}
