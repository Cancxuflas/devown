import { Injectable, effect, inject, signal, untracked } from '@angular/core';
import { Client } from '@stomp/stompjs';
import { Subject } from 'rxjs';
import { Api, SERVER } from './api';
import { Message, Notice } from './models';
import { Session } from './session';
import { Ui } from './ui';

/** Conexión STOMP autenticada: mensajes y avisos en tiempo real, sin consultas periódicas. */
@Injectable({ providedIn: 'root' })
export class Realtime {
  private readonly session = inject(Session);
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private client?: Client;

  readonly messages = new Subject<Message>();
  /** Se emite al reconectar, para recuperar lo que llegó sin conexión. */
  readonly reconnected = new Subject<void>();
  readonly unread = signal(0);

  constructor() {
    effect(() => {
      const loggedIn = this.session.loggedIn();
      untracked(() => (loggedIn ? this.connect() : this.disconnect()));
    });
  }

  async loadUnread(): Promise<void> {
    const { count } = await this.api.get<{ count: number }>('/notifications/unread-count').catch(() => ({ count: this.unread() }));
    this.unread.set(count);
  }

  private connect(): void {
    if (this.client) return;
    let first = true;
    const client = new Client({
      brokerURL: `${SERVER.replace(/^http/, 'ws')}/ws`,
      reconnectDelay: 5000,
      beforeConnect: async () => {
        client.connectHeaders = { Authorization: `Bearer ${this.session.accessToken}` };
      },
      onConnect: () => {
        client.subscribe('/user/queue/messages', (f) => this.messages.next(JSON.parse(f.body)));
        client.subscribe('/user/queue/notifications', (f) => {
          const notice: Notice = JSON.parse(f.body);
          this.unread.update((n) => n + 1);
          this.ui.toast(notice.text);
        });
        this.loadUnread();
        if (!first) this.reconnected.next();
        first = false;
      },
      // El servidor rechaza un token caducado: se renueva antes del siguiente intento.
      onStompError: () => void this.session.refresh(this.session.accessToken).catch(() => undefined),
    });
    this.client = client;
    client.activate();
  }

  private disconnect(): void {
    this.client?.deactivate();
    this.client = undefined;
    this.unread.set(0);
  }
}
