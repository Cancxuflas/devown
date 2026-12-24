import { Component, ElementRef, computed, effect, inject, input, linkedSignal, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Api } from '../core/api';
import { Conversation, Message, Page } from '../core/models';
import { Realtime } from '../core/realtime';
import { Session } from '../core/session';
import { Ui } from '../core/ui';
import { KIT } from '../shared/ui-kit';

type Tab = Conversation['type'];
/** Al volver de un chat a la lista se crea otra pantalla: así se conserva la pestaña. */
let lastTab: Tab = 'DIRECT';

@Component({
  selector: 'app-chat',
  imports: [...KIT],
  template: `
    <div class="chat" [class.open]="id()">
      <section class="list">
        <h1>Mensajes</h1>
        <ion-segment [value]="tab()" (ionChange)="change($event.detail.value)">
          @for (t of tabs; track t.type) {
            <ion-segment-button [value]="t.type"><ion-label>{{ t.text }} @if (unread(t.type)) { <i class="dot" role="img" aria-label="Hay mensajes sin leer"></i> }</ion-label></ion-segment-button>
          }
        </ion-segment>
        @for (c of visible(); track c.id) {
          <a class="conv" [class.on]="c.id === id()" [routerLink]="['/mensajes', c.id]">
            @if (c.type === 'PROJECT') { <div class="group" [appPixels]="c.projectId ?? c.id" [size]="36"></div> }
            @else { <app-avatar [name]="c.title" [person]="c.other" /> }
            <span class="grow"><strong>{{ c.title }}</strong><small>{{ c.canRespond ? 'Solicitud de mensaje' : (c.lastMessage ?? 'Chat del equipo') }}</small></span>
            @if (c.unread && c.id !== id()) { <i class="dot" title="Sin leer"></i> }
          </a>
        } @empty { @if (loaded()) { <p class="empty">{{ tab() === 'PROJECT' ? 'Aquí saldrán los chats de equipo de tus proyectos.' : 'Escribe a alguien desde su perfil.' }}</p> } }
      </section>
      <section class="talk">
        @if (current(); as c) {
          <header class="row">
            <a class="link back" routerLink="/mensajes">Volver</a>
            @if (c.other) { <app-person class="grow" [person]="c.other" /> }
            @else { <div class="group" [appPixels]="c.projectId ?? c.id" [size]="36"></div> <strong class="grow">{{ c.title }} <small>· Equipo</small></strong> <a class="link" [routerLink]="['/proyectos', c.projectId]">Abrir proyecto</a> }
          </header>
          <div class="messages" #box aria-live="polite">
            @if (more()) { <button class="link" (click)="older()">Ver mensajes anteriores</button> }
            @for (m of messages(); track m.id) {
              <div class="msg" [class.mine]="m.sender.id === session.userId">
                @if (c.type === 'PROJECT' && m.sender.id !== session.userId) { <small>{{ m.sender.displayName }}</small> }
                <p class="pre">{{ m.content }}</p>
                <small>{{ m.createdAt | date: 'd MMM, HH:mm' }}@if (m.sender.id !== session.userId) { · <button class="link" (click)="report(m)">Denunciar</button> }</small>
              </div>
            }
          </div>
          @if (c.canRespond) {
            <div class="row foot"><span class="grow">Quiere hablar contigo.</span><ion-button (click)="respond(c, 'accept')">Aceptar</ion-button><ion-button fill="outline" (click)="respond(c, 'decline')">Rechazar</ion-button></div>
          } @else if (c.canSend) {
            <form class="row foot" (ngSubmit)="send(c)">
              <ion-input class="grow" fill="outline" name="text" aria-label="Mensaje" placeholder="Escribe un mensaje..." autocomplete="off" maxlength="2000" [(ngModel)]="text" />
              <ion-button type="submit">Enviar</ion-button>
            </form>
          } @else { <p class="muted foot">{{ c.status === 'REQUEST' ? 'Podrás escribir más cuando acepte tu solicitud.' : 'No puedes escribir en esta conversación.' }}</p> }
        } @else { <p class="empty">Elige una conversación.</p> }
      </section>
    </div>`,
  styles: `
    .chat { display: grid; grid-template-columns: 290px 1fr; gap: 14px; height: calc(100vh - 110px); height: calc(100dvh - 110px); min-height: 360px; }
    .list { overflow-y: auto; }
    .conv { display: flex; align-items: center; gap: 10px; padding: 10px; border-radius: 2px; text-decoration: none; }
    .conv.on { background: var(--lime); color: #22231e; } .conv.on small { color: inherit; }
    .conv strong { font-weight: 600; } .conv small { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .group { width: 38px; height: 38px; flex: none; border: 1.5px solid var(--edge); }
    .dot { display: inline-block; flex: none; width: 10px; height: 10px; border-radius: 50%; background: var(--orange); }
    .talk { display: flex; flex-direction: column; min-width: 0; min-height: 0; background: var(--card); border: 1.5px solid var(--edge); border-radius: 2px; }
    header { padding: 12px 16px; border-bottom: 1px solid var(--line); }
    .back { display: none; }
    .messages { flex: 1; overflow-y: auto; padding: 16px; display: flex; flex-direction: column; gap: 10px; }
    .msg { max-width: 78%; align-self: flex-start; background: var(--soft); border-radius: 2px; padding: 9px 12px; }
    .msg.mine { align-self: flex-end; background: var(--lime); color: #22231e; } .msg.mine small { color: #45483a; }
    .msg p { margin: 0 0 2px; } .msg .link { padding: 0; font-size: inherit; }
    .foot { padding: 12px 16px; border-top: 1px solid var(--line); margin: 0; }
    @media (max-width: 767px) {
      .chat { display: block; height: auto; min-height: 0; }
      .talk { display: none; } .open .list { display: none; } .back { display: inline; }
      .open .talk { display: flex; height: calc(100dvh - 160px - env(safe-area-inset-top) - env(safe-area-inset-bottom)); }
    }`,
})
export class ChatPage {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly realtime = inject(Realtime);
  readonly session = inject(Session);
  readonly id = input<string>();
  readonly box = viewChild<ElementRef<HTMLElement>>('box');
  readonly conversations = signal<Conversation[]>([]);
  readonly messages = signal<Message[]>([]);
  readonly loaded = signal(false);
  readonly more = signal(false);
  readonly current = computed(() => this.conversations().find((c) => c.id === this.id()) ?? null);
  readonly tabs: { type: Tab; text: string }[] = [{ type: 'DIRECT', text: 'Personas' }, { type: 'PROJECT', text: 'Grupos' }];
  /** Se puede cambiar a mano; al abrir un chat pasa a la pestaña que le corresponde. */
  readonly tab = linkedSignal<Tab | undefined, Tab>({ source: () => this.current()?.type, computation: (type) => type ?? lastTab });
  readonly visible = computed(() => this.conversations().filter((c) => c.type === this.tab()));
  text = '';

  constructor() {
    effect(() => void this.open(this.id()));
    effect(() => void (lastTab = this.tab()));
    this.realtime.messages.pipe(takeUntilDestroyed()).subscribe((m) => this.receive(m));
    this.realtime.reconnected.pipe(takeUntilDestroyed()).subscribe(() => this.open(this.id()));
  }

  change(value: unknown): void {
    this.tab.set(value as Tab);
  }

  unread(type: Tab): boolean {
    return this.conversations().some((c) => c.type === type && c.unread && c.id !== this.id());
  }

  private async open(id?: string): Promise<void> {
    this.messages.set([]);
    await this.ui.run(async () => {
      const list = (await this.api.get<Page<Conversation>>('/conversations', { size: 50 })).content;
      // Una conversación antigua abierta desde un enlace puede no estar en la primera página.
      if (id && !list.some((c) => c.id === id)) list.push(await this.api.get<Conversation>(`/conversations/${id}`));
      this.conversations.set(list);
      this.loaded.set(true);
      if (!id) return;
      const page = await this.api.get<Page<Message>>(`/conversations/${id}/messages`, { size: 30 });
      if (id !== this.id()) return;
      this.merge(page.content);
      this.more.set(page.totalPages > 1);
      this.scrollDown();
      this.markRead(id);
    });
  }

  /** Se pide por tamaño ya cargado, para que los mensajes nuevos no descoloquen las páginas. */
  older(): void {
    const id = this.id();
    this.ui.run(async () => {
      const page = await this.api.get<Page<Message>>(`/conversations/${id}/messages`, { size: 30, page: Math.floor(this.messages().length / 30) });
      if (id !== this.id()) return;
      this.merge(page.content);
      this.more.set(this.messages().length < page.totalElements && page.content.length > 0);
    });
  }

  send(c: Conversation): void {
    const content = this.text.trim();
    if (!content) return;
    this.ui.run(async () => {
      const m = await this.api.post<Message>(`/conversations/${c.id}/messages`, { content });
      this.text = '';
      this.receive(m);
    });
  }

  respond(c: Conversation, action: 'accept' | 'decline'): void {
    this.ui.run(async () => {
      const updated = await this.api.post<Conversation>(`/conversations/${c.id}/${action}`);
      this.conversations.update((l) => l.map((x) => (x.id === c.id ? updated : x)));
    });
  }

  async report(m: Message): Promise<void> {
    const reason = await this.ui.prompt('Denunciar mensaje', '¿Qué ocurre?', 'Denunciar');
    if (reason) this.ui.run(() => this.api.post('/reports', { targetType: 'MESSAGE', targetId: m.id, reason }), 'Gracias, lo revisaremos');
  }

  private receive(m: Message): void {
    const conversation = this.conversations().find((c) => c.id === m.conversationId);
    if (!conversation) {
      this.ui.run(async () => {
        const created = await this.api.get<Conversation>(`/conversations/${m.conversationId}`);
        this.conversations.update((l) => [created, ...l.filter((c) => c.id !== created.id)]);
      });
      return;
    }
    const mine = m.sender.id === this.session.userId;
    const updated = { ...conversation, lastMessage: m.content, unread: !mine, status: mine ? conversation.status : ('ACTIVE' as const), canSend: mine ? conversation.canSend : true };
    if (conversation.canRespond) Object.assign(updated, { status: conversation.status, canSend: conversation.canSend });
    this.conversations.update((l) => [updated, ...l.filter((c) => c.id !== m.conversationId)]);
    if (m.conversationId === this.id()) {
      this.merge([m]);
      this.scrollDown();
      if (!mine) this.markRead(m.conversationId);
    }
  }

  private merge(incoming: Message[]): void {
    this.messages.update((l) => {
      const byId = new Map([...l, ...incoming].map((m) => [m.id, m]));
      return [...byId.values()].sort((a, b) => a.createdAt.localeCompare(b.createdAt));
    });
  }

  private markRead(id: string): void {
    this.api.post(`/conversations/${id}/read`).catch(() => undefined);
    this.conversations.update((l) => l.map((c) => (c.id === id ? { ...c, unread: false } : c)));
  }

  private scrollDown(): void {
    setTimeout(() => {
      const el = this.box()?.nativeElement;
      el?.scrollTo({ top: el.scrollHeight });
    }, 30);
  }
}
