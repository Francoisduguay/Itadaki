// Photo upload: preview, drag and drop, AI analysis.
import {$} from './dom.js';
import {api, notifyMealsChanged} from './api.js';
import {showError, startBusy} from './busy.js';
import {showMeal} from './meal-view.js';

const MAX_BYTES = 10 * 1024 * 1024;
const ACCEPTED = ['image/jpeg', 'image/png', 'image/webp'];

export function initUpload() {
    const form = $('#upload-form');
    const input = $('#image-input');
    const dropzone = $('#dropzone');
    const preview = $('#preview');
    const empty = $('#dropzone-empty');
    const button = $('#upload-button');
    const status = $('#upload-status');
    let previewUrl;

    function selectFile(file) {
        status.hidden = true;
        if (!file) return;
        if (!ACCEPTED.includes(file.type)) {
            showError(status, 'Format non pris en charge : choisissez une photo JPEG, PNG ou WebP.');
            return resetPreview();
        }
        if (file.size > MAX_BYTES) {
            showError(status, 'Photo trop lourde : 10 Mo maximum.');
            return resetPreview();
        }
        if (previewUrl) URL.revokeObjectURL(previewUrl);
        previewUrl = URL.createObjectURL(file);
        preview.src = previewUrl;
        preview.hidden = false;
        empty.hidden = true;
        button.disabled = false;
    }

    function resetPreview() {
        input.value = '';
        preview.hidden = true;
        preview.removeAttribute('src');
        empty.hidden = false;
        button.disabled = true;
    }

    input.addEventListener('change', () => selectFile(input.files[0]));

    dropzone.addEventListener('dragover', (e) => {
        e.preventDefault();
        dropzone.classList.add('dropzone--over');
    });
    dropzone.addEventListener('dragleave', () => dropzone.classList.remove('dropzone--over'));
    dropzone.addEventListener('drop', (e) => {
        e.preventDefault();
        dropzone.classList.remove('dropzone--over');
        if (e.dataTransfer.files.length) {
            input.files = e.dataTransfer.files;
            selectFile(input.files[0]);
        }
    });

    form.addEventListener('submit', async (e) => {
        e.preventDefault();
        const file = input.files[0];
        if (!file) return;
        const hint = $('#hint-input').value.trim();
        setFormDisabled(form, true);
        const stop = startBusy(status, 'Analyse de votre assiette en cours…');
        try {
            const meal = await api.uploadMeal(file, hint);
            stop();
            form.reset();
            resetPreview();
            showMeal(meal, {tab: 'analyser'}); // the result stays here even if the user went to another tab
            notifyMealsChanged();
        } catch (error) {
            stop();
            showError(status, error.message);
        } finally {
            setFormDisabled(form, false);
            button.disabled = !input.files.length;
        }
    });
}

function setFormDisabled(form, disabled) {
    form.querySelectorAll('input, button').forEach((node) => node.disabled = disabled);
    form.classList.toggle('upload--busy', disabled);
}
