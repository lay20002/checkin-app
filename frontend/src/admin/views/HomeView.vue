<script setup>
import Icon from '../Icon.vue';
import { computed, ref } from 'vue';
import { call } from '../../shared/api.js';
import { inHours } from '../../shared/format.js';
import { toast } from '../../shared/toast.js';
import { ask } from '../ask.js';
import InitialAvatar from '../InitialAvatar.vue';
import { loadDay, loadRequests, openDay, s, tab } from '../store.js';

const KINDS = [['present', '#16a34a', 'មកទាន់ម៉ោង', 'check'], ['late', '#d97706', 'មកយឺត', 'clock'], ['leave', '#2f5bb0', 'ច្បាប់ / ឈប់', 'cal'], ['absent', '#e11d48', 'មិនទាន់មក', 'x']];
const d = computed(() => s.homeDay);
const total = computed(() => d.value?.list.length || 0);
const count = computed(() => {
  const n = { present: 0, late: 0, leave: 0, absent: 0 };
  d.value?.list.forEach((p) => { n[p.state === 'off' ? 'leave' : p.state]++; });
  return n;
});
const percent = computed(() => (total.value ? Math.round(((count.value.present + count.value.late) * 100) / total.value) : 0));
const donut = computed(() => {
  if (!total.value) return '#E6EAF2';
  let at = 0;
  return `conic-gradient(${KINDS.map(([k, color]) => { const from = at; at += (count.value[k] * 100) / total.value; return `${color} ${from}% ${at}%`; }).join(',')})`;
});
const missing = computed(() => ['absent', 'late'].flatMap((k) => (d.value?.list || []).filter((p) => p.state === k)));
const pending = computed(() => s.requests.pending);
const kindText = (r) => (r.kind === 'សុំច្បាប់' ? r.type || r.kind : r.kind === 'ភ្លេចចេញ' ? 'ភ្លេច Check-out' : r.kind === 'មកយឺត' ? 'មកយឺត ' + r.time : r.kind);

const busy = ref('');
async function decide(r, yes) {
  if (!(await ask(`${yes ? 'អនុញ្ញាត' : 'មិនអនុញ្ញាត'} សំណើរបស់ ${r.name}?`))) return;
  busy.value = r.id;
  toast('កំពុងរក្សាទុក...', 'info', true);
  try {
    toast('✔ ' + (await call('adminDecide', s.token, r.id, yes, '')), 'ok');
    loadRequests(); loadDay();
  } catch (e) { toast(e.message, 'err'); }
  busy.value = '';
}
</script>

<template>
  <section id="v-home" class="view on">
    <div class="hd2"><div><h2>ថ្ងៃនេះ</h2><small><template v-if="d">{{ d.date }} · បុគ្គលិក {{ total }} នាក់{{ d.holiday ? ' · ' + d.holiday : d.workDay ? '' : ' (ថ្ងៃឈប់)' }}</template></small></div></div>
    <div class="sum">
      <div v-for="[k, , label, icon] in KINDS" :key="k" :class="'k-' + k" @click="openDay(k)"><i><Icon :name="icon" /></i><p><b>{{ count[k] }}</b><span>{{ label }}</span></p></div>
    </div>
    <div class="hcols">
      <div class="card"><h3>សង្ខេបវត្តមាន</h3><div class="donut" :style="{ background: donut }"><div><b>{{ percent }}%</b><small>មកធ្វើការ</small></div></div>
        <div id="legend"><p v-for="[k, color, label] in KINDS" :key="k" @click="openDay(k)"><i :style="{ background: color }"></i>{{ label }}<b>{{ count[k] }}</b></p></div></div>
      <div class="card"><h3><span>សំណើរង់ចាំ <em class="pill">{{ pending.length || '' }}</em></span><a href="#" @click.prevent="tab('req')">មើលទាំងអស់ ›</a></h3>
        <div>
          <div v-for="r in pending.slice(0, 4)" :key="r.id" class="hrow"><InitialAvatar :name="r.name" /><div class="g" @click="tab('req')"><b>{{ r.name }}</b><small>{{ kindText(r) }} · {{ r.from }}{{ r.to && r.to !== r.from ? ' → ' + r.to : '' }}</small><small v-if="r.status !== 'រង់ចាំ'" class="st2">{{ r.status }}</small></div><button type="button" class="hok" :disabled="busy === r.id" @click="decide(r, true)">អនុញ្ញាត</button><button type="button" class="hno" title="មិនអនុញ្ញាត" :disabled="busy === r.id" @click="decide(r, false)">✕</button></div>
          <div v-if="!pending.length" class="empty">គ្មានសំណើរង់ចាំទេ</div>
        </div></div>
      <div class="card"><h3><span>មិនទាន់មក / យឺត</span><a href="#" @click.prevent="openDay('all')">មើលទាំងអស់ ›</a></h3>
        <div>
          <div v-for="p in missing.slice(0, 6)" :key="p.id" class="hrow"><InitialAvatar :name="p.name" /><div class="g"><b>{{ p.name }}</b><small>{{ p.role || p.id }}</small></div><span v-if="p.state === 'late'" class="badge b-late">{{ inHours(p.inStatus) }}</span><span v-else class="badge b-no">មិនទាន់មក</span></div>
          <div v-if="missing.length > 6" class="more">+ {{ missing.length - 6 }}</div>
          <div v-if="!missing.length" class="empty">គ្មានទេ</div>
        </div></div>
    </div>
  </section>
</template>
