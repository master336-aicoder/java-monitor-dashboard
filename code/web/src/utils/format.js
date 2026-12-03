/**
 * Display helpers shared by the console views.
 *
 * The backend serialises timestamps in two shapes: ISO-8601 local date-time
 * strings (entities) and epoch milliseconds (aggregated metric points). Both
 * are normalised to `yyyy-MM-dd HH:mm:ss` for display.
 */

function pad (n) {
  return String(n).padStart(2, '0')
}

/**
 * Format a timestamp for table and detail display.
 *
 * @param {string|number|Date|null|undefined} value ISO string, epoch millis or Date
 * @returns {string} formatted local time, or '—' when the value is missing
 */
export function formatDateTime (value) {
  if (value === null || value === undefined || value === '') return '—'
  const d = value instanceof Date ? value : new Date(value)
  if (Number.isNaN(d.getTime())) return String(value)
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} `
    + `${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

/**
 * Format a timestamp as `HH:mm` for dense chart axes and timelines.
 *
 * @param {string|number|Date|null|undefined} value ISO string, epoch millis or Date
 * @returns {string} formatted local time of day, or '—' when the value is missing
 */
export function formatTime (value) {
  if (value === null || value === undefined || value === '') return '—'
  const d = value instanceof Date ? value : new Date(value)
  if (Number.isNaN(d.getTime())) return String(value)
  return `${pad(d.getHours())}:${pad(d.getMinutes())}`
}