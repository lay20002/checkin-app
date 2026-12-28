export const money = (n) => '$' + Number(n || 0).toFixed(2);
/** Minutes as days, hours and minutes, without the parts that are 0. Only for showing: the server keeps minutes. */
function split(n, day, hour, minute) {
  return [[Math.floor(n / 1440), day], [Math.floor(n / 60) % 24, hour], [n % 60, minute]].filter((x) => x[0]).map((x) => x[0] + x[1]).join(' ');
}
/** For tables. 75 -> "1h 15m", 1530 -> "1d 1h 30m" */
export const hm = (n) => split(Math.round(Number(n) || 0), 'd', 'h', 'm') || '0';
/** For sentences. "មកយឺត 75 នាទី" -> "មកយឺត 1 ម៉ោង 15 នាទី" */
export const inHours = (text) => String(text || '').replace(/(\d+) នាទី/g, (all, n) => split(Number(n), ' ថ្ងៃ', ' ម៉ោង', ' នាទី') || all);
export const safeUrl = (u) => (/^(https:\/\/|\/api\/photos\/)/.test(u || '') ? u : '#');
export const isPhoto = (u) => /^data:image\//.test(u || '');
