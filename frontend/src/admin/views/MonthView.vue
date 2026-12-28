<script setup>
import Icon from '../Icon.vue';
import { ref } from 'vue';
import { call } from '../../shared/api.js';
import { BACKEND } from '../../shared/config.js';
import { hm, safeUrl } from '../../shared/format.js';
import { toast } from '../../shared/toast.js';
import { exportAttendance } from '../excel.js';
import { api, s } from '../store.js';

const report = ref(null), loading = ref(true), saving = ref(false);
async function loadMonth() {
  loading.value = true;
  report.value = await api('adminMonth', s.month);
  loading.value = false;
}
loadMonth();
const WARN = [5, 6, 9]; // absent, times late, forgot check-out: red when above 0
const cellClass = (v, i) => (i <= 1 ? '' : 'num' + (WARN.includes(i + 1) && Number(v) > 0 ? ' warn' : ''));

async function saveMonth() {
  saving.value = true;
  toast('កំពុងរក្សាទុក...', 'info', true);
  try {
    const w = await call('adminSaveMonth', s.token, s.month);
    toast(`✔ បានរក្សាទុកក្នុង tab "${w.name}"។ ក្នុង Sheet ចុច File → Download → Excel`, 'ok');
    window.open(safeUrl(w.url), '_blank');
  } catch (e) { toast(e.message, 'err'); }
  saving.value = false;
}
</script>

<template>
  <section id="v-month" class="view on">
    <div class="hd2"><h2>របាយការណ៍ខែ</h2></div>
    <div class="bar">
      <input id="month" v-model="s.month" type="month" @change="loadMonth">
      <button class="btn ghost" @click="loadMonth"><Icon name="refresh" /> Refresh</button>
      <button class="btn" @click="exportAttendance(s.month)"><Icon name="down" /> ទាញយក Excel</button>
      <button v-if="BACKEND !== 'java'" class="btn ghost" id="saveBtn" :disabled="saving" @click="saveMonth"><Icon name="save" /> រក្សាទុកក្នុង Sheet</button>
    </div>
    <div class="card"><h3>{{ report ? `របាយការណ៍ខែ ${report.month} · ថ្ងៃធ្វើការ ${report.workDays} ថ្ងៃ (ដល់ថ្ងៃនេះ)` : 'របាយការណ៍' }}</h3><div id="monthTbl" class="tbl">
      <div v-if="loading" class="empty">កំពុងគណនា...</div>
      <div v-else-if="!report?.rows.length" class="empty">មិនទាន់មានទិន្នន័យ</div>
      <table v-else>
        <tbody>
          <tr><th v-for="t in report.header.slice(1)" :key="t">{{ t.replace('យឺតសរុប (នាទី)', 'យឺតសរុប') }}</th></tr>
          <tr v-for="row in report.rows" :key="row[0]"><td v-for="(v, i) in row.slice(1)" :key="i" :class="cellClass(v, i)" :style="i === 6 ? 'white-space:nowrap' : ''">{{ i === 6 ? hm(v) : v }}</td></tr>
        </tbody>
      </table>
    </div></div>
  </section>
</template>
