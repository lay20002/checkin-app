/** Everything the Admin screens share. */
import { reactive } from 'vue';
import { call } from '../shared/api.js';
import { refused, remember, remembered } from '../shared/remember.js';
import { toast } from '../shared/toast.js';

export const s = reactive({
  token: '', info: null, view: 'home', more: false,
  pane: { day: 0, staff: 0, acc: 0 },
  dayDate: '', day: null, homeDay: null, dayFilter: 'all', dayFind: '',
  requests: { pending: [], recent: [] },
  weekOffs: { max: 0, list: [], staff: [] },
  offices: [], staff: [], staffFind: '', staffAsked: 0,
  month: '', payDirty: false, payAsked: 0,
  pendingUsers: 0,
  password: null, // { must, old } while the change-password box is open
  newAdmin: null, // shown once, after someone is made Admin
});

/** Calls the server with the session. Shows the error and gives back null when it fails. */
export async function api(name, ...args) {
  try {
    return await call(name, s.token, ...args);
  } catch (e) {
    toast(e.message, 'err');
    if (/ចូលម្តងទៀត/.test(e.message)) logout();
    return null;
  }
}

export async function openSession(token, typed) {
  const info = await call('adminLogin', token);
  Object.assign(s, { token, info, dayDate: info.today, month: info.month, pendingUsers: info.user.pendingUsers });
  tab('home');
  if (info.user.mustChange) openPassword(true, typed);
}
/** After a refresh: the same session, on the same screen. */
export async function resume() {
  const r = remembered('admin');
  if (!r) return;
  try {
    await openSession(r.token);
    tab(r.view);
  } catch (e) {
    if (refused(e)) remember('admin', null);
    toast(e.message, 'err');
  }
}
export function signOut() {
  call('adminSignOut', s.token).catch(() => {}); // the session on the server ends by itself later
  logout();
}
export function logout() {
  remember('admin', null);
  Object.assign(s, { token: '', info: null, day: null, homeDay: null, staff: [], payDirty: false, password: null, newAdmin: null });
}
export function openPassword(must = false, old = '') { s.password = { must, old }; }

export function tab(v) {
  s.view = v;
  remember('admin', { token: s.token, view: v });
  s.more = false;
  if (v === 'home') { s.dayDate = s.info.today; loadDay(); loadRequests(); }
  if (v === 'day') loadWeekOffs();
  if (v === 'req') loadRequests();
  if (v === 'staff') { s.pane.staff = 0; s.staffAsked++; }
  if (v === 'set') { loadWeekOffs(); loadOffices(); }
  if (v === 'pay') s.payAsked++;
  window.scrollTo(0, 0);
}
export function openDay(filter) {
  Object.assign(s, { dayFilter: filter, dayFind: '' });
  s.pane.day = 0;
  tab('day');
}
export function openUsers(pane) { s.pane.acc = pane; tab('acc'); }

const ORDER = { late: 0, absent: 1, present: 2, leave: 3, off: 4 };
export async function loadDay() {
  const d = await api('adminDay', s.dayDate);
  if (!d) return;
  d.list.sort((a, b) => ORDER[a.state] - ORDER[b.state]);
  s.day = d;
  if (d.date === s.info?.today) s.homeDay = d;
}
export async function loadRequests() { s.requests = (await api('adminRequests')) || s.requests; }
export async function loadWeekOffs() { s.weekOffs = (await api('adminWeekOffs')) || s.weekOffs; }
export async function loadOffices() { s.offices = (await api('adminOffices')) || s.offices; }
export async function loadStaff() {
  s.staff = (await api('adminStaffList')) || s.staff;
  loadOffices();
}
