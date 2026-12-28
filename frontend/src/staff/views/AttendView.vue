<script setup>
import { computed, ref, watch } from 'vue';
import { MONTHS, pad, toMin, WEEKDAYS, ymd } from '../../shared/dates.js';
import { hm, inHours } from '../../shared/format.js';
import { toast } from '../../shared/toast.js';
import { button, loadReport, mainAction, s } from '../store.js';
import SubTabs from '../SubTabs.vue';

const LEAVE_CODES = ['AL', 'SL', 'ML', 'WL', 'SP', 'UL', 'AL+', 'H'];
const CODES = { P: 'ទាន់ម៉ោង', LT: 'មកយឺត', NS: 'ស្កេនមិនគ្រប់', A: 'អវត្តមាន', H: 'ច្បាប់កន្លះថ្ងៃ', AL: 'ច្បាប់ប្រចាំឆ្នាំ', SL: 'ច្បាប់ឈឺ',
  ML: 'លំហែមាតុភាព', WL: 'រៀបអាពាហ៍ពិពាហ៍', SP: 'ច្បាប់ពិសេស', UL: 'គ្មានប្រាក់ឈ្នួល', 'AL+': 'ច្បាប់' };

const month = ref(ymd().slice(0, 7)), report = ref(null), loading = ref(false);
let asked = 0;
async function load() {
  const mine = ++asked;
  loading.value = true;
  try {
    const r = await loadReport(month.value);
    if (mine === asked) report.value = r;
  } catch (e) { toast(e.message, 'err'); }
  if (mine === asked) loading.value = false;
}
watch(() => s.pane.attend, (n) => { if (n === 2) load(); }, { immediate: true });
function shiftMonth(n) {
  const [y, m] = month.value.split('-').map(Number), d = new Date(y, m - 1 + n, 1);
  month.value = `${d.getFullYear()}-${pad(d.getMonth() + 1)}`;
  load();
}

const stats = computed(() => {
  const r = report.value, c = r.count, leave = LEAVE_CODES.reduce((n, k) => n + (c[k] || 0), 0);
  return [['✅', (c.P || 0) + (c.LT || 0) + (c.NS || 0), 'ថ្ងៃមកធ្វើការ'], ['⏰', c.LT || 0, 'ដងមកយឺត'], ['⏱', hm(r.lateMin), 'យឺតសរុប'],
    ['❌', c.A || 0, 'អវត្តមាន'], ['🏖', leave, 'ថ្ងៃច្បាប់'], ['📅', r.workDays, 'ថ្ងៃធ្វើការ']];
});
const days = computed(() => report.value.days.filter((d) => d.code || (d.work && d.date <= ymd())).reverse().map((d) => {
  const early = toMin(report.value.workStart) - toMin(d.in);
  return { ...d, note: d.late ? '' : early > 0 && early < 120 ? inHours(`មកមុន ${early} នាទី`) : 'ទាន់ម៉ោង', noOut: d.in && !d.out && d.date < ymd() };
}));
const codeClass = (c) => ({ P: 'c-P', LT: 'c-LT', NS: 'c-NS', A: 'c-A', H: 'c-H' }[c] || 'c-L');
</script>

<template>
  <section id="v-attend" class="view on">
    <SubTabs view="attend" :tabs="[['📅 ថ្ងៃនេះ'], ['🕘 ប្រវត្តិ'], ['📊 របាយការណ៍ខែ']]" />

    <div v-if="s.pane.attend === 0" class="card">
      <h3>📅 ថ្ងៃនេះ</h3>
      <div class="times">
        <div class="time"><div class="l">ម៉ោងចូល</div><div class="v">{{ s.data.today.in || '--:--' }}</div><div class="s">
          <span v-if="s.data.today.inStatus" class="badge" :class="/យឺត/.test(s.data.today.inStatus) ? 'b-late' : 'b-ok'">{{ inHours(s.data.today.inStatus) }}</span>
          <span v-else style="color:#9ca3af">ចូល {{ s.data.workStart }}</span></div></div>
        <div class="time"><div class="l">ម៉ោងចេញ</div><div class="v">{{ s.data.today.out || '--:--' }}</div><div class="s">
          <span v-if="s.data.today.outStatus" class="badge" :class="/មុន/.test(s.data.today.outStatus) ? 'b-late' : 'b-ok'">{{ inHours(s.data.today.outStatus) }}</span>
          <span v-else style="color:#9ca3af">ចេញ {{ s.data.workEnd }}</span></div></div>
      </div>
      <button id="mainBtn" class="big" :class="button.kind" :disabled="s.busy" @click="mainAction">{{ button.text }}</button>
      <div class="gpsnote">📍 ត្រូវនៅក្នុងការិយាល័យ (២០០ ម៉ែត្រ)</div>
    </div>

    <div v-else-if="s.pane.attend === 1" class="card">
      <h3>🕘 វត្តមាន ១៤ ថ្ងៃចុងក្រោយ</h3>
      <div>
        <div v-for="h in s.data.history" :key="h.date" class="item">
          <div><div class="a">{{ h.date }}</div><div class="b">ចូល {{ h.in || '--' }} · ចេញ {{ h.out || '--' }}</div></div>
          <span v-if="h.inStatus" class="badge" :class="/យឺត/.test(h.inStatus) ? 'b-late' : 'b-ok'">{{ inHours(h.inStatus) }}</span>
        </div>
        <div v-if="!s.data.history.length" class="empty">មិនទាន់មាន</div>
      </div>
    </div>

    <template v-else>
      <div class="card">
        <h3 style="margin:0">📊 របាយការណ៍វត្តមាន</h3>
        <div style="display:flex;gap:8px;align-items:center;margin-top:12px"><button class="rbtn" @click="shiftMonth(-1)">‹</button><input id="rpMonth" v-model="month" type="month" style="flex:1;text-align:center" @change="load"><button class="rbtn" @click="shiftMonth(1)">›</button></div>
      </div>
      <div id="rpStats" class="rstats"><template v-if="report"><div v-for="x in stats" :key="x[2]" class="rstat"><b>{{ x[1] }}</b><small>{{ x[0] }} {{ x[2] }}</small></div></template></div>
      <div class="card">
        <h3>{{ report ? `ខែ ${MONTHS[Number(report.month.slice(5, 7)) - 1]} ${report.month.slice(0, 4)} · ចូល ${report.workStart} · ចេញ ${report.workEnd}` : 'ប្រចាំថ្ងៃ' }}</h3>
        <div v-if="loading" class="empty">កំពុងផ្ទុក...</div>
        <div v-else-if="report" id="rpDays">
          <div v-for="d in days" :key="d.date" class="rday" :class="{ off: !d.work }">
            <div class="dd"><b>{{ Number(d.date.slice(8)) }}</b><small>{{ WEEKDAYS[d.dow] }}</small></div>
            <div class="tm">
              <div v-if="d.in">🟢 ចូល <b>{{ d.in }}</b><template v-if="d.late"> · <span style="color:#c2410c">យឺត {{ hm(d.late) }}</span></template><template v-else> · {{ d.note }}</template></div>
              <div v-if="d.out">🔵 ចេញ <b>{{ d.out }}</b><template v-if="d.early"> · <span style="color:#c2410c">ចេញមុន {{ hm(d.early) }}</span></template></div>
              <div v-else-if="d.noOut">🔵 ចេញ <span style="color:#c2410c">មិនបានស្កេន</span></div>
              <div v-if="!d.in && !d.out" style="color:#6b7280">{{ d.holiday ? '🎉 ' + d.holiday : CODES[d.code] || '-' }}</div>
            </div>
            <span v-if="d.code" class="code" :class="codeClass(d.code)">{{ d.code }} · {{ CODES[d.code] || '' }}</span>
          </div>
          <div v-if="!days.length" class="empty">មិនទាន់មានទិន្នន័យ</div>
        </div>
      </div>
    </template>
  </section>
</template>
