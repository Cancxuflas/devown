import { Component, ElementRef, Pipe, PipeTransform, computed, input, model, signal, viewChild } from '@angular/core';
import { knownSkill, searchSkills, skillName, skillValue } from '../core/skills';

/** Nombre para mostrar de una habilidad guardada: «javascript» es JavaScript. */
@Pipe({ name: 'skill' })
export class SkillName implements PipeTransform {
  transform = skillName;
}

let counter = 0;

/** Elige habilidades de una lista con buscador. Si no está, se puede añadir la escrita. */
@Component({
  selector: 'app-skill-picker',
  imports: [SkillName],
  template: `
    <div class="field" (click)="box()?.nativeElement?.focus()">
      <label [attr.for]="id">{{ label() }}</label>
      @for (s of skills(); track s) {
        <span class="chip">{{ s | skill }}<button type="button" [attr.aria-label]="'Quitar ' + (s | skill)" (click)="remove(s, $event)">×</button></span>
      }
      @if (skills().length < max()) {
        <input #box [id]="id" type="text" role="combobox" aria-autocomplete="list" autocomplete="off" autocapitalize="off" spellcheck="false" maxlength="40"
          [placeholder]="skills().length ? 'Añadir otra' : placeholder()" [value]="text()"
          [attr.aria-expanded]="open()" [attr.aria-controls]="id + '-list'" [attr.aria-activedescendant]="open() && options().length ? id + '-' + active() : null"
          (input)="write(box.value)" (focus)="open.set(true)" (click)="open.set(true)" (blur)="leave()" (keydown)="key($event)" />
      }
    </div>
    @if (open() && options().length && skills().length < max()) {
      <ul role="listbox" [id]="id + '-list'" [attr.aria-label]="label()">
        @for (o of options(); track o.value + o.custom) {
          <li role="option" [id]="id + '-' + $index" [class.on]="$index === active()" [attr.aria-selected]="$index === active()"
            (mousedown)="$event.preventDefault()" (click)="add(o.value)">{{ o.custom ? 'Añadir «' + o.name + '»' : o.name }}</li>
        }
      </ul>
    }
    @if (text().trim() && !open()) { <small>«{{ text().trim() }}» no está añadida: elígela en la lista o pulsa Intro.</small> }`,
  styles: `
    :host { display: block; position: relative; min-width: 0; }
    .field { position: relative; display: flex; flex-wrap: wrap; align-items: center; gap: 6px; min-height: 56px; padding: 10px 12px; background: var(--card); border: 1px solid var(--edge); border-radius: 2px; cursor: text; }
    .field:focus-within { outline: 1px solid var(--edge); }
    label { position: absolute; top: -8px; left: 8px; padding: 0 4px; background: linear-gradient(#0000 5px, var(--card) 5px); font-size: .7rem; line-height: 16px; }
    .chip { display: inline-flex; align-items: center; padding: 0 0 0 10px; }
    .chip button { min-width: 30px; min-height: 30px; background: none; border: 0; color: inherit; font: inherit; font-size: 1.1rem; cursor: pointer; }
    input { flex: 1 1 110px; min-width: 0; min-height: 32px; background: none; border: 0; outline: 0; color: inherit; font: inherit; font-size: .94rem; }
    input::placeholder { color: var(--muted); }
    ul { position: absolute; z-index: 20; left: 0; right: 0; margin: 4px 0 0; padding: 0; max-height: 264px; overflow-y: auto; overscroll-behavior: contain; list-style: none; background: var(--card); border: 1.5px solid var(--edge); border-radius: 2px; box-shadow: 5px 5px 0 #0003; }
    li { padding: 11px 12px; cursor: pointer; font-size: .94rem; }
    li:hover { background: var(--soft); } li.on { background: var(--lime); color: #22231e; }
    small { display: block; margin-top: 6px; }`,
})
export class SkillPicker {
  readonly skills = model.required<string[]>();
  readonly label = input('Habilidades');
  readonly placeholder = input('Busca una tecnología');
  readonly max = input(30);
  readonly id = `skills-${++counter}`;
  readonly box = viewChild<ElementRef<HTMLInputElement>>('box');
  readonly text = signal('');
  readonly open = signal(false);
  readonly active = signal(0);
  readonly options = computed(() => {
    const text = this.text().trim();
    const chosen = this.skills();
    const list = searchSkills(text).filter((s) => !chosen.includes(s.value)).map((s) => ({ value: s.value, name: s.name, custom: false }));
    const own = skillValue(text);
    return text && !knownSkill(text) && !chosen.includes(own) ? [...list, { value: own, name: text, custom: true }] : list;
  });

  write(text: string): void {
    // Con comas, como se escribía antes: se añade lo que queda delante
    const parts = text.split(',');
    const rest = parts.pop()!;
    parts.filter((p) => p.trim()).forEach((p) => this.add(skillValue(p)));
    this.text.set(rest);
    if (parts.length && this.box()) this.box()!.nativeElement.value = rest;
    this.active.set(0);
    this.open.set(true);
  }

  key(event: KeyboardEvent): void {
    const last = this.options().length - 1;
    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault();
      if (this.open()) this.move(event.key === 'ArrowDown' ? Math.min(this.active() + 1, last) : Math.max(this.active() - 1, 0));
      this.open.set(true);
    } else if (event.key === 'Enter') {
      event.preventDefault(); // no envía el formulario
      const option = this.options()[this.active()];
      if (option && (this.text().trim() || this.open())) this.add(option.value);
    } else if (event.key === 'Escape') {
      this.open.set(false);
    } else if (event.key === 'Backspace' && !this.text() && this.skills().length) {
      this.skills.update((l) => l.slice(0, -1));
    }
  }

  add(value: string): void {
    if (!this.skills().includes(value) && this.skills().length < this.max()) this.skills.update((l) => [...l, value]);
    this.text.set('');
    if (this.box()) this.box()!.nativeElement.value = '';
    this.active.set(0);
  }

  remove(value: string, event: Event): void {
    event.stopPropagation();
    this.skills.update((l) => l.filter((s) => s !== value));
  }

  /** Al salir del campo se añade lo escrito si es una de la lista; si no, se avisa. */
  leave(): void {
    this.open.set(false);
    const known = knownSkill(this.text());
    if (known) this.add(known.value);
  }

  private move(index: number): void {
    this.active.set(index);
    document.getElementById(`${this.id}-${index}`)?.scrollIntoView({ block: 'nearest' });
  }
}
