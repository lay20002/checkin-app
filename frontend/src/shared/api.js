/**
 * Every call to a server goes through here. In the old app this was google.script.run.
 *
 *   const data = await call('getMyData', token);
 *
 * The names are the same as in Code.gs. With VITE_BACKEND=java each one goes to a Spring Boot address.
 * With VITE_BACKEND=sample they use the invented data in src/sample, and nothing is saved.
 */
import { BACKEND } from './config.js';
import { sampleCall } from '../sample/server.js';

async function send(method, path, body, token) {
  let res;
  try {
    res = await fetch('/api' + path, {
      method,
      headers: { ...(body !== undefined && { 'Content-Type': 'application/json' }), ...(token && { Authorization: 'Bearer ' + token }) },
      body: body === undefined ? undefined : JSON.stringify(body),
      signal: AbortSignal.timeout(30000),
    });
  } catch {
    throw new Error('ភ្ជាប់ទៅ server មិនបាន។ សូមពិនិត្យ Internet ហើយសាកម្តងទៀត');
  }
  const data = await res.json().catch(() => null);
  if (!res.ok || data === null) throw Object.assign(new Error(data?.message || 'Server មានបញ្ហា សូមសាកម្តងទៀត'), { status: res.status });
  return data;
}
const post = (path, body, token) => send('POST', path, body, token);
const get = (path, token) => send('GET', path, undefined, token);
const q = encodeURIComponent;
const message = (answer) => answer.message;

const java = {
  // ===== Staff page: every call carries the token from staffSignIn =====
  staffSignIn: (staffId, pin) => post('/staff/sign-in', { staffId, pin }),
  staffSignOut: (token) => post('/staff/sign-out', { token }),
  getMyData: (token) => post('/staff/my-data', { token }),
  record: (token, type, lat, lng) => post(type === 'in' ? '/staff/check-in' : '/staff/check-out', { token, lat, lng }),
  submitRequest: (token, kind, form) => post('/staff/requests', { token, kind, form }),
  cancelDayOff: (token, requestId) => post('/staff/days-off/cancel', { token, requestId }),
  getMyReport: (token, month) => post('/staff/report', { token, month }),
  getMyPayslips: (staffId, pin) => post('/staff/payslips', { staffId, pin }), // asks for the PIN again
  myTeamRequests: (token) => post('/staff/team', { token }),
  managerDecide: (token, requestId, approve, note) => post('/staff/team/decide', { token, requestId, approve, note }).then(message),
  hrRequests: (token) => post('/staff/hr', { token }),
  hrDecide: (token, requestId, approve, note) => post('/staff/hr/decide', { token, requestId, approve, note }).then(message),

  // ===== Admin page: every call carries the session from adminSignIn =====
  adminSignIn: (username, password) => post('/admin/sign-in', { username, password }),
  adminSignOut: (t) => post('/admin/sign-out', {}, t),
  adminLogin: (t) => get('/admin/info', t),
  adminChangePassword: (t, oldPassword, newPassword) => post('/admin/password', { oldPassword, newPassword }, t),
  adminListUsers: (t) => get('/admin/users', t),
  adminCreateUser: (t, username, name, password, role) => post('/admin/users', { username, name, password, role }, t),
  adminUserAction: (t, username, action) => post(`/admin/users/${q(username)}/action`, { action }, t),
  adminAudit: (t) => get('/admin/log', t),
  adminDay: (t, date) => get('/admin/day?date=' + q(date), t),
  adminEditAttendance: (t, date, staffId, from, to, excuse, note) => post('/admin/attendance', { date, staffId, in: from, out: to, excuse, note }, t),
  adminRequests: (t) => get('/admin/requests', t),
  adminDecide: (t, id, approve, note) => post(`/admin/requests/${q(id)}/decide`, { approve, note }, t).then(message),
  adminWeekOffs: (t) => get('/admin/days-off', t),
  adminSetWeekOff: (t, staffId, date) => post('/admin/days-off', { staffId, date }, t),
  adminRemoveWeekOff: (t, id) => send('DELETE', '/admin/days-off/' + q(id), undefined, t),
  adminSetOffMax: (t, value) => send('PUT', '/admin/days-off/max', { value }, t).then((r) => r.value),
  adminSetLoginPin: (t, on) => send('PUT', '/admin/login-pin', { on }, t).then((r) => r.on),
  adminMonth: (t, month) => get('/admin/month?month=' + q(month), t),
  adminAttendanceGrid: (t, month) => get('/admin/month-table?month=' + q(month), t),
  adminStaffList: (t) => get('/admin/staff', t),
  adminSaveStaff: (t, staff, oldId) => post('/admin/staff', { staff, oldId }, t),
  adminPayroll: (t, month, rate, inputs) => post(`/admin/payroll/${q(month)}/calculate`, { rate, inputs }, t),
  adminSavePayroll: (t, month, rate, inputs, publish) => send('PUT', '/admin/payroll/' + q(month), { rate, inputs, publish }, t),
  adminOffices: (t) => get('/admin/offices', t),
  adminSaveOffice: (t, office, oldName) => post('/admin/offices', { ...office, oldName }, t),
  adminDeleteOffice: (t, name) => send('DELETE', '/admin/offices?name=' + q(name), undefined, t),
};

export const call = (name, ...args) => (BACKEND === 'java' ? java[name](...args) : sampleCall(name, args));
