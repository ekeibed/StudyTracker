// Date helpers. Dates are exchanged with the API as "YYYY-MM-DD" strings.

export function todayIso() {
  const d = new Date();
  return toIso(d);
}

export function tomorrowIso() {
  const d = new Date();
  d.setDate(d.getDate() + 1);
  return toIso(d);
}

function toIso(d) {
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${d.getFullYear()}-${m}-${day}`;
}

export function formatDate(iso) {
  const [y, m, d] = iso.split('-').map(Number);
  return new Date(y, m - 1, d).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' });
}

export function daysLabel(days) {
  if (days < 0) return `Exam was ${-days} day${days === -1 ? '' : 's'} ago`;
  if (days === 0) return 'Exam is today';
  if (days === 1) return 'Exam tomorrow';
  return `${days} days left`;
}
