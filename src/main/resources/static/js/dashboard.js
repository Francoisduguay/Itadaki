// "Ma consommation": stat tiles and daily calories chart over the selected period.
// Everything below the period picker is computed from the same /api/stats/daily slice.
import {$, el, svg} from './dom.js';
import {api} from './api.js';
import {formatDayLong, formatDayShort, grams, int, isoToday, kcal} from './format.js';
import {macroBar} from './macros.js';
import {bindTooltip} from './tooltip.js';

let days = 7;
let data = null;

export function initDashboard() {
    const picker = $('#range-picker');
    picker.addEventListener('click', (e) => {
        const button = e.target.closest('button[data-days]');
        if (!button) return;
        days = Number(button.dataset.days);
        picker.querySelectorAll('button').forEach((b) => b.setAttribute('aria-checked', String(b === button)));
        load();
    });
    document.addEventListener('meals:changed', load);
    document.addEventListener('goal:changed', load);
    new ResizeObserver(() => data && renderChart(data)).observe($('#chart-plot'));
    load();
}

async function load() {
    const dashboard = $('#dashboard');
    dashboard.classList.add('is-loading'); // keep the previous render, dimmed, while refetching
    try {
        data = await api.daily(isoToday(-(days - 1)), isoToday());
        renderTiles(data);
        renderChart(data);
        renderTable(data);
        $('#chart-subtitle').textContent = `du ${formatDayShort(data.from)} au ${formatDayShort(data.to)}`;
    } catch (error) {
        $('#tiles').replaceChildren(el('p', {class: 'muted', text: error.message}));
    } finally {
        dashboard.classList.remove('is-loading');
    }
}

function renderTiles({days: list, dailyCalorieGoal: goal}) {
    const today = list.at(-1);
    const tracked = list.filter((d) => d.meals > 0);
    const average = tracked.length ? tracked.reduce((s, d) => s + d.calories, 0) / tracked.length : 0;
    const meals = list.reduce((s, d) => s + d.meals, 0);
    const totals = {
        carbsG: list.reduce((s, d) => s + d.carbsG, 0),
        proteinG: list.reduce((s, d) => s + d.proteinG, 0),
        fatG: list.reduce((s, d) => s + d.fatG, 0),
    };

    const ratio = goal ? today.calories / goal : 0;
    const over = today.calories - goal;
    const meter = el('div', {class: 'meter', role: 'meter', 'aria-valuemin': '0', 'aria-valuemax': String(goal),
        'aria-valuenow': String(today.calories), 'aria-label': "Calories du jour par rapport à l'objectif"},
        el('div', {class: `meter__fill${over > 0 ? ' meter__fill--over' : ''}`, style: `width:${Math.min(100, ratio * 100)}%`}));

    $('#tiles').replaceChildren(
        tile("Aujourd'hui", int(today.calories), 'kcal', [
            meter,
            over > 0
                ? el('span', {class: 'tile__status'}, el('span', {'aria-hidden': 'true', text: '▲ '}), `Objectif dépassé de ${kcal(over)}`)
                : el('span', {class: 'muted small', text: `Reste ${kcal(goal - today.calories)} sur ${kcal(goal)}`}),
        ]),
        tile('Moyenne par jour', int(Math.round(average)), 'kcal', [
            el('span', {class: 'muted small', text: tracked.length
                ? `sur ${tracked.length} jour${tracked.length > 1 ? 's' : ''} renseigné${tracked.length > 1 ? 's' : ''}`
                : 'aucun repas sur la période'}),
        ]),
        tile('Repas analysés', int(meals), null, [
            el('span', {class: 'muted small', text: `sur les ${list.length} derniers jours`}),
        ]),
        el('div', {class: 'tile tile--wide'},
            meals ? macroBar(totals, {caption: 'Répartition des calories sur la période'})
                : el('p', {class: 'muted small', text: 'La répartition des macronutriments apparaîtra après votre premier repas.'})),
    );
}

function tile(label, value, unit, extra) {
    return el('div', {class: 'tile'},
        el('span', {class: 'tile__label', text: label}),
        el('span', {class: 'tile__value'}, value, unit ? el('span', {class: 'tile__unit', text: ` ${unit}`}) : null),
        ...extra);
}

// ---------- Column chart ----------

const M = {top: 16, right: 72, bottom: 28, left: 48}; // right margin holds the goal label
const HEIGHT = 240;

function renderChart({days: list, dailyCalorieGoal: goal}) {
    const plot = $('#chart-plot');
    const width = Math.max(plot.clientWidth, 280);
    const innerW = width - M.left - M.right;
    const innerH = HEIGHT - M.top - M.bottom;

    const max = Math.max(goal, ...list.map((d) => d.calories)) * 1.08;
    const step = niceStep(max);
    const top = Math.ceil(max / step) * step;
    const y = (v) => M.top + innerH - (v / top) * innerH;
    const band = innerW / list.length;
    const barW = Math.min(24, band * 0.62);
    const labelEvery = list.length > 14 ? 5 : list.length > 7 ? 2 : 1;

    const root = svg('svg', {width, height: HEIGHT, viewBox: `0 0 ${width} ${HEIGHT}`, class: 'chart__svg',
        role: 'img', 'aria-label': `Calories par jour du ${formatDayLong(list[0].date)} au ${formatDayLong(list.at(-1).date)}`});

    // Grid and y ticks (recessive hairlines)
    for (let v = 0; v <= top; v += step) {
        root.append(
            svg('line', {class: v === 0 ? 'chart__axis' : 'chart__grid', x1: M.left, x2: width - M.right, y1: y(v), y2: y(v)}),
            svg('text', {class: 'chart__tick', x: M.left - 8, y: y(v) + 4, 'text-anchor': 'end', text: int(v)}));
    }

    // Columns: 4px rounded data end, square at the baseline
    list.forEach((d, i) => {
        const cx = M.left + band * i + band / 2;
        const group = svg('g', {class: 'chart__col', tabindex: '0',
            'aria-label': `${formatDayLong(d.date)} : ${d.meals ? kcal(d.calories) : 'aucun repas'}`});
        group.append(svg('rect', {class: 'chart__hit', x: M.left + band * i, y: M.top, width: band, height: innerH}));
        if (d.calories > 0) {
            const h = Math.max(2, y(0) - y(d.calories));
            group.append(svg('path', {class: 'chart__bar', d: columnPath(cx - barW / 2, y(0), barW, h, Math.min(4, barW / 2, h))}));
        }
        if (i % labelEvery === (list.length - 1) % labelEvery) {
            root.append(svg('text', {class: 'chart__tick', x: cx, y: HEIGHT - 8, 'text-anchor': 'middle',
                text: d.date === isoToday() ? "Auj." : formatDayShort(d.date)}));
        }
        bindTooltip(group, formatDayLong(d.date), d.meals
            ? [
                {value: kcal(d.calories), label: `${d.meals} repas`, key: 'var(--series-1)'},
                {value: grams(d.carbsG), label: 'glucides'},
                {value: grams(d.proteinG), label: 'protéines'},
                {value: grams(d.fatG), label: 'lipides'},
            ]
            : [{value: '—', label: 'aucun repas'}]);
        root.append(group);
    });

    // Goal reference line, labelled in the right margin so it never collides with a column
    root.append(
        svg('line', {class: 'chart__goal', x1: M.left, x2: width - M.right + 4, y1: y(goal), y2: y(goal)}),
        svg('text', {class: 'chart__goal-label', x: width - M.right + 8, y: y(goal) - 2, text: 'Objectif'}),
        svg('text', {class: 'chart__goal-value', x: width - M.right + 8, y: y(goal) + 11, text: int(goal)}));

    plot.replaceChildren(root);
}

function columnPath(x, baseline, w, h, r) {
    const top = baseline - h;
    return `M${x},${baseline} V${top + r} Q${x},${top} ${x + r},${top} H${x + w - r} Q${x + w},${top} ${x + w},${top + r} V${baseline} Z`;
}

function niceStep(max) {
    for (const s of [100, 250, 500, 1000, 2000, 5000]) if (max / s <= 5) return s;
    return 10000;
}

function renderTable({days: list}) {
    $('#chart-table').replaceChildren(el('table', {class: 'table'},
        el('thead', {}, el('tr', {},
            ...['Jour', 'Calories', 'Repas', 'Glucides', 'Protéines', 'Lipides'].map((h, i) =>
                el('th', {scope: 'col', class: i ? 'num' : null, text: h})))),
        el('tbody', {}, [...list].reverse().map((d) => el('tr', {},
            el('td', {text: formatDayLong(d.date)}),
            el('td', {class: 'num', text: kcal(d.calories)}),
            el('td', {class: 'num', text: int(d.meals)}),
            el('td', {class: 'num', text: grams(d.carbsG)}),
            el('td', {class: 'num', text: grams(d.proteinG)}),
            el('td', {class: 'num', text: grams(d.fatG)}))))));
}
