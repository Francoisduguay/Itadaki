// Status line with a spinner and an elapsed-time counter while the AI works.
import {el} from './dom.js';

export function startBusy(statusNode, message) {
    const started = Date.now();
    const seconds = el('span', {class: 'status__time', text: '0 s'});
    statusNode.className = 'status';
    statusNode.replaceChildren(
        el('span', {class: 'spinner', 'aria-hidden': 'true'}),
        el('span', {}, el('strong', {text: message}), ' ', seconds,
            el('span', {class: 'muted small status__hint',
                text: "Le modèle tourne en local sur le processeur : comptez environ une minute."})));
    statusNode.hidden = false;
    const timer = setInterval(() => {
        seconds.textContent = `${Math.round((Date.now() - started) / 1000)} s`;
    }, 1000);
    return () => {
        clearInterval(timer);
        statusNode.hidden = true;
        statusNode.replaceChildren();
    };
}

export function showError(statusNode, message) {
    statusNode.className = 'status status--error';
    statusNode.setAttribute('role', 'alert');
    statusNode.replaceChildren(el('span', {'aria-hidden': 'true', text: '⚠️'}), el('span', {text: message}));
    statusNode.hidden = false;
}
