import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { IonIcon } from '@ionic/angular';
import { Api } from '../core/api';
import { CONNECTIONS } from '../core/connections';
import { ConnectionType, Me, Person } from '../core/models';
import { Session } from '../core/session';
import { Ui } from '../core/ui';
import { KIT } from '../shared/ui-kit';

@Component({
  selector: 'app-settings',
  imports: [...KIT, IonIcon],
  template: `
    <div class="head"><h1>Configuración</h1><ion-button fill="outline" routerLink="/perfil">Volver</ion-button></div>
    <p class="muted">{{ session.user()?.email }}</p>
    <section class="card"><ion-toggle justify="space-between" [checked]="ui.dark()" (ionChange)="ui.setDark($event.detail.checked)">Modo oscuro</ion-toggle></section>
    <section class="card row between">
      <div class="grow"><h3>Plan {{ session.pro() ? 'Pro' : 'Free' }}</h3>
        <small>{{ session.pro() ? 'Proyectos sin límite, filtro por presupuesto, cambios de acuerdo y estadísticas.' : 'Hasta 3 oportunidades o proyectos propios activos. Pro (9,99 €/mes orientativos) añade filtros, cambios de acuerdo y estadísticas.' }} En esta versión no se cobra.</small></div>
      <ion-button fill="outline" (click)="plan()">{{ session.pro() ? 'Volver a Free' : 'Probar Pro' }}</ion-button>
    </section>
    <h2>Conexiones</h2>
    <section class="card">
      <p class="muted">Activa un sitio y pon tu enlace: su icono aparecerá en tu perfil para que otras personas entren con un toque.</p>
      @for (c of connections; track c.type) {
        <div class="connection">
          <div class="row"><ion-icon [icon]="c.icon" aria-hidden="true" />
            <ion-toggle class="grow" justify="space-between" [checked]="!!saved(c.type) || editing().includes(c.type)" [disabled]="busy()" (ionChange)="toggle(c.type, $event)">{{ c.name }}</ion-toggle></div>
          @if (saved(c.type) || editing().includes(c.type)) {
            <form class="row" (ngSubmit)="connect(c.type, c.name)">
              <ion-input class="grow" [label]="'Tu enlace de ' + c.name" labelPlacement="stacked" fill="outline" [name]="c.type" inputmode="url" autocapitalize="off" maxlength="300" [placeholder]="c.example" [(ngModel)]="links[c.type]" />
              <ion-button type="submit" [disabled]="busy() || !links[c.type]?.trim() || links[c.type] === saved(c.type)">{{ saved(c.type) && links[c.type] === saved(c.type) ? 'Guardado' : 'Guardar' }}</ion-button>
            </form>
            @if (!saved(c.type)) { <small>Todavía no sale en tu perfil: falta guardar el enlace.</small> }
          }
        </div>
      }
    </section>
    <h2>Privacidad</h2>
    <section class="card"><p>La visibilidad del perfil y del currículum se cambia en <a routerLink="/perfil/editar">Editar perfil</a>.</p>
      <h3>Usuarios bloqueados</h3>
      @for (p of blocked(); track p.id) { <div class="row between"><span>{{ p.displayName }}</span><button class="link" (click)="unblock(p)">Desbloquear</button></div> }
      @empty { <small>No has bloqueado a nadie.</small> }
    </section>
    <h2>Mis datos</h2>
    <section class="card row between">
      <div class="grow"><h3>Descargar mis datos</h3><small>Un ZIP con tu perfil, publicaciones, mensajes enviados, proyectos, currículum y foto.</small></div>
      <ion-button fill="outline" [disabled]="busy()" (click)="exportData()">Descargar</ion-button>
    </section>
    <section class="card row between">
      <div class="grow"><h3>Borrar mi cuenta</h3><small>Se borran tu perfil, archivos, publicaciones y contactos. No se puede deshacer.</small></div>
      <ion-button fill="outline" color="danger" [disabled]="busy()" (click)="deleteAccount()">Borrar cuenta</ion-button>
    </section>
    <ion-button fill="outline" (click)="logout()">Cerrar sesión</ion-button>`,
  styles: `ion-toggle { width: 100%; }
    .connection { padding: 14px 0; border-top: 1px solid var(--line); } .connection:last-child { padding-bottom: 0; }
    .connection > .row { flex-wrap: nowrap; } .connection ion-icon { flex: none; font-size: 1.5rem; } .connection ion-toggle { width: auto; }
    .connection form { margin-top: 12px; } .connection form ion-input { min-width: min(100%, 220px); } .connection small { display: block; margin-top: 8px; }`,
})
export class SettingsPage {
  private readonly api = inject(Api);
  private readonly router = inject(Router);
  readonly ui = inject(Ui);
  readonly session = inject(Session);
  readonly blocked = signal<Person[]>([]);
  readonly connections = CONNECTIONS;
  /** Activadas pero aún sin enlace guardado. */
  readonly editing = signal<ConnectionType[]>([]);
  readonly busy = signal(false);
  links: Partial<Record<ConnectionType, string>> = { ...this.session.user()?.connections };

  constructor() {
    this.ui.run(async () => this.blocked.set(await this.api.get<Person[]>('/network/blocks')));
  }

  plan(): void {
    this.ui.run(async () => {
      this.session.updateUser(await this.api.put<Me>('/users/me/plan', { plan: this.session.pro() ? 'FREE' : 'PRO' }));
    }, 'Plan actualizado, sin cobro');
  }

  saved(type: ConnectionType): string | undefined {
    return this.session.user()?.connections?.[type];
  }

  async toggle(type: ConnectionType, event: Event): Promise<void> {
    const field = event.target as HTMLIonToggleElement;
    if (field.checked) {
      if (!this.saved(type)) this.editing.update((l) => [...l.filter((t) => t !== type), type]);
      return;
    }
    if (this.saved(type)) {
      this.busy.set(true);
      const removed = await this.ui.run(async () => this.session.updateUser(await this.api.delete<Me>(`/users/me/connections/${type}`)), 'Ya no sale en tu perfil');
      this.busy.set(false);
      if (!removed) {
        field.checked = true;
        return;
      }
    }
    this.editing.update((l) => l.filter((t) => t !== type));
  }

  async connect(type: ConnectionType, name: string): Promise<void> {
    this.busy.set(true);
    await this.ui.run(async () => {
      const me = await this.api.put<Me>(`/users/me/connections/${type}`, { url: this.links[type] });
      this.links[type] = me.connections[type];
      this.session.updateUser(me);
      this.editing.update((l) => l.filter((t) => t !== type));
    }, `${name} ya sale en tu perfil`);
    this.busy.set(false);
  }

  unblock(p: Person): void {
    this.ui.run(async () => {
      await this.api.delete(`/network/blocks/${p.id}`);
      this.blocked.update((l) => l.filter((x) => x.id !== p.id));
    });
  }

  async exportData(): Promise<void> {
    this.busy.set(true);
    await this.ui.run(() => this.api.download('/users/me/export', 'mis-datos-devown.zip'));
    this.busy.set(false);
  }

  async deleteAccount(): Promise<void> {
    let me!: Me;
    if (!(await this.ui.run(async () => (me = await this.api.get<Me>('/users/me'))))) return;
    const confirmation = await this.ui.ask('Borrar mi cuenta',
      'Se borrará todo lo tuyo. Los mensajes que enviaste y los proyectos terminados los conservan los demás, sin tu nombre. '
        + (me.hasPassword ? 'Escribe tu contraseña para confirmar.' : 'Escribe ELIMINAR para confirmar.'),
      me.hasPassword ? 'password' : 'text', me.hasPassword ? 'Contraseña' : 'ELIMINAR', 'Borrar para siempre');
    if (!confirmation) return;
    this.busy.set(true);
    if (await this.ui.run(() => this.api.post('/users/me/delete', { confirmation }), 'Tu cuenta se ha borrado')) {
      this.session.set(null);
      this.router.navigateByUrl('/acceso');
    }
    this.busy.set(false);
  }

  async logout(): Promise<void> {
    await this.session.logout();
    this.router.navigateByUrl('/acceso');
  }
}
