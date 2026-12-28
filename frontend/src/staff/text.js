/** How a request reads on the screen. */
import { MONTHS } from '../shared/dates.js';

export const partText = (r) => (r.kind !== 'សុំច្បាប់' ? '' : r.time === 'AM' ? ' (ព្រឹក)' : r.time === 'PM' ? ' (ល្ងាច)' : '');
export function title(r) {
  if (r.kind === 'ភ្លេចចេញ') return '🚪 កែម៉ោងចេញ ' + r.time;
  if (r.kind === 'សុំច្បាប់') return r.type || 'ច្បាប់';
  if (r.kind === 'ថ្ងៃឈប់') return '🌙 ថ្ងៃឈប់';
  return 'មកយឺត ម៉ោង ' + r.time;
}
export const when = (r) => r.from + (r.to && r.to !== r.from ? ' → ' + r.to : '') + (r.days ? ` · ${r.days} ថ្ងៃ` : '') + partText(r);
export const badgeClass = (status) => (status === 'អនុញ្ញាត' ? 'b-ok' : status === 'មិនអនុញ្ញាត' ? 'b-no' : 'b-wait');

const DAYS = ['អាទិត្យ', 'ច័ន្ទ', 'អង្គារ', 'ពុធ', 'ព្រហ', 'សុក្រ', 'សៅរ៍'];
export function longDate(text) {
  const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(text || '');
  return m ? `${DAYS[new Date(+m[1], +m[2] - 1, +m[3]).getDay()]} ${+m[3]} ${MONTHS[+m[2] - 1]} ${m[1]}` : text || '';
}
export function shortDate(text, noYear) {
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(text || '');
  return m ? `${+m[3]} ${MONTHS[+m[2] - 1]}${noYear ? '' : ' ' + m[1]}` : '-';
}
/** Time since the start date: "2 ឆ្នាំ 3 ខែ 5 ថ្ងៃ" */
export function period(text) {
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(text || '');
  if (!m) return '-';
  const a = new Date(+m[1], +m[2] - 1, +m[3]), b = new Date();
  if (b < a) return 'មិនទាន់ចាប់ផ្តើម';
  let months = (b.getFullYear() - a.getFullYear()) * 12 + b.getMonth() - a.getMonth(), days = b.getDate() - a.getDate();
  if (days < 0) { months--; days += new Date(b.getFullYear(), b.getMonth(), 0).getDate(); }
  const years = Math.floor(months / 12);
  months %= 12;
  return [years ? years + ' ឆ្នាំ' : '', months ? months + ' ខែ' : '', days + ' ថ្ងៃ'].filter(Boolean).join(' ');
}
