// History of the uploaded photos, shown by day, week or month, with navigation
// between periods. In week and month views the meals are grouped by day.
import {$, el} from './dom.js';
import {api} from './api.js';
import {formatDateTime, formatDayLong, int, kcal, toIsoDate} from './format.js';
import {showMeal, shownMealId} from './meal-view.js';

const time = new Intl.DateTimeFormat('fr-FR', {hour: '2-digit', minute: '2-digit'});
const monthYear = new Intl.DateTimeFormat('fr-FR', {month: 'long', year: 'numeric'});
const dayMonth = new Intl.DateTimeFormat('fr-FR', {day: 'numeric', month: 'long'});
const dayMonthYear = new Intl.DateTimeFormat('fr-FR', {day: 'numeric', month: 'long', year: 'numeric'});
const capitalize = (text) => text.charAt(0).toUpperCase() + text.slice(1);

let mode = 'week';
let anchor = startOfDay(new Date()); // any day inside the displayed period
let requestId = 0;

export function initHistory() {
    $('#history-mode').addEventListener('click', (e) => {
        const button = e.target.closest('button[data-mode]');
        if (button) setMode(button.dataset.mode);
    });
    $('#period-prev').addEventListener('click', () => shift(-1));
    $('#period-next').addEventListener('click', () => shift(1));
    $('#period-today').addEventListener('click', () => {
        anchor = startOfDay(new Date());
        load();
    });
    document.addEventListener('meals:changed', load);
    document.addEventListener('meal:shown', markSelected);
    load();
}

function setMode(newMode, day = anchor) {
    mode = newMode;
    anchor = day;
    $('#history-mode').querySelectorAll('button')
        .forEach((b) => b.setAttribute('aria-checked', String(b.dataset.mode === newMode)));
    load();
}

// ---------- Periods ----------

function startOfDay(d) {
    return new Date(d.getFullYear(), d.getMonth(), d.getDate());
}

/** First and last day (inclusive) of the period containing `day`. Weeks start on Monday. */
function periodOf(day, periodMode) {
    if (periodMode === 'day') return {start: day, end: day};
    if (periodMode === 'week') {
        const start = new Date(day);
        start.setDate(day.getDate() - ((day.getDay() + 6) % 7));
        const end = new Date(start);
        end.setDate(start.getDate() + 6);
        return {start, end};
    }
    return {start: new Date(day.getFullYear(), day.getMonth(), 1), end: new Date(day.getFullYear(), day.getMonth() + 1, 0)};
}

function shift(direction) {
    const next = new Date(anchor);
    if (mode === 'day') next.setDate(next.getDate() + direction);
    else if (mode === 'week') next.setDate(next.getDate() + 7 * direction);
    else next.setMonth(next.getMonth() + direction, 1);
    anchor = next;
    load();
}

function periodLabel({start, end}) {
    if (mode === 'day') return capitalize(formatDayLong(toIsoDate(start))) + ` ${start.getFullYear()}`;
    if (mode === 'month') return capitalize(monthYear.format(start));
    const sameYear = start.getFullYear() === end.getFullYear();
    const from = sameYear && start.getMonth() === end.getMonth() ? String(start.getDate())
        : (sameYear ? dayMonth : dayMonthYear).format(start);
    return `Semaine du ${from} au ${dayMonthYear.format(end)}`;
}

// ---------- Loading ----------

async function load() {
    const id = ++requestId;
    const period = periodOf(anchor, mode);
    const today = startOfDay(new Date());
    $('#period-label').textContent = periodLabel(period);
    $('#period-next').disabled = period.end >= today;
    $('#period-today').disabled = period.start <= today && today <= period.end;
    const groups = $('#history-groups');
    groups.classList.add('is-loading'); // keep the previous render, dimmed, while loading

    try {
        const meals = await fetchAll(toIsoDate(period.start), toIsoDate(period.end));
        if (id !== requestId) return; // a newer request was made meanwhile
        render(meals, period);
    } catch (error) {
        if (id === requestId) $('#period-summary').textContent = error.message;
    } finally {
        if (id === requestId) groups.classList.remove('is-loading');
    }
}

/** Every meal of the period (the API is paged), newest first. */
async function fetchAll(from, to) {
    const meals = [];
    for (let page = 0; ; page++) {
        const result = await api.listMeals({from, to, page, size: 100});
        meals.push(...result.content);
        if (page + 1 >= result.totalPages) return meals;
    }
}

// ---------- Rendering ----------

const WEEKDAYS = ['Lun.', 'Mar.', 'Mer.', 'Jeu.', 'Ven.', 'Sam.', 'Dim.'];
const weekdayShort = new Intl.DateTimeFormat('fr-FR', {weekday: 'short'});

function render(meals, period) {
    const byDay = groupByDay(meals);
    const total = meals.reduce((sum, m) => sum + m.calories, 0);
    const stat = (value, label) => el('span', {class: 'period-nav__stat'}, el('strong', {text: value}), ` ${label}`);
    $('#period-summary').replaceChildren(...(meals.length ? [
        stat(String(meals.length), 'repas'),
        stat(kcal(total), 'au total'),
        mode === 'day' ? null : stat(kcal(Math.round(total / byDay.size)), 'par jour renseigné en moyenne'),
    ] : []).filter(Boolean));

    const container = $('#history-groups');
    if (mode === 'day') {
        $('#history-empty').hidden = meals.length > 0;
        container.replaceChildren(...[...byDay.values()].map(grid));
    } else {
        // the calendar is shown even when empty, so the period stays readable
        $('#history-empty').hidden = true;
        container.replaceChildren(mode === 'week' ? weekView(period, byDay) : monthView(period, byDay));
    }
    markSelected();
}

/** Map 'yyyy-MM-dd' -> meals of that day, in the order they were eaten. */
function groupByDay(meals) {
    const days = new Map();
    for (const meal of [...meals].sort((a, b) => a.uploadedAt.localeCompare(b.uploadedAt))) {
        const day = toIsoDate(new Date(meal.uploadedAt));
        if (!days.has(day)) days.set(day, []);
        days.get(day).push(meal);
    }
    return days;
}

const dayTotal = (items) => items.reduce((s, m) => s + m.calories, 0);

/** Clickable day heading: opens the day view for that date. */
function dayButton(date, children, className) {
    return el('button', {type: 'button', class: className,
        'aria-label': `Voir le ${formatDayLong(toIsoDate(date))}`,
        onClick: () => setMode('day', date)}, ...children);
}

function weekView({start}, byDay) {
    const today = toIsoDate(new Date());
    const columns = [];
    for (let i = 0; i < 7; i++) {
        const date = new Date(start.getFullYear(), start.getMonth(), start.getDate() + i);
        const iso = toIsoDate(date);
        const items = byDay.get(iso) ?? [];
        columns.push(el('section', {class: `cal-day${iso === today ? ' cal-day--today' : ''}`},
            dayButton(date, [
                el('span', {class: 'cal-day__name', text: capitalize(weekdayShort.format(date))}),
                el('span', {class: 'cal-day__number', text: String(date.getDate())}),
                el('span', {class: 'cal-day__total', text: items.length ? kcal(dayTotal(items)) : '—'}),
            ], 'cal-day__head'),
            items.length
                ? el('ul', {class: 'cal-day__meals'}, items.map((m) => el('li', {}, compactCard(m))))
                : null));
    }
    return el('div', {class: 'calendar-scroll'}, el('div', {class: 'calendar-week'}, columns));
}

function monthView({start, end}, byDay) {
    const today = toIsoDate(new Date());
    const first = new Date(start);
    first.setDate(start.getDate() - ((start.getDay() + 6) % 7)); // Monday on or before the 1st
    const last = new Date(end);
    last.setDate(end.getDate() + (6 - ((end.getDay() + 6) % 7))); // Sunday on or after the last day

    const cells = WEEKDAYS.map((d) => el('div', {class: 'cal-weekday', text: d}));
    for (let date = new Date(first); date <= last; date.setDate(date.getDate() + 1)) {
        const day = new Date(date);
        const iso = toIsoDate(day);
        const inMonth = day.getMonth() === start.getMonth();
        const items = inMonth ? byDay.get(iso) ?? [] : [];
        const classes = ['cal-cell', inMonth ? '' : 'cal-cell--outside', iso === today ? 'cal-cell--today' : ''];
        cells.push(el('div', {class: classes.filter(Boolean).join(' ')},
            inMonth
                ? dayButton(day, [
                    el('span', {class: 'cal-cell__number', text: String(day.getDate())}),
                    items.length ? el('span', {class: 'cal-cell__total', text: kcal(dayTotal(items))}) : null,
                ], 'cal-cell__head')
                : el('span', {class: 'cal-cell__number', text: String(day.getDate())}),
            items.length ? thumbs(items, day) : null));
    }
    return el('div', {class: 'calendar-scroll'}, el('div', {class: 'calendar-month'}, cells));
}

function grid(meals) {
    return el('ul', {class: 'meal-grid'}, meals.map(card));
}

/** Large card (day view). */
function card(meal) {
    return el('li', {},
        el('button', {
            type: 'button', class: 'meal-card', dataset: {mealId: meal.id},
            'aria-label': `${meal.dishName}, ${int(meal.calories)} kcal, ${formatDateTime(meal.uploadedAt)}`,
            onClick: () => open(meal.id),
        },
        el('img', {class: 'meal-card__photo', src: meal.imageUrl, alt: '', loading: 'lazy'}),
        el('span', {class: 'meal-card__body'},
            el('span', {class: 'meal-card__name', text: meal.dishName}),
            el('span', {class: 'meal-card__kcal', text: `${int(meal.calories)} kcal`}),
            el('span', {class: 'meal-card__date muted', text: time.format(new Date(meal.uploadedAt))}),
            badges(meal))));
}

/** Compact row stacked in a week column: stays short even with many meals a day. */
function compactCard(meal) {
    return el('button', {
        type: 'button', class: 'cal-meal', dataset: {mealId: meal.id},
        title: meal.dishName,
        'aria-label': `${meal.dishName}, ${int(meal.calories)} kcal, ${formatDateTime(meal.uploadedAt)}`,
        onClick: () => open(meal.id),
    },
    el('img', {class: 'cal-meal__photo', src: meal.imageUrl, alt: '', loading: 'lazy'}),
    el('span', {class: 'cal-meal__meta'},
        el('span', {class: 'muted', text: time.format(new Date(meal.uploadedAt))}),
        el('strong', {text: `${int(meal.calories)} kcal`})),
    meal.correctedByUser || meal.analysisCount > 1
        ? el('span', {class: 'cal-meal__flag', title: meal.correctedByUser ? 'Corrigé' : `${meal.analysisCount} analyses`,
            'aria-hidden': 'true', text: meal.correctedByUser ? '✎' : '↻'})
        : null,
    // full column width for the name, the photo and figures sit above it
    el('span', {class: 'cal-meal__name', text: meal.dishName}));
}

const MAX_THUMBS = 6;

/** Thumbnails of a month cell; past MAX_THUMBS, a "+N" button opens the day view. */
function thumbs(items, day) {
    const shown = items.length > MAX_THUMBS ? items.slice(0, MAX_THUMBS - 1) : items;
    const rest = items.length - shown.length;
    return el('div', {class: 'cal-cell__thumbs'}, shown.map(thumb),
        rest > 0 ? el('button', {type: 'button', class: 'cal-thumb cal-thumb--more', text: `+${rest}`,
            'aria-label': `${rest} autres repas : voir le ${formatDayLong(toIsoDate(day))}`,
            onClick: () => setMode('day', day)}) : null);
}

/** Thumbnail in a month cell. */
function thumb(meal) {
    return el('button', {
        type: 'button', class: 'cal-thumb', dataset: {mealId: meal.id},
        title: `${meal.dishName}\n${time.format(new Date(meal.uploadedAt))}, ${int(meal.calories)} kcal`,
        'aria-label': `${meal.dishName}, ${int(meal.calories)} kcal, ${formatDateTime(meal.uploadedAt)}`,
        onClick: () => open(meal.id),
    }, el('img', {src: meal.imageUrl, alt: '', loading: 'lazy'}));
}

function badges(meal) {
    if (!meal.correctedByUser && meal.analysisCount < 2) return null;
    return el('span', {class: 'meal-card__badges'},
        meal.correctedByUser ? el('span', {class: 'badge', text: 'Corrigé'}) : null,
        meal.analysisCount > 1 ? el('span', {class: 'badge', text: `${meal.analysisCount} analyses`}) : null);
}

async function open(id) {
    try {
        showMeal(await api.getMeal(id));
    } catch (error) {
        $('#period-summary').textContent = error.message;
    }
}

function markSelected() {
    const selected = shownMealId();
    document.querySelectorAll('#history-groups [data-meal-id]').forEach((node) =>
        node.classList.toggle('is-selected', Number(node.dataset.mealId) === selected));
}

