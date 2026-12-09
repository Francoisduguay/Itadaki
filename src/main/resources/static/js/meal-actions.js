// What the user can do with a meal: say the AI was wrong (new analysis with a hint),
// correct the values by hand, delete it. Also shows the timeline of its analyses.
import {el} from './dom.js';
import {api, notifyMealsChanged} from './api.js';
import {showError, startBusy} from './busy.js';
import {formatDateTime, grams, int, kcal} from './format.js';
import {closeMeal, showMeal} from './meal-view.js';

export function mealActions(meal) {
    const status = el('div', {class: 'status', 'aria-live': 'polite', hidden: true});
    const formSlot = el('div', {class: 'action-form-slot'});
    const buttons = el('div', {class: 'actions'},
        el('button', {type: 'button', class: 'button', text: "Ce n'est pas ça",
            onClick: () => formSlot.replaceChildren(reanalyzeForm(meal, {status, buttons, formSlot}))}),
        el('button', {type: 'button', class: 'button', text: 'Corriger à la main',
            onClick: () => formSlot.replaceChildren(correctionForm(meal, {status, buttons, formSlot}))}),
        el('button', {type: 'button', class: 'button button--danger', text: 'Supprimer',
            onClick: () => remove(meal, status)}));
    return el('div', {class: 'meal-actions'}, buttons, formSlot, status, timeline(meal));
}

function reanalyzeForm(meal, ctx) {
    const hint = el('textarea', {name: 'hint', maxlength: '500', required: true, rows: '3',
        placeholder: 'ex. ce ne sont pas des pâtes mais du riz complet, et la portion est plus petite'});
    const form = el('form', {class: 'action-form'},
        el('label', {class: 'field'},
            el('span', {class: 'field__label', text: "En quoi l'IA s'est-elle trompée ?"}),
            hint,
            el('span', {class: 'muted small',
                text: "Votre indication et la précédente réponse sont envoyées au modèle avec la photo."})),
        el('div', {class: 'actions'},
            el('button', {type: 'submit', class: 'button button--primary', text: "Relancer l'analyse"}),
            el('button', {type: 'button', class: 'button', text: 'Annuler', onClick: () => ctx.formSlot.replaceChildren()})));
    form.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!hint.value.trim()) return hint.focus();
        await run(ctx, form, 'Nouvelle analyse en cours…', () => api.reanalyze(meal.id, hint.value.trim()));
    });
    queueMicrotask(() => hint.focus());
    return form;
}

function correctionForm(meal, ctx) {
    const number = (name, label, value) => el('label', {class: 'field'},
        el('span', {class: 'field__label', text: label}),
        el('input', {type: 'number', name, min: '0', step: '0.1', required: true, value: String(value)}));
    const caloriesInput = el('input', {type: 'number', name: 'calories', min: '0', step: '1',
        placeholder: 'calculées depuis les macros'});
    const computed = el('span', {class: 'muted small'});
    const form = el('form', {class: 'action-form'},
        el('label', {class: 'field'},
            el('span', {class: 'field__label', text: 'Nom du plat'}),
            el('input', {type: 'text', name: 'dishName', required: true, maxlength: '255', value: meal.dishName})),
        el('div', {class: 'field-row'},
            number('carbsG', 'Glucides (g)', meal.carbsG),
            number('proteinG', 'Protéines (g)', meal.proteinG),
            number('fatG', 'Lipides (g)', meal.fatG)),
        el('label', {class: 'field'},
            el('span', {class: 'field__label'}, 'Calories (kcal) ', el('span', {class: 'muted', text: '(facultatif)'})),
            caloriesInput, computed),
        el('label', {class: 'field'},
            el('span', {class: 'field__label'}, 'Note ', el('span', {class: 'muted', text: '(facultatif)'})),
            el('input', {type: 'text', name: 'note', maxlength: '1000', placeholder: "ex. j'en ai mangé la moitié"})),
        el('div', {class: 'actions'},
            el('button', {type: 'submit', class: 'button button--primary', text: 'Enregistrer la correction'}),
            el('button', {type: 'button', class: 'button', text: 'Annuler', onClick: () => ctx.formSlot.replaceChildren()})));

    const values = () => Object.fromEntries(new FormData(form));
    const updateComputed = () => {
        const v = values();
        const total = 4 * (+v.carbsG || 0) + 4 * (+v.proteinG || 0) + 9 * (+v.fatG || 0);
        computed.textContent = `D'après les macros : ${kcal(total)} (4 kcal/g de glucides et protéines, 9 kcal/g de lipides)`;
    };
    form.addEventListener('input', updateComputed);
    updateComputed();

    form.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!form.reportValidity()) return;
        const v = values();
        await run(ctx, form, 'Enregistrement…', () => api.correct(meal.id, {
            dishName: v.dishName.trim(),
            carbsG: +v.carbsG, proteinG: +v.proteinG, fatG: +v.fatG,
            calories: v.calories === '' ? null : +v.calories,
            note: v.note.trim() || null,
        }), {showTimer: false});
    });
    return form;
}

async function run(ctx, form, message, call, {showTimer = true} = {}) {
    const controls = [...form.elements, ...ctx.buttons.querySelectorAll('button')];
    controls.forEach((c) => c.disabled = true);
    const stop = showTimer ? startBusy(ctx.status, message) : () => {};
    try {
        const updated = await call();
        stop();
        showMeal(updated, {scroll: false});
        notifyMealsChanged();
    } catch (error) {
        stop();
        showError(ctx.status, error.message);
        controls.forEach((c) => c.disabled = false);
    }
}

async function remove(meal, status) {
    if (!confirm(`Supprimer « ${meal.dishName} », sa photo et ses analyses ?`)) return;
    try {
        await api.deleteMeal(meal.id);
        closeMeal();
        notifyMealsChanged();
    } catch (error) {
        showError(status, error.message);
    }
}

const SOURCE_LABELS = {AI: 'analyse IA', USER_CORRECTION: 'correction manuelle'};

function timeline(meal) {
    if (meal.analyses.length < 2) return null;
    const items = [...meal.analyses].reverse().map((a, index) => el('li', {class: index === 0 ? 'timeline__item timeline__item--current' : 'timeline__item'},
        el('div', {class: 'timeline__head'},
            el('strong', {text: `Version ${a.attempt} : ${SOURCE_LABELS[a.source]}`}),
            index === 0 ? el('span', {class: 'badge', text: 'Actuelle'}) : null,
            el('span', {class: 'muted small', text: formatDateTime(a.createdAt)})),
        el('p', {}, el('span', {text: a.dishName}), ', ', el('strong', {text: `${int(a.calories)} kcal`})),
        el('p', {class: 'muted small',
            text: `glucides ${grams(a.carbsG)}, protéines ${grams(a.proteinG)}, lipides ${grams(a.fatG)}`}),
        a.userHint ? el('p', {class: 'timeline__hint muted'}, '«\u00a0', a.userHint, '\u00a0»') : null));
    return el('details', {class: 'timeline-wrap', open: true},
        el('summary', {text: `Historique des analyses (${meal.analyses.length})`}),
        el('ol', {class: 'timeline', reversed: true}, items));
}
