/**
 * Khmer / English button. The templates are written in Khmer, and this file swaps the words on the page.
 * It is the same engine as the old app, so every translation reads the same as before.
 * To fix a translation, edit english.json next to each page.
 */
import { ref } from 'vue';

export const lang = ref('km');
try { if (localStorage.getItem('lang') === 'en') lang.value = 'en'; } catch { /* private window */ }

const KHMER = /[\u1780-\u17FF]/;
const RUN = /[\u1780-\u17FF][\u1780-\u17FF\u200b ]*[\u1780-\u17FF]|[\u1780-\u17FF]/g;
const ON_BUTTONS = { 'ចូល': 'Sign in', 'អនុញ្ញាត': 'Approve', 'មិនអនុញ្ញាត': 'Reject', 'HR អនុញ្ញាត': 'HR approve' };
const FIRST = [['រូបកាត ប.ស.ស', 'NSSF card photo'], ['លេខ ប.ស.ស', 'NSSF No.'], ['ប.ស.ស', 'NSSF']];
const SKIP_TEXT = new Set(['SCRIPT', 'STYLE', 'TEXTAREA', 'NOSCRIPT']), SKIP = new Set(['SCRIPT', 'STYLE', 'NOSCRIPT']);

let words = {}, keys = [], busy = false;
const cache = new Map(), original = new WeakMap(); // text node -> { km, en }

/** Splits a Khmer run into words from the dictionary, longest first. Null when a part is unknown. */
function split(s) {
  if (cache.has(s)) return cache.get(s);
  const n = s.length, best = new Array(n + 1);
  best[0] = [];
  for (let i = 0; i < n; i++) {
    if (!best[i]) continue;
    if (s[i] === ' ' || s[i] === '\u200b') { best[i + 1] ||= best[i]; continue; }
    for (const w of keys) if (!best[i + w.length] && s.startsWith(w, i)) best[i + w.length] = best[i].concat([words[w]]);
  }
  const out = best[n] ? best[n].filter(Boolean).join(' ') : null;
  cache.set(s, out);
  return out;
}
function translate(text, onButton) {
  for (const [from, to] of FIRST) text = text.split(from).join(to);
  // A length of time: "2 ម៉ោង 5 នាទី". Elsewhere ម៉ោង means a clock time
  text = text.replace(/(\d+) ថ្ងៃ(?= \d+ (?:ម៉ោង|នាទី))/g, '$1 d').replace(/(\d+) ម៉ោង(?![\u1780-\u17FF])/g, '$1 h');
  return text.replace(RUN, (run) => {
    const t = run.trim();
    if (onButton && ON_BUTTONS[t]) return ON_BUTTONS[t];
    return words[t] !== undefined ? words[t] : split(t) ?? run;
  }).replace(/ +([.,:])/g, '$1').replace(/\.\./g, '.');
}

function visit(n) {
  if (n.nodeType === 3) {
    const p = n.parentNode;
    if (!p || SKIP_TEXT.has(p.nodeName) || p.classList?.contains('langbtn')) return;
    let o = original.get(n);
    if (!o || (n.nodeValue !== o.en && n.nodeValue !== o.km)) original.set(n, (o = { km: n.nodeValue }));
    if (lang.value === 'en' && KHMER.test(o.km)) o.en ??= translate(o.km, p.nodeName === 'BUTTON');
    const want = lang.value === 'en' ? o.en ?? o.km : o.km;
    if (n.nodeValue !== want) n.nodeValue = want;
    return;
  }
  if (n.nodeType !== 1 || SKIP.has(n.nodeName) || n.classList.contains('langbtn')) return;
  for (const a of ['placeholder', 'title']) {
    if (!n.hasAttribute(a)) continue;
    const key = `data-km-${a}`, v = n.getAttribute(a);
    if (!n.hasAttribute(key) || (v !== n.getAttribute(key) && v !== translate(n.getAttribute(key)))) n.setAttribute(key, v);
    const want = lang.value === 'en' ? translate(n.getAttribute(key)) : n.getAttribute(key);
    if (v !== want) n.setAttribute(a, want);
  }
  for (let c = n.firstChild; c; c = c.nextSibling) visit(c);
}
function quietly(work) { if (busy) return; busy = true; try { work(); } finally { busy = false; } }

export function toggleLang() {
  lang.value = lang.value === 'en' ? 'km' : 'en';
  try { localStorage.setItem('lang', lang.value); } catch { /* private window */ }
  document.documentElement.lang = lang.value;
  quietly(() => visit(document.body));
}
export function startI18n(...dictionaries) {
  words = Object.assign({}, ...dictionaries);
  keys = Object.keys(words).sort((a, b) => b.length - a.length);
  document.documentElement.lang = lang.value;
  quietly(() => visit(document.body));
  new MutationObserver((changes) => quietly(() => {
    for (const m of changes) if (m.type === 'childList') m.addedNodes.forEach(visit); else visit(m.target);
  })).observe(document.body, { childList: true, subtree: true, characterData: true, attributes: true, attributeFilter: ['placeholder', 'title'] });
}
