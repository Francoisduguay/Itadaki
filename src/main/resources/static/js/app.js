import {api} from './api.js';
import {showError} from './busy.js';
import {$} from './dom.js';
import {closeMeal, showMeal} from './meal-view.js';
import {initDashboard} from './dashboard.js';
import {initGoal} from './goal.js';
import {initHistory} from './history.js';
import {initUpload} from './upload.js';

initDashboard();
initGoal();
initUpload();
initHistory();

/** Deep link: /#meal/42 opens meal 42. */
async function openFromHash() {
    const match = location.hash.match(/^#meal\/(\d+)$/);
    if (!match) return;
    try {
        showMeal(await api.getMeal(Number(match[1])), {scroll: false});
    } catch (error) {
        closeMeal();
        showError($('#upload-status'), error.message);
    }
}

window.addEventListener('hashchange', openFromHash);
openFromHash();
