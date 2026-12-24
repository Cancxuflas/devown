import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Api } from '../core/api';
import { Notice, Page } from '../core/models';
import { Realtime } from '../core/realtime';
import { Ui } from '../core/ui';
import { KIT } from '../shared/ui-kit';

@Component({
  selector: 'app-notifications',
  imports: [...KIT],
  template: `
    <div class="head"><h1>Avisos</h1>@if (realtime.unread()) { <ion-button fill="outline" (click)="readAll()">Marcar todo como leído</ion-button> }</div>
    @for (n of list(); track n.id) {
      <button class="card notice" [class.new]="!n.read" (click)="open(n)"><span>{{ n.text }}</span><small>{{ n.createdAt | date: 'd MMM, HH:mm' }}</small></button>
    } @empty { @if (loaded()) { <p class="empty">No tienes avisos.</p> } }
    @if (more()) { <ion-button fill="outline" expand="block" (click)="load(page + 1)">Cargar más</ion-button> }`,
  styles: `.notice { display: flex; justify-content: space-between; gap: 12px; width: 100%; text-align: left; font: inherit; color: inherit; cursor: pointer; } .new { border-left: 4px solid var(--lime); font-weight: 600; } small { flex: none; font-weight: 400; }`,
})
export class NotificationsPage {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly router = inject(Router);
  readonly realtime = inject(Realtime);
  readonly list = signal<Notice[]>([]);
  readonly loaded = signal(false);
  readonly more = signal(false);
  page = 0;

  constructor() {
    this.load(0);
  }

  load(page: number): void {
    this.ui.run(async () => {
      const result = await this.api.get<Page<Notice>>('/notifications', { page });
      this.page = page;
      this.list.update((l) => (page ? [...l, ...result.content] : result.content));
      this.more.set(page + 1 < result.totalPages);
      this.loaded.set(true);
    });
  }

  async open(n: Notice): Promise<void> {
    if (!n.read) await this.api.post(`/notifications/${n.id}/read`).catch(() => undefined);
    this.realtime.loadUnread();
    this.router.navigateByUrl(n.link);
  }

  readAll(): void {
    this.ui.run(async () => {
      await this.api.post('/notifications/read-all');
      this.realtime.unread.set(0);
      this.list.update((l) => l.map((n) => ({ ...n, read: true })));
    });
  }
}
