import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { Router } from '@angular/router';
import { IonIcon } from '@ionic/angular';
import { addIcons } from 'ionicons';
import { brushOutline, settingsOutline } from 'ionicons/icons';
import { Api } from '../core/api';
import { CONNECTIONS } from '../core/connections';
import { Conversation, HistoryItem, MyStats, Page, Post, Profile, Relation, Repository, Review, Stats } from '../core/models';
import { Session } from '../core/session';
import { Ui } from '../core/ui';
import { PostCard } from '../shared/post-card';
import { SkillName } from '../shared/skill-picker';
import { KIT } from '../shared/ui-kit';

@Component({
  selector: 'app-profile',
  imports: [...KIT, PostCard, IonIcon, SkillName],
  template: `
    @if (profile(); as p) {
      @if (mine()) {
        <div class="head"><h1>Mi perfil</h1>
          <div class="row">
            <a class="icon" routerLink="/perfil/editar" aria-label="Editar perfil" title="Editar perfil"><ion-icon name="brush-outline" aria-hidden="true" /></a>
            <a class="icon" routerLink="/configuracion" aria-label="Configuración" title="Configuración"><ion-icon name="settings-outline" aria-hidden="true" /></a>
          </div>
        </div>
      } @else { <h1>Perfil profesional</h1> }
      <section class="card cover">
        <div class="band" [appPixels]="p.id" [size]="64"></div>
        <div class="row who"><app-avatar class="big" [name]="p.displayName" [person]="p" /><div><h2>{{ p.displayName }}</h2><small>{{ p.headline }}@if (p.location) { · {{ p.location }} }</small></div></div>
        @if (links().length) {
          <div class="row links">@for (c of links(); track c.type) {
            <a class="icon" [href]="c.url" target="_blank" rel="noopener noreferrer" [attr.aria-label]="c.name + ' de ' + p.displayName" [title]="c.name"><ion-icon [icon]="c.icon" aria-hidden="true" /></a>
          }</div>
        }
        @if (stats(); as s) {
          <p class="stats">{{ s.followers }} seguidores · {{ s.following }} seguidos · {{ s.completedProjects }} proyectos@if (s.rating !== null) { · {{ s.rating | number: '1.0-1' }}/5 ({{ s.reviews }}) }</p>
        }
        @if (!mine() && relation(); as r) {
          <div class="row">
            @if (r.blockedByMe) { <ion-button fill="outline" (click)="block(p, false)">Desbloquear</ion-button> }
            @else {
              <ion-button (click)="follow(p, r)">{{ r.following ? 'Dejar de seguir' : 'Seguir' }}</ion-button>
              <ion-button fill="outline" (click)="message(p)">Mensaje</ion-button>
              <ion-button fill="outline" (click)="contact(p, r)">{{ contactText[r.contact] }}</ion-button>
              <button class="link" (click)="block(p, true)">Bloquear</button>
              <button class="link" (click)="report(p)">Denunciar</button>
            }
          </div>
        }
      </section>
      <h2>Sobre mí</h2>
      <p class="pre">{{ p.bio || 'Sin descripción.' }}</p>
      <div class="row">@for (s of p.skills; track s) { <span class="chip">{{ s | skill }}</span> }</div>
      @if (p.portfolio.length) {
        <h2>Portfolio</h2>
        @for (l of p.portfolio; track l.url) { <p><a [href]="l.url" target="_blank" rel="noopener noreferrer">{{ l.title }}</a></p> }
      }
      @if (p.connections.GITHUB; as github) {
        <h2>Proyectos en GitHub</h2>
        @if (repositories(); as list) {
          <div class="repos">@for (r of list; track r.url) {
            <a class="card" [href]="r.url" target="_blank" rel="noopener noreferrer"><h3>{{ r.name }}</h3>
              @if (r.description) { <p>{{ r.description }}</p> }
              <small>{{ r.language }}{{ r.language ? ' · ' : '' }}@if (r.stars) { ★ {{ r.stars }} · }{{ r.updatedAt | date: 'MMM y' }}</small></a>
          }</div>
          @if (!list.length) { <p class="muted">No tiene repositorios públicos propios.</p> }
        } @else if (githubDown()) { <p class="muted">GitHub no responde ahora mismo. <a [href]="github" target="_blank" rel="noopener noreferrer">Abrir su perfil</a></p> }
        @else { <ion-spinner /> }
      }
      @if (p.cvAvailable) {
        <section class="card row between cv"><div><h3>Currículum profesional</h3><small>PDF</small></div><ion-button fill="outline" (click)="cv(p)">Ver CV</ion-button></section>
      } @else if (mine()) {
        <section class="card row between cv"><div><h3>Currículum profesional</h3><small>Todavía no has subido ninguno.</small></div><ion-button fill="outline" routerLink="/perfil/editar">Subir CV</ion-button></section>
      }
      @if (mine()) {
        <h2>Mis estadísticas</h2>
        @if (myStats(); as s) {
          <div class="tiles">
            <div class="card"><strong>{{ s.profile.completedProjects }}</strong><small>Proyectos terminados</small></div>
            <div class="card"><strong>{{ s.activeProjects }}</strong><small>Proyectos activos</small></div>
            <div class="card"><strong>{{ s.profile.rating === null ? '—' : (s.profile.rating | number: '1.0-1') }}</strong><small>Nota media</small></div>
            <div class="card"><strong>{{ s.applicationsAccepted }} / {{ s.applicationsSent }}</strong><small>Solicitudes aceptadas</small></div>
            <div class="card"><strong>{{ s.agreedCents | euros }}</strong><small>Remuneración acordada</small></div>
            <div class="card"><strong>{{ s.profile.followers }}</strong><small>Seguidores</small></div>
          </div>
        } @else if (!session.pro()) {
          <p class="muted">Las estadísticas son del plan Pro. Puedes probarlo en <a routerLink="/configuracion">Configuración</a>.</p>
        }
      }
      <h2>Historial de colaboraciones</h2>
      @for (h of history(); track $index) {
        <section class="card row between"><div><h3>{{ h.projectName }}</h3><small>{{ h.title }} · Registrado en Devown · {{ h.finishedAt | date: 'MMM y' }}</small></div>@if (h.score !== null) { <strong>{{ h.score | number: '1.0-1' }}/5</strong> }</section>
      } @empty { <p class="muted">Todavía no ha terminado proyectos en Devown.</p> }
      @if (reviews().length) {
        <h2>Valoraciones</h2>
        @for (r of reviews(); track r.id) { <section class="card"><div class="row between"><app-person [person]="r.author" /><strong>{{ r.score }}/5</strong></div>@if (r.comment) { <p class="pre stats">{{ r.comment }}</p> }</section> }
      }
      @if (posts().length) { <h2>Publicaciones</h2> @for (x of posts(); track x.id) { <app-post [post]="x" (removed)="load(p.id)" /> } }
    } @else if (error()) { <p class="empty">{{ error() }}</p> } @else { <p class="empty"><ion-spinner /></p> }`,
  styles: `.cover { padding-top: 0; overflow: hidden; } .band { height: 128px; margin: 0 -18px; border-bottom: 1.5px solid var(--edge); }
    .who { align-items: flex-end; margin-top: -36px; } .who h2 { margin: 48px 0 2px; font: 400 2.4rem/1 var(--display); } .stats { margin: 12px 0; } .links { margin-top: 14px; }
    .repos { display: grid; gap: 12px; grid-template-columns: repeat(auto-fill, minmax(min(240px, 100%), 1fr)); } .repos .card { margin: 0; display: flex; flex-direction: column; color: inherit; text-decoration: none; overflow-wrap: anywhere; } .repos .card:hover { background: var(--soft); }
    .repos p { margin: 6px 0 12px; display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 3; overflow: hidden; } .repos small { margin-top: auto; } .cv { margin-top: 20px; }
    .icon { display: grid; place-items: center; width: 42px; height: 42px; border: 1.5px solid var(--edge); border-radius: 2px; background: var(--card); font-size: 1.25rem; } .icon:hover { background: var(--lime); color: #22231e; }
    .tiles { display: grid; gap: 12px; grid-template-columns: repeat(auto-fill, minmax(150px, 1fr)); } .tiles .card { margin: 0; } .tiles strong { display: block; font: 400 2.6rem/1 var(--display); }`,
})
export class ProfilePage {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly router = inject(Router);
  readonly session = inject(Session);
  /** Sin id en la ruta es mi propio perfil. */
  readonly id = input<string>();
  readonly userId = computed(() => this.id() ?? this.session.userId);
  readonly profile = signal<Profile | null>(null);
  readonly links = computed(() => CONNECTIONS.flatMap((c) => { const url = this.profile()?.connections[c.type]; return url ? [{ ...c, url }] : []; }));
  readonly repositories = signal<Repository[] | null>(null);
  readonly githubDown = signal(false);
  readonly stats = signal<Stats | null>(null);
  readonly myStats = signal<MyStats | null>(null);
  readonly relation = signal<Relation | null>(null);
  readonly history = signal<HistoryItem[]>([]);
  readonly reviews = signal<Review[]>([]);
  readonly posts = signal<Post[]>([]);
  readonly error = signal('');
  readonly contactText = { NONE: 'Añadir contacto', SENT: 'Cancelar solicitud', RECEIVED: 'Aceptar contacto', ACCEPTED: 'Quitar contacto' };

  constructor() {
    addIcons({ brushOutline, settingsOutline });
    effect(() => {
      const id = this.userId();
      untracked(() => void this.load(id));
    });
  }

  mine(): boolean {
    return this.userId() === this.session.userId;
  }

  async load(id: string): Promise<void> {
    this.error.set('');
    this.profile.set(null);
    this.repositories.set(null);
    this.githubDown.set(false);
    this.myStats.set(null);
    if (this.mine() && this.session.pro()) this.ui.run(async () => this.myStats.set(await this.api.get<MyStats>('/stats/me')));
    try {
      const [profile, stats, relation, history, reviews, posts] = await Promise.all([
        this.api.get<Profile>(`/users/${id}`), this.api.get<Stats>(`/users/${id}/stats`), this.api.get<Relation>(`/network/users/${id}`),
        this.api.get<Page<HistoryItem>>(`/users/${id}/history`), this.api.get<Page<Review>>(`/users/${id}/reviews`, { size: 10 }),
        this.api.get<Page<Post>>('/posts', { author: id, size: 5 }),
      ]);
      if (id !== this.userId()) return;
      this.stats.set(stats);
      this.relation.set(relation);
      this.history.set(history.content);
      this.reviews.set(reviews.content);
      this.posts.set(posts.content);
      this.profile.set(profile);
      if (profile.connections.GITHUB) void this.loadRepositories(id);
    } catch (e) {
      this.error.set(this.ui.message(e));
    }
  }

  /** Aparte del resto: GitHub puede tardar o fallar y el perfil no depende de él. */
  private async loadRepositories(id: string): Promise<void> {
    try {
      const list = await this.api.get<Repository[]>(`/users/${id}/github`);
      if (id === this.userId()) this.repositories.set(list);
    } catch {
      if (id === this.userId()) this.githubDown.set(true);
    }
  }

  follow(p: Profile, r: Relation): void {
    const path = `/network/follows/${p.id}`;
    this.ui.run(async () => {
      await (r.following ? this.api.delete(path) : this.api.post(path));
      this.relation.set({ ...r, following: !r.following });
      this.stats.set(await this.api.get<Stats>(`/users/${p.id}/stats`));
    });
  }

  async contact(p: Profile, r: Relation): Promise<void> {
    const path = `/network/contacts/${p.id}`;
    if (r.contact === 'ACCEPTED' && !(await this.ui.confirm('Quitar contacto', 'Dejaréis de ver lo que compartís solo con contactos.', 'Quitar'))) return;
    this.ui.run(async () => {
      if (r.contact === 'NONE') this.relation.set(await this.api.post<Relation>(path));
      else if (r.contact === 'RECEIVED') {
        await this.api.post(`${path}/accept`);
        this.load(p.id);
      } else {
        await this.api.delete(path);
        this.load(p.id);
      }
    });
  }

  async block(p: Profile, blocked: boolean): Promise<void> {
    if (blocked && !(await this.ui.confirm('Bloquear', 'No podréis veros ni escribiros, y dejaréis de ser contactos.', 'Bloquear'))) return;
    const path = `/network/blocks/${p.id}`;
    this.ui.run(async () => {
      await (blocked ? this.api.post(path) : this.api.delete(path));
      this.router.navigateByUrl(blocked ? '/red' : `/perfil/${p.id}`);
    }, blocked ? 'Usuario bloqueado' : 'Usuario desbloqueado');
  }

  async message(p: Profile): Promise<void> {
    const content = await this.ui.prompt(`Mensaje para ${p.displayName}`, 'Escribe tu mensaje');
    if (!content) return;
    this.ui.run(async () => {
      const c = await this.api.post<Conversation>('/conversations', { userId: p.id, content });
      this.router.navigate(['/mensajes', c.id]);
    });
  }

  async report(p: Profile): Promise<void> {
    const reason = await this.ui.prompt('Denunciar usuario', '¿Qué ocurre?', 'Denunciar');
    if (reason) this.ui.run(() => this.api.post('/reports', { targetType: 'USER', targetId: p.id, reason }), 'Gracias, lo revisaremos');
  }

  cv(p: Profile): void {
    this.ui.run(() => this.api.download(`/users/${p.id}/cv`, `CV ${p.displayName}.pdf`));
  }
}
