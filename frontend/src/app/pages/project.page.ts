import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Api, checkUpload } from '../core/api';
import {
  Activity, Agreement, Conversation, Deliverable, Page, Person, Profile, Project, ProjectMember, ProjectPermission, Review, Task, TaskState,
} from '../core/models';
import { Session } from '../core/session';
import { Ui } from '../core/ui';
import { KIT, toCents } from '../shared/ui-kit';

type Tab = 'board' | 'team' | 'deliverables' | 'agreements' | 'activity' | 'reviews';

@Component({
  selector: 'app-project',
  imports: [...KIT],
  templateUrl: './project.page.html',
  styleUrl: './project.page.scss',
})
export class ProjectPage {
  private readonly api = inject(Api);
  private readonly ui = inject(Ui);
  private readonly router = inject(Router);
  readonly session = inject(Session);
  readonly id = input.required<string>();

  readonly project = signal<Project | null>(null);
  readonly error = signal('');
  readonly tab = signal<Tab>('board');
  readonly tasks = signal<Task[]>([]);
  readonly deliverables = signal<Deliverable[]>([]);
  readonly agreements = signal<Agreement[]>([]);
  readonly activity = signal<Activity[]>([]);
  readonly reviews = signal<Review[]>([]);

  readonly editingTask = signal<Partial<Task> | null>(null);
  readonly addingMember = signal(false);
  readonly found = signal<Profile[]>([]);
  readonly newMember = signal<Person | null>(null);
  readonly proposing = signal<string | null>(null);
  readonly submitting = signal(false);

  readonly columns: { state: TaskState; name: string }[] = [
    { state: 'TODO', name: 'Pendiente' }, { state: 'IN_PROGRESS', name: 'En curso' }, { state: 'DONE', name: 'Completada' },
  ];
  readonly agreementStatus = { PROPOSED: 'Pendiente', ACCEPTED: 'Aceptado', REJECTED: 'Rechazado', SUPERSEDED: 'Sustituido' };
  readonly permissions: ProjectPermission[] = ['TEAM_MANAGE', 'TASKS_MANAGE', 'DELIVERABLES_REVIEW', 'AGREEMENTS_MANAGE'];
  readonly progress = computed(() => {
    const all = this.tasks();
    return all.length ? Math.round((100 * all.filter((t) => t.state === 'DONE').length) / all.length) : 0;
  });
  readonly open = computed(() => this.project()?.status === 'ACTIVE');
  readonly active = computed(() => this.project()?.members.filter((m) => m.status === 'ACTIVE') ?? []);
  readonly toReview = computed(() => this.active().filter((m) => m.person.id !== this.session.userId
    && !this.reviews().some((r) => r.author.id === this.session.userId && r.recipient.id === m.person.id)));

  task = { title: '', description: '', assigneeId: '', dueDate: '' };
  member = { q: '', title: '', amount: null as number | null, terms: '' };
  deliverable = { title: '', note: '', taskId: '', file: null as File | null };
  proposal = { amount: null as number | null, terms: '' };
  scores: Record<string, { score: number; comment: string }> = {};

  constructor() {
    effect(() => void this.load(this.id()));
  }

  can(permission: ProjectPermission): boolean {
    return this.project()?.myPermissions.includes(permission) ?? false;
  }

  /** Responsable o gestor desde la organización: el único que tiene todos los permisos y puede finalizar. */
  lead(): boolean {
    return this.project()?.myRole === 'LEAD' || (this.project()?.myRole === null);
  }

  async load(id: string): Promise<void> {
    try {
      const p = await this.api.get<Project>(`/projects/${id}`);
      if (p.myStatus === 'PENDING') {
        this.agreements.set(await this.api.get<Agreement[]>(`/projects/${id}/agreements`));
      } else {
        this.tasks.set(await this.api.get<Task[]>(`/projects/${id}/tasks`));
        if (p.status === 'FINISHED') this.reviews.set(await this.api.get<Review[]>(`/projects/${id}/reviews`));
      }
      this.project.set(p);
    } catch (e) {
      this.project.set(null);
      this.error.set(this.ui.message(e));
    }
  }

  select(value: unknown): void {
    const tab = value as Tab;
    this.tab.set(tab);
    const base = `/projects/${this.id()}`;
    this.ui.run(async () => {
      // Otra persona puede haber aceptado su acuerdo o movido una tarea mientras tanto.
      if (tab === 'team') this.project.set(await this.api.get(base));
      if (tab === 'board') this.tasks.set(await this.api.get(`${base}/tasks`));
      if (tab === 'deliverables') this.deliverables.set(await this.api.get(`${base}/deliverables`));
      if (tab === 'agreements') this.agreements.set(await this.api.get(`${base}/agreements`));
      if (tab === 'activity') this.activity.set((await this.api.get<Page<Activity>>(`${base}/activity`, { size: 50 })).content);
    });
  }

  // ---------------------------------------------------------------- tareas

  inColumn(state: TaskState): Task[] {
    return this.tasks().filter((t) => t.state === state);
  }

  editTask(t: Partial<Task>): void {
    this.task = { title: t.title ?? '', description: t.description ?? '', assigneeId: t.assignee?.id ?? '', dueDate: t.dueDate ?? '' };
    this.editingTask.set(t);
  }

  saveTask(): void {
    const id = this.editingTask()?.id;
    const body = { ...this.task, assigneeId: this.task.assigneeId || null, dueDate: this.task.dueDate || null };
    const path = `/projects/${this.id()}/tasks`;
    this.ui.run(async () => {
      const saved = await (id ? this.api.put<Task>(`${path}/${id}`, body) : this.api.post<Task>(path, body));
      this.tasks.update((l) => (id ? l.map((t) => (t.id === id ? saved : t)) : [...l, saved]));
      this.editingTask.set(null);
    });
  }

  async deleteTask(): Promise<void> {
    const id = this.editingTask()?.id;
    if (!(await this.ui.confirm('Eliminar tarea', 'No se puede deshacer.', 'Eliminar'))) return;
    this.ui.run(async () => {
      await this.api.delete(`/projects/${this.id()}/tasks/${id}`);
      this.tasks.update((l) => l.filter((t) => t.id !== id));
      this.editingTask.set(null);
    });
  }

  move(t: Task, state: TaskState): void {
    if (!t.canMove || t.state === state) return;
    this.ui.run(async () => {
      const saved = await this.api.patch<Task>(`/projects/${this.id()}/tasks/${t.id}/state`, { state });
      this.tasks.update((l) => l.map((x) => (x.id === t.id ? saved : x)));
    });
  }

  step(t: Task, delta: number): TaskState | undefined {
    return this.columns[this.columns.findIndex((c) => c.state === t.state) + delta]?.state;
  }

  drop(event: DragEvent, state: TaskState): void {
    event.preventDefault();
    const t = this.tasks().find((x) => x.id === event.dataTransfer?.getData('text/plain'));
    if (t) this.move(t, state);
  }

  // ---------------------------------------------------------------- equipo

  search(): void {
    this.ui.run(async () => {
      const ids = new Set(this.project()!.members.map((m) => m.person.id));
      const result = await this.api.get<Page<Profile>>('/users', { q: this.member.q, size: 10 });
      this.found.set(result.content.filter((p) => !ids.has(p.id)));
    });
  }

  addMember(): void {
    const body = { userId: this.newMember()!.id, title: this.member.title, amountCents: toCents(this.member.amount), terms: this.member.terms || null };
    this.ui.run(async () => {
      this.project.set(await this.api.post<Project>(`/projects/${this.id()}/members`, body));
      this.addingMember.set(false);
      this.newMember.set(null);
      this.found.set([]);
      this.member = { q: '', title: '', amount: null, terms: '' };
    }, 'Condiciones enviadas');
  }

  togglePermission(m: ProjectMember, permission: ProjectPermission): void {
    const permissions = m.permissions.includes(permission) ? m.permissions.filter((p) => p !== permission) : [...m.permissions, permission];
    this.ui.run(async () => this.project.set(await this.api.patch<Project>(`/projects/${this.id()}/members/${m.person.id}`, { permissions })));
  }

  async removeMember(m: ProjectMember): Promise<void> {
    const me = m.person.id === this.session.userId;
    if (!(await this.ui.confirm(me ? 'Salir del proyecto' : 'Quitar del equipo', 'Perderá el acceso al proyecto y sus tareas pendientes quedarán libres.'))) return;
    this.ui.run(async () => {
      await this.api.delete(`/projects/${this.id()}/members/${m.person.id}`);
      if (me) this.router.navigateByUrl('/proyectos');
      else this.load(this.id());
    });
  }

  // ---------------------------------------------------------------- entregas

  pick(event: Event): void {
    this.deliverable.file = (event.target as HTMLInputElement).files?.[0] ?? null;
  }

  submit(): void {
    const data = new FormData();
    data.append('title', this.deliverable.title);
    if (this.deliverable.note) data.append('note', this.deliverable.note);
    if (this.deliverable.taskId) data.append('taskId', this.deliverable.taskId);
    if (this.deliverable.file) data.append('file', this.deliverable.file);
    this.ui.run(async () => {
      if (this.deliverable.file) checkUpload(this.deliverable.file);
      const d = await this.api.post<Deliverable>(`/projects/${this.id()}/deliverables`, data);
      this.deliverables.update((l) => [d, ...l]);
      this.submitting.set(false);
      this.deliverable = { title: '', note: '', taskId: '', file: null };
    }, 'Entrega enviada');
  }

  async reviewDeliverable(d: Deliverable, approved: boolean): Promise<void> {
    const comment = approved ? null : await this.ui.prompt('Pedir cambios', '¿Qué hay que cambiar?');
    if (!approved && !comment) return;
    this.ui.run(async () => {
      const saved = await this.api.post<Deliverable>(`/projects/${this.id()}/deliverables/${d.id}/review`, { approved, comment });
      this.deliverables.update((l) => l.map((x) => (x.id === d.id ? saved : x)));
    });
  }

  download(d: Deliverable): void {
    this.ui.run(() => this.api.download(`/projects/${this.id()}/deliverables/${d.id}/file`, d.fileName!));
  }

  taskTitle(id: string | null): string {
    return this.tasks().find((t) => t.id === id)?.title ?? '';
  }

  // ---------------------------------------------------------------- acuerdos

  propose(userId: string): void {
    this.ui.run(async () => {
      this.agreements.set(await this.api.post<Agreement[]>(`/projects/${this.id()}/agreements`,
        { userId, amountCents: toCents(this.proposal.amount), terms: this.proposal.terms || null }));
      this.proposing.set(null);
      this.proposal = { amount: null, terms: '' };
    }, 'Propuesta enviada');
  }

  async respond(a: Agreement, accept: boolean): Promise<void> {
    const pending = this.project()?.myStatus === 'PENDING';
    if (!accept && pending && !(await this.ui.confirm('Rechazar condiciones', 'No entrarás en el proyecto.', 'Rechazar'))) return;
    this.ui.run(async () => {
      this.agreements.set(await this.api.post<Agreement[]>(`/projects/${this.id()}/agreements/${a.id}/${accept ? 'accept' : 'reject'}`));
      if (!accept && pending) this.router.navigateByUrl('/proyectos');
      else this.load(this.id());
    });
  }

  // ---------------------------------------------------------------- cierre y valoraciones

  async finish(): Promise<void> {
    const pending = this.tasks().some((t) => t.state !== 'DONE');
    const message = pending ? 'Todavía hay tareas sin completar. Después no se podrá modificar nada.' : 'Después no se podrá modificar nada y podréis valoraros.';
    if (!(await this.ui.confirm('Finalizar proyecto', message, 'Finalizar'))) return;
    this.ui.run(async () => {
      await this.api.post(`/projects/${this.id()}/finish?force=${pending}`);
      await this.load(this.id());
      this.tab.set('reviews');
    });
  }

  score(userId: string): { score: number; comment: string } {
    return (this.scores[userId] ??= { score: 5, comment: '' });
  }

  review(userId: string): void {
    this.ui.run(async () => {
      const r = await this.api.post<Review>(`/projects/${this.id()}/reviews`, { recipientId: userId, ...this.score(userId) });
      this.reviews.update((l) => [...l, r]);
    }, 'Valoración guardada');
  }

  openChat(): void {
    this.ui.run(async () => {
      const list = (await this.api.get<Page<Conversation>>('/conversations', { size: 50 })).content;
      const c = list.find((x) => x.projectId === this.id());
      if (c) this.router.navigate(['/mensajes', c.id]);
      else throw new Error('Este proyecto no tiene chat para ti');
    });
  }
}
