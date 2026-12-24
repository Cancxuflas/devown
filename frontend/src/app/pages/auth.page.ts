import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { Api } from '../core/api';
import { prepareGoogle } from '../core/google';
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
        <p class="brand" aria-label="Devown">devown<i class="cursor">_</i></p>
        <h1>Encuentra talento, forma tu equipo y vuelve a colaborar.</h1>
        <div class="wall">@for (s of wall; track s) { <div [appPixels]="s" [size]="64" [style.animation-delay.ms]="($index % 12) * 60"></div> }</div>
      </section>
      <form (ngSubmit)="submit()">
        <h2>{{ titles[mode()] }}</h2>
        @if (mode() === 'register') {
          <ion-input label="Nombre" labelPlacement="stacked" fill="outline" name="name" autocomplete="name" maxlength="80" required [(ngModel)]="name" />
        }
        @if (mode() !== 'reset') {
          <ion-input label="Email" labelPlacement="stacked" fill="outline" type="email" name="email" autocomplete="email" required [(ngModel)]="email" />
        }
        @if (mode() === 'reset') {
          <p class="muted">Si ese email tiene cuenta, te hemos enviado un código. Puede tardar un minuto; mira también en spam.</p>
          <ion-input label="Código de recuperación" labelPlacement="stacked" fill="outline" name="code" required [(ngModel)]="code" />
        }
        @if (mode() !== 'forgot') {
          <ion-input [label]="mode() === 'reset' ? 'Nueva contraseña' : 'Contraseña'" labelPlacement="stacked" fill="outline" type="password" name="password"
            [autocomplete]="mode() === 'login' ? 'current-password' : 'new-password'" required [(ngModel)]="password"
            [helperText]="mode() === 'login' ? '' : 'Entre 8 y 72 caracteres'" />
        }
        @if (mode() === 'register' || mode() === 'reset') {
          <div>
            <ion-input label="Repetir contraseña" labelPlacement="stacked" fill="outline" type="password" name="repeat" autocomplete="new-password" required [(ngModel)]="repeat" />
            <p class="error" role="status">{{ repeat && repeat !== password ? 'Las contraseñas no coinciden' : '' }}</p>
          </div>
        }
        <ion-button type="submit" expand="block" [disabled]="busy()">{{ actions[mode()] }}</ion-button>
        @if (google(); as choose) {
          @if (mode() === 'login' || mode() === 'register') {
            <p class="or">o</p>
            <button type="button" class="google" [disabled]="busy()" (click)="choose()">
              <svg viewBox="0 0 48 48" width="20" height="20" aria-hidden="true">
                <path fill="#EA4335" d="M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5z" />
                <path fill="#4285F4" d="M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.78 7.18l7.73 6c4.51-4.18 7.09-10.36 7.09-17.65z" />
                <path fill="#FBBC05" d="M10.53 28.59c-.48-1.45-.76-2.99-.76-4.59s.27-3.14.76-4.59l-7.98-6.19C.92 16.46 0 20.12 0 24c0 3.88.92 7.54 2.56 10.78l7.97-6.19z" />
                <path fill="#34A853" d="M24 48c6.48 0 11.93-2.13 15.89-5.81l-7.73-6c-2.15 1.45-4.92 2.3-8.16 2.3-6.26 0-11.57-4.22-13.47-9.91l-7.98 6.19C6.51 42.62 14.62 48 24 48z" />
              </svg>
              Continuar con Google
            </button>
          }
        }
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
    :host { position: absolute; inset: 0; overflow-y: auto; background: var(--bg); }
    main { min-height: 100%; display: grid; grid-template-columns: minmax(0, 1.3fr) minmax(380px, 1fr); }
    .intro { background: #22231e; color: #f4f3e9; display: flex; flex-direction: column; overflow: hidden; }
    .brand { font: 400 clamp(5rem, 12vw, 11rem)/.85 var(--display); color: #c4da72; margin: 0; padding: 48px 48px 20px; }
    h1 { font: 400 1.35rem/1.45 var(--ion-font-family); max-width: 24em; margin: 0; padding: 0 48px 40px; }
    .wall { flex: 1; contain: size; display: grid; grid-template-columns: repeat(12, 128px); grid-auto-rows: 128px; min-height: 256px; overflow: hidden; }
    .wall div { animation: appear .3s steps(4) backwards; }
    @keyframes appear { from { opacity: 0; } }
    .error { margin: 4px 0 0; font-size: .84rem; }
    .or { display: flex; align-items: center; gap: 12px; margin: 0; color: var(--muted); }
    .or::before, .or::after { content: ''; flex: 1; border-top: 1px solid var(--line); }
    .google { min-height: 44px; display: flex; align-items: center; justify-content: center; gap: 10px; background: #fff; color: #1f1f1f;
      border: 1px solid #747775; border-radius: 4px; font: 500 .92rem var(--ion-font-family); cursor: pointer; }
    .google:hover { background: #f2f3ee; }
    h2 { margin: 0 0 6px; font: 400 3rem/1 var(--display); }
    form { width: 100%; max-width: 420px; display: grid; grid-template-columns: minmax(0, 1fr); gap: 16px; align-self: center; justify-self: center; padding: 32px 24px; }
    @media (max-width: 900px) {
      main { grid-template-columns: minmax(0, 1fr); grid-template-rows: auto 1fr; }
      .brand { padding: calc(28px + env(safe-area-inset-top)) 24px 10px; font-size: min(5rem, 22vw); white-space: nowrap; } h1 { padding: 0 24px 22px; font-size: 1.05rem; }
      .wall { flex: none; grid-template-columns: repeat(15, 64px); grid-auto-rows: 64px; min-height: 0; height: 64px; } form { align-self: start; }
    }`,
})
export class AuthPage {
  private readonly api = inject(Api);
  private readonly session = inject(Session);
  private readonly router = inject(Router);
  private readonly ui = inject(Ui);

  /** Solo decora: una muestra de los patrones que genera la aplicación. */
  readonly wall = Array.from({ length: 96 }, (_, i) => `devown-${i}`);
  readonly mode = signal<Mode>('login');
  readonly busy = signal(false);
  readonly google = signal<(() => void) | null>(null);
  readonly titles: Record<Mode, string> = { login: 'Iniciar sesión', register: 'Crear cuenta', forgot: 'Recuperar acceso', reset: 'Nueva contraseña' };
  readonly actions: Record<Mode, string> = { login: 'Entrar', register: 'Crear cuenta', forgot: 'Enviar código', reset: 'Guardar contraseña' };
  name = '';
  email = '';
  password = '';
  repeat = '';
  code = '';

  constructor() {
    // Enlace del correo de recuperación: /acceso#codigo=...
    const code = new URLSearchParams(inject(ActivatedRoute).snapshot.fragment ?? '').get('codigo');
    if (code) {
      this.code = code;
      this.mode.set('reset');
      history.replaceState(history.state, '', location.pathname);
    }
    void this.setUpGoogle();
  }

  /** Si no está configurado o no carga, se sigue pudiendo entrar con email. */
  private async setUpGoogle(): Promise<void> {
    try {
      const { googleClientId } = await this.api.get<{ googleClientId: string | null }>('/auth/config');
      if (!googleClientId) return;
      this.google.set(await prepareGoogle(googleClientId,
        (accessToken) => void this.ui.run(async () => this.enter(await this.api.post<Auth>('/auth/google', { accessToken }))),
        (message) => this.ui.toast(message, true)));
    } catch (e) {
      console.warn(this.ui.message(e));
    }
  }

  async submit(): Promise<void> {
    if ((this.mode() === 'register' || this.mode() === 'reset') && this.password !== this.repeat) {
      this.ui.toast('Las contraseñas no coinciden', true);
      return;
    }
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
          this.repeat = '';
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
