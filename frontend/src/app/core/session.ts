import { Injectable, computed, signal } from '@angular/core';
import { API } from './api';
import { Auth, Me } from './models';

const KEY = 'devown.session';

/** Sesión actual. Se comparte entre pestañas mediante localStorage. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly auth = signal<Auth | null>(this.read());
  readonly user = computed(() => this.auth()?.user ?? null);
  readonly loggedIn = computed(() => this.auth() !== null);
  readonly pro = computed(() => this.user()?.plan === 'PRO');

  constructor() {
    addEventListener('storage', (e) => {
      if (e.key === KEY) this.auth.set(this.read());
    });
  }

  get accessToken(): string | null {
    return this.auth()?.accessToken ?? null;
  }

  get userId(): string {
    return this.user()?.id ?? '';
  }

  set(auth: Auth | null): void {
    if (auth) localStorage.setItem(KEY, JSON.stringify(auth));
    else localStorage.removeItem(KEY);
    this.auth.set(auth);
  }

  updateUser(user: Me): void {
    const auth = this.auth();
    if (auth) this.set({ ...auth, user });
  }

  async logout(): Promise<void> {
    const refreshToken = this.auth()?.refreshToken;
    this.set(null);
    if (refreshToken) await this.call('logout', refreshToken).catch(() => undefined);
  }

  /**
   * Renueva los tokens. El de refresco es de un solo uso, así que se hace de una en una (también entre
   * pestañas): si otra petición ya lo renovó, se aprovecha el resultado.
   */
  async refresh(failedToken: string | null): Promise<string | null> {
    const work = async () => {
      const current = this.read();
      if (!current) return null;
      if (current.accessToken !== failedToken) {
        this.auth.set(current);
        return current.accessToken;
      }
      const response = await this.call('refresh', current.refreshToken);
      if (response.status === 401) {
        this.set(null);
        return null;
      }
      if (!response.ok) throw new Error('No se ha podido renovar la sesión');
      const auth: Auth = await response.json();
      this.set(auth);
      return auth.accessToken;
    };
    if (navigator.locks) return navigator.locks.request('devown.refresh', work);
    return (this.running ??= work().finally(() => (this.running = undefined)));
  }

  private running?: Promise<string | null>;

  private call(action: string, refreshToken: string): Promise<Response> {
    return fetch(`${API}/auth/${action}`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ refreshToken }),
    });
  }

  private read(): Auth | null {
    try {
      return JSON.parse(localStorage.getItem(KEY) ?? 'null');
    } catch {
      return null;
    }
  }
}
