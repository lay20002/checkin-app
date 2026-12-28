/** Everything the Staff screens share: who is signed in, their data, and which screen is open. */
import { computed, reactive } from 'vue';
import { call } from '../shared/api.js';
import { REQUIRE_GPS, REQUIRE_SELFIE } from '../shared/config.js';
import { addDays, ymd } from '../shared/dates.js';
import { refused, remember, remembered } from '../shared/remember.js';
import { pickPhoto } from '../shared/photo.js';
import { inHours } from '../shared/format.js';
import { toast } from '../shared/toast.js';

/** Inner tabs, and the request kind each screen shows. */
export const KINDS = { leave: 'សុំច្បាប់', late: 'មកយឺត', fix: 'ភ្លេចចេញ', off: 'ថ្ងៃឈប់' };
export const OK = 'អនុញ្ញាត', NO = 'មិនអនុញ្ញាត';

export const s = reactive({
  staff: null, data: null, view: 'home', nav: 'home', busy: false, showCard: false,
  pane: { attend: 0, leave: 0, late: 0, fix: 0, off: 0 },
  team: { pending: [], recent: [], loaded: false },
  hr: { pending: [], recent: [], waitingMgr: 0, loaded: false },
  seen: [], fresh: [],
});
let token = ''; // proves who is signed in. The PIN itself is never kept

/** Calls the server as the person who is signed in. When the sign-in has ended, goes back to the sign-in page. */
async function ask(name, ...args) {
  try {
    return await call(name, token, ...args);
  } catch (e) {
    if (s.staff && /ចូលម្តងទៀត/.test(e.message)) logout();
    throw e;
  }
}

// ---------- sign in ----------
export async function login(id, pin) { await open((await call('staffSignIn', id, pin)).token); }
async function open(signedIn) {
  const d = await call('getMyData', signedIn);
  token = signedIn;
  s.staff = d.staff;
  try { s.seen = JSON.parse(localStorage.getItem('seen_' + d.staff.id) || '[]'); } catch { s.seen = []; }
  setData(d);
  go('home');
}
/** After a refresh: the same person, on the same screen. */
export async function resume() {
  const r = remembered('staff');
  if (!r) return;
  try {
    await open(r.token);
    go(r.view);
  } catch (e) {
    if (refused(e)) remember('staff', null);
    toast(e.message, 'err');
  }
}
export function signOut() {
  call('staffSignOut', token).catch(() => {}); // the session on the server ends by itself later
  logout();
}
export function logout() {
  token = '';
  remember('staff', null);
  Object.assign(s, { staff: null, data: null, showCard: false, fresh: [] });
  s.team = { pending: [], recent: [], loaded: false };
  s.hr = { pending: [], recent: [], waitingMgr: 0, loaded: false };
}
function setData(d) {
  s.data = d;
  s.staff = d.staff;
  if (d.managerOf.length) loadTeam();
  if (d.isHr) loadHr();
}
export async function refresh() {
  if (!s.staff) return;
  try { setData(await ask('getMyData')); } catch (e) { toast(e.message, 'err'); }
}

// ---------- which screen ----------
export function go(v) {
  const inner = v === 'history' ? 1 : v === 'report' ? 2 : 0;
  s.nav = v;
  remember('staff', { token, view: v });
  if (inner) v = 'attend';
  s.view = v;
  if (v in s.pane) setPane(v, inner);
  if (v === 'result') openResults();
  if (v === 'fix') markSeen((s.data.missOut || []).map((m) => 'fix|' + m.date));
  if (v === 'team') loadTeam();
  if (v === 'hr') loadHr();
  window.scrollTo(0, 0);
}
export function setPane(v, n) {
  s.pane[v] = n;
  if (KINDS[v] && n === 2) markSeen(unseen.value.filter((r) => r.kind === KINDS[v]).map(resultKey));
}

// ---------- red numbers: results not looked at yet ----------
export const resultKey = (r) => `${r.id}|${r.status}`;
export const decided = computed(() => (s.data?.requests || [])
  .filter((r) => (r.status === OK || r.status === NO) && !r.cancelled)
  .sort((a, b) => String(b.decided || '').localeCompare(String(a.decided || ''))));
export const unseen = computed(() => {
  const from = addDays(ymd(), -7);
  return decided.value.filter((r) => r.decided >= from && !s.seen.includes(resultKey(r)));
});
export const unseenOf = (v) => unseen.value.filter((r) => r.kind === KINDS[v]).length;
export const missedUnseen = computed(() => (s.data?.missOut || []).filter((m) => !s.seen.includes('fix|' + m.date)).length);
function markSeen(keys) {
  const add = keys.filter((k) => !s.seen.includes(k));
  if (!add.length) return;
  s.seen = [...s.seen, ...add].slice(-200);
  try { localStorage.setItem('seen_' + s.staff.id, JSON.stringify(s.seen)); } catch { /* private window */ }
}
function openResults() {
  s.fresh = unseen.value.map(resultKey);
  markSeen(s.fresh);
}

// ---------- check-in / check-out ----------
export const button = computed(() => {
  const t = s.data?.today || {};
  if (!t.in) return { kind: 'in', text: '✅ Check-in' + (REQUIRE_SELFIE ? ' 📷' : '') };
  if (!t.out) return { kind: 'out', text: '🚪 Check-out' };
  return { kind: 'done', text: '✔ ថ្ងៃនេះរួចរាល់ហើយ' };
});
export async function mainAction() {
  const { kind } = button.value;
  if (kind === 'done' || s.busy) return;
  const photo = kind === 'in' && REQUIRE_SELFIE ? await pickPhoto({ selfie: true }) : null;
  s.busy = true;
  try {
    toast('📍 កំពុងរកទីតាំង...', 'info', true);
    const at = await position();
    toast('កំពុងផ្ញើ...', 'info', true);
    const r = await ask('record', kind, at.lat, at.lng, photo);
    toast(`✔ ${r.label} ម៉ោង ${r.time} (${inHours(r.status)})`, 'ok');
    refresh();
  } catch (e) {
    toast(e.message, 'err');
  } finally {
    s.busy = false;
  }
}
function position() {
  const none = { lat: null, lng: null };
  return new Promise((resolve, reject) => {
    if (!navigator.geolocation) return REQUIRE_GPS ? reject(new Error('ទូរស័ព្ទនេះមិនមាន GPS')) : resolve(none);
    navigator.geolocation.getCurrentPosition(
      (p) => resolve({ lat: p.coords.latitude, lng: p.coords.longitude }),
      (err) => (!REQUIRE_GPS ? resolve(none) : reject(new Error(err?.code === 1
        ? '📍 សូមចុច Allow ឲ្យប្រើ Location។ បើបានបដិសេធ សូមបើកវិញក្នុង Settings របស់ browser'
        : '📍 រកទីតាំងមិនឃើញ។ សូមបើក GPS/Location រួចសាកម្តងទៀត'))),
      { enableHighAccuracy: true, timeout: 15000, maximumAge: 30000 },
    );
  });
}

// ---------- requests ----------
/** Sends a request, then shows it under "waiting". Returns true when it was sent. */
export async function sendRequest(kind, form) {
  toast('កំពុងផ្ញើ...', 'info', true);
  try {
    const r = await ask('submitRequest', kind, form);
    toast('✔ ' + r.message, 'ok');
    setPane(kind === 'fixout' ? 'fix' : kind, 1);
    refresh();
    return true;
  } catch (e) {
    toast(e.message, 'err');
    return false;
  }
}
export async function cancelOff(id) {
  await ask('cancelDayOff', id);
  toast('✔ បានបោះបង់។ អ្នកអាចជ្រើសថ្ងៃថ្មីបាន', 'ok');
  refresh();
}

// ---------- Manager and HR ----------
export async function loadTeam() {
  try { s.team = { ...(await ask('myTeamRequests')), loaded: true }; } catch (e) { toast(e.message, 'err'); }
}
export async function loadHr() {
  try { s.hr = { ...(await ask('hrRequests')), loaded: true }; } catch (e) { toast(e.message, 'err'); }
}
export async function decideRequest(role, id, yes, note) {
  toast('កំពុងរក្សាទុក...', 'info', true);
  try {
    toast('✔ ' + (await ask(role === 'hr' ? 'hrDecide' : 'managerDecide', id, yes, note)), 'ok');
    await (role === 'hr' ? loadHr() : loadTeam());
  } catch (e) {
    toast(e.message, 'err');
  }
}
export const loadReport = (month) => ask('getMyReport', month);
export const loadPayslips = (payPin) => call('getMyPayslips', s.staff.id, payPin);
