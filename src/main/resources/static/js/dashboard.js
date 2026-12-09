// "Ma consommation": stat tiles and calories chart over the selected period.
// The tiles come from /api/stats/daily. Over several days the chart shows one column per
// day; for today alone it shows one column per meal (from /api/meals).
import {$, el, svg} from './dom.js';
import {api} from './api.js';
import {formatDayLong, formatDayShort, formatTime, grams, int, isoToday, kcal} from './format.js';
import {MACROS, macroBar} from './macros.js';
import {bindTooltip} from './tooltip.js';

let days = 7;
let data = null;
let todayMeals = null; // the meals of today, only when the period is today alone
let requestId = 0;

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
    new ResizeObserver(() => data && renderPlot()).observe($('#chart-plot'));
    load();
}

async function load() {
    const dashboard = $('#dashboard');
    dashboard.classList.add('is-loading'); // keep the previous render, dimmed, while refetching
    const id = ++requestId;
    try {
        const [stats, meals] = await Promise.all([
            api.daily(isoToday(-(days - 1)), isoToday()),
            days === 1 ? mealsOfToday() : null,
        ]);
        if (id !== requestId) return; // a newer period was picked meanwhile
        data = stats;
        todayMeals = meals;
        renderTiles(data);
        renderPlot();
        if (todayMeals) {
            renderMealTable(todayMeals);
            $('#chart-title').textContent = 'Calories par repas';
            $('#chart-subtitle').textContent = formatDayLong(data.to);
        } else {
            renderTable(data);
            $('#chart-title').textContent = 'Calories par jour';
            $('#chart-subtitle').textContent = `du ${formatDayShort(data.from)} au ${formatDayShort(data.to)}`;
        }
    } catch (error) {
        if (id === requestId) $('#tiles').replaceChildren(el('p', {class: 'muted', text: error.message}));
    } finally {
        if (id === requestId) dashboard.classList.remove('is-loading');
    }
}

/** Today's meals, oldest first. */
async function mealsOfToday() {
    const page = await api.listMeals({from: isoToday(), to: isoToday(), size: 100});
    return [...page.content].sort((a, b) => a.uploadedAt.localeCompare(b.uploadedAt));
}

function renderPlot() {
    if (todayMeals) renderMealChart(todayMeals);
    else renderChart(data);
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

    // Over today alone, an average per day would only repeat today's total
    const single = list.length === 1;
    $('#tiles').classList.toggle('tiles--day', single);
    $('#tiles').replaceChildren(...[
        tile("Aujourd'hui", int(today.calories), 'kcal', [
            meter,
            over > 0
                ? el('span', {class: 'tile__status'}, el('span', {'aria-hidden': 'true', text: '▲ '}), `Objectif dépassé de ${kcal(over)}`)
                : el('span', {class: 'muted small', text: `Reste ${kcal(goal - today.calories)} sur ${kcal(goal)}`}),
        ]),
        single ? null : tile('Moyenne par jour', int(Math.round(average)), 'kcal', [
            el('span', {class: 'muted small', text: tracked.length
                ? `sur ${tracked.length} jour${tracked.length > 1 ? 's' : ''} renseigné${tracked.length > 1 ? 's' : ''}`
                : 'aucun repas sur la période'}),
        ]),
        tile('Repas analysés', int(meals), null, [
            el('span', {class: 'muted small', text: single ? "aujourd'hui" : `sur les ${list.length} derniers jours`}),
        ]),
        el('div', {class: 'tile tile--wide'},
            meals ? macroBar(totals, {caption: single ? "Répartition des calories aujourd'hui" : 'Répartition des calories sur la période'})
                : el('p', {class: 'muted small', text: single
                    ? "La répartition des macronutriments apparaîtra après votre premier repas de la journée."
                    : 'La répartition des macronutriments apparaîtra après votre premier repas.'})),
    ].filter(Boolean));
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

    // Columns split by macro: 4px rounded data end, square at the baseline
    list.forEach((d, i) => {
        const cx = M.left + band * i + band / 2;
        const group = svg('g', {class: 'chart__col', tabindex: '0',
            'aria-label': `${formatDayLong(d.date)} : ${d.meals ? kcal(d.calories) : 'aucun repas'}`});
        group.append(svg('rect', {class: 'chart__hit', x: M.left + band * i, y: M.top, width: band, height: innerH}));
        if (d.calories > 0) group.append(...stackedColumn(cx, barW, d, y));
        if (i % labelEvery === (list.length - 1) % labelEvery) {
            root.append(svg('text', {class: 'chart__tick', x: cx, y: HEIGHT - 8, 'text-anchor': 'middle',
                text: d.date === isoToday() ? "Auj." : formatDayShort(d.date)}));
        }
        bindTooltip(group, formatDayLong(d.date), d.meals
            ? [{value: kcal(d.calories), label: `${d.meals} repas`}, ...macroRows(d)]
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

/** Today alone: one column per meal, labelled with its time; the goal is a daily total, so no goal line. */
function renderMealChart(meals) {
    const plot = $('#chart-plot');
    if (!meals.length) {
        plot.replaceChildren(el('p', {class: 'chart__empty muted',
            text: "Aucun repas aujourd'hui. Analysez une photo dans l'onglet « Analyser un plat » pour remplir cette journée."}));
        return;
    }
    const width = Math.max(plot.clientWidth, 280);
    const innerW = width - M.left - M.right;
    const innerH = HEIGHT - M.top - M.bottom - 16; // room for a second label line: the dish

    const max = Math.max(...meals.map((m) => m.calories)) * 1.08;
    const step = niceStep(max);
    const top = Math.ceil(max / step) * step;
    const y = (v) => M.top + innerH - (v / top) * innerH;
    // A few meals: keep the columns together in the middle rather than spread across the width
    const band = Math.min(innerW / meals.length, 140);
    const start = M.left + (innerW - band * meals.length) / 2;
    const barW = Math.min(24, band * 0.62);

    const root = svg('svg', {width, height: HEIGHT, viewBox: `0 0 ${width} ${HEIGHT}`, class: 'chart__svg',
        role: 'img', 'aria-label': `Calories de chacun des ${meals.length} repas d'aujourd'hui`});

    for (let v = 0; v <= top; v += step) {
        root.append(
            svg('line', {class: v === 0 ? 'chart__axis' : 'chart__grid', x1: M.left, x2: width - M.right, y1: y(v), y2: y(v)}),
            svg('text', {class: 'chart__tick', x: M.left - 8, y: y(v) + 4, 'text-anchor': 'end', text: int(v)}));
    }

    meals.forEach((meal, i) => {
        const cx = start + band * i + band / 2;
        const time = formatTime(meal.uploadedAt);
        const group = svg('g', {class: 'chart__col', tabindex: '0', 'aria-label': `${time}, ${meal.dishName} : ${kcal(meal.calories)}`});
        group.append(svg('rect', {class: 'chart__hit', x: start + band * i, y: M.top, width: band, height: innerH}));
        if (meal.calories > 0) group.append(...stackedColumn(cx, barW, meal, y));
        root.append(
            svg('text', {class: 'chart__tick', x: cx, y: HEIGHT - 24, 'text-anchor': 'middle', text: time}),
            svg('text', {class: 'chart__tick chart__tick--name', x: cx, y: HEIGHT - 8, 'text-anchor': 'middle',
                text: shorten(meal.dishName, Math.floor((band - 8) / 6))}));
        bindTooltip(group, `${time}, ${meal.dishName}`, [{value: kcal(meal.calories), label: 'calories'}, ...macroRows(meal)]);
        root.append(group);
    });

    plot.replaceChildren(root);
}

const SEGMENT_GAP = 2; // surface gap between two stacked segments

/**
 * A column as tall as the calories, split by the energy share of each macro
 * (carbohydrates at the base, then proteins, then fats, as in the macro bar).
 * Only the top segment gets the rounded data end.
 */
function stackedColumn(cx, barW, values, y) {
    const x = cx - barW / 2;
    const height = Math.max(2, y(0) - y(values.calories));
    const energy = MACROS.map((m) => (values[m.key] ?? 0) * m.factor);
    const total = energy.reduce((a, b) => a + b, 0);
    if (!total) { // calories without macros: a plain neutral column
        return [svg('path', {class: 'chart__bar chart__bar--plain', d: columnPath(x, y(0), barW, height, Math.min(4, barW / 2, height))})];
    }
    const heights = energy.map((e) => (height * e) / total);
    const topIndex = heights.findLastIndex((h) => h > 0);
    const segments = [];
    let base = y(0);
    heights.forEach((h, i) => {
        if (h <= 0) return;
        const top = i === topIndex;
        const drawn = top ? h : h - SEGMENT_GAP;
        if (drawn >= 0.5) {
            segments.push(svg('path', {class: 'chart__bar', style: `fill:${MACROS[i].css}`,
                d: columnPath(x, base, barW, drawn, top ? Math.min(4, barW / 2, drawn) : 0)}));
        }
        base -= h;
    });
    return segments;
}

/** Tooltip rows of the macros, keyed with their colour. */
function macroRows(values) {
    return MACROS.map((m) => ({value: grams(values[m.key]), label: m.name.toLowerCase(), key: m.css}));
}

/** Cuts a label to about `max` characters (11px text is about 6px a character). */
function shorten(text, max) {
    return text.length <= max ? text : `${text.slice(0, Math.max(1, max - 1)).trimEnd()}…`;
}

function columnPath(x, baseline, w, h, r) {
    const top = baseline - h;
    return `M${x},${baseline} V${top + r} Q${x},${top} ${x + r},${top} H${x + w - r} Q${x + w},${top} ${x + w},${top + r} V${baseline} Z`;
}

function niceStep(max) {
    for (const s of [100, 250, 500, 1000, 2000, 5000]) if (max / s <= 5) return s;
    return 10000;
}

function renderMealTable(meals) {
    $('#chart-table').replaceChildren(el('table', {class: 'table'},
        el('thead', {}, el('tr', {},
            ...['Heure', 'Plat', 'Calories', 'Glucides', 'Protéines', 'Lipides'].map((h, i) =>
                el('th', {scope: 'col', class: i > 1 ? 'num' : null, text: h})))),
        el('tbody', {}, meals.map((m) => el('tr', {},
            el('td', {text: formatTime(m.uploadedAt)}),
            el('td', {text: m.dishName}),
            el('td', {class: 'num', text: kcal(m.calories)}),
            el('td', {class: 'num', text: grams(m.carbsG)}),
            el('td', {class: 'num', text: grams(m.proteinG)}),
            el('td', {class: 'num', text: grams(m.fatG)}))))));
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
