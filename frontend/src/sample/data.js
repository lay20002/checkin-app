/** Invented staff. No real person, phone number or salary is in this file. S001 to S004 match the Java sample. */
import { addDays, dow, pad, ymd } from '../shared/dates.js';

const today = ymd();
const person = (id, name, gender, dept, role, branch, salary, joinDate, more = {}) => ({
  id, name, gender: gender === 'M' ? 'ប្រុស / M' : 'ស្រី / F', dept, role, branch, salary: String(salary), joinDate,
  email: '', al: '18', phone: `012 000 ${id.slice(1)}`, probationEnd: '', photo: '', birthday: `199${id.slice(3)}-0${1 + (Number(id.slice(1)) % 9)}-15`,
  payPin: '1234', marital: 'នៅលីវ / Single', idCard: '', nssfNo: '', status: 'Active', idPhoto: '', nssfPhoto: '', access: '', ...more,
});
export const STAFF = [
  person('S001', 'សុខ ដារ៉ា', 'M', 'Accounting', 'Accountant', 'MK5', 450, '2023-03-01'),
  person('S002', 'ចាន់ សុភា', 'F', 'Sales', 'Sales Executive', '', 380, '2024-06-10'),
  person('S003', 'គឹម លីណា', 'F', 'HR', 'HR Officer', 'MK5', 520, '2022-01-17', { access: 'HR' }),
  person('S004', 'ហេង វិសាល', 'M', 'IT', 'IT Support', 'MK5', 400, '2023-09-04', { status: 'Inactive' }),
  person('S005', 'លឹម សុជាតា', 'F', 'Sales', 'Sales Manager', 'MK5', 750, '2021-05-03', { access: 'Y' }),
  person('S006', 'ជា សុវណ្ណ', 'M', 'Engineering', 'Site Engineer', 'MK6', 600, '2022-08-15'),
  person('S007', 'ប៊ុន ស្រីពៅ', 'F', 'Accounting', 'Cashier', 'MK5', 320, addDays(today, -40), { probationEnd: addDays(today, 50) }),
  person('S008', 'ម៉ៅ សំណាង', 'M', 'Sales', 'Sales Executive', 'MK6', 380, '2024-02-12'),
  person('S009', 'ទេព រតនា', 'M', 'Accounting', 'Accounting Manager', 'MK5', 800, '2020-11-02', { access: 'Y' }),
  person('S010', 'នួន ចិន្តា', 'F', 'QS', 'Quantity Surveyor', 'MK6', 550, '2025-01-06'),
];
export const ADMINS = [
  { username: 'admin', name: 'Admin', password: 'sample1', role: 'owner', status: 'active', last: `${today} 08:05` },
  { username: 'lina.hr', name: 'គឹម លីណា', password: 'sample1', role: 'admin', status: 'active', last: `${addDays(today, -1)} 16:40` },
  { username: 'new.user', name: 'អ៊ុក ធារ៉ា', password: 'sample1', role: 'admin', status: 'pending', last: '' },
];

/** Two months of attendance: mostly on time, some late, a few forgotten check-outs. The same every time. */
export function makeLog(staff, holidays) {
  const log = {};
  for (let i = 62; i >= 0; i--) {
    const d = addDays(today, -i);
    if (holidays[d]) continue;
    staff.forEach((s, k) => {
      const n = (i * 7 + k * 13) % 29, flex = /Sales|Engineering|QS/.test(s.dept);
      if (s.status === 'Inactive' || d < s.joinDate || (dow(d) === 0 && !flex)) return;
      if (i > 0 ? n === 5 : k === 0 || k === 7) return;                         // absent, or not here yet today
      const late = n === 11 || n === 23 || (i === 0 && k === 5);
      const start = late ? 8 * 60 + 47 + (n % 20) : 8 * 60 + 8 + ((n * 5) % 30), end = n === 17 ? 16 * 60 + 30 : 17 * 60 + 1 + ((n * 3) % 25);
      const hm = (m) => `${pad(Math.floor(m / 60))}:${pad(m % 60)}`;
      const forgot = i > 0 && (n === 19 || (k === 0 && i === 3));
      log[`${s.id}|${d}`] = { in: hm(start), ...(i > 0 && !forgot ? { out: hm(end) } : {}) };
    });
  }
  return log;
}

export function makeRequests() {
  const AL = 'ច្បាប់ឈប់សម្រាកប្រចាំឆ្នាំ', SL = 'ច្បាប់ឈឺ', ok = 'អនុញ្ញាត', no = 'មិនអនុញ្ញាត', wait = 'រង់ចាំ', mgr = 'រង់ចាំ Manager';
  const name = Object.fromEntries(STAFF.map((s) => [s.id, s.name]));
  const day = (n) => addDays(today, n);
  const r = (n, sent, staffId, kind, type, from, to, days, time, reason, status, decided = '', manager = '') =>
    ({ id: `R${pad(n)}`, sent: `${day(sent)} 09:20`, staffId, name: name[staffId], kind, type, from: day(from), to: day(to), days, time, reason, status, decided, manager, photo: '' });
  const hr = (n) => `${day(n)} 14:05 · HR គឹម លីណា`;
  return [
    r(20, 0, 'S001', 'សុំច្បាប់', AL, 9, 10, 2, '', 'ទៅលេងស្រុកកំណើត', mgr),
    r(19, 0, 'S008', 'ថ្ងៃឈប់', '', 6, 6, '', '', 'ថ្ងៃឈប់ប្រចាំសប្តាហ៍', mgr),
    r(18, 0, 'S007', 'មកយឺត', '', 1, 1, '', '09:15', 'ទៅពេទ្យ', mgr),
    r(17, 0, 'S002', 'សុំច្បាប់', SL, 2, 2, 0.5, 'AM', 'ឈឺក្បាល', mgr),
    r(16, -1, 'S006', 'សុំច្បាប់', AL, 15, 17, 3, '', 'រៀបចំផ្ទះ', wait),
    r(15, -1, 'S010', 'ភ្លេចចេញ', '', -1, -1, '', '17:10', 'ភ្លេច Check-out', wait),
    r(14, -1, 'S009', 'មកយឺត', '', 1, 1, '', '10:00', 'ប្រជុំខាងក្រៅ', wait),
    r(13, -1, 'S002', 'ថ្ងៃឈប់', '', 4, 4, '', '', 'ថ្ងៃឈប់ប្រចាំសប្តាហ៍', ok, `${day(-1)} 15:30 · Manager`, `✅ Manager លឹម សុជាតា (Sales) ${day(-1)} 15:30`),
    r(12, -2, 'S010', 'សុំច្បាប់', AL, 0, 0, 1, '', 'កិច្ចការគ្រួសារ', ok, hr(-1)),
    r(11, -3, 'S001', 'មកយឺត', '', -2, -2, '', '09:00', 'ស្ទះចរាចរណ៍', ok, hr(-2), `✅ Manager ទេព រតនា (Accounting) ${day(-3)} 10:00`),
    r(10, -6, 'S001', 'សុំច្បាប់', SL, -5, -5, 1, '', 'ឈឺក្តៅខ្លួន', ok, hr(-5), `✅ Manager ទេព រតនា (Accounting) ${day(-6)} 10:00`),
    r(9, -12, 'S001', 'សុំច្បាប់', AL, -10, -9, 2, '', 'ទៅលេងស្រុកកំណើត', no, hr(-11), `✅ Manager ទេព រតនា (Accounting) ${day(-12)} 10:00`),
    r(8, -33, 'S001', 'សុំច្បាប់', AL, -31, -30, 2, '', 'បុណ្យគ្រួសារ', ok, hr(-32), `✅ Manager ទេព រតនា (Accounting) ${day(-33)} 10:00`),
    r(7, -20, 'S006', 'សុំច្បាប់', AL, -18, -18, 1, '', 'កិច្ចការផ្ទាល់ខ្លួន', ok, hr(-19)),
  ];
}
