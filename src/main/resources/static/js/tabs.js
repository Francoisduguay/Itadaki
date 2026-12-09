// The three parts of the app as tabs: analyse a plate, consumption, history.
// The selected tab is kept in the URL (#analyser, #consommation, #historique), or
// #meal/42 when the tab shows an open meal.
import {$} from './dom.js';

const TABS = ['analyser', 'consommation', 'historique'];
let active = 'analyser';

export const activeTab = () => active;

/** The tab named by the URL, the first one by default. */
export const tabFromHash = () => TABS.find((name) => location.hash === `#${name}`) ?? TABS[0];

export function initTabs() {
    const list = $('#tabs');
    list.addEventListener('click', (e) => {
        const tab = e.target.closest('[role="tab"]');
        if (tab) selectTab(tab.dataset.tab);
    });
    // Arrow keys move between tabs, as in any tab list
    list.addEventListener('keydown', (e) => {
        const index = TABS.indexOf(active);
        const next = {
            ArrowRight: (index + 1) % TABS.length,
            ArrowLeft: (index - 1 + TABS.length) % TABS.length,
            Home: 0,
            End: TABS.length - 1,
        }[e.key];
        if (next === undefined) return;
        e.preventDefault();
        selectTab(TABS[next], {focus: true});
    });
}

export function selectTab(name, {focus = false, updateUrl = true} = {}) {
    active = name;
    for (const tab of $('#tabs').querySelectorAll('[role="tab"]')) {
        const selected = tab.dataset.tab === name;
        tab.setAttribute('aria-selected', String(selected));
        tab.tabIndex = selected ? 0 : -1;
        $(`#${tab.getAttribute('aria-controls')}`).hidden = !selected;
        if (selected && focus) tab.focus();
    }
    if (updateUrl) {
        const meal = $('#meal-panel');
        const mealHere = !meal.hidden && $(`#panel-${name}`).contains(meal);
        history.replaceState(null, '', mealHere ? `#meal/${meal.dataset.mealId}` : `#${name}`);
    }
}
