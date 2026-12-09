// History of the uploaded photos, newest first, with a date filter.
import {$, el} from './dom.js';
import {api} from './api.js';
import {formatDateTime, int} from './format.js';
import {showMeal, shownMealId} from './meal-view.js';

const PAGE_SIZE = 12;
let page = 0;
let loading = false;

export function initHistory() {
    const filters = $('#history-filters');
    filters.addEventListener('change', () => reload());
    filters.addEventListener('reset', () => setTimeout(reload));
    $('#history-more').addEventListener('click', () => load(page + 1));
    document.addEventListener('meals:changed', () => reload());
    document.addEventListener('meal:shown', markSelected);
    reload();
}

function reload() {
    return load(0);
}

async function load(pageToLoad) {
    if (loading) return;
    loading = true;
    const list = $('#history-list');
    list.classList.add('is-loading');
    try {
        const result = await api.listMeals({
            from: $('#history-from').value || null,
            to: $('#history-to').value || null,
            page: pageToLoad,
            size: PAGE_SIZE,
        });
        page = result.page;
        const cards = result.content.map(card);
        if (pageToLoad === 0) list.replaceChildren(...cards); else list.append(...cards);
        $('#history-empty').hidden = result.totalElements > 0;
        $('#history-more').hidden = page + 1 >= result.totalPages;
        $('#history-count').textContent = result.totalElements
            ? `${result.totalElements} repas${$('#history-from').value || $('#history-to').value ? ' sur la période' : ''}`
            : '';
        markSelected();
    } catch (error) {
        $('#history-count').textContent = error.message;
    } finally {
        loading = false;
        list.classList.remove('is-loading');
    }
}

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
            el('span', {class: 'meal-card__date muted', text: formatDateTime(meal.uploadedAt)}),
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
        $('#history-count').textContent = error.message;
    }
}

function markSelected() {
    const selected = shownMealId();
    document.querySelectorAll('.meal-card').forEach((node) =>
        node.classList.toggle('meal-card--selected', Number(node.dataset.mealId) === selected));
}
