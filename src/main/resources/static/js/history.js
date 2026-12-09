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
    const picker = $('#history-mode');
    picker.addEventListener('click', (e) => {
        const button = e.target.closest('button[data-mode]');
        if (!button) return;
        mode = button.dataset.mode;
        picker.querySelectorAll('button').forEach((b) => b.setAttribute('aria-checked', String(b === button)));
        load();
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
        render(meals);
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

function render(meals) {
    const total = meals.reduce((sum, m) => sum + m.calories, 0);
    const byDay = groupByDay(meals);
    $('#period-summary').textContent = meals.length
        ? `${meals.length} repas · ${kcal(total)}` + (mode === 'day' ? ''
            : ` · ${kcal(Math.round(total / byDay.length))} par jour renseigné en moyenne`)
        : '';
    $('#history-empty').hidden = meals.length > 0;

    const container = $('#history-groups');
    if (mode === 'day') {
        container.replaceChildren(...byDay.map(({items}) => grid(items))); // one day: meals in the order eaten
    } else {
        container.replaceChildren(...byDay.map(({day, items}) => el('section', {class: 'day-group'},
            el('div', {class: 'day-group__head'},
                el('h4', {class: 'day-group__title', text: capitalize(formatDayLong(day))}),
                el('span', {class: 'muted small',
                    text: `${items.length} repas · ${kcal(items.reduce((s, m) => s + m.calories, 0))}`})),
            grid(items))));
    }
    markSelected();
}

/** [{day: 'yyyy-MM-dd', items: [...]}], newest day first, meals in the order they were eaten. */
function groupByDay(meals) {
    const days = new Map();
    for (const meal of meals) {
        const day = toIsoDate(new Date(meal.uploadedAt));
        if (!days.has(day)) days.set(day, []);
        days.get(day).push(meal);
    }
    return [...days.entries()]
        .sort(([a], [b]) => b.localeCompare(a))
        .map(([day, items]) => ({day, items: items.sort((a, b) => a.uploadedAt.localeCompare(b.uploadedAt))}));
}

function grid(meals) {
    return el('ul', {class: 'meal-grid'}, meals.map(card));
}

function card(meal) {
    const eatenAt = new Date(meal.uploadedAt);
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
            // the day is given by the period or the day heading: only the time is shown
            el('span', {class: 'meal-card__date muted', text: time.format(eatenAt)}),
            meal.correctedByUser || meal.analysisCount > 1
                ? el('span', {class: 'meal-card__badges'},
                    meal.correctedByUser ? el('span', {class: 'badge', text: 'Corrigé'}) : null,
                    meal.analysisCount > 1 ? el('span', {class: 'badge', text: `${meal.analysisCount} analyses`}) : null)
                : null)));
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
    document.querySelectorAll('.meal-card').forEach((node) =>
        node.classList.toggle('meal-card--selected', Number(node.dataset.mealId) === selected));
}

