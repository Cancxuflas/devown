import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, Pipe, PipeTransform, computed, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import {
  IonBadge, IonButton, IonCheckbox, IonInput, IonLabel, IonSegment, IonSegmentButton, IonSelect, IonSelectOption, IonSpinner,
  IonTextarea, IonToggle,
} from '@ionic/angular';
import { Person } from '../core/models';
import { Photos } from '../core/photos';
import { Pixels, tone } from './pixels';

/** Foto de perfil o, si no hay o no se puede ver, las iniciales. */
@Component({
  selector: 'app-avatar',
  template: `<span class="avatar" aria-hidden="true" [style.background]="color()">@if (photo(); as url) { <img [src]="url" alt="" /> } @else { {{ initials() }} }</span>`,
})
export class Avatar {
  private readonly photos = inject(Photos);
  readonly name = input.required<string>();
  readonly person = input<Pick<Person, 'id' | 'avatarId'> | null>();
  readonly color = computed(() => tone(this.person()?.id ?? this.name()));
  readonly photo = signal<string | null>(null);
  readonly initials = computed(() => this.name().split(/\s+/).map((w) => w[0]).filter(Boolean).slice(0, 2).join('').toUpperCase());

  constructor() {
    effect((onCleanup) => {
      const person = this.person();
      let current = true;
      onCleanup(() => (current = false));
      this.photo.set(null);
      if (person?.avatarId) this.photos.url(person.id, person.avatarId).then((url) => current && this.photo.set(url));
    });
  }
}

@Component({
  selector: 'app-person',
  imports: [Avatar, RouterLink],
  template: `
    <a class="person" [routerLink]="['/perfil', person().id]">
      <app-avatar [name]="person().displayName" [person]="person()" />
      <span><strong>{{ person().displayName }}</strong><small>{{ detail() ?? person().headline }}</small></span>
    </a>`,
})
export class PersonLink {
  readonly person = input.required<Person>();
  readonly detail = input<string>();
}

/** Céntimos a euros. */
@Pipe({ name: 'euros' })
export class Euros implements PipeTransform {
  transform(cents: number | null | undefined): string {
    return cents === null || cents === undefined ? 'A convenir'
      : new Intl.NumberFormat('es-ES', { style: 'currency', currency: 'EUR', maximumFractionDigits: cents % 100 ? 2 : 0 }).format(cents / 100);
  }
}

export const LABELS: Record<string, string> = {
  PENDING: 'Pendiente', ACCEPTED: 'Aceptada', REJECTED: 'Rechazada', CANCELLED: 'Cancelada', ENDED: 'Terminada',
  OPEN: 'Abierta', FILLED: 'Completa', CLOSED: 'Cerrada', ACTIVE: 'En desarrollo', FINISHED: 'Finalizado',
  SUBMITTED: 'Por revisar', APPROVED: 'Aprobada', CHANGES_REQUESTED: 'Cambios pedidos', PROPOSED: 'Propuesta', SUPERSEDED: 'Sustituida',
  PUBLIC: 'Público', CONTACTS: 'Contactos', PRIVATE: 'Solo yo', ORGANIZATION: 'Organización',
  UPDATE: 'Novedad', OPPORTUNITY: 'Oportunidad', PROJECT: 'Proyecto',
  TEAM_MANAGE: 'Gestionar equipo', TASKS_MANAGE: 'Gestionar tareas', DELIVERABLES_REVIEW: 'Validar entregas', AGREEMENTS_MANAGE: 'Gestionar acuerdos',
  ORG_UPDATE: 'Editar organización', MEMBERS_INVITE: 'Invitar miembros', MEMBERS_REMOVE: 'Expulsar miembros',
  MEMBERS_MANAGE_ROLES: 'Gestionar roles', OPPORTUNITIES_PUBLISH: 'Publicar oportunidades', PROJECTS_MANAGE: 'Gestionar proyectos',
  OWNER: 'Propietario', ADMIN: 'Administrador', MEMBER: 'Miembro', LEAD: 'Responsable', COLLABORATOR: 'Colaborador',
  USER: 'Usuario', POST: 'Publicación', COMMENT: 'Comentario', MESSAGE: 'Mensaje',
};

@Pipe({ name: 'label' })
export class Label implements PipeTransform {
  transform(value: string | null | undefined): string {
    return value ? (LABELS[value] ?? value) : '';
  }
}

/** Euros escritos en un formulario a céntimos; vacío es null. */
export function toCents(euros: number | string | null | undefined): number | null {
  return euros === null || euros === undefined || euros === '' ? null : Math.round(Number(euros) * 100);
}

export const KIT = [
  Avatar, PersonLink, Pixels, Euros, Label, DatePipe, DecimalPipe, FormsModule, RouterLink, IonBadge, IonButton, IonCheckbox, IonInput, IonLabel, IonSegment,
  IonSegmentButton, IonSelect, IonSelectOption, IonSpinner, IonTextarea, IonToggle,
];
