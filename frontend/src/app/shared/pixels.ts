import { Directive, computed, input } from '@angular/core';

const INK = '#22231e', LIME = '#c4da72', ORANGE = '#f58a5b', LILAC = '#b9a9f0', CREAM = '#f4f3e9';
/** Fondo y dibujo. */
const PAIRS = [[LIME, INK], [ORANGE, INK], [LILAC, INK], [INK, LIME], [INK, ORANGE], [INK, LILAC], [LIME, CREAM], [LILAC, CREAM]];
const HALF = 4;

/** Números repetibles a partir de un texto: el mismo identificador da siempre el mismo dibujo. */
function random(seed: string): () => number {
  let h = 2166136261;
  for (const c of seed) h = Math.imul(h ^ c.charCodeAt(0), 16777619);
  return () => {
    h = (h + 0x6d2b79f5) | 0;
    let t = Math.imul(h ^ (h >>> 15), 1 | h);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

/** Color de una persona cuando no tiene foto. */
export function tone(seed: string): string {
  return [LIME, ORANGE, LILAC][Math.floor(random(seed)() * 3)];
}

/** Baldosa de 8 x 8 píxeles con simetría en los dos ejes. */
export function tile(seed: string): string {
  const next = random(seed);
  const [back, front] = PAIRS[Math.floor(next() * PAIRS.length)];
  const cells = Array.from({ length: HALF * HALF }, (_, i) => ({ i, order: next() })).sort((a, b) => a.order - b.order).slice(0, 8);
  const path = cells.flatMap(({ i }) => {
    const x = i % HALF, y = Math.floor(i / HALF), mx = 7 - x, my = 7 - y;
    return [[x, y], [mx, y], [x, my], [mx, my]].map(([a, b]) => `M${a} ${b}h1v1h-1z`);
  }).join('');
  const svg = `<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 8 8' shape-rendering='crispEdges'><path fill='${back}' d='M0 0h8v8H0z'/><path fill='${front}' d='${path}'/></svg>`;
  return `url("data:image/svg+xml,${encodeURIComponent(svg)}")`;
}

/** Rellena un elemento decorativo con el patrón propio de una persona, un proyecto o una oportunidad. */
@Directive({
  selector: '[appPixels]',
  host: { 'aria-hidden': 'true', '[style.background-image]': 'image()', '[style.background-size]': "size() + 'px'" },
})
export class Pixels {
  readonly appPixels = input.required<string>();
  readonly size = input(48);
  readonly image = computed(() => tile(this.appPixels()));
}
