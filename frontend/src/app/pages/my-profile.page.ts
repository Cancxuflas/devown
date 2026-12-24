import { Component, inject, signal } from '@angular/core';
import { Api } from '../core/api';
import { Me } from '../core/models';
import { Session } from '../core/session';
import { Ui } from '../core/ui';
import { KIT } from '../shared/ui-kit';

@Component({
  selector: 'app-my-profile',
  imports: [...KIT],
  template: `
    <div class="head"><h1>Mi perfil</h1><ion-button fill="outline" [routerLink]="['/perfil', session.userId]">Ver como los demás</ion-button></div>
    <form class="card form" (ngSubmit)="save()">
      <ion-input label="Nombre" labelPlacement="stacked" fill="outline" name="name" maxlength="80" [(ngModel)]="f.displayName" />
      <ion-input label="Titular" labelPlacement="stacked" fill="outline" name="headline" maxlength="120" [(ngModel)]="f.headline" />
      <ion-input label="Ubicación" labelPlacement="stacked" fill="outline" name="location" maxlength="120" [(ngModel)]="f.location" />
      <ion-input label="Habilidades (separadas por comas)" labelPlacement="stacked" fill="outline" name="skills" [(ngModel)]="f.skills" />
      <ion-textarea class="wide" label="Sobre mí" labelPlacement="stacked" fill="outline" name="bio" maxlength="2000" [rows]="4" [autoGrow]="true" [(ngModel)]="f.bio" />
      <ion-textarea class="wide" label="Portfolio: un enlace por línea, «Título | https://…»" labelPlacement="stacked" fill="outline" name="portfolio" [rows]="3" [(ngModel)]="f.portfolio" />
      <ion-select label="Quién ve mi perfil" labelPlacement="stacked" fill="outline" interface="popover" name="pv" [(ngModel)]="f.profileVisibility">
        <ion-select-option value="PUBLIC">Todos</ion-select-option><ion-select-option value="CONTACTS">Mis contactos</ion-select-option><ion-select-option value="PRIVATE">Solo yo</ion-select-option>
      </ion-select>
      <ion-select label="Quién ve mi currículum" labelPlacement="stacked" fill="outline" interface="popover" name="cv" [(ngModel)]="f.cvVisibility">
        <ion-select-option value="PUBLIC">Todos</ion-select-option><ion-select-option value="CONTACTS">Mis contactos</ion-select-option><ion-select-option value="PRIVATE">Solo yo</ion-select-option>
      </ion-select>
      <div class="wide"><ion-button type="submit" [disabled]="busy()">Guardar cambios</ion-button></div>
    </form>
    <section class="card">
      <h3>Currículum profesional</h3>
      <p class="muted">PDF de hasta 5 MB. {{ session.user()?.hasCv ? 'Ya tienes uno subido.' : 'Todavía no has subido ninguno.' }}</p>
      <input class="file" type="file" accept="application/pdf" aria-label="Currículum en PDF" (change)="upload($event)" />
      @if (session.user()?.hasCv) {
        <div class="row cv"><ion-button fill="outline" (click)="download()">Descargar</ion-button><ion-button fill="outline" (click)="remove()">Eliminar</ion-button></div>
      }
    </section>`,
  styles: `.cv { margin-top: 12px; }`,
})
export class MyProfilePage {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  readonly session = inject(Session);
  readonly busy = signal(false);
  f = this.toForm(this.session.user()!);

  async save(): Promise<void> {
    this.busy.set(true);
    await this.ui.run(async () => {
      const portfolio = this.f.portfolio.split('\n').map((l) => l.trim()).filter(Boolean).map((line) => {
        const [title, url] = line.includes('|') ? line.split('|').map((x) => x.trim()) : [line, line];
        return { title, url };
      });
      const me = await this.api.patch<Me>('/users/me', {
        ...this.f, portfolio, skills: this.f.skills.split(',').map((s) => s.trim()).filter(Boolean),
      });
      this.session.updateUser(me);
      this.f = this.toForm(me);
    }, 'Perfil actualizado');
    this.busy.set(false);
  }

  upload(event: Event): void {
    const field = event.target as HTMLInputElement;
    const file = field.files?.[0];
    if (!file) return;
    const data = new FormData();
    data.append('file', file);
    this.ui.run(async () => this.session.updateUser(await this.api.put<Me>('/users/me/cv', data)), 'Currículum guardado').then(() => (field.value = ''));
  }

  download(): void {
    this.ui.run(() => this.api.download(`/users/${this.session.userId}/cv`, 'Curriculum.pdf'));
  }

  async remove(): Promise<void> {
    if (!(await this.ui.confirm('Eliminar currículum', 'El archivo se borrará del servidor.', 'Eliminar'))) return;
    this.ui.run(async () => this.session.updateUser(await this.api.delete<Me>('/users/me/cv')), 'Currículum eliminado');
  }

  private toForm(u: Me) {
    return {
      displayName: u.displayName, headline: u.headline ?? '', bio: u.bio ?? '', location: u.location ?? '', skills: u.skills.join(', '),
      portfolio: u.portfolio.map((l) => `${l.title} | ${l.url}`).join('\n'), profileVisibility: u.profileVisibility, cvVisibility: u.cvVisibility,
    };
  }
}
