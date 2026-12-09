// Renders one meal (photo, dish, calories, macros, ingredients, tip) in the meal panel.
import {$, el} from './dom.js';
import {CONFIDENCE_LABELS, formatDateTime, grams, int, kcal} from './format.js';
import {macroBar} from './macros.js';
import {mealActions} from './meal-actions.js';
import {activeTab} from './tabs.js';

const panel = () => $('#meal-panel');
const slotOf = (tab) => $(`#panel-${tab} .meal-slot`);

/**
 * Shows a meal in the given tab (by default the current one, or the history when
 * the current tab has no room for a meal). There is one panel: it moves between tabs.
 */
export function showMeal(meal, {scroll = true, tab} = {}) {
    const target = tab ?? (slotOf(activeTab()) ? activeTab() : 'historique');
    const node = panel();
    slotOf(target).append(node);
    node.replaceChildren(renderMeal(meal));
    node.hidden = false;
    node.dataset.mealId = meal.id;
    document.dispatchEvent(new CustomEvent('meal:shown'));
    if (target !== activeTab()) return;
    history.replaceState(null, '', `#meal/${meal.id}`);
    if (scroll) node.scrollIntoView({behavior: 'smooth', block: 'start'});
}

export function closeMeal() {
    const node = panel();
    node.hidden = true;
    node.replaceChildren();
    delete node.dataset.mealId;
    history.replaceState(null, '', `#${activeTab()}`);
    document.dispatchEvent(new CustomEvent('meal:shown'));
}

export const shownMealId = () => Number(panel().dataset.mealId) || null;

function renderMeal(meal) {
    const current = meal.current;
    return el('article', {class: 'meal'},
        el('button', {type: 'button', class: 'button button--small meal__close', text: 'Fermer', onClick: () => closeMeal()}),
        el('div', {class: 'meal__main'},
            el('div', {class: 'meal__head'},
                el('img', {class: 'meal__photo', src: meal.imageUrl, alt: `Photo : ${meal.dishName}`}),
                el('div', {class: 'meal__summary'},
                    el('p', {class: 'muted small', text: formatDateTime(meal.uploadedAt)}),
                    el('h2', {class: 'meal__name', text: meal.dishName}),
                    el('p', {class: 'hero-figure'}, int(meal.calories), el('span', {class: 'hero-figure__unit', text: ' kcal'})),
                    el('div', {class: 'badges'},
                        current.source === 'USER_CORRECTION'
                            ? el('span', {class: 'badge', text: 'Corrigé à la main'})
                            : el('span', {class: 'badge', text: CONFIDENCE_LABELS[current.confidence] ?? 'Analyse IA'}),
                        meal.analyses.length > 1
                            ? el('span', {class: 'badge', text: `${meal.analyses.length} analyses`}) : null))),
            calorieNote(current),
            current.userHint ? el('p', {class: 'note'}, el('strong', {text: 'Votre indication : '}), current.userHint) : null,
            macroBar(meal),
            current.healthTip ? el('aside', {class: 'tip'},
                el('strong', {class: 'tip__label', text: 'Conseil'}),
                el('p', {text: current.healthTip})) : null),
        el('div', {class: 'meal__side'},
            ingredientsTable(current.ingredients),
            mealActions(meal)));
}

function calorieNote(analysis) {
    if (!analysis.caloriesAdjusted) return null;
    const text = analysis.source === 'AI' && analysis.modelCalories
        ? `Calories recalculées à partir des macros (4 kcal/g de glucides et protéines, 9 kcal/g de lipides) : le modèle annonçait ${kcal(analysis.modelCalories)}, incohérent avec ses propres macros.`
        : 'Calories calculées à partir des macros (4 kcal/g de glucides et protéines, 9 kcal/g de lipides).';
    return el('p', {class: 'note note--info', text});
}

function ingredientsTable(ingredients) {
    if (!ingredients?.length) return null;
    return el('details', {class: 'ingredients', open: true},
        el('summary', {text: `Ingrédients estimés (${ingredients.length})`}),
        el('table', {class: 'table'},
            el('thead', {}, el('tr', {}, el('th', {scope: 'col', text: 'Ingrédient'}), el('th', {scope: 'col', class: 'num', text: 'Quantité'}))),
            el('tbody', {}, ingredients.map((i) => el('tr', {},
                el('td', {text: i.name}), el('td', {class: 'num', text: grams(i.grams)}))))));
}
