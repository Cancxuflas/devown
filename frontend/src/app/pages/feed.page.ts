import { Component, computed, inject, signal } from '@angular/core';
import { Api } from '../core/api';
import { Opportunity, Page, Post, PostType, ProjectSummary, Visibility } from '../core/models';
import { Session } from '../core/session';
import { Ui } from '../core/ui';
import { PostCard } from '../shared/post-card';
import { KIT } from '../shared/ui-kit';

@Component({
  selector: 'app-feed',
  imports: [...KIT, PostCard],
  template: `
    <section class="hello">
      <div><h1>Hola, {{ firstName() }}</h1><p>{{ summary() }}</p></div>
      <div class="art" [appPixels]="session.userId" [size]="56"></div>
    </section>
    <div class="cols"><div>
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
    @if (more()) { <ion-button fill="outline" expand="block" (click)="load(page + 1)">Cargar más</ion-button> }
    </div>
    <aside>
      @if (projects().length) {
        <h2>En marcha</h2>
        @for (p of projects(); track p.id) {
          <a class="card mini" [routerLink]="['/proyectos', p.id]">
            <div class="art" [appPixels]="p.id" [size]="32"></div>
            <div class="grow"><strong>{{ p.name }}</strong>
              @if (p.myStatus === 'PENDING') { <small>Condiciones por aceptar</small> }
              @else { <div class="bar"><i [style.width.%]="p.totalTasks ? (100 * p.doneTasks) / p.totalTasks : 0"></i></div><small>{{ p.doneTasks }} de {{ p.totalTasks }} tareas</small> }
            </div>
          </a>
        }
      }
      @if (opportunities().length) {
        <h2>Oportunidades abiertas</h2>
        @for (o of opportunities(); track o.id) {
          <a class="card mini" [routerLink]="['/oportunidades', o.id]">
            <div class="art" [appPixels]="o.id" [size]="32"></div>
            <div class="grow"><strong>{{ o.title }}</strong><small>{{ o.organizationName ?? o.publisher.displayName }}</small><span class="figure">{{ o.budgetCents | euros }}</span></div>
          </a>
        }
        <a class="link" routerLink="/oportunidades">Ver todas</a>
      }
    </aside></div>`,
  styles: `
    .tools { margin-top: 10px; } ion-select { min-height: 38px; }
    .hello { display: flex; justify-content: space-between; background: var(--ink); color: #f4f3e9; margin-bottom: 20px; min-height: 112px; }
    .hello > div:first-child { padding: 22px 24px; align-self: center; } .hello h1 { color: var(--lime); font-size: 3.2rem; } .hello p { margin: 0; }
    .hello .art { width: 336px; flex: none; }
    .cols { display: grid; grid-template-columns: minmax(0, 1fr) 300px; gap: 28px; align-items: start; } aside h2:first-child { margin-top: 0; }
    .mini { display: flex; padding: 0; text-decoration: none; overflow: hidden; } .mini .art { width: 32px; flex: none; } .mini .grow { padding: 12px 14px; }
    .mini strong, .mini small { display: block; } .figure { font-size: 1.7rem; }
    @media (max-width: 1023px) { .cols { grid-template-columns: minmax(0, 1fr); } .hello .art { width: 168px; } }
    @media (max-width: 767px) { .hello { min-height: 0; margin: -16px -14px 16px; } .hello > div:first-child { padding: 18px 14px; } .hello h1 { font-size: 2.6rem; } .hello .art { width: 84px; } }`,
})
export class FeedPage {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  readonly session = inject(Session);
  readonly posts = signal<Post[]>([]);
  readonly projects = signal<ProjectSummary[]>([]);
  readonly opportunities = signal<Opportunity[]>([]);
  readonly firstName = computed(() => this.session.user()?.displayName.split(' ')[0] ?? '');
  readonly summary = computed(() => {
    const projects = this.projects().length, open = this.opportunities().length;
    if (projects) return projects === 1 ? 'Tienes un proyecto en marcha.' : `Tienes ${projects} proyectos en marcha.`;
    return open ? 'Hay oportunidades abiertas esperando equipo.' : 'Esto es lo último de tu red.';
  });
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
    this.ui.run(async () => this.projects.set((await this.api.get<ProjectSummary[]>('/projects')).filter((p) => p.status === 'ACTIVE')));
    this.ui.run(async () => this.opportunities.set((await this.api.get<Page<Opportunity>>('/opportunities', { size: 3 })).content));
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
