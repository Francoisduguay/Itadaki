const number = new Intl.NumberFormat('fr-FR', {maximumFractionDigits: 0});
const decimal = new Intl.NumberFormat('fr-FR', {maximumFractionDigits: 1});
const dateTime = new Intl.DateTimeFormat('fr-FR', {dateStyle: 'medium', timeStyle: 'short'});
const dayLong = new Intl.DateTimeFormat('fr-FR', {weekday: 'long', day: 'numeric', month: 'long'});
const dayShort = new Intl.DateTimeFormat('fr-FR', {day: 'numeric', month: 'short'});
const timeOfDay = new Intl.DateTimeFormat('fr-FR', {hour: '2-digit', minute: '2-digit'});

export const kcal = (value) => `${number.format(value ?? 0)} kcal`;
export const grams = (value) => `${decimal.format(value ?? 0)} g`;
export const pct = (value) => `${number.format(value ?? 0)} %`;
export const int = (value) => number.format(value ?? 0);
export const formatDateTime = (iso) => dateTime.format(new Date(iso));
export const formatTime = (iso) => timeOfDay.format(new Date(iso));

/** "2026-12-09" (a LocalDate) read as a local date, not as UTC midnight. */
export function parseLocalDate(isoDate) {
    const [y, m, d] = isoDate.split('-').map(Number);
    return new Date(y, m - 1, d);
}

export const formatDayLong = (isoDate) => dayLong.format(parseLocalDate(isoDate));
export const formatDayShort = (isoDate) => dayShort.format(parseLocalDate(isoDate));

/** A local Date as yyyy-MM-dd. */
export const toIsoDate = (d) =>
    `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;

/** Today as yyyy-MM-dd in the browser's time zone. */
export function isoToday(offsetDays = 0) {
    const d = new Date();
    d.setDate(d.getDate() + offsetDays);
    return toIsoDate(d);
}

export const CONFIDENCE_LABELS = {LOW: 'Confiance faible', MEDIUM: 'Confiance moyenne', HIGH: 'Confiance élevée'};
