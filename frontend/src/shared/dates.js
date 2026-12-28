/** Dates are text, "yyyy-MM-dd", the same as in the old app. */
export const pad = (n) => (n < 10 ? '0' : '') + n;
export const ymd = (d = new Date()) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
const parse = (text) => { const [y, m, d] = text.split('-').map(Number); return new Date(y, m - 1, d); };
export const addDays = (text, n) => { const d = parse(text); d.setDate(d.getDate() + n); return ymd(d); };
export const dow = (text) => parse(text).getDay(); // 0 = Sunday
export const toMin = (hm) => { const p = String(hm || '').split(':'); return Number(p[0]) * 60 + Number(p[1]); };
export function monthDays(month) {
  const [y, m] = month.split('-').map(Number), last = new Date(y, m, 0).getDate();
  return Array.from({ length: last }, (_, i) => `${month}-${pad(i + 1)}`);
}
export const MONTHS = ['មករា', 'កុម្ភៈ', 'មីនា', 'មេសា', 'ឧសភា', 'មិថុនា', 'កក្កដា', 'សីហា', 'កញ្ញា', 'តុលា', 'វិច្ឆិកា', 'ធ្នូ'];
export const WEEKDAYS = ['អាទិត្យ', 'ច័ន្ទ', 'អង្គារ', 'ពុធ', 'ព្រហស្បតិ៍', 'សុក្រ', 'សៅរ៍'];
