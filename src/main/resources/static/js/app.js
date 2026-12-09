import {api} from './api.js';
import {showError} from './busy.js';
import {$} from './dom.js';
import {closeMeal, showMeal} from './meal-view.js';
import {initDashboard} from './dashboard.js';
import {initGoal} from './goal.js';
import {initHistory} from './history.js';
import {initTabs, selectTab, tabFromHash} from './tabs.js';
import {initUpload} from './upload.js';

initTabs();
initDashboard();
initGoal();
initUpload();
initHistory();

/** The URL picks the tab: #analyser, #consommation, #historique, or #meal/42 (meal 42, in the history). */
async function route() {
    const match = location.hash.match(/^#meal\/(\d+)$/);
    if (!match) {
        selectTab(tabFromHash(), {updateUrl: location.hash !== ''});
        return;
    }
    selectTab('historique', {updateUrl: false});
    try {
        showMeal(await api.getMeal(Number(match[1])), {scroll: false});
    } catch (error) {
        selectTab('analyser');
        closeMeal();
        showError($('#upload-status'), error.message);
    }
}

window.addEventListener('hashchange', route);
route();
