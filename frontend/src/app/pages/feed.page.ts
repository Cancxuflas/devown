import { Component, inject, signal } from '@angular/core';
import { Api } from '../core/api';
import { Page, Post, PostType, Visibility } from '../core/models';
import { Ui } from '../core/ui';
import { PostCard } from '../shared/post-card';
import { KIT } from '../shared/ui-kit';

@Component({
  selector: 'app-feed',
  imports: [...KIT, PostCard],
  template: `
    <h1>Inicio</h1>
    <p class="muted">Actividad de tu red</p>
    <form class="card" (ngSubmit)="publish()">
      <ion-textarea fill="outline" name="content" aria-label="Publicación" placeholder="Comparte una novedad profesional" [autoGrow]="true" maxlength="2000" [(ngModel)]="content" />
      <div class="row between tools">
        <div class="row">
          <ion-select aria-label="Tipo" name="type" interface="popover" [(ngModel)]="type">
            <ion-select-option value="UPDATE">Novedad</ion-select-option><ion-select-option value="OPPORTUNITY">Oportunidad</ion-select-option><ion-select-option value="PROJECT">Proyecto</ion-select-option>
          </ion-select>
          <ion-select aria-label="Visibilidad" name="visibility" interface="popover" [(ngModel)]="visibility">
            <ion-select-option value="PUBLIC">Público</ion-select-option><ion-select-option value="CONTACTS">Contactos</ion-select-option><ion-select-option value="PRIVATE">Solo yo</ion-select-option>
          </ion-select>
        </div>
        <ion-button type="submit" [disabled]="busy()">Publicar</ion-button>
      </div>
    </form>
    <ion-segment [value]="scope()" (ionChange)="change($event.detail.value)">
      <ion-segment-button value="network"><ion-label>Mi red</ion-label></ion-segment-button>
      <ion-segment-button value="discover"><ion-label>Descubrir</ion-label></ion-segment-button>
    </ion-segment>
    @for (p of posts(); track p.id) { <app-post [post]="p" (removed)="drop(p)" /> }
    @empty {
      @if (loaded()) { <p class="empty">Aún no hay actividad. Sigue a otros profesionales o entra en «Descubrir».</p> }
      @else { <p class="empty"><ion-spinner /></p> }
    }
    @if (more()) { <ion-button fill="outline" expand="block" (click)="load(page + 1)">Cargar más</ion-button> }`,
  styles: `.tools { margin-top: 10px; } ion-select { min-height: 38px; }`,
})
export class FeedPage {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  readonly posts = signal<Post[]>([]);
  readonly loaded = signal(false);
  readonly more = signal(false);
  readonly busy = signal(false);
  readonly scope = signal<'network' | 'discover'>('network');
  page = 0;
  content = '';
  type: PostType = 'UPDATE';
  visibility: Visibility = 'PUBLIC';

  constructor() {
    this.load(0);
  }

  change(value: unknown): void {
    this.scope.set(value as 'network' | 'discover');
    this.load(0);
  }

  load(page: number): void {
    const scope = this.scope();
    this.ui.run(async () => {
      const result = await this.api.get<Page<Post>>('/posts', { discover: scope === 'discover', page });
      if (scope !== this.scope()) return; // se cambió de pestaña mientras cargaba
      this.page = page;
      this.posts.update((l) => (page ? [...l, ...result.content] : result.content));
      this.more.set(page + 1 < result.totalPages);
      this.loaded.set(true);
    });
  }

  async publish(): Promise<void> {
    if (!this.content.trim()) return;
    this.busy.set(true);
    await this.ui.run(async () => {
      const post = await this.api.post<Post>('/posts', { content: this.content, type: this.type, visibility: this.visibility });
      this.content = '';
      this.posts.update((l) => [post, ...l]);
    });
    this.busy.set(false);
  }

  drop(p: Post): void {
    this.posts.update((l) => l.filter((x) => x.id !== p.id));
  }
}
