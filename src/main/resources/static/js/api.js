// Thin client for the Itadaki REST API. Errors are RFC 9457 problem details.

export class ApiError extends Error {
    constructor(status, message, problem = {}) {
        super(message);
        this.status = status;
        this.problem = problem;
    }
}

async function request(path, options = {}) {
    let response;
    try {
        response = await fetch(path, options);
    } catch {
        throw new ApiError(0, "Le serveur Itadaki ne répond pas. L'application est-elle démarrée ?");
    }
    if (!response.ok) {
        let problem = {};
        try {
            problem = await response.json();
        } catch {
            // not a problem detail
        }
        throw new ApiError(response.status, messageFor(response.status, problem), problem);
    }
    return response.status === 204 ? null : response.json();
}

function messageFor(status, problem) {
    switch (status) {
        case 413:
            return 'Photo trop lourde : 10 Mo maximum.';
        case 422:
            return problem.seen
                ? `Aucun aliment détecté sur cette photo (l'IA voit : « ${problem.seen} »).`
                : 'Aucun aliment détecté sur cette photo.';
        case 502:
            return `L'IA n'a pas pu analyser la photo : ${problem.detail ?? 'erreur du modèle'}.`;
        case 504:
            return "L'IA a mis trop de temps à répondre. Réessayez dans un instant.";
        default:
            return problem.detail ?? problem.title ?? `Erreur ${status}`;
    }
}

const json = (method, body) => ({
    method,
    headers: {'Content-Type': 'application/json'},
    body: JSON.stringify(body),
});

export const api = {
    uploadMeal(file, hint) {
        const form = new FormData();
        form.append('image', file);
        if (hint) form.append('hint', hint);
        return request('/api/meals', {method: 'POST', body: form});
    },
    getMeal: (id) => request(`/api/meals/${id}`),
    listMeals({from, to, page = 0, size = 12} = {}) {
        const params = new URLSearchParams({page, size});
        if (from) params.set('from', from);
        if (to) params.set('to', to);
        return request(`/api/meals?${params}`);
    },
    reanalyze: (id, hint) => request(`/api/meals/${id}/reanalyze`, json('POST', {hint})),
    correct: (id, correction) => request(`/api/meals/${id}`, json('PUT', correction)),
    deleteMeal: (id) => request(`/api/meals/${id}`, {method: 'DELETE'}),
    summary: () => request('/api/stats/summary'),
    goal: () => request('/api/goal'),
    setGoal: (dailyCalories) => request('/api/goal', json('PUT', {dailyCalories})),
    estimateGoal: (profile) => request('/api/goal/estimate', json('POST', profile)),
    choosePlan: (profile, plan) => request('/api/goal/plan', json('PUT', {profile, plan})),
    daily(from, to) {
        const params = new URLSearchParams();
        if (from) params.set('from', from);
        if (to) params.set('to', to);
        return request(`/api/stats/daily?${params}`);
    },
};

/** Tells the other parts of the page that meals changed (history and stats refresh). */
export const notifyMealsChanged = () => document.dispatchEvent(new CustomEvent('meals:changed'));

/** Tells the dashboard that the daily calorie goal changed. */
export const notifyGoalChanged = () => document.dispatchEvent(new CustomEvent('goal:changed'));
