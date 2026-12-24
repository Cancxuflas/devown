import { Component, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Opportunity } from '../core/models';
import { Session } from '../core/session';
import { SkillName } from './skill-picker';

/** Habilidades que pide una oportunidad, con las mías marcadas y un resumen de cuánto encajo. */
@Component({
  selector: 'app-match',
  imports: [RouterLink, SkillName],
  template: `
    <div class="list">@for (s of skills(); track s.name) { <span class="chip" [class.mine]="s.mine">{{ s.mine ? '✓ ' : '' }}{{ s.name | skill }}</span> }</div>
    @if (opportunity().matchedSkills; as m) {
      @if (!session.user()?.skills?.length) { <p class="muted"><a routerLink="/perfil/editar">Añade tus habilidades</a> para ver si encajas.</p> }
      @else if (m.length) { <p><strong>{{ m.length === skills().length ? 'Encajas en todo' : 'Encajas en ' + m.length + ' de ' + skills().length }}</strong></p> }
      @else if (skills().length) { <p class="muted">No coincide con tus habilidades</p> }
    }`,
  styles: `.list { display: flex; flex-wrap: wrap; gap: 6px; } .mine { background: var(--lime); color: #22231e; } p { margin: 8px 0 0; font-size: .88rem; }`,
})
export class Match {
  readonly session = inject(Session);
  readonly opportunity = input.required<Opportunity>();
  readonly skills = computed(() => {
    const { skills, matchedSkills } = this.opportunity();
    const list = skills.map((name) => ({ name, mine: !!matchedSkills?.includes(name) }));
    return [...list.filter((s) => s.mine), ...list.filter((s) => !s.mine)];
  });
}
