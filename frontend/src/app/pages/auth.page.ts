import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Api } from '../core/api';
import { Auth } from '../core/models';
import { Session } from '../core/session';
import { Ui } from '../core/ui';
import { KIT } from '../shared/ui-kit';

type Mode = 'login' | 'register' | 'forgot' | 'reset';

@Component({
  selector: 'app-auth',
  imports: [...KIT],
  template: `
    <main>
      <section class="intro">
        <p class="brand">devown_</p>
        <h1>Encuentra talento, forma tu equipo y vuelve a colaborar.</h1>
      </section>
      <form class="card" (ngSubmit)="submit()">
        <h2>{{ titles[mode()] }}</h2>
        @if (mode() === 'register') {
          <ion-input label="Nombre" labelPlacement="stacked" fill="outline" name="name" autocomplete="name" maxlength="80" required [(ngModel)]="name" />
        }
        @if (mode() !== 'reset') {
          <ion-input label="Email" labelPlacement="stacked" fill="outline" type="email" name="email" autocomplete="email" required [(ngModel)]="email" />
        }
        @if (mode() === 'reset') {
          <p class="muted">Si el email tiene cuenta, recibirás un código. En desarrollo aparece en la consola de la API.</p>
          <ion-input label="Código de recuperación" labelPlacement="stacked" fill="outline" name="code" required [(ngModel)]="code" />
        }
        @if (mode() !== 'forgot') {
          <ion-input [label]="mode() === 'reset' ? 'Nueva contraseña' : 'Contraseña'" labelPlacement="stacked" fill="outline" type="password" name="password"
            [autocomplete]="mode() === 'login' ? 'current-password' : 'new-password'" required [(ngModel)]="password"
            [helperText]="mode() === 'login' ? '' : 'Entre 8 y 72 caracteres'" />
        }
        <ion-button type="submit" expand="block" [disabled]="busy()">{{ actions[mode()] }}</ion-button>
        <div class="row between">
          @if (mode() === 'login') {
            <button type="button" class="link" (click)="mode.set('register')">Crear una cuenta</button>
            <button type="button" class="link" (click)="mode.set('forgot')">He olvidado mi contraseña</button>
          } @else {
            <button type="button" class="link" (click)="mode.set('login')">Volver a iniciar sesión</button>
          }
        </div>
      </form>
    </main>`,
  styles: `
    :host { position: absolute; inset: 0; overflow-y: auto; background: #22231e; }
    main { min-height: 100%; display: flex; flex-wrap: wrap; align-items: center; justify-content: center; gap: 32px 64px; padding: 32px 16px; }
    .intro { color: #f4f3e9; max-width: 380px; }
    .brand { font-family: var(--mono); font-size: 2.6rem; color: #c4da72; }
    h1 { font-size: 1.25rem; line-height: 1.5; }
    h2 { margin-top: 0; }
    form { width: 100%; max-width: 380px; display: grid; gap: 14px; margin: 0; padding: 24px; }`,
})
export class AuthPage {
  private readonly api = inject(Api);
  private readonly session = inject(Session);
  private readonly router = inject(Router);
  private readonly ui = inject(Ui);

  readonly mode = signal<Mode>('login');
  readonly busy = signal(false);
  readonly titles: Record<Mode, string> = { login: 'Iniciar sesión', register: 'Crear cuenta', forgot: 'Recuperar acceso', reset: 'Nueva contraseña' };
  readonly actions: Record<Mode, string> = { login: 'Entrar', register: 'Crear cuenta', forgot: 'Enviar código', reset: 'Guardar contraseña' };
  name = '';
  email = '';
  password = '';
  code = '';

  async submit(): Promise<void> {
    this.busy.set(true);
    await this.ui.run(async () => {
      switch (this.mode()) {
        case 'login':
          return this.enter(await this.api.post<Auth>('/auth/login', { email: this.email, password: this.password }));
        case 'register':
          return this.enter(await this.api.post<Auth>('/auth/register', { email: this.email, password: this.password, displayName: this.name }));
        case 'forgot':
          await this.api.post('/auth/forgot-password', { email: this.email });
          return this.mode.set('reset');
        case 'reset':
          await this.api.post('/auth/reset-password', { token: this.code.trim(), newPassword: this.password });
          this.ui.toast('Contraseña actualizada');
          return this.mode.set('login');
      }
    });
    this.busy.set(false);
  }

  private enter(auth: Auth): void {
    this.session.set(auth);
    this.router.navigateByUrl('/inicio');
  }
}
