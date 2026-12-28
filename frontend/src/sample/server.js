/**
 * Sample server. It answers the same calls as Code.gs, with invented staff, and keeps everything in memory.
 * Nothing is saved: reload the page and it starts again.
 *
 * When a Java endpoint is ready, connect it in src/shared/api.js and delete the matching function here.
 */
import { STAFF, ADMINS, makeLog, makeRequests } from './data.js';
import { addDays, dow, monthDays, pad, toMin, ymd } from '../shared/dates.js';

const APPROVED = 'អនុញ្ញាត', REJECTED = 'មិនអនុញ្ញាត', WAIT = 'រង់ចាំ', WAIT_MGR = 'រង់ចាំ Manager';
const LEAVE = 'សុំច្បាប់', LATE = 'មកយឺត', FIX = 'ភ្លេចចេញ', OFF = 'ថ្ងៃឈប់';
const ANNUAL = 'ច្បាប់ឈប់សម្រាកប្រចាំឆ្នាំ', SICK = 'ច្បាប់ឈឺ', UNPAID = 'ច្បាប់គ្មានប្រាក់ឈ្នួល', WEDDING = 'ច្បាប់រៀបអាពាហ៍ពិពាហ៍';
const LEAVE_CODE = { [ANNUAL]: 'AL', [SICK]: 'SL', [UNPAID]: 'UL', [WEDDING]: 'WL' };
const QUOTA = { [SICK]: 7, [WEDDING]: 7 };
const WORK_START = '08:30', WORK_END = '17:00', GRACE = 15, HALF_AM = '13:00', HALF_PM = '12:00';
const COMPANY = 'បុរីមង្គលភ្នំពេញ', COMPANY_EN = 'Borey Mongkul Phnom Penh';
const HOLIDAYS = {
  '2026-12-29': 'ទិវាសន្តិភាពនៅកម្ពុជា', '2027-01-01': 'ទិវាចូលឆ្នាំសកល', '2027-01-07': 'ទិវាជ័យជម្នះលើរបបប្រល័យពូជសាសន៍',
  '2027-03-08': 'ទិវានារីអន្តរជាតិ', '2027-04-14': 'ពិធីបុណ្យចូលឆ្នាំថ្មីប្រពៃណីជាតិ', '2027-04-15': 'ពិធីបុណ្យចូលឆ្នាំថ្មីប្រពៃណីជាតិ',
  '2027-04-16': 'ពិធីបុណ្យចូលឆ្នាំថ្មីប្រពៃណីជាតិ', '2027-05-01': 'ទិវាពលកម្មអន្តរជាតិ',
};

const db = {
  staff: STAFF.map((s) => ({ ...s })),
  log: makeLog(STAFF, HOLIDAYS),
  requests: makeRequests(),
  admins: ADMINS.map((a) => ({ ...a })),
  offices: [{ name: 'MK5', lat: 11.532968, lng: 104.993419, radius: 200 }, { name: 'MK6', lat: 11.5512, lng: 104.9287, radius: 150 }],
  audit: [
    { at: `${addDays(ymd(), -1)} 16:42`, who: 'Admin (@admin)', action: 'កែវត្តមាន', detail: `ម៉ៅ សំណាង (S008) · ${addDays(ymd(), -1)} · 08:31-គ្មាន → 08:31-17:02` },
    { at: `${addDays(ymd(), -2)} 09:15`, who: 'Admin (@admin)', action: 'អនុញ្ញាតសំណើ', detail: 'ជា សុវណ្ណ (S006) · សុំច្បាប់' },
  ],
  payroll: {},
  offMax: 2,
  loginPin: true,
};
let nextId = 100;

const now = () => `${ymd()} ${pad(new Date().getHours())}:${pad(new Date().getMinutes())}`;
const fail = (text) => { throw new Error(text); };
const norm = (v) => String(v || '').replace(/\s/g, '').toLowerCase();
const byId = (id) => db.staff.find((s) => norm(s.id) === norm(id) || norm(s.name) === norm(id));
const active = () => db.staff.filter((s) => s.status !== 'Inactive');
const isFlex = (s) => /sale|engineer|\bQS\b/i.test(s.dept);
const audit = (action, detail) => db.audit.unshift({ at: now(), who: 'Admin (@admin)', action, detail });
const weekStart = (d) => addDays(d, -((dow(d) || 7) - 1));
const onProbation = (s) => !!s.probationEnd && ymd() <= s.probationEnd;

// ---------- working days and leave ----------
const approvedLeave = (id, d) => db.requests.find((r) => r.kind === LEAVE && r.status === APPROVED && r.staffId === id && r.from <= d && d <= (r.to || r.from));
function worksOn(s, d) {
  if (HOLIDAYS[d]) return false;
  if (isFlex(s)) return !db.requests.some((r) => r.kind === OFF && r.status === APPROVED && r.staffId === s.id && r.from === d);
  return dow(d) !== 0;
}
function balances(s) {
  const year = ymd().slice(0, 4);
  return [ANNUAL, SICK, WEDDING, UNPAID].map((type) => {
    const mine = db.requests.filter((r) => r.kind === LEAVE && r.staffId === s.id && r.type === type && r.from.startsWith(year));
    const sum = (list) => list.reduce((n, r) => n + (Number(r.days) || 0), 0);
    const quota = type === ANNUAL ? Number(s.al) || 18 : QUOTA[type] ?? null;
    const used = sum(mine.filter((r) => r.status === APPROVED)), pending = sum(mine.filter((r) => r.status.startsWith(WAIT)));
    return { type, quota, used, pending, left: quota === null ? null : quota - used };
  });
}

// ---------- attendance ----------
const inStatus = (d, t) => HOLIDAYS[d] ? `ថ្ងៃបុណ្យ (${HOLIDAYS[d]})` : toMin(t) - toMin(WORK_START) > GRACE ? `មកយឺត ${toMin(t) - toMin(WORK_START)} នាទី` : 'ទាន់ម៉ោង';
const outStatus = (d, t) => HOLIDAYS[d] ? `ថ្ងៃបុណ្យ (${HOLIDAYS[d]})` : toMin(WORK_END) > toMin(t) ? `ចេញមុន ${toMin(WORK_END) - toMin(t)} នាទី` : 'ធម្មតា';
function dayOf(id, d) {
  const e = db.log[`${id}|${d}`];
  if (!e) return null;
  const out = { date: d, in: e.in || '', out: e.out || '', edit: e.edit || '' };
  out.inStatus = e.in ? (e.excuse ? 'ទាន់ម៉ោង' : inStatus(d, e.in)) : '';
  out.outStatus = e.out ? outStatus(d, e.out) : '';
  out.late = Number(/មកយឺត (\d+)/.exec(out.inStatus)?.[1] || 0);
  out.early = Number(/ចេញមុន (\d+)/.exec(out.outStatus)?.[1] || 0);
  const leave = approvedLeave(id, d);
  if (leave?.time === 'AM' && e.in) { const l = toMin(e.in) - toMin(HALF_AM); out.late = l > GRACE ? l : 0; }
  if (leave?.time === 'PM' && e.out) out.early = Math.max(0, toMin(HALF_PM) - toMin(e.out));
  return out;
}
function grid(month, only) {
  const today = ymd();
  const days = monthDays(month).map((date) => ({ date, dow: dow(date), work: !HOLIDAYS[date], holiday: HOLIDAYS[date] || '' }));
  const scan = [];
  const staff = (only ? [only] : active()).map((s) => {
    const count = { P: 0, A: 0, H: 0, LT: 0, NS: 0, AL: 0, SL: 0, ML: 0, WL: 0, SP: 0, UL: 0, 'AL+': 0 };
    let lateMin = 0;
    const codes = days.map(({ date }) => {
      const e = dayOf(s.id, date), leave = approvedLeave(s.id, date), work = worksOn(s, date);
      if (e?.in) lateMin += e.late;
      if (e) scan.push({ ...e, id: s.id, name: s.name });
      let code;
      if (!work || date > today) code = e?.in ? (e.late ? 'LT' : 'P') : '';
      else if (leave) code = leave.time ? 'H' : LEAVE_CODE[leave.type] || 'AL+';
      else if (e?.in && (e.out || date === today)) code = e.late ? 'LT' : 'P';
      else if (e?.in) code = 'NS';
      else code = date === today ? '' : 'A';
      if (code) count[code]++;
      return code;
    });
    return { id: s.id, name: s.name, dept: s.dept, role: s.role, codes, count, lateMin, workDays: days.filter((d) => worksOn(s, d.date)).length, offDays: days.map((d) => !worksOn(s, d.date)) };
  });
  scan.sort((a, b) => (a.id + a.date).localeCompare(b.id + b.date));
  return { month, company: COMPANY, companyEn: COMPANY_EN, workStart: WORK_START, workEnd: WORK_END, grace: GRACE, days, workDays: days.filter((d) => d.work).length, staff, scan };
}

// ---------- requests ----------
const managerOf = (dept) => db.staff.find((s) => s.access === 'Y' && s.dept === dept);
const view = (r) => ({ ...r });
function missedOut(id) {
  const out = [];
  for (let i = 7; i >= 1; i--) {
    const d = addDays(ymd(), -i), e = db.log[`${id}|${d}`];
    if (e?.in && !e.out && !db.requests.some((r) => r.staffId === id && r.kind === FIX && r.from === d && r.status !== REJECTED)) out.push({ date: d, in: e.in });
  }
  return out;
}
function decide(r, yes, note, who) {
  if (!r) fail('រកមិនឃើញសំណើនេះទេ');
  if (!r.status.startsWith(WAIT)) fail('សំណើនេះបានសម្រេចរួចហើយ: ' + r.status);
  r.status = yes ? APPROVED : REJECTED;
  r.decided = `${now()} · ${who}${note ? ' - ' + note : ''}`;
  if (yes && r.kind === FIX) { const e = db.log[`${r.staffId}|${r.from}`]; if (e && !e.out) e.out = r.time; }
  return r.status;
}
const find = (id) => db.requests.find((r) => r.id === id);
const signedIn = (id) => byId(id) || fail(`រកមិនឃើញ "${id}" ទេ។ សូមពិនិត្យ Staff ID ឬឈ្មោះក្នុង tab Staff`);

// ---------- payroll ----------
const cents = (n) => Math.round(n * 100) / 100;
function monthRows(month) {
  const g = grid(month), today = ymd();
  return g.staff.map((s) => {
    const done = g.days.filter((d) => d.date <= today).map((d) => ({ ...d, e: dayOf(s.id, d.date), work: worksOn(byId(s.id), d.date) }));
    const leave = db.requests.filter((r) => r.kind === LEAVE && r.status === APPROVED && r.staffId === s.id && r.from.startsWith(month));
    const sum = (f) => leave.filter(f).reduce((n, r) => n + Number(r.days), 0);
    return [s.id, s.name, s.role, done.filter((d) => d.work).length, done.filter((d) => d.e?.in).length, s.count.A, done.filter((d) => d.e?.late).length, s.lateMin,
      done.filter((d) => d.e?.early).length, done.filter((d) => d.e?.in && !d.e.out && d.date < today).length,
      sum((r) => r.type !== SICK), sum((r) => r.type === SICK), balances(byId(s.id))[0].left, sum((r) => r.type === UNPAID)];
  });
}
function payroll(month, rate, typed) {
  const saved = db.payroll[month];
  if (saved?.published && !typed) return structuredClone(saved);
  const by = Object.fromEntries((typed || saved?.list || []).map((x) => [x.id, x])), att = Object.fromEntries(monthRows(month).map((r) => [r[0], r]));
  const khr = Number(String(rate || '').replace(/[,\s]/g, '')) || saved?.rate || 4000;
  const list = db.staff.map((s) => {
    const m = by[s.id] || {}, n = (k) => cents(Number(m[k]) || 0), a = att[s.id] || [];
    const salary = Number(s.salary) || 0, gross = cents(Math.max(0, salary + n('allowance') + n('bonus') + n('th13'))), net = cents(gross - n('nssf') - n('tax') - n('other'));
    return { id: s.id, name: s.name, role: s.role, salary, absent: a[5] || 0, lateMin: a[7] || 0, absentDed: 0, lateDed: 0, allowance: n('allowance'), bonus: n('bonus'), th13: n('th13'),
      gross, nssf: n('nssf'), nssfKhr: 0, tax: n('tax'), taxKhr: 0, other: n('other'), net, netKhr: Math.round(net * khr / 100) * 100, rate: khr, joinDate: s.joinDate, inactive: s.status === 'Inactive' };
  });
  const total = {};
  for (const k of ['gross', 'nssf', 'tax', 'net']) total[k] = cents(list.reduce((t, x) => t + x[k], 0));
  return { month, rate: khr, workDays: monthDays(month).filter((d) => !HOLIDAYS[d]).length, list, total, nssfAuto: false, taxAuto: false, published: !!saved?.published };
}
// Last month's payslips are already issued, so the Payslip screen has something to show.
{
  const last = addDays(ymd().slice(0, 8) + '01', -1).slice(0, 7);
  const typed = db.staff.map((s, i) => ({ id: s.id, allowance: i % 3 ? 20 : 35, bonus: i % 2 ? 0 : 15, other: i === 1 ? 10 : 0 }));
  db.payroll[last] = { ...payroll(last, 4000, typed), published: true };
}

const calls = {
  // ===== Staff page =====
  staffSignIn(id, pin) { // here the token is just the Staff ID
    const s = signedIn(id);
    if (s.status === 'Inactive') fail(`គណនី ${s.id} មិនសកម្មទេ។ សូមទាក់ទង HR`);
    if (db.loginPin && String(pin) !== s.payPin) fail('PIN មិនត្រឹមត្រូវ');
    return { token: s.id };
  },
  staffSignOut: () => true,
  getMyData(id) {
    const s = signedIn(id), today = ymd(), lt = balances(s), history = [];
    for (let i = 0; i < 40 && history.length < 14; i++) { const e = dayOf(s.id, addDays(today, -i)); if (e) history.push(e); }
    const mine = db.requests.filter((r) => r.staffId === s.id).slice(0, 10).map((r) => ({
      ...r, photo: r.photo ? 1 : 0, decided: String(r.decided || '').slice(0, 10), cancelled: r.kind === OFF && /បោះបង់/.test(r.decided || ''),
      canCancel: r.kind === OFF && r.status !== REJECTED && (r.from > today || (r.from === today && r.status !== APPROVED)),
    }));
    const { id: sid, name, role, phone, probationEnd, photo, birthday, joinDate, branch, dept, gender } = s;
    return {
      staff: { id: sid, name, role, phone, probationEnd, onProbation: onProbation(s), photo, birthday, joinDate, branch, dept, gender },
      balance: lt[0], leaveTypes: lt, requests: mine, history, today: dayOf(s.id, today) || { date: today },
      flexOff: isFlex(s),
      offList: isFlex(s) ? db.requests.filter((r) => r.kind === OFF && r.status !== REJECTED && r.from >= weekStart(today) && byId(r.staffId)?.dept === s.dept)
        .map((r) => ({ name: r.name, date: r.from, status: r.status, me: r.staffId === s.id })).sort((a, b) => a.date.localeCompare(b.date)) : [],
      workStart: WORK_START, workEnd: WORK_END, halfAm: HALF_AM, halfPm: HALF_PM,
      holidayToday: HOLIDAYS[today] || '', holidays: Object.keys(HOLIDAYS).filter((d) => d >= today).sort().slice(0, 5).map((date) => ({ date, name: HOLIDAYS[date] })),
      managerOf: s.access === 'Y' ? [s.dept] : [], isHr: s.access === 'HR', missOut: missedOut(s.id),
    };
  },
  record(id, type) {
    const s = signedIn(id), d = ymd(), key = `${s.id}|${d}`, e = (db.log[key] = db.log[key] || {});
    if (type === 'out' && !e.in) fail('សូម Check-in ជាមុនសិន');
    e[type] = e[type] || now().slice(11);
    const day = dayOf(s.id, d);
    return { name: s.name, label: type === 'in' ? 'Check-in' : 'Check-out', time: e[type], status: type === 'in' ? day.inStatus : day.outStatus };
  },
  submitRequest(id, kind, f) {
    const s = signedIn(id), today = ymd();
    let reason = String(f.reason || '').trim();
    if (!reason && kind === 'off') reason = 'ថ្ងៃឈប់ប្រចាំសប្តាហ៍';
    if (!reason && kind === 'fixout') reason = 'ភ្លេច Check-out';
    if (!reason) fail('សូមសរសេរមូលហេតុ');
    const r = { type: '', from: f.date, to: f.date, days: '', time: '', reason };
    if (kind === 'leave') {
      if (!f.from) fail('សូមជ្រើសថ្ងៃចាប់ផ្តើម');
      const to = f.part ? f.from : f.to || f.from;
      if (to < f.from) fail('ថ្ងៃបញ្ចប់ត្រូវនៅក្រោយថ្ងៃចាប់ផ្តើម');
      let days = 0;
      for (let d = f.from; d <= to; d = addDays(d, 1)) if (worksOn(s, d)) days++;
      if (f.part) days *= 0.5;
      if (days <= 0) fail('ថ្ងៃដែលជ្រើស ជាថ្ងៃឈប់របស់អ្នក មិនមែនថ្ងៃធ្វើការទេ');
      const b = balances(s).find((x) => x.type === f.type);
      if (b && b.quota !== null && days > b.left - b.pending) fail(`${f.type} នៅសល់តែ ${Math.max(0, b.left - b.pending)} ថ្ងៃ (អ្នកសុំ ${days} ថ្ងៃ)`);
      Object.assign(r, { kind: LEAVE, type: f.type, from: f.from, to, days, time: f.part });
    } else if (kind === 'off') {
      if (!f.date) fail('សូមជ្រើសថ្ងៃ');
      if (f.date < today) fail('សូមជ្រើសថ្ងៃចាប់ពីថ្ងៃនេះទៅ');
      if (HOLIDAYS[f.date]) fail('ថ្ងៃនោះជាថ្ងៃបុណ្យស្រាប់ហើយ');
      const same = db.requests.find((x) => x.kind === OFF && x.staffId === s.id && x.status !== REJECTED && weekStart(x.from) === weekStart(f.date));
      if (same) fail(`សប្តាហ៍នោះ អ្នកមានសំណើថ្ងៃឈប់ហើយ (${same.from} · ${same.status})`);
      r.kind = OFF;
    } else if (kind === 'fixout') {
      const m = missedOut(s.id).find((x) => x.date === f.date);
      if (!m) fail('ថ្ងៃនោះមិនត្រូវកែទេ (មាន Check-out ឬសំណើរួចហើយ)');
      if (f.time <= m.in) fail(`ម៉ោងចេញត្រូវនៅក្រោយម៉ោងចូល (${m.in})`);
      Object.assign(r, { kind: FIX, time: f.time });
    } else {
      if (!f.date) fail('សូមជ្រើសថ្ងៃ');
      if (!f.time) fail('សូមជ្រើសម៉ោងដែលនឹងមកដល់');
      Object.assign(r, { kind: LATE, time: f.time });
    }
    let mgr = managerOf(s.dept);
    if (mgr?.id === s.id) mgr = null;
    db.requests.unshift({ ...r, id: 'R' + nextId++, sent: now(), staffId: s.id, name: s.name, status: mgr ? WAIT_MGR : WAIT, decided: '', manager: '', photo: f.photo ? 'attached' : '' });
    const text = { leave: 'បានផ្ញើសំណើសុំច្បាប់', off: 'បានផ្ញើសំណើថ្ងៃឈប់', fixout: 'បានផ្ញើសំណើកែម៉ោងចេញ', late: 'បានជូនដំណឹងថានឹងមកយឺត' }[kind];
    return { name: s.name, message: text + (mgr ? ` ទៅ Manager (${mgr.name})${kind === 'off' ? '' : ' រួចបន្តទៅ HR'}` : ' ទៅ HR') };
  },
  cancelDayOff(id, reqId) {
    const r = find(reqId) || fail('រកមិនឃើញសំណើនេះទេ');
    r.status = REJECTED; r.decided = `${now()} · បុគ្គលិកបោះបង់`;
    return r.from;
  },
  getMyReport(id, month) {
    const s = signedIn(id), g = grid(month || ymd().slice(0, 7), s), me = g.staff[0];
    return { month: g.month, workDays: me.workDays, workStart: WORK_START, workEnd: WORK_END, count: me.count, lateMin: me.lateMin,
      days: g.days.map((d, i) => { const e = dayOf(s.id, d.date) || {}; return { date: d.date, dow: d.dow, work: !me.offDays[i], holiday: d.holiday, code: me.codes[i], in: e.in || '', out: e.out || '', late: e.late || 0, early: e.early || 0 }; }) };
  },
  getMyPayslips(id, pin) {
    const s = signedIn(id);
    if (String(pin) !== s.payPin) fail('PIN មិនត្រឹមត្រូវ');
    return Object.values(db.payroll).filter((p) => p.published).sort((a, b) => b.month.localeCompare(a.month))
      .map((p) => ({ ...p.list.find((x) => x.id === s.id), month: p.month })).filter((x) => x.id);
  },
  myTeamRequests(id) {
    const me = signedIn(id), team = db.requests.filter((r) => r.staffId !== me.id && me.access === 'Y' && byId(r.staffId)?.dept === me.dept).map(view);
    return { pending: team.filter((r) => r.status === WAIT_MGR), recent: team.filter((r) => r.manager).slice(0, 10) };
  },
  managerDecide(id, reqId, yes, note) {
    const me = signedIn(id), r = find(reqId), who = `Manager ${me.name} (${me.dept})`;
    if (r?.status !== WAIT_MGR) fail('សំណើនេះមិនមែនរបស់ក្រុមអ្នក ឬបានសម្រេចរួចហើយ');
    r.manager = `${yes ? '✅' : '❌'} ${who} ${now()}${note ? ' - ' + note : ''}`;
    if (yes && r.kind !== OFF) { r.status = WAIT; return 'អនុញ្ញាត (បានបញ្ជូនទៅ HR)'; }
    return decide(r, yes, note, who);
  },
  hrRequests(id) {
    const all = calls.adminRequests();
    return { pending: all.pending.filter((r) => r.status === WAIT && r.staffId !== id), waitingMgr: all.pending.filter((r) => r.status === WAIT_MGR && r.kind !== OFF).length, recent: all.recent.slice(0, 15) };
  },
  hrDecide: (id, reqId, yes, note) => decide(find(reqId), yes, note, 'HR ' + signedIn(id).name),

  // ===== Admin page =====
  adminSignIn(user, pw) {
    const a = db.admins.find((x) => x.username === norm(user));
    if (!a || a.password !== pw) fail('ឈ្មោះអ្នកប្រើ ឬពាក្យសម្ងាត់ មិនត្រឹមត្រូវ');
    if (a.status === 'pending') fail('គណនីនេះកំពុងរង់ចាំ Admin ធំ អនុញ្ញាត');
    if (a.status !== 'active') fail('គណនីនេះត្រូវបានបិទ។ សូមទាក់ទង Admin ធំ');
    a.last = now();
    return { token: a.username };
  },
  adminSignOut: () => true,
  adminCreateUser(t, user, name, pw, role) {
    const username = norm(user);
    if (!/^[a-z0-9._-]{3,30}$/.test(username)) fail('ឈ្មោះអ្នកប្រើ ត្រូវជាអក្សរឡាតាំង ឬលេខ ៣–៣០ តួ (ឧ. dara.hr)');
    if (pw.length < 6) fail('ពាក្យសម្ងាត់ ត្រូវមានយ៉ាងហោចណាស់ ៦ តួ');
    if (db.admins.some((a) => a.username === username)) fail(`ឈ្មោះអ្នកប្រើ "${username}" មានរួចហើយ`);
    db.admins.push({ username, name, password: pw, role, status: 'active', mustChange: true, last: '' });
    audit('បង្កើតគណនី Admin', `@${username} · ${role}`);
    return { username };
  },
  adminLogin(token) {
    const a = db.admins.find((x) => x.username === token) || fail('សូមចូលម្តងទៀត');
    return { company: COMPANY, companyEn: COMPANY_EN, sheetUrl: '', month: ymd().slice(0, 7), today: ymd(), loginPin: db.loginPin,
      user: { username: a.username, name: a.name, role: a.role, mustChange: !!a.mustChange, pendingUsers: a.role === 'owner' ? db.admins.filter((x) => x.status === 'pending').length : 0 } };
  },
  adminSetLoginPin(t, on) { db.loginPin = on; audit(on ? 'បើក PIN បុគ្គលិក' : 'បិទ PIN បុគ្គលិក', ''); return on; },
  adminChangePassword(t, old, pw) {
    const a = db.admins.find((x) => x.username === t);
    if (a.password !== old) fail('ពាក្យសម្ងាត់ចាស់ មិនត្រឹមត្រូវ');
    if (old === pw) fail('ពាក្យសម្ងាត់ថ្មី ដូចចាស់');
    a.password = pw; a.mustChange = false;
    return true;
  },
  adminListUsers: (t) => db.admins.map((a) => ({ username: a.username, name: a.name, role: a.role, status: a.status, last: a.last, me: a.username === t })),
  adminUserAction(t, user, action) {
    const a = db.admins.find((x) => x.username === user) || fail('រកមិនឃើញគណនី ' + user), out = { ok: true };
    if (action === 'approve') a.status = 'active';
    else if (action === 'disable') a.status = 'disabled';
    else if (action === 'delete') db.admins.splice(db.admins.indexOf(a), 1);
    else if (action === 'reset') { a.password = out.tempPassword = `${100000 + Math.floor(Math.random() * 900000)}bm`; a.mustChange = true; }
    else a.role = action;
    audit('គណនី: ' + action, '@' + user);
    return out;
  },
  adminAudit: () => ({ list: db.audit.map((x) => ({ ...x })), backup: `${addDays(ymd(), -1)} 23:10` }),
  adminDay(t, date) {
    const list = active().map((s) => {
      const e = dayOf(s.id, date) || {}, leave = approvedLeave(s.id, date), off = !worksOn(s, date);
      const late = db.requests.find((r) => r.kind === LATE && r.staffId === s.id && r.from === date);
      return { id: s.id, name: s.name, role: s.role, phone: s.phone, photo: '', map: e.in ? 'https://maps.google.com/?q=11.532968,104.993419' : '', dist: e.in ? 12 + (toMin(e.in) % 60) : '',
        state: e.in ? (e.late ? 'late' : 'present') : leave ? 'leave' : off ? 'off' : 'absent', inTime: e.in || '', inStatus: e.inStatus || '', outTime: e.out || '', outStatus: e.outStatus || '',
        leave: leave ? leave.type + ({ AM: ' (ព្រឹក)', PM: ' (ល្ងាច)' }[leave.time] || '') : '', lateNote: late ? `${late.time} - ${late.reason} (${late.status})` : '', edited: e.edit || '' };
    });
    return { date, workDay: !HOLIDAYS[date], holiday: HOLIDAYS[date] || '', list };
  },
  adminEditAttendance(t, date, id, i, o, excuse, note) {
    if (o && !i) fail('សូមដាក់ម៉ោងចូលផង');
    if (i && o && o <= i) fail('ម៉ោងចេញត្រូវនៅក្រោយម៉ោងចូល');
    const key = `${id}|${date}`, was = db.log[key] || {};
    if (i) db.log[key] = { in: i, out: o, excuse, edit: `HR កែ ${now()}${note ? ': ' + note : ''}` }; else delete db.log[key];
    audit('កែវត្តមាន', `${byId(id).name} (${id}) · ${date} · ${was.in || 'គ្មាន'}-${was.out || 'គ្មាន'} → ${i || '--'}-${o || '--'}`);
    const e = dayOf(id, date) || {};
    return { inStatus: e.inStatus || '', outStatus: e.outStatus || '' };
  },
  adminRequests() {
    const all = db.requests.map((r) => {
      const o = view(r), b = r.kind === LEAVE && r.status.startsWith(WAIT) && balances(byId(r.staffId)).find((x) => x.type === r.type);
      if (b && b.quota !== null) o.balance = { left: b.left, quota: b.quota, type: r.type === ANNUAL ? undefined : r.type };
      return o;
    });
    return { pending: all.filter((r) => r.status.startsWith(WAIT)), recent: all.filter((r) => !r.status.startsWith(WAIT)).slice(0, 40) };
  },
  adminDecide(t, id, yes, note) {
    const r = find(id), res = decide(r, yes, note, 'Admin');
    audit(yes ? 'អនុញ្ញាតសំណើ' : 'មិនអនុញ្ញាតសំណើ', `${r.name} (${r.staffId}) · ${r.kind} · ${r.from}`);
    return res;
  },
  adminWeekOffs() {
    const from = weekStart(ymd());
    return { max: db.offMax, staff: active().filter(isFlex).map((s) => ({ id: s.id, name: s.name, dept: s.dept })),
      list: db.requests.filter((r) => r.kind === OFF && r.status !== REJECTED && r.from >= from).sort((a, b) => a.from.localeCompare(b.from))
        .map((r) => ({ id: r.id, staffId: r.staffId, name: r.name, dept: byId(r.staffId)?.dept || '', date: r.from, status: r.status, by: r.status === APPROVED ? r.manager.replace(/^✅ /, '') || r.decided : '' })) };
  },
  adminSetWeekOff(t, id, date) {
    const s = byId(id);
    db.requests = db.requests.filter((r) => !(r.kind === OFF && r.staffId === id && weekStart(r.from) === weekStart(date)));
    db.requests.unshift({ id: 'R' + nextId++, sent: now(), staffId: id, name: s.name, kind: OFF, type: '', from: date, to: date, days: '', time: '', reason: 'Admin កំណត់', status: APPROVED, decided: `${now()} · Admin`, manager: '', photo: '' });
    return { name: s.name, date };
  },
  adminRemoveWeekOff(t, id) { db.requests = db.requests.filter((r) => r.id !== id); return true; },
  adminSetOffMax(t, n) {
    if (!(n >= 0 && n <= 200 && Number.isInteger(n))) fail('សូមដាក់ចំនួនពី 0 ដល់ 200');
    return (db.offMax = n);
  },
  adminOffices: () => db.offices.map((o) => ({ ...o })),
  adminSaveOffice(t, o, old) {
    if (!String(o.name).trim()) fail('សូមដាក់ឈ្មោះគម្រោង');
    if (db.offices.some((x) => norm(x.name) === norm(o.name) && x.name !== old)) fail(`មានគម្រោងឈ្មោះ ${o.name} រួចហើយ`);
    const row = { name: o.name.trim(), lat: o.lat, lng: o.lng, radius: Number(o.radius) || 200 }, at = db.offices.findIndex((x) => x.name === old);
    if (at >= 0) db.offices[at] = row; else db.offices.push(row);
    audit('រក្សាទុកគម្រោង', `${row.name} · ${row.lat}, ${row.lng} · ${row.radius}m`);
    return calls.adminOffices();
  },
  adminDeleteOffice(t, name) { db.offices = db.offices.filter((o) => o.name !== name); audit('លុបគម្រោង', name); return calls.adminOffices(); },
  adminStaffList: () => db.staff.map((s) => ({ ...s, onProbation: onProbation(s), left: balances(s)[0].left })),
  adminSaveStaff(t, f, oldId) {
    const id = String(f.id || '').trim().toUpperCase(), name = String(f.name || '').trim();
    if (!id) fail('សូមបញ្ចូល Staff ID');
    if (!name) fail('សូមបញ្ចូលឈ្មោះ');
    if (db.staff.some((s) => s.id === id && s.id !== oldId)) fail(`Staff ID "${id}" មានរួចហើយ`);
    if (f.payPin && !/^\d{4,6}$/.test(f.payPin)) fail('PIN ត្រូវជាលេខ 4-6 ខ្ទង់');
    const old = db.staff.find((s) => s.id === oldId), wasAdmin = old?.access === 'ADMIN';
    const row = { ...(old || { photo: '' }), ...f, id, name, payPin: f.payPin || String(1000 + Math.floor(Math.random() * 9000)) };
    if (old) Object.assign(old, row); else db.staff.push(row);
    audit(old ? 'កែបុគ្គលិក' : 'បន្ថែមបុគ្គលិក', `${name} (${id})`);
    const out = { id, name, added: !old, payPin: row.payPin, adminUser: '', adminPw: '' };
    if (f.access === 'ADMIN' && !wasAdmin) {
      out.adminUser = id.toLowerCase(); out.adminPw = `${100000 + Math.floor(Math.random() * 900000)}bm`;
      db.admins.push({ username: out.adminUser, name, password: out.adminPw, role: 'admin', status: 'active', last: '', mustChange: true });
    }
    return out;
  },
  adminMonth: (t, month) => ({ month, workDays: monthDays(month).filter((d) => !HOLIDAYS[d] && d <= ymd()).length, rows: monthRows(month),
    header: ['Staff ID', 'ឈ្មោះ', 'តួនាទី', 'ថ្ងៃធ្វើការ', 'មកធ្វើការ', 'អវត្តមាន (គ្មានច្បាប់)', 'មកយឺត (ដង)', 'យឺតសរុប (នាទី)', 'ចេញមុន (ដង)', 'ភ្លេច Check-out', 'ច្បាប់ (ថ្ងៃ)', 'ច្បាប់ឈឺ (ថ្ងៃ)', 'ច្បាប់ប្រចាំឆ្នាំនៅសល់', 'ច្បាប់គ្មានប្រាក់ឈ្នួល (ថ្ងៃ)'] }),
  adminAttendanceGrid: (t, month) => grid(month),
  adminSaveMonth: () => fail('ទិន្នន័យគំរូ៖ មិនទាន់ភ្ជាប់ Google Sheet ទេ'),
  adminSaveXlsx: () => fail('ទិន្នន័យគំរូ៖ មិនទាន់ភ្ជាប់ Google Drive ទេ'),
  adminPayroll: (t, month, rate, typed) => payroll(month, rate, typed),
  adminSavePayroll(t, month, rate, typed, publish) {
    db.payroll[month] = { ...payroll(month, rate, typed), published: publish };
    audit(publish ? 'ចេញ Payslip' : 'រក្សាទុក Payroll (ព្រាង)', 'ខែ ' + month);
    return structuredClone(db.payroll[month]);
  },
};

/** Same shape as google.script.run: name, arguments, then a result or an error with Khmer text. */
export function sampleCall(name, args) {
  return new Promise((resolve, reject) => {
    setTimeout(() => {
      try { resolve(JSON.parse(JSON.stringify(calls[name](...args) ?? null))); } catch (e) { reject(e); }
    }, 120);
  });
}
