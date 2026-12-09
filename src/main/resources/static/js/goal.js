// "Mon objectif calorique": the daily goal, entered by hand or calculated from a profile.
// The server does the maths (same formula and plans as calculator.net): this module only
// collects the profile, shows the plans it gets back and saves the chosen one.
import {$, el} from './dom.js';
import {api, notifyGoalChanged} from './api.js';
import {int, kcal} from './format.js';

const RATES = {MILD_LOSS: 0.25, LOSS: 0.5, EXTREME_LOSS: 1, MILD_GAIN: 0.25, GAIN: 0.5, FAST_GAIN: 1};
const rate = new Intl.NumberFormat('fr-FR', {maximumFractionDigits: 2});
const isLoss = (plan) => plan.endsWith('LOSS');
/** Keeps "1 500 kcal" on one line. */
const nbsp = (text) => text.replace(' kcal', '\u00a0kcal');

const planLabel = (plan) => plan === 'MAINTAIN'
    ? 'Maintenir mon poids'
    : `${isLoss(plan) ? 'Perdre' : 'Prendre'} ${rate.format(RATES[plan])}\u00a0kg par semaine`;

const planPurpose = (plan) => plan === 'MAINTAIN'
    ? 'pour maintenir votre poids'
    : `pour ${isLoss(plan) ? 'perdre' : 'prendre'} ${rate.format(RATES[plan])}\u00a0kg par semaine`;

let goal = null;      // GET /api/goal
let estimate = null;  // POST /api/goal/estimate for the profile in the form
let mode = 'calculate';
let requestId = 0;
let timer = 0;

export function initGoal() {
    const dialog = $('#goal-dialog');
    $('#goal-open').addEventListener('click', open);
    $('#goal-cancel').addEventListener('click', () => dialog.close());
    // A click on the backdrop lands on the <dialog> itself, outside its box
    dialog.addEventListener('click', (e) => {
        const box = dialog.getBoundingClientRect();
        const outside = e.clientX < box.left || e.clientX > box.right || e.clientY < box.top || e.clientY > box.bottom;
        if (e.target === dialog && outside) dialog.close();
    });

    $('#goal-mode').addEventListener('click', (e) => {
        const button = e.target.closest('button[data-mode]');
        if (button) setMode(button.dataset.mode);
    });

    const profileForm = $('#goal-profile-form');
    profileForm.addEventListener('input', () => {
        clearTimeout(timer);
        timer = setTimeout(runEstimate, 250);
    });
    profileForm.addEventListener('submit', (e) => e.preventDefault());
    $('#goal-plans').addEventListener('change', updateSave);
    $('#goal-manual-form').addEventListener('submit', (e) => {
        e.preventDefault();
        save();
    });
    $('#goal-save').addEventListener('click', save);

    load();
}

async function load() {
    try {
        goal = await api.goal();
        renderGoalLine();
    } catch (error) {
        $('#goal-text').textContent = error.message;
    }
}

function renderGoalLine() {
    const value = el('strong', {text: `${nbsp(kcal(goal.dailyCalories))} par jour`});
    const text = {
        DEFAULT: ['Objectif par défaut\u00a0: ', value, '.'],
        MANUAL: ['Objectif\u00a0: ', value, ', saisi à la main.'],
        CALCULATED: ['Objectif\u00a0: ', value, ` ${planPurpose(goal.plan ?? 'MAINTAIN')}.`],
    }[goal.source];
    $('#goal-text').replaceChildren(...text);
    $('#goal-open').textContent = goal.source === 'DEFAULT' ? 'Définir mon objectif' : "Modifier l'objectif";
}

function open() {
    fillProfile(goal?.profile);
    $('#goal-manual-form').elements.dailyCalories.value = goal ? goal.dailyCalories : '';
    $('#goal-status').textContent = '';
    estimate = null;
    setMode(goal?.source === 'MANUAL' ? 'manual' : 'calculate');
    $('#goal-dialog').showModal();
    runEstimate();
}

function setMode(newMode) {
    mode = newMode;
    $('#goal-mode').querySelectorAll('button').forEach((b) =>
        b.setAttribute('aria-checked', String(b.dataset.mode === mode)));
    $('#goal-calc').hidden = mode !== 'calculate';
    $('#goal-manual-form').hidden = mode !== 'manual';
    $('#goal-status').textContent = '';
    updateSave();
}

// ---------- Profile form ----------

function fillProfile(profile) {
    const f = $('#goal-profile-form').elements;
    f.sex.value = profile?.sex ?? '';
    f.age.value = profile?.age ?? '';
    f.heightCm.value = profile?.heightCm ?? '';
    f.weightKg.value = profile?.weightKg ?? '';
    f.activity.value = profile?.activity ?? 'MODERATE';
}

function readProfile() {
    const f = $('#goal-profile-form').elements;
    return {
        sex: f.sex.value,
        age: Number(f.age.value),
        heightCm: Number(f.heightCm.value),
        weightKg: Number(f.weightKg.value),
        activity: f.activity.value,
    };
}

const RANGES = {
    age: "L'âge doit être compris entre 15 et 80\u00a0ans.",
    heightCm: 'La taille doit être comprise entre 100 et 250\u00a0cm.',
    weightKg: 'Le poids doit être compris entre 25 et 300\u00a0kg.',
};

/** Why the profile cannot be computed yet: a value out of range, or what is still missing. */
function profileProblem() {
    const form = $('#goal-profile-form');
    if (form.checkValidity()) return null;
    const outOfRange = [...form.elements].find((e) => RANGES[e.name] && e.value !== '' && !e.validity.valid);
    if (outOfRange) return {error: true, text: RANGES[outOfRange.name]};
    return {error: false,
        text: 'Indiquez votre sexe, votre âge, votre taille et votre poids\u00a0: vos besoins et les objectifs possibles apparaîtront ici.'};
}

/** Recomputes the plans while the profile is typed. */
async function runEstimate() {
    clearTimeout(timer);
    const id = ++requestId;
    const problem = profileProblem();
    if (problem) {
        estimate = null;
        renderPlans(problem);
        return;
    }
    try {
        const result = await api.estimateGoal(readProfile());
        if (id !== requestId) return;
        estimate = result;
        renderPlans();
    } catch (error) {
        if (id !== requestId) return;
        estimate = null;
        renderPlans({error: true, text: error.message});
    }
}

// ---------- Plans ----------

/** Shows the plans of the current estimate, or a message ({error, text}) when there is none. */
function renderPlans(message) {
    const panel = $('#goal-plans');
    if (message || !estimate) {
        panel.replaceChildren(el('p', {class: message?.error ? 'goal-plans__error' : 'goal-plans__empty muted',
            text: message?.text ?? ''}));
        updateSave();
        return;
    }

    const previous = panel.querySelector('input[name="plan"]:checked')?.value
        ?? (goal?.source === 'CALCULATED' ? goal.plan : null);
    const offered = estimate.options.map((o) => o.plan);
    const selected = offered.includes(previous) ? previous : 'MAINTAIN';
    const options = [...estimate.options].sort((a, b) => b.calories - a.calories); // gain on top, loss below

    const needs = el('div', {class: 'goal-needs'},
        figure('Métabolisme de base', estimate.bmr, 'au repos'),
        figure('Maintien du poids', estimate.maintenanceCalories, 'avec votre activité'));

    const list = el('fieldset', {class: 'plans'},
        el('legend', {class: 'field__label', text: 'Choisissez votre objectif'}),
        el('div', {class: 'plans__head', 'aria-hidden': 'true'},
            el('span'), el('span'), el('span', {text: 'par jour'}), el('span', {text: 'du maintien'})),
        options.map((o) => el('label', {class: 'plan'},
            el('input', {type: 'radio', name: 'plan', value: o.plan, checked: o.plan === selected}),
            el('span', {class: 'plan__label', text: planLabel(o.plan)}),
            el('span', {class: 'plan__kcal', text: nbsp(kcal(o.calories))}),
            el('span', {class: 'plan__pct', text: `${o.percentOfMaintenance}\u00a0%`}),
            o.belowMinimum ? el('span', {class: 'plan__flag'},
                el('span', {'aria-hidden': 'true', text: '▲ '}), 'Sous le minimum recommandé') : null)));

    // Same advice as calculator.net, from the first loss rate that goes below the minimum
    const firstLow = estimate.options.find((o) => isLoss(o.plan) && o.belowMinimum);
    const warning = estimate.lowMaintenance
        ? "Vos besoins pour maintenir votre poids semblent bas\u00a0: aucune perte de poids n'est proposée. "
        + 'Parlez-en à un médecin, ou augmentez plutôt votre activité physique.'
        : firstLow
            ? `Consultez un médecin avant de perdre ${rate.format(RATES[firstLow.plan])}\u00a0kg ou plus par semaine\u00a0: `
            + `il faudrait manger moins que le minimum recommandé de ${nbsp(kcal(estimate.minimumCalories))} par jour.`
            : null;

    panel.replaceChildren(...[needs, list, warning ? el('p', {class: 'goal-warning', text: warning}) : null].filter(Boolean));
    updateSave();
}

function figure(label, value, detail) {
    return el('div', {class: 'goal-figure'},
        el('span', {class: 'tile__label', text: label}),
        el('span', {class: 'goal-figure__value'}, int(value), el('span', {class: 'tile__unit', text: ' kcal'})),
        el('span', {class: 'muted small', text: detail}));
}

// ---------- Save ----------

function selectedPlan() {
    return $('#goal-plans').querySelector('input[name="plan"]:checked')?.value ?? null;
}

function updateSave() {
    const button = $('#goal-save');
    button.textContent = mode === 'manual' ? 'Enregistrer cet objectif' : 'Choisir cet objectif';
    button.disabled = mode === 'calculate' && !(estimate && selectedPlan());
}

async function save() {
    const button = $('#goal-save');
    const status = $('#goal-status');
    status.textContent = '';
    let request;
    if (mode === 'manual') {
        const form = $('#goal-manual-form');
        if (!form.reportValidity()) return;
        request = () => api.setGoal(Number(form.elements.dailyCalories.value));
    } else {
        const plan = selectedPlan();
        if (!estimate || !plan) return;
        request = () => api.choosePlan(readProfile(), plan);
    }
    button.disabled = true;
    try {
        goal = await request();
        renderGoalLine();
        $('#goal-dialog').close();
        notifyGoalChanged();
    } catch (error) {
        status.textContent = error.message;
    } finally {
        updateSave();
    }
}
