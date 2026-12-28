/**
 * The three Excel reports: attendance, payroll and staff list.
 * ExcelJS is large, so it is only loaded when someone asks for a file.
 */
import { shallowRef } from 'vue';
import { COMPANY, COMPANY_EN, LOGO } from '../shared/config.js';
import { ymd } from '../shared/dates.js';
import { hm, inHours } from '../shared/format.js';
import { toast } from '../shared/toast.js';
import { api, s } from './store.js';

export const excelFile = shallowRef(null); // { name, bytes, url } while the download box is open
let logo = '';

function toBase64(bytes) {
  let text = '';
  for (let i = 0; i < bytes.length; i += 32768) text += String.fromCharCode(...bytes.subarray(i, i + 32768));
  return btoa(text);
}
export const excelBase64 = () => toBase64(excelFile.value.bytes);
export function closeExcel() {
  if (excelFile.value) URL.revokeObjectURL(excelFile.value.url);
  excelFile.value = null;
}
async function make(name, build) {
  toast('កំពុងរៀបចំ Excel...', 'info', true);
  try {
    const { default: ExcelJS } = await import('exceljs');
    logo ||= await fetch(LOGO).then((r) => r.arrayBuffer()).then((b) => toBase64(new Uint8Array(b))).catch(() => '');
    const wb = new ExcelJS.Workbook();
    build(wb);
    const bytes = new Uint8Array(await wb.xlsx.writeBuffer());
    closeExcel();
    excelFile.value = { name, bytes, url: URL.createObjectURL(new Blob([bytes], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' })) };
    toast('✔ Excel រួចរាល់ — ចុចប៊ូតុងទាញយក', 'ok');
  } catch (e) {
    console.error(e);
    toast('មិនអាចបង្កើត Excel: ' + e.message, 'err');
  }
}
const today = () => ymd(new Date());

const XL = { navy: 'FF1F3864', gold: 'FFB08A1E', font: 'Khmer OS Battambang', thin: { style: 'thin', color: { argb: 'FFBFBFBF' } } };
const CODE_STYLE = { P: ['FFC6EFCE', 'FF006100'], A: ['FFFFC7CE', 'FF9C0006'], H: ['FFBDD7EE', 'FF1F4E78'], LT: ['FFF8CBAD', 'FF833C0B'], NS: ['FFF8CBAD', 'FF833C0B'],
  AL: ['FFFFEB9C', 'FF9C5700'], SL: ['FFFFEB9C', 'FF9C5700'], ML: ['FFFFEB9C', 'FF9C5700'], WL: ['FFFFEB9C', 'FF9C5700'], SP: ['FFFFEB9C', 'FF9C5700'], UL: ['FFFFEB9C', 'FF9C5700'], 'AL+': ['FFFFEB9C', 'FF9C5700'] };
const KH_MONTH = ['មករា', 'កុម្ភៈ', 'មីនា', 'មេសា', 'ឧសភា', 'មិថុនា', 'កក្កដា', 'សីហា', 'កញ្ញា', 'តុលា', 'វិច្ឆិកា', 'ធ្នូ'];
const KH_DOW = ['អា', 'ច', 'អ', 'ពុ', 'ព្រ', 'សុ', 'ស'];
function monthName(m) { return KH_MONTH[Number(m.slice(5, 7)) - 1] + ' ' + m.slice(0, 4); }
function xlCell(c, v, o) {
  o = o || {};
  c.value = v;
  c.font = { name: XL.font, size: o.size || 10, bold: !!o.bold, color: { argb: o.color || 'FF000000' } };
  c.alignment = { vertical: 'middle', horizontal: o.align || 'center', wrapText: o.wrap !== false };
  if (o.fill) c.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: o.fill } };
  if (o.border !== false) c.border = { top: XL.thin, left: XL.thin, bottom: XL.thin, right: XL.thin };
  if (o.fmt) c.numFmt = o.fmt;
  return c;
}
/** Logo, company name and title at the top of a sheet. Gives back the row where the table starts. */
function xlHeader(wb, ws, ncol, title, info) {
  if (logo) ws.addImage(wb.addImage({ base64: logo, extension: 'png' }), { tl: { col: 0.15, row: 0.1 }, ext: { width: 62, height: 72 } });
  ws.getRow(1).height = 32; ws.getRow(2).height = 24; ws.getRow(3).height = 26; ws.getRow(4).height = 20;
  const L = ws.getColumn(ncol).letter;
  ws.mergeCells('C1:' + L + '1'); xlCell(ws.getCell('C1'), info.company, { size: 16, bold: true, color: XL.navy, align: 'left', border: false });
  ws.mergeCells('C2:' + L + '2'); xlCell(ws.getCell('C2'), (info.companyEn || '').toUpperCase(), { size: 10, bold: true, color: XL.gold, align: 'left', border: false });
  ws.mergeCells('A3:' + L + '3'); xlCell(ws.getCell('A3'), title, { size: 14, bold: true, color: XL.navy, border: false });
  ws.mergeCells('A4:' + L + '4'); xlCell(ws.getCell('A4'), info.sub, { size: 10, color: 'FF595959', border: false });
  return 6;
}
function xlHeadRow(ws, r, heads, h) {
  heads.forEach((t, i) => { xlCell(ws.getRow(r).getCell(i + 1), t, { bold: true, color: 'FFFFFFFF', fill: XL.navy }); });
  ws.getRow(r).height = h || 34;
}
function xlNotes(ws, r, lines, ncol) {
  const L = ws.getColumn(Math.min(ncol, 20)).letter;
  xlCell(ws.getCell('A' + r), '📌 ការពន្យល់ / Notes', { bold: true, color: XL.navy, align: 'left', border: false }); ws.mergeCells('A' + r + ':' + L + r);
  lines.forEach((t, i) => {
    const rr = r + 1 + i; ws.mergeCells('A' + rr + ':' + L + rr);
    xlCell(ws.getCell('A' + rr), '• ' + t, { align: 'left', border: false, wrap: false });
  });
  return r + lines.length + 2;
}
function xlSign(ws, r, ncol) {
  const parts = [['រៀបចំដោយ', 'Prepared by'], ['ពិនិត្យដោយ', 'Checked by'], ['អនុម័តដោយ', 'Approved by']];
  const w = Math.max(3, Math.floor(ncol / 3));
  parts.forEach((p, i) => {
    const c1 = ws.getColumn(i * w + 1).letter, c2 = ws.getColumn(Math.min(ncol, i * w + w)).letter;
    ws.mergeCells(c1 + r + ':' + c2 + r); xlCell(ws.getCell(c1 + r), p[0] + ' / ' + p[1], { bold: true, border: false });
    ws.mergeCells(c1 + (r + 4) + ':' + c2 + (r + 4)); xlCell(ws.getCell(c1 + (r + 4)), '..................................', { border: false, color: 'FF808080' });
    ws.mergeCells(c1 + (r + 5) + ':' + c2 + (r + 5)); xlCell(ws.getCell(c1 + (r + 5)), 'ឈ្មោះ / Name: ....................', { border: false, color: 'FF595959' });
  });
}
/** 1. Monthly attendance: the grid and the scan log. */
export async function exportAttendance(month) {
  toast('កំពុងរៀបចំ Excel...', 'info', true);
  const g = await api('adminAttendanceGrid', month);
  if (g) await make('Attendance_' + g.month + '.xlsx', (wb) => buildAttendance(wb, g));
}
function buildAttendance(wb, g) {
  wb.creator = g.company;
  const SUM = ['P', 'A', 'H', 'LT', 'NS', 'AL', 'SL', 'ML', 'WL', 'SP', 'UL'];
  const nd = g.days.length, first = 5, ncol = 4 + nd + SUM.length + 3;
  const ws = wb.addWorksheet('វត្តមាន Attendance', { views: [{ state: 'frozen', xSplit: 4, ySplit: 7 }], pageSetup: { orientation: 'landscape', fitToPage: true, fitToWidth: 1, fitToHeight: 0, paperSize: 9 } });
  const r = xlHeader(wb, ws, ncol, 'បញ្ជីវត្តមានបុគ្គលិក ខែ ' + monthName(g.month) + ' / Employee Attendance List',
    { company: g.company, companyEn: g.companyEn, sub: 'ថ្ងៃធ្វើការ / Working days: ' + g.workDays + ' ថ្ងៃ  ·  ម៉ោងធ្វើការ ' + g.workStart + ' – ' + g.workEnd + '  ·  អនុគ្រោះ ' + g.grace + ' នាទី  ·  ចេញរបាយការណ៍ ' + today() });
  // Weekday names above the day numbers
  let heads = ['ល.រ\nNo.', 'អត្តលេខ\nEmp. ID', 'ឈ្មោះ\nName', 'ផ្នែក\nDept.'];
  ['', '', '', ''].forEach((t, i) => { xlCell(ws.getRow(r).getCell(i + 1), '', { border: false }); });
  g.days.forEach((d, i) => {
    xlCell(ws.getRow(r).getCell(first + i), KH_DOW[d.dow], { size: 8, color: 'FF595959', fill: d.work ? null : 'FFE7E6E6' });
    heads.push(String(Number(d.date.slice(8))));
  });
  ws.mergeCells(r, first + nd, r, ncol); xlCell(ws.getRow(r).getCell(first + nd), 'សរុប / Summary', { bold: true, color: XL.navy, fill: 'FFD9E1F2' });
  heads = heads.concat(['P', 'A', 'H', 'យឺត\nLT', 'មិនស្កេន\nNS', 'AL', 'SL', 'ML', 'WL', 'SP', 'UL', 'ច្បាប់សរុប\nTotal Leave', 'ចំនួនដងវត្តមាន\nAttend.', 'យឺតសរុប\nTotal late']);
  xlHeadRow(ws, r + 1, heads, 44);
  g.days.forEach((d, i) => { if (!d.work) ws.getRow(r + 1).getCell(first + i).fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FF7F7F7F' } }; });
  let row = r + 2, daily = g.days.map(() => 0);
  g.staff.forEach((s, k) => {
    const R = ws.getRow(row), zebra = k % 2 ? 'FFF7F9FC' : null;
    xlCell(R.getCell(1), k + 1, { fill: zebra }); xlCell(R.getCell(2), s.id, { fill: zebra });
    xlCell(R.getCell(3), s.name, { align: 'left', fill: zebra }); xlCell(R.getCell(4), s.dept, { align: 'left', fill: zebra, size: 9 });
    s.codes.forEach((cd, i) => {
      const st = CODE_STYLE[cd], d = g.days[i];
      xlCell(R.getCell(first + i), cd, { size: 8, bold: !!st, color: st ? st[1] : 'FF000000', fill: st ? st[0] : (d.work ? zebra : 'FFE7E6E6') });
      if (cd === 'P' || cd === 'LT' || cd === 'NS' || cd === 'H') daily[i]++;
    });
    const c = s.count, leave = c.AL + c.SL + c.ML + c.WL + c.SP + c.UL + c['AL+'], col = first + nd;
    // Totals are formulas: change a day code in Excel and the total follows
    const days = nd ? ws.getColumn(first).letter + row + ':' + ws.getColumn(first + nd - 1).letter + row : '';
    const cnt = (code) => 'COUNTIF(' + days + ',"' + code + '")';
    const at = (j) => ws.getColumn(col + j).letter + row;
    SUM.forEach((k2, j) => { xlCell(R.getCell(col + j), { formula: cnt(k2), result: c[k2] || 0 }, { fill: 'FFF2F2F2', bold: true, color: (k2 === 'A' || k2 === 'LT' || k2 === 'NS') && c[k2] ? 'FFC00000' : 'FF000000' }); });
    xlCell(R.getCell(col + SUM.length), { formula: 'SUM(' + at(5) + ':' + at(10) + ')+' + cnt('AL+'), result: leave }, { fill: 'FFF2F2F2', bold: true });
    xlCell(R.getCell(col + SUM.length + 1), { formula: at(0) + '+' + at(3) + '+' + at(4) + '+' + at(2), result: c.P + c.LT + c.NS + c.H }, { fill: 'FFF2F2F2', bold: true });
    xlCell(R.getCell(col + SUM.length + 2), hm(s.lateMin), { fill: 'FFF2F2F2', bold: true, color: s.lateMin ? 'FFC00000' : 'FF000000' });
    R.height = 20; row++;
  });
  const T = ws.getRow(row); ws.mergeCells(row, 1, row, 4);
  xlCell(T.getCell(1), 'សរុបមកធ្វើការប្រចាំថ្ងៃ / Daily present', { bold: true, color: XL.navy, fill: 'FFD9E1F2' });
  daily.forEach((n, i) => {
    const L = ws.getColumn(first + i).letter, rng = L + (r + 2) + ':' + L + (row - 1);
    const f = ['P', 'LT', 'NS', 'H'].map((k2) => 'COUNTIF(' + rng + ',"' + k2 + '")').join('+');
    xlCell(T.getCell(first + i), g.days[i].work ? (g.staff.length ? { formula: f, result: n } : n) : '', { bold: true, size: 8, fill: 'FFD9E1F2' }); });
  wb.calcProperties.fullCalcOnLoad = true;
  T.height = 22;
  ws.getColumn(1).width = 5; ws.getColumn(2).width = 13; ws.getColumn(3).width = 24; ws.getColumn(4).width = 16;
  for (let i = 0; i < nd; i++) ws.getColumn(first + i).width = 4.2;
  for (let j = 0; j < SUM.length; j++) ws.getColumn(first + nd + j).width = 5.2;
  ws.getColumn(ncol - 2).width = 10; ws.getColumn(ncol - 1).width = 11; ws.getColumn(ncol).width = 9;
  const nr = xlNotes(ws, row + 2, [
    'P = មកធ្វើការ (Present)  ·  A = អវត្តមាន គ្មានច្បាប់ (Absent)  ·  H = ច្បាប់កន្លះថ្ងៃ (Half day)',
    'LT = មកយឺត លើស ' + g.grace + ' នាទីក្រោយម៉ោង ' + g.workStart + ' (Late)  ·  NS = ស្កេនមិនគ្រប់ ចូល ឬចេញ (No scan)',
    'AL = ច្បាប់ប្រចាំឆ្នាំ · SL = ច្បាប់ឈឺ · ML = លំហែមាតុភាព · WL = រៀបអាពាហ៍ពិពាហ៍ · SP = ពិសេស · UL = គ្មានប្រាក់ឈ្នួល · AL+ = ច្បាប់ផ្សេងៗ',
    'ក្រឡាពណ៌ប្រផេះ = ថ្ងៃឈប់សម្រាក (ចុងសប្តាហ៍ ឬថ្ងៃបុណ្យជាតិ)  ·  ទិន្នន័យទាញពីប្រព័ន្ធ Check-in ដោយស្វ័យប្រវត្តិ'], ncol);
  xlSign(ws, nr, Math.min(ncol, 24));
  // Scan Log
  const ws2 = wb.addWorksheet('ម៉ោងស្កេន Scan Log', { views: [{ state: 'frozen', ySplit: 6 }] });
  const r2 = xlHeader(wb, ws2, 9, 'ម៉ោងស្កេន ខែ ' + monthName(g.month) + ' / Scan Log',
    { company: g.company, companyEn: g.companyEn, sub: 'ម៉ោងចូល ' + g.workStart + ' · អនុគ្រោះ ' + g.grace + ' នាទី · ម៉ោងចេញ ' + g.workEnd });
  xlHeadRow(ws2, r2, ['កាលបរិច្ឆេទ\nDate', 'អត្តលេខ\nEmp. ID', 'ឈ្មោះ\nName', 'ម៉ោងចូល\nTime In', 'ម៉ោងចេញ\nTime Out', 'ស្ថានភាព\nStatus', 'យឺត\nLate', 'ចេញមុន\nEarly', 'កំណត់សម្គាល់ HR\nHR note']);
  g.scan.forEach((e, k) => {
    const R = ws2.getRow(r2 + 1 + k), z = k % 2 ? 'FFF7F9FC' : null, late = e.late > 0;
    [e.date, e.id, e.name, e['in'] || '', e.out || '', inHours(e.inStatus), hm(e.late), hm(e.early), e.edit || ''].forEach((v, i) => {
      xlCell(R.getCell(i + 1), v, { align: i === 2 || i === 8 ? 'left' : 'center', fill: i === 5 && late ? 'FFF8CBAD' : z, color: i === 5 && late ? 'FF833C0B' : 'FF000000' });
    });
  });
  [13, 13, 24, 10, 10, 18, 9, 10, 34].forEach((w, i) => { ws2.getColumn(i + 1).width = w; });
}

/** 2. Payroll, with working formulas. */
export const exportPayroll = (p) => make('Payroll_' + p.month + '.xlsx', (wb) => buildPayroll(wb, p));
function buildPayroll(wb, p) {
  let heads = ['ល.រ\nNo.', 'អត្តលេខ\nEmp. ID', 'ឈ្មោះ\nName', 'តួនាទី\nPosition', 'ប្រាក់ខែគោល\nBase ($)', 'អវត្តមាន\nAbsent (d)', 'យឺត\nLate',
    'ប្រាក់កាត់\nDeduction ($)', 'ឧបត្ថម្ភ\nAllowance ($)', 'រង្វាន់/OT\nBonus ($)', 'ប្រាក់ខែទី១៣\n13th month ($)', 'ប្រាក់ខែសរុប\nGross ($)', 'ប.ស.ស\nNSSF ($)', 'ពន្ធលើប្រាក់បៀវត្ស\nTax ($)',
    'កាត់ផ្សេងៗ\nOther ($)', 'ប្រាក់ទទួល\nNet ($)', 'ប្រាក់ទទួល\nNet (៛)'];
  const ded = p.list.some((x) => x.absentDed + x.lateDed > 0);
  // NSSF, tax and 13th month are always there so they can be typed in Excel. The deduction column is hidden when nobody has one.
  const cols = heads.map((h, i) => i).filter((i) => ded || i !== 7);
  heads = cols.map((i) => heads[i]);
  const nc = heads.length;
  const ws = wb.addWorksheet('Payroll ' + p.month, { views: [{ state: 'frozen', xSplit: 3, ySplit: 6 }], pageSetup: { orientation: 'landscape', fitToPage: true, fitToWidth: 1, fitToHeight: 0, paperSize: 9 } });
  wb.calcProperties.fullCalcOnLoad = true; // recalculate when the file opens
  const r = xlHeader(wb, ws, nc, 'តារាងបើកប្រាក់ខែ ខែ ' + monthName(p.month) + ' / Payroll',
    { company: COMPANY, companyEn: COMPANY_EN, sub: 'ថ្ងៃធ្វើការ ' + p.workDays + ' ថ្ងៃ  ·  ' + (p.unsaved ? 'មិនទាន់រក្សាទុក / Unsaved' : p.published ? 'បានចេញ Payslip' : 'ព្រាង / Draft') + '  ·  ចេញ ' + today() });
  const INPUT = 'FFFFF2CC', M = '#,##0.00';
  // The exchange rate sits in one cell; every riel formula points here
  ws.mergeCells(r - 1, 1, r - 1, 4);
  xlCell(ws.getRow(r - 1).getCell(1), 'អត្រាប្តូរប្រាក់ / Rate 1$ = (៛)', { bold: true, color: XL.navy, align: 'right' });
  xlCell(ws.getRow(r - 1).getCell(5), p.rate, { bold: true, fill: INPUT, fmt: '#,##0' });
  const RATE = '$E$' + (r - 1);
  xlHeadRow(ws, r, heads, 48);
  const L = {}; cols.forEach((i, c) => { L[i] = ws.getColumn(c + 1).letter; });
  const typing = { 4: 1, 8: 1, 9: 1, 10: 1, 12: 1, 13: 1, 14: 1 }; // cells to type in
  const cents = (f) => 'INT((' + f + ')*100+0.5)/100'; // same rounding as Math.round in the app
  const first = r + 1, last = r + p.list.length, tot = {};
  p.list.forEach((x, k) => {
    const n = r + 1 + k, R = ws.getRow(n), z = k % 2 ? 'FFF7F9FC' : null;
    const at = (i) => L[i] + n;
    const vals = [k + 1, x.id, x.name, x.role, x.salary, x.absent, hm(x.lateMin), x.absentDed + x.lateDed, x.allowance, x.bonus, x.th13 || 0, x.gross, x.nssf, x.tax, x.other, x.net, x.netKhr];
    const f = {};
    f[11] = cents('MAX(0,' + at(4) + (ded ? '-' + at(7) : '') + '+' + cents(at(8)) + '+' + cents(at(9)) + '+' + cents(at(10)) + ')');
    f[15] = cents(at(11) + '-' + cents('MAX(0,' + at(12) + ')') + '-' + cents('MAX(0,' + at(13) + ')') + '-' + cents(at(14)));
    f[16] = 'INT(' + at(15) + '*' + RATE + '/100+0.5)*100';
    cols.forEach((i, c) => {
      const money = i >= 7 && i <= 15 || i === 4;
      const v = f[i] ? { formula: f[i], result: vals[i] } : typing[i] && i !== 4 && !vals[i] ? null : vals[i];
      const cell = xlCell(R.getCell(c + 1), v, { align: i === 2 || i === 3 ? 'left' : money ? 'right' : 'center', fill: typing[i] ? INPUT : i === 15 ? 'FFE2EFDA' : z, bold: i === 15,
        color: (i === 7 || i === 12 || i === 13 || i === 14) && vals[i] ? 'FFC00000' : 'FF000000', fmt: money ? M : i === 16 ? '#,##0' : null });
      if (typing[i]) cell.dataValidation = { type: 'decimal', operator: 'greaterThanOrEqual', formulae: [0], allowBlank: true, showErrorMessage: true, error: 'សូមវាយតែលេខ (0 ឬធំជាង) / Numbers only' };
      if (i >= 4) tot[i] = (tot[i] || 0) + (i === 6 ? x.lateMin : Number(vals[i]) || 0);
    });
    R.height = 20;
  });
  const tr = r + 1 + p.list.length, T = ws.getRow(tr);
  ws.mergeCells(tr, 1, tr, 4); xlCell(T.getCell(1), 'សរុប / Total', { bold: true, color: XL.navy, fill: 'FFD9E1F2' });
  cols.forEach((i, c) => {
    if (i < 4) return;
    const v = i === 6 ? hm(tot[i]) : !p.list.length ? 0 : { formula: cents('SUM(' + L[i] + first + ':' + L[i] + last + ')'), result: Math.round(tot[i] * 100) / 100 };
    xlCell(T.getCell(c + 1), v, { bold: true, fill: 'FFD9E1F2', align: i === 5 || i === 6 ? 'center' : 'right', fmt: i === 5 || i === 6 ? null : i === 16 ? '#,##0' : M });
  });
  T.height = 24;
  const widths = [5, 13, 24, 22, 11, 9, 8, 11, 11, 10, 13, 12, 9, 12, 10, 12, 13];
  cols.forEach((i, c) => { ws.getColumn(c + 1).width = widths[i]; });
  const nr = xlNotes(ws, tr + 2, [
    'ក្រឡាពណ៌លឿង = វាយ ឬកែបាន · ក្រឡាផ្សេង (Gross, Net, ៛, សរុប) គណនាដោយរូបមន្ត សូមកុំវាយជាន់',
    'ប្រាក់ខែសរុប (Gross) = ប្រាក់ខែគោល' + (ded ? ' − ប្រាក់កាត់' : '') + ' + ឧបត្ថម្ភ + រង្វាន់/OT + ប្រាក់ខែទី១៣',
    'ប្រាក់ទទួល (Net) = Gross − ប.ស.ស − ពន្ធ − កាត់ផ្សេងៗ · ៛ = Net × អត្រា (បង្គត់ ១០០៛)',
    'ការកែក្នុង Excel មិនចូលទៅ app ទេ · ចង់ឲ្យ Staff ឃើញ សូមកែក្នុង Admin / Edits here do not change the app'], nc);
  xlSign(ws, nr, nc);
}

/** 3. Staff list. */
export function exportStaff() {
  if (!s.staff.length) return toast('មិនទាន់មានបុគ្គលិក', 'err');
  return make('Masterlist_' + today() + '.xlsx', (wb) => buildStaff(wb, s.staff));
}
function buildStaff(wb, list) {
  let heads = ['ល.រ\nNo.', 'អត្តលេខ\nEmp. ID', 'ឈ្មោះ\nName', 'ភេទ\nGender', 'រៀបការ/នៅលីវ\nMarital Status', 'ផ្នែក\nDept.', 'តួនាទី\nPosition', 'គម្រោង\nProject',
    'ថ្ងៃចូលធ្វើការ\nStart Date', 'អតីតភាព\nSeniority', 'ប្រាក់ខែ\nSalary ($)', 'លេខទូរស័ព្ទ\nPhone', 'លេខអត្តសញ្ញាណប័ណ្ណ\nID Card No.', 'លេខ ប.ស.ស\nNSSF No.', 'អ៊ីមែល\nEmail', 'ស្ថានភាព\nStatus'];
  const nc = heads.length;
  const ws = wb.addWorksheet('Masterlist', { views: [{ state: 'frozen', xSplit: 3, ySplit: 6 }], pageSetup: { orientation: 'landscape', fitToPage: true, fitToWidth: 1, fitToHeight: 0, paperSize: 9 } });
  const active = list.filter((x) => !/inactive/i.test(x.status || '')).length;
  const r = xlHeader(wb, ws, nc, 'បញ្ជីបុគ្គលិក / Employee Masterlist',
    { company: COMPANY, companyEn: COMPANY_EN, sub: 'សរុបបុគ្គលិកសកម្ម / Active staff: ' + active + ' នាក់  ·  ចេញ ' + today() });
  xlHeadRow(ws, r, heads, 48);
  const seniority = (d) => {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(d || '')) return '';
    const a = new Date(d), b = new Date(), m = (b.getFullYear() - a.getFullYear()) * 12 + b.getMonth() - a.getMonth() - (b.getDate() < a.getDate() ? 1 : 0);
    return Math.floor(m / 12) + ' ឆ្នាំ ' + (m % 12) + ' ខែ';
  };
  list.forEach((x, k) => {
    const R = ws.getRow(r + 1 + k), z = k % 2 ? 'FFF7F9FC' : null, off = /inactive/i.test(x.status || '');
    [k + 1, x.id, x.name, x.gender, x.marital, x.dept, x.role, x.branch, x.joinDate, seniority(x.joinDate), x.salary ? Number(x.salary) : '', x.phone, x.idCard, x.nssfNo, x.email, x.status || 'Active']
      .forEach((v, i) => {
        xlCell(R.getCell(i + 1), v, { align: [2, 5, 6, 14].indexOf(i) >= 0 ? 'left' : 'center', fill: i === 15 ? (off ? 'FFFFC7CE' : 'FFC6EFCE') : z,
          color: i === 15 ? (off ? 'FF9C0006' : 'FF006100') : 'FF000000', fmt: i === 10 ? '#,##0.00' : null });
      });
    R.height = 20;
  });
  [5, 15, 24, 9, 14, 18, 26, 10, 12, 13, 10, 16, 16, 20, 26, 9].forEach((w, i) => { ws.getColumn(i + 1).width = w; });
  xlSign(ws, r + list.length + 3, nc);
}
