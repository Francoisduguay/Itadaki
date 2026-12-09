// Macronutrient display: a tall segmented bar of the energy share of each macro,
// with a legend carrying the grams and kcal as text (the colors are never alone).
import {el} from './dom.js';
import {grams, kcal, pct} from './format.js';
import {bindTooltip} from './tooltip.js';

export const MACROS = [
    {key: 'carbsG', name: 'Glucides', factor: 4, css: 'var(--series-1)'},
    {key: 'proteinG', name: 'Protéines', factor: 4, css: 'var(--series-2)'},
    {key: 'fatG', name: 'Lipides', factor: 9, css: 'var(--series-3)'},
];

/** Energy (kcal) and share (%) of each macro of a {carbsG, proteinG, fatG} object. */
export function macroParts(values) {
    const parts = MACROS.map((m) => ({...m, grams: values[m.key] ?? 0, kcal: (values[m.key] ?? 0) * m.factor}));
    const total = parts.reduce((sum, p) => sum + p.kcal, 0);
    const shares = roundToHundred(parts.map((p) => (total ? (100 * p.kcal) / total : 0)));
    return parts.map((p, i) => ({...p, share: shares[i]}));
}

/** Rounds percentages so that they still add up to 100 (largest remainder method). */
function roundToHundred(values) {
    const floors = values.map(Math.floor);
    const missing = Math.round(values.reduce((a, b) => a + b, 0)) - floors.reduce((a, b) => a + b, 0);
    values.map((v, i) => ({i, rest: v - floors[i]}))
        .sort((a, b) => b.rest - a.rest)
        .slice(0, Math.max(0, missing))
        .forEach(({i}) => floors[i]++);
    return floors;
}

export function macroBar(values, {caption = 'Répartition des calories'} = {}) {
    const parts = macroParts(values);
    const bar = el('div', {class: 'macro-bar', role: 'img',
        'aria-label': `${caption} : ` + parts.map((p) => `${p.name} ${pct(p.share)}`).join(', ')});
    for (const p of parts) {
        if (p.share <= 0) continue;
        const label = el('span', {class: 'macro-bar__label', text: pct(p.share)});
        const block = el('div', {
            class: 'macro-bar__part', tabindex: '0', style: `flex-grow:${p.share};background:${p.css}`,
        }, label);
        bindTooltip(block, p.name, [
            {value: pct(p.share), label: 'des calories'},
            {value: grams(p.grams), label: kcal(p.kcal)},
        ]);
        bar.append(block);
    }
    // A label that does not fit inside its block is dropped (the legend and tooltip keep the value).
    requestAnimationFrame(() => bar.querySelectorAll('.macro-bar__label').forEach((label) => {
        if (label.scrollWidth + 12 > label.parentElement.clientWidth) label.remove();
    }));

    const legend = el('ul', {class: 'macro-legend'}, parts.map((p) => el('li', {},
        el('span', {class: 'swatch', style: `background:${p.css}`, 'aria-hidden': 'true'}),
        el('span', {class: 'macro-legend__name', text: p.name}),
        el('span', {class: 'macro-legend__value', text: grams(p.grams)}),
        el('span', {class: 'macro-legend__sub muted', text: kcal(p.kcal)}))));

    return el('div', {class: 'macros'}, el('p', {class: 'macros__caption muted', text: caption}), bar, legend);
}
