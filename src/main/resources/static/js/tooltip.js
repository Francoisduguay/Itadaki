// One shared tooltip for every chart mark. Content is built with textContent.
import {el} from './dom.js';

let tip;

function ensure() {
    if (!tip) {
        tip = el('div', {class: 'tooltip', role: 'tooltip', hidden: true});
        document.body.append(tip);
    }
    return tip;
}

/**
 * @param target element the tooltip is about
 * @param rows   [{value, label, key?}] - value first (strong), label second; key = CSS color of a line key
 * @param title  optional heading
 */
export function showTooltip(target, title, rows) {
    const t = ensure();
    t.replaceChildren(
        title ? el('div', {class: 'tooltip__title', text: title}) : null,
        ...rows.map((r) => el('div', {class: 'tooltip__row'},
            r.key ? el('span', {class: 'tooltip__key', style: `background:${r.key}`}) : null,
            el('strong', {text: r.value}),
            el('span', {class: 'tooltip__label', text: r.label}))));
    t.hidden = false;
    const box = target.getBoundingClientRect();
    const tipBox = t.getBoundingClientRect();
    let left = box.left + box.width / 2 - tipBox.width / 2 + window.scrollX;
    left = Math.max(8 + window.scrollX, Math.min(left, window.scrollX + document.documentElement.clientWidth - tipBox.width - 8));
    let top = box.top + window.scrollY - tipBox.height - 8;
    if (top < window.scrollY + 4) top = box.bottom + window.scrollY + 8;
    t.style.left = `${left}px`;
    t.style.top = `${top}px`;
}

export function hideTooltip() {
    if (tip) tip.hidden = true;
}

/** Wires hover and keyboard focus of `node` to the tooltip. */
export function bindTooltip(node, title, rows) {
    const show = () => showTooltip(node, title, rows);
    node.addEventListener('pointerenter', show);
    node.addEventListener('focus', show);
    node.addEventListener('pointerleave', hideTooltip);
    node.addEventListener('blur', hideTooltip);
}
