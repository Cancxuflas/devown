import { Component, inject, input, linkedSignal, output, signal } from '@angular/core';
import { IonIcon } from '@ionic/angular';
import { addIcons } from 'ionicons';
import { chatbubbleOutline, heart, heartOutline } from 'ionicons/icons';
import { Api } from '../core/api';
import { Page, Post, PostComment } from '../core/models';
import { Ui } from '../core/ui';
import { KIT } from './ui-kit';

@Component({
  selector: 'app-post',
  imports: [...KIT, IonIcon],
  template: `
    <article class="card">
      <div class="row between top">
        <app-person class="grow" [person]="item().author" [detail]="(item().author.headline ?? '') + ' · ' + (item().createdAt | date: 'd MMM')" />
        <span class="tag {{ item().type.toLowerCase() }}">{{ item().type | label }}</span>
      </div>
      <p class="pre body">{{ item().content }}</p>
      <div class="row">
        <button class="act" [class.on]="item().liked" [attr.aria-pressed]="item().liked" (click)="like()"><ion-icon [name]="item().liked ? 'heart' : 'heart-outline'" aria-hidden="true" />Me gusta @if (item().likes) { <b>{{ item().likes }}</b> }</button>
        <button class="act" [attr.aria-expanded]="open()" (click)="toggle()"><ion-icon name="chatbubble-outline" aria-hidden="true" />Comentar @if (item().comments) { <b>{{ item().comments }}</b> }</button>
        <small class="grow">@if (item().visibility !== 'PUBLIC') { {{ item().visibility | label }} }</small>
        @if (item().mine) { <button class="link" (click)="remove()">Eliminar</button> }
        @else { <button class="link" (click)="report('POST', item().id)">Denunciar</button> }
      </div>
      @if (open()) {
        <div class="comments">
          @for (c of comments(); track c.id) {
            <div>
              <strong>{{ c.author.displayName }}</strong> <small>{{ c.createdAt | date: 'd MMM, HH:mm' }}</small>
              <p class="pre">{{ c.content }}</p>
              @if (c.mine || item().mine) { <button class="link" (click)="removeComment(c)">Eliminar</button> }
              @if (!c.mine) { <button class="link" (click)="report('COMMENT', c.id)">Denunciar</button> }
            </div>
          }
          @if (more()) { <button class="link" (click)="load(page + 1)">Ver más comentarios</button> }
          <form class="row" (ngSubmit)="comment()">
            <ion-input class="grow" fill="outline" name="text" aria-label="Comentario" placeholder="Escribe un comentario" maxlength="1000" [(ngModel)]="text" />
            <ion-button type="submit">Enviar</ion-button>
          </form>
        </div>
      }
    </article>`,
  styles: `.body { margin: 14px 0 12px; font-size: 1.06rem; } .top { flex-wrap: nowrap; align-items: flex-start; }
    .act { display: inline-flex; align-items: center; gap: 6px; background: none; border: 0; padding: 6px 0; margin-right: 8px; font: inherit; font-size: .9rem; color: var(--text); cursor: pointer; }
    .act ion-icon { font-size: 1.2rem; } .act.on ion-icon { color: var(--heart); }
    .comments { border-top: 1px solid var(--line); margin-top: 10px; padding-top: 12px; display: grid; gap: 10px; } .comments p { margin: 2px 0; }`,
})
export class PostCard {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  readonly post = input.required<Post>();
  readonly removed = output<void>();
  readonly item = linkedSignal(() => this.post());
  readonly open = signal(false);
  readonly comments = signal<PostComment[]>([]);
  readonly more = signal(false);
  page = 0;
  text = '';

  constructor() {
    addIcons({ chatbubbleOutline, heart, heartOutline });
  }

  like(): void {
    const path = `/posts/${this.item().id}/like`;
    this.ui.run(async () => this.item.set(await (this.item().liked ? this.api.delete<Post>(path) : this.api.post<Post>(path))));
  }

  toggle(): void {
    this.open.update((o) => !o);
    if (this.open()) this.load(0);
  }

  load(page: number): void {
    this.ui.run(async () => {
      const result = await this.api.get<Page<PostComment>>(`/posts/${this.item().id}/comments`, { page });
      this.page = page;
      this.comments.update((list) => (page ? [...list, ...result.content] : result.content));
      this.more.set(page + 1 < result.totalPages);
    });
  }

  comment(): void {
    if (!this.text.trim()) return;
    this.ui.run(async () => {
      const created = await this.api.post<PostComment>(`/posts/${this.item().id}/comments`, { content: this.text });
      this.text = '';
      this.comments.update((l) => [...l, created]);
      this.item.update((p) => ({ ...p, comments: p.comments + 1 }));
    });
  }

  removeComment(c: PostComment): void {
    this.ui.run(async () => {
      await this.api.delete(`/posts/${this.item().id}/comments/${c.id}`);
      this.comments.update((l) => l.filter((x) => x.id !== c.id));
      this.item.update((p) => ({ ...p, comments: p.comments - 1 }));
    });
  }

  async remove(): Promise<void> {
    if (!(await this.ui.confirm('Eliminar publicación', 'Se borrará junto con sus comentarios.', 'Eliminar'))) return;
    if (await this.ui.run(() => this.api.delete(`/posts/${this.item().id}`))) this.removed.emit();
  }

  async report(targetType: string, targetId: string): Promise<void> {
    const reason = await this.ui.prompt('Denunciar contenido', '¿Qué ocurre?', 'Denunciar');
    if (reason) this.ui.run(() => this.api.post('/reports', { targetType, targetId, reason }), 'Gracias, lo revisaremos');
  }
}
