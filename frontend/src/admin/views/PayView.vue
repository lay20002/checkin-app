<script setup>
import Icon from '../Icon.vue';
/**
 * Payroll. Numbers are recalculated here while you type, with the same rounding as the server,
 * and are only saved by the Save or Issue buttons.
 */
import { computed, reactive, ref, watch } from 'vue';
import { call } from '../../shared/api.js';
import { hm, money } from '../../shared/format.js';
import { BACKEND } from '../../shared/config.js';
import { toast } from '../../shared/toast.js';
import { ask } from '../ask.js';
import { exportPayroll } from '../excel.js';
import SlipDialog from '../SlipDialog.vue';
import { api, s } from '../store.js';

const LINES = [['allowance', 'ឧបត្ថម្ភ'], ['bonus', 'រង្វាន់/OT'], ['th13', 'ប្រាក់ខែទី ១៣ ($)'], ['gross'], ['nssf', 'ប.ស.ស ($)'], ['tax', 'ពន្ធ ($)'], ['other', 'កាត់ផ្សេងៗ']];
const BOXES = ['allowance', 'bonus', 'th13', 'nssf', 'tax', 'other'];
const pay = ref(null), month = ref(''), rate = ref(''), loading = ref(false), busy = ref(false), editing = ref(false), slip = ref(null);
const text = reactive({}); // what is typed in each box: text['S001'].bonus
const opened = reactive({}); // which people are unfolded
let asked = 0;
const locked = computed(() => pay.value?.published && !editing.value);

const cents = (n) => Math.round(n * 100) / 100;
const number = (v) => { const n = Number(String(v ?? '').replace(/[$,\s]/g, '')); return Number.isFinite(n) ? n : 0; };
const valid = (v) => /^\s*\$?\s*(\d+|\d{1,3}(,\d{3})+)?(\.\d*)?\s*$/.test(v); // "7,5" and Khmer digits are refused
const rateOk = computed(() => valid(rate.value) && number(rate.value) > 0);
const anyBad = () => !rateOk.value || pay.value.list.some((x) => BOXES.some((k) => !valid(text[x.id][k])));
function warnBad() {
  if (!anyBad()) return false;
  toast('មានប្រអប់វាយលេខខុស (ពណ៌ក្រហម) សូមកែជាមុនសិន', 'err');
  return true;
}
function recalc(x) {
  x.gross = cents(Math.max(0, x.salary - x.absentDed - x.lateDed + x.allowance + x.bonus + (x.th13 || 0)));
  x.net = cents(x.gross - x.nssf - x.tax - x.other);
  x.netKhr = Math.round((x.net * pay.value.rate) / 100) * 100;
  x.rate = pay.value.rate;
}
function put(x, k, n) { x[k] = n; text[x.id][k] = n ? String(n) : ''; }
function typed(x, k) {
  x[k] = valid(text[x.id][k]) ? cents(number(text[x.id][k])) : 0;
  if (k === 'nssf') x.nssfKhr = 0;
  if (k === 'tax') x.taxKhr = 0;
  recalc(x);
  s.payDirty = true;
}
const inputs = () => pay.value.list.map((x) => ({
  id: x.id, allowance: x.allowance, bonus: x.bonus, th13: x.th13 || 0, other: x.other,
  // Old numbers that were worked out automatically do not count as typed
  nssf: x.nssfKhr > 0 && !pay.value.nssfAuto ? 0 : x.nssf, tax: x.taxKhr > 0 && !pay.value.taxAuto ? 0 : x.tax,
}));

const total = computed(() => Object.fromEntries(['gross', 'nssf', 'tax', 'net'].map((k) => [k, cents((pay.value?.list || []).reduce((n, x) => n + x[k], 0))])));
const kpis = computed(() => (!pay.value ? [] : [['ប្រាក់ខែសរុប', total.value.gross, true], ['NSSF', total.value.nssf], ['ពន្ធលើប្រាក់បៀវត្ស', total.value.tax], ['ត្រូវបើកសរុប', total.value.net, true]].filter((k) => k[2] || k[1] > 0)));

function show(r) {
  for (const x of r.list) text[x.id] = Object.fromEntries(BOXES.map((k) => [k, x[k] ? String(x[k]) : '']));
  pay.value = r;
  rate.value = String(r.rate);
}
async function load(keepTyped) {
  month.value ||= s.month;
  const send = keepTyped && pay.value?.month === month.value && !locked.value ? inputs() : null;
  if (!send) { editing.value = false; s.payDirty = false; }
  const mine = ++asked;
  loading.value = true;
  const r = await api('adminPayroll', month.value, rate.value, send);
  if (mine !== asked) return;
  if (r) show(r);
  loading.value = false;
}
watch(() => s.payAsked, () => { if (!s.payDirty) load(); }, { immediate: true });

async function changeMonth() {
  if (s.payDirty && !(await ask('លេខដែលកែ មិនទាន់រក្សាទុកទេ។ ប្តូរខែ ហើយបោះបង់ការកែ?'))) { month.value = pay.value.month; return; }
  pay.value = null;
  load();
}
function cancel() { pay.value = null; rate.value = ''; load(); }
function startEdit() { editing.value = true; s.payDirty = true; load(true); }
function rateTyped() {
  if (!rateOk.value || !pay.value || locked.value) return;
  pay.value.rate = number(rate.value);
  pay.value.list.forEach(recalc);
  s.payDirty = true;
}
function rateDone() {
  if (!pay.value) return;
  if (locked.value) { rate.value = String(pay.value.rate); return toast('ខែនេះបានចេញ Payslip ហើយ សូមចុច កែ Payslip ជាមុនសិន', 'info'); }
  if (!number(rate.value)) rate.value = String(pay.value.rate);
  if (pay.value.nssfAuto || pay.value.taxAuto) load(true);
}
const boxDone = () => { if (pay.value.nssfAuto || pay.value.taxAuto) load(true); };

async function clearDeductions() {
  if (!(await ask('លុប ប.ស.ស និងពន្ធ របស់គ្រប់គ្នាក្នុងខែនេះ?'))) return;
  for (const x of pay.value.list) { put(x, 'nssf', 0); put(x, 'tax', 0); x.nssfKhr = x.taxKhr = 0; recalc(x); }
  s.payDirty = true;
}
/** Months worked up to the end of the payroll month. Null when there is no start date. */
function serviceMonths(joinDate) {
  const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(joinDate || '');
  if (!m) return null;
  const [y, mo] = pay.value.month.split('-').map(Number), next = new Date(y, mo, 1);
  return Math.max(0, (next.getFullYear() - m[1]) * 12 + next.getMonth() + 1 - m[2] - (next.getDate() < Number(m[3]) ? 1 : 0));
}
function serviceText(x) {
  const n = serviceMonths(x.joinDate);
  return n < 12 ? 'មិនទាន់គ្រប់ ១ ឆ្នាំ' : `ធ្វើការ ${Math.floor(n / 12)} ឆ្នាំ${n % 12 ? ` ${n % 12} ខែ` : ''}`;
}
/** 13th month: one month of base salary after a full year of work. */
async function fill13() {
  if (pay.value.list.some((x) => x.th13 > 0) && !(await ask('មានលេខប្រាក់ខែទី ១៣ រួចហើយ។ ជំនួសដោយលេខគណនាថ្មី?'))) return;
  let got = 0, noDate = 0;
  for (const x of pay.value.list) {
    if (x.inactive) continue;
    const n = serviceMonths(x.joinDate);
    if (n === null) { noDate++; continue; } // left as it is, for you to check
    put(x, 'th13', n >= 12 ? cents(x.salary) : 0);
    if (x.th13) got++;
    recalc(x);
  }
  s.payDirty = true;
  toast(`បានបំពេញ ${got} នាក់${noDate ? ` · អត់ថ្ងៃចូល ${noDate} នាក់` : ''} សូមពិនិត្យ រួចរក្សាទុក`, 'ok');
}

async function save(publish) {
  if (!pay.value) return;
  if (publish && locked.value) return startEdit();
  if (warnBad()) return;
  if (publish && !(await ask(`ចេញ Payslip ខែ ${pay.value.month} ឲ្យបុគ្គលិក? បុគ្គលិកនឹងមើលឃើញ Payslip ខ្លួនឯងក្នុង app។`))) return;
  busy.value = true;
  toast('កំពុងរក្សាទុក...', 'info', true);
  try {
    const r = await call('adminSavePayroll', s.token, pay.value.month, pay.value.rate, inputs(), publish);
    toast(publish ? '✔ បានចេញ Payslip (បុគ្គលិកមើលក្នុង app)' : BACKEND === 'java' ? '✔ បានរក្សាទុក' : '✔ បានរក្សាទុកក្នុង tab "Payroll"', 'ok');
    editing.value = false;
    s.payDirty = false;
    month.value = r.month;
    show({ ...r, published: publish });
  } catch (e) { toast(e.message, 'err'); }
  busy.value = false;
}
function excel() {
  if (!pay.value) return toast('សូមគណនា Payroll ជាមុនសិន', 'err');
  if (!warnBad()) exportPayroll({ ...pay.value, unsaved: s.payDirty });
}
</script>

<template>
  <section id="v-pay" class="view on">
    <div class="hd2"><h2>ប្រាក់ខែ</h2></div>
    <div class="bar">
      <input id="payMonth" v-model="month" type="month" :disabled="busy" @change="changeMonth">
      <label style="font-size:14px">1$ = <input id="payRate" v-model="rate" inputmode="numeric" style="width:80px" :class="{ bad: pay && !rateOk }" :disabled="busy" @input="rateTyped" @change="rateDone"> ៛</label>
      <button class="btn ghost" @click="load(true)"><Icon name="refresh" /> គណនាឡើងវិញ</button>
    </div>
    <div class="kpis"><div v-for="k in kpis" :key="k[0]" class="kpi"><small>{{ k[0] }}</small><b>{{ money(k[1]) }}</b></div></div>
    <div v-if="pay && !loading && (locked || editing || s.payDirty)" id="payDirty" :class="{ locked }">
      <template v-if="locked"><span>ខែនេះបានចេញ Payslip ហើយ · ចង់កែ ចុចប៊ូតុងនេះ</span><div><button type="button" class="go" @click="startEdit"><Icon name="edit" /> កែ Payslip ដែលបានចេញ</button></div></template>
      <template v-else-if="editing"><span>មិនទាន់ចេញទេ · Staff នៅឃើញលេខចាស់</span><div><button type="button" class="go" :disabled="busy" @click="save(true)"><Icon name="check" /> ចេញ Payslip ម្តងទៀត</button><button type="button" :disabled="busy" @click="cancel">បោះបង់ការកែ</button></div></template>
      <template v-else><span>មានការកែ មិនទាន់រក្សាទុក</span><div><button type="button" class="go" :disabled="busy" @click="save(false)">រក្សាទុក</button><button type="button" class="go" :disabled="busy" @click="save(true)">ចេញ Payslip</button><button type="button" :disabled="busy" @click="cancel">បោះបង់ការកែ</button></div></template>
    </div>
    <div class="card"><h3><template v-if="pay">Payroll ខែ {{ pay.month }} · ថ្ងៃធ្វើការ {{ pay.workDays }} ថ្ងៃ{{ pay.published ? ' · បានចេញ Payslip' : '' }}</template><template v-else><Icon name="money" /> Payroll</template></h3>
      <div class="dt" style="font-size:13px;color:var(--mut);margin:-6px 0 10px">អវត្តមាន និងនាទីមកយឺត គ្រាន់តែបង្ហាញ មិនកាត់ប្រាក់ទេ។ ប្រាក់ឧបត្ថម្ភ ប្រាក់រង្វាន់/OT និងកាត់ផ្សេងៗ (ឧ. ខ្ចីមុន) វាយបញ្ចូលបាន។ ប.ស.ស និងពន្ធ វាយបញ្ចូលដោយដៃ (ទុកទទេ = 0)។ លេខលោតតាមភ្លាមពេលវាយ តែត្រូវចុច រក្សាទុក ឬចេញ Payslip ទើបរក្សាទុក។</div>
      <button type="button" v-if="pay && !locked && pay.list.length" id="payClear" class="btn ghost" @click="clearDeductions">លុប ប.ស.ស និងពន្ធ ទាំងអស់</button>
      <div v-if="pay && !locked && pay.list.length" id="pay13"><button type="button" class="btn ghost" @click="fill13">បំពេញប្រាក់ខែទី ១៣ ឲ្យគ្រប់គ្នា</button>
        <small>ធ្វើការគ្រប់ ១ ឆ្នាំ = ប្រាក់ខែគោល ១ ខែ · មិនគ្រប់ = មិនបាន · អត់ថ្ងៃចូល = សូមពិនិត្យខ្លួនឯង</small></div>
      <div id="payTbl" class="tbl">
        <div v-if="loading || !pay" class="empty">កំពុងគណនា...</div>
        <template v-else>
          <details v-for="(x, i) in pay.list" :key="x.id" class="pl" :open="opened[x.id]" @toggle="opened[x.id] = $event.target.open">
            <summary><div><b>{{ x.name }}</b><small>{{ x.id }}<template v-if="!x.salary"> · <em>មិនទាន់ដាក់ប្រាក់ខែ</em></template><template v-if="!locked && serviceMonths(x.joinDate) === null"> · <em>អត់ថ្ងៃចូល</em></template></small></div><div class="amt">{{ money(x.net) }}</div></summary>
            <div class="det">
              <p><span>ប្រាក់ខែគោល</span><b>{{ money(x.salary) }}</b></p>
              <p><span>អវត្តមាន / យឺត</span><b>{{ x.absent }} ថ្ងៃ / {{ hm(x.lateMin) }}</b></p>
              <p v-if="x.absentDed + x.lateDed > 0"><span>ប្រាក់កាត់</span><b class="neg">- {{ money(x.absentDed + x.lateDed) }}</b></p>
              <template v-for="[k, label] in LINES" :key="k">
                <p v-if="k === 'gross'"><span>ប្រាក់ខែសរុប</span><b>{{ money(x.gross) }}</b></p>
                <template v-else-if="locked || (k === 'nssf' && pay.nssfAuto) || (k === 'tax' && pay.taxAuto)">
                  <p v-if="k !== 'nssf' && k !== 'tax'"><span>{{ label }}<small v-if="k === 'th13'" class="svc"><em v-if="serviceMonths(x.joinDate) === null" class="nodate">អត់ថ្ងៃចូល សូមពិនិត្យ</em><template v-else>{{ serviceText(x) }}</template></small></span>{{ money(x[k]) }}</p>
                  <p v-else-if="x[k]"><span>{{ label }}</span><b class="neg">- {{ money(x[k]) }}</b></p>
                </template>
                <p v-else><span>{{ label }}<small v-if="k === 'th13'" class="svc"><em v-if="serviceMonths(x.joinDate) === null" class="nodate">អត់ថ្ងៃចូល សូមពិនិត្យ</em><template v-else>{{ serviceText(x) }}</template></small></span><input :id="'pi_' + k + i" v-model="text[x.id][k]" inputmode="decimal" placeholder="0" :class="{ bad: !valid(text[x.id][k]) }" :disabled="busy" @input="typed(x, k)" @change="boxDone"></p>
              </template>
              <template v-if="locked"><button class="edit go" @click="startEdit"><Icon name="edit" /> កែលេខ</button>{{ ' ' }}</template><button class="edit" @click="slip = x"><Icon name="eye" /> មើល Payslip</button>
            </div>
          </details>
          <div v-if="!pay.list.length" class="empty">មិនទាន់មានបុគ្គលិក</div>
        </template>
      </div>
      <div class="bar" style="margin:14px 0 0">
        <button v-if="!pay?.published" id="payDraft" class="btn ghost" :disabled="busy || loading" @click="save(false)"><Icon name="save" /> រក្សាទុក (ព្រាង)</button>
        <button id="payPub" class="btn ok" :disabled="busy || loading" @click="save(true)"><template v-if="pay">{{ locked ? 'កែ Payslip ដែលបានចេញ' : pay.published ? 'ចេញ Payslip ម្តងទៀត' : 'ចេញ Payslip ឲ្យបុគ្គលិក' }}</template><template v-else><Icon name="check" /> ចេញ Payslip ឲ្យបុគ្គលិក</template></button>
        <button class="btn ghost" @click="excel"><Icon name="down" /> ទាញយក Excel</button>
      </div>
    </div>
    <SlipDialog v-if="slip" :x="slip" :month="pay.month" :unsaved="s.payDirty" @close="slip = null" />
  </section>
</template>
