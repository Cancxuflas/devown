import { Component, effect, inject, input, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Api } from '../core/api';
import { OrgMember, OrgPermission, OrgRole, Organization, Page } from '../core/models';
import { Session } from '../core/session';
import { Ui } from '../core/ui';
import { KIT } from '../shared/ui-kit';

@Component({
  selector: 'app-organization',
  imports: [...KIT],
  template: `
    @if (org(); as o) {
      <div class="head"><div><h1>{{ o.name }}</h1><p class="muted">{{ o.description }}</p></div><ion-badge>Plan {{ o.plan }}</ion-badge></div>
      @if (can('ORG_UPDATE')) {
        <form class="card form" (ngSubmit)="save()">
          <ion-input label="Nombre" labelPlacement="stacked" fill="outline" name="name" maxlength="80" [(ngModel)]="name" />
          <ion-input label="Descripción" labelPlacement="stacked" fill="outline" name="description" maxlength="500" [(ngModel)]="description" />
          <div class="wide"><ion-button type="submit" fill="outline">Guardar</ion-button></div>
        </form>
      }
      @if (o.ownerId === session.userId) {
        <section class="card row between">
          <div><h3>{{ o.plan === 'BUSINESS' ? 'Plan Business activo' : 'Prueba el plan Business' }}</h3><small>Miembros ilimitados y roles personalizados. 24,99 €/mes orientativos: en esta versión no se cobra.</small></div>
          <ion-button fill="outline" (click)="plan(o)">{{ o.plan === 'BUSINESS' ? 'Volver a Free' : 'Activar Business' }}</ion-button>
        </section>
      }
      <h2>Miembros</h2>
      @if (can('MEMBERS_INVITE')) {
        <form class="card row" (ngSubmit)="invite()">
          <ion-input class="grow" fill="outline" type="email" name="email" aria-label="Email" placeholder="Email de la persona" [(ngModel)]="email" />
          <ion-select fill="outline" interface="popover" name="role" aria-label="Rol" placeholder="Rol" [(ngModel)]="roleId">
            @for (r of assignable(); track r.id) { <ion-select-option [value]="r.id">{{ r.name | label }}</ion-select-option> }
          </ion-select>
          <ion-button type="submit">Invitar</ion-button>
        </form>
      }
      @for (m of members(); track m.userId) {
        <section class="card row between">
          <app-person [person]="{ id: m.userId, displayName: m.displayName, headline: m.headline, avatarId: m.avatarId }" />
          <div class="row">
            @if (m.status === 'INVITED') { <ion-badge>Invitación pendiente</ion-badge> }
            @if (can('MEMBERS_MANAGE_ROLES') && m.userId !== o.ownerId && m.userId !== session.userId && m.status === 'ACTIVE') {
              <ion-select interface="popover" aria-label="Rol" [value]="m.roleId" (ionChange)="changeRole(m, $event.detail.value)">
                @for (r of assignable(); track r.id) { <ion-select-option [value]="r.id">{{ r.name | label }}</ion-select-option> }
              </ion-select>
            } @else { <span class="chip">{{ m.roleName | label }}</span> }
            @if (m.userId !== o.ownerId && m.status === 'ACTIVE' && (can('MEMBERS_REMOVE') || m.userId === session.userId)) { <button class="link" (click)="remove(m)">{{ m.userId === session.userId ? 'Salir' : 'Expulsar' }}</button> }
          </div>
        </section>
      }
      <h2>Roles</h2>
      @for (r of roles(); track r.id) {
        <section class="card">
          <div class="row between"><h3>{{ r.name | label }}</h3>
            @if (!r.system && can('MEMBERS_MANAGE_ROLES')) { <span class="row"><button class="link" (click)="editRole(r)">Editar</button><button class="link" (click)="deleteRole(r)">Eliminar</button></span> }</div>
          <div class="row">@for (p of r.permissions; track p) { <span class="chip">{{ p | label }}</span> } @empty { <small>Sin permisos adicionales</small> }</div>
        </section>
      }
      @if (can('MEMBERS_MANAGE_ROLES')) {
        @if (o.plan === 'BUSINESS') {
          <form class="card" (ngSubmit)="saveRole()">
            <h3>{{ editing() ? 'Editar rol' : 'Nuevo rol personalizado' }}</h3>
            <ion-input label="Nombre" labelPlacement="stacked" fill="outline" name="roleName" maxlength="40" [(ngModel)]="roleName" />
            <div class="row perms">@for (p of all; track p) { <ion-checkbox labelPlacement="end" [disabled]="!can(p)" [checked]="rolePermissions().includes(p)" (ionChange)="toggle(p)">{{ p | label }}</ion-checkbox> }</div>
            <div class="row"><ion-button type="submit">Guardar rol</ion-button>@if (editing()) { <ion-button fill="outline" (click)="resetRole()">Cancelar</ion-button> }</div>
          </form>
        } @else { <p class="muted">Los roles personalizados necesitan el plan Business.</p> }
      }
    } @else if (error()) { <p class="empty">{{ error() }}</p> }`,
  styles: `.perms { margin: 14px 0; gap: 8px 20px; } ion-select { min-height: 38px; min-width: 130px; }`,
})
export class OrganizationPage {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly router = inject(Router);
  readonly session = inject(Session);
  readonly id = input.required<string>();
  readonly org = signal<Organization | null>(null);
  readonly error = signal('');
  readonly members = signal<OrgMember[]>([]);
  readonly roles = signal<OrgRole[]>([]);
  readonly editing = signal<OrgRole | null>(null);
  readonly rolePermissions = signal<OrgPermission[]>([]);
  readonly all: OrgPermission[] = ['ORG_UPDATE', 'MEMBERS_INVITE', 'MEMBERS_REMOVE', 'MEMBERS_MANAGE_ROLES', 'OPPORTUNITIES_PUBLISH', 'PROJECTS_MANAGE'];
  name = '';
  description = '';
  email = '';
  roleId = '';
  roleName = '';

  constructor() {
    effect(() => void this.load(this.id()));
  }

  can(permission: OrgPermission): boolean {
    return this.org()?.myPermissions.includes(permission) ?? false;
  }

  assignable(): OrgRole[] {
    return this.roles().filter((r) => !(r.system && r.name === 'OWNER') && r.permissions.every((p) => this.can(p)));
  }

  async load(id: string): Promise<void> {
    try {
      const [org, roles, members] = await Promise.all([
        this.api.get<Organization>(`/organizations/${id}`), this.api.get<OrgRole[]>(`/organizations/${id}/roles`),
        this.api.get<Page<OrgMember>>(`/organizations/${id}/members`, { size: 50 }),
      ]);
      this.name = org.name;
      this.description = org.description ?? '';
      this.roles.set(roles);
      this.members.set(members.content);
      this.org.set(org);
    } catch (e) {
      this.error.set(this.ui.message(e));
    }
  }

  save(): void {
    this.act(() => this.api.patch(this.path(), { name: this.name, description: this.description }), 'Organización actualizada');
  }

  plan(o: Organization): void {
    this.act(() => this.api.put(`${this.path()}/plan`, { plan: o.plan === 'BUSINESS' ? 'FREE' : 'BUSINESS' }), 'Plan actualizado, sin cobro');
  }

  invite(): void {
    this.act(async () => {
      await this.api.post(`${this.path()}/members`, { email: this.email, roleId: this.roleId });
      this.email = '';
    }, 'Invitación enviada');
  }

  changeRole(m: OrgMember, roleId: string): void {
    if (roleId !== m.roleId) this.act(() => this.api.patch(`${this.path()}/members/${m.userId}`, { roleId }), 'Rol actualizado');
  }

  async remove(m: OrgMember): Promise<void> {
    const me = m.userId === this.session.userId;
    if (!(await this.ui.confirm(me ? 'Salir de la organización' : 'Expulsar miembro', 'Perderá el acceso a los datos de la organización.'))) return;
    this.ui.run(async () => {
      await this.api.delete(`${this.path()}/members/${m.userId}`);
      if (me) this.router.navigateByUrl('/organizaciones');
      else this.load(this.id());
    });
  }

  editRole(r: OrgRole): void {
    this.editing.set(r);
    this.roleName = r.name;
    this.rolePermissions.set([...r.permissions]);
  }

  resetRole(): void {
    this.editing.set(null);
    this.roleName = '';
    this.rolePermissions.set([]);
  }

  toggle(p: OrgPermission): void {
    this.rolePermissions.update((l) => (l.includes(p) ? l.filter((x) => x !== p) : [...l, p]));
  }

  saveRole(): void {
    const body = { name: this.roleName, permissions: this.rolePermissions() };
    const editing = this.editing();
    this.act(async () => {
      await (editing ? this.api.put(`${this.path()}/roles/${editing.id}`, body) : this.api.post(`${this.path()}/roles`, body));
      this.resetRole();
    }, 'Rol guardado');
  }

  async deleteRole(r: OrgRole): Promise<void> {
    if (await this.ui.confirm('Eliminar rol', `Se eliminará «${r.name}».`, 'Eliminar')) this.act(() => this.api.delete(`${this.path()}/roles/${r.id}`), 'Rol eliminado');
  }

  private path(): string {
    return `/organizations/${this.id()}`;
  }

  private async act(action: () => Promise<unknown>, message: string): Promise<void> {
    await this.ui.run(action, message);
    this.load(this.id());
  }
}
