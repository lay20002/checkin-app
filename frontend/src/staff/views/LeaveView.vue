<script setup>
import { computed, reactive, ref } from 'vue';
import { ymd } from '../../shared/dates.js';
import AttachPhoto from '../AttachPhoto.vue';
import RequestTabs from '../RequestTabs.vue';
import { s, sendRequest } from '../store.js';

const AL = 'ច្បាប់ឈប់សម្រាកប្រចាំឆ្នាំ', SL = 'ច្បាប់ឈឺ', UL = 'ច្បាប់គ្មានប្រាក់ឈ្នួល', WL = 'ច្បាប់រៀបអាពាហ៍ពិពាហ៍';
const COLORS = [[SL, '#6366f1'], [AL, '#38bdf8'], [UL, '#e11d48'], [WL, '#0f766e']];

const probation = computed(() => s.staff.onProbation);
const typeOf = (type) => s.data.leaveTypes.find((x) => x.type === type) || {};
const f = reactive({ type: probation.value ? UL : SL, part: '', from: ymd(), to: ymd(), reason: '', photo: '' });
const busy = ref(false);

// The ring: how the used days split between the four kinds of leave
const used = computed(() => COLORS.map(([type, color]) => ({ type, color, used: Number(typeOf(type).used) || 0, quota: typeOf(type).quota })));
const total = computed(() => used.value.reduce((n, x) => n + x.used, 0));
const ring = computed(() => {
  let at = 0;
  const stops = used.value.filter((x) => x.used).map((x) => { const from = at; at += (x.used / total.value) * 360; return `${x.color} ${from}deg ${at}deg`; });
  return `conic-gradient(${stops.length ? stops.join(',') : '#E6EAF2 0deg 360deg'})`;
});

const options = computed(() => [SL, AL, UL, WL].map((type) => {
  const x = typeOf(type), blocked = probation.value && (type === AL || type === SL);
  return { type, blocked, note: blocked ? ' (មិនទាន់មាន)' : !x.type ? '' : x.quota !== null ? ` (${Math.max(0, x.left)})` : ` (ប្រើ ${x.used})` };
}));
const partNote = computed(() => (f.part === 'AM' ? `🌅 ឈប់ពេលព្រឹក · មកធ្វើការត្រឹមម៉ោង ${s.data.halfAm} · គិត 0.5 ថ្ងៃ` : `🌇 ឈប់ពេលល្ងាច · ចេញបានចាប់ពីម៉ោង ${s.data.halfPm} · គិត 0.5 ថ្ងៃ`));

async function submit() {
  busy.value = true;
  if (await sendRequest('leave', { ...f, to: f.part ? f.from : f.to })) Object.assign(f, { reason: '', photo: '', part: '' });
  busy.value = false;
}
</script>

<template>
  <section id="v-leave" class="view on">
    <RequestTabs view="leave">
      <div class="card lvsum">
        <div class="ring" :style="{ background: ring }"><div><b>{{ total % 1 ? total.toFixed(1) : total }}</b><small>ថ្ងៃប្រើ</small></div></div>
        <div class="lvleg">
          <div v-for="x in used" :key="x.type"><i :style="{ background: x.color }"></i><span>{{ x.type }}:</span> <b>{{ x.used }}{{ x.quota != null ? ' / ' + x.quota : '' }}</b></div>
        </div>
      </div>
      <div class="card">
        <h3>➕ ស្នើសុំច្បាប់ថ្មី</h3>
        <div class="time" style="margin-bottom:4px"><div class="l">ច្បាប់ប្រចាំឆ្នាំនៅសល់</div>
          <div class="v">
            <template v-if="probation">0 <span style="font-size:14px;color:#6b7280">(សាកល្បង)</span></template>
            <template v-else>{{ s.data.balance.left }} <span style="font-size:14px;color:#6b7280">/ {{ s.data.balance.quota }} ថ្ងៃ{{ s.data.balance.pending ? ' · កំពុងរង់ចាំ ' + s.data.balance.pending : '' }}</span></template>
          </div>
        </div>
        <label>ប្រភេទច្បាប់</label>
        <div v-if="probation" style="background:#fee2e2;color:#991b1b;border-radius:12px;padding:10px 12px;margin-top:10px;font-size:14px;font-weight:600">⏳ អ្នកកំពុងសាកល្បងដល់ថ្ងៃ {{ s.staff.probationEnd }}។ មិនទាន់មានច្បាប់ប្រចាំឆ្នាំ (AL) និងច្បាប់ឈឺទេ</div>
        <select id="lvType" v-model="f.type">
          <option v-for="o in options" :key="o.type" :value="o.type" :disabled="o.blocked">{{ o.type }}{{ o.note }}</option>
        </select>
        <label>រយៈពេល</label>
        <div class="lvparts">
          <button v-for="[p, text] in [['', 'ពេញមួយថ្ងៃ'], ['AM', '🌅 ព្រឹក'], ['PM', '🌇 ល្ងាច']]" :key="p" type="button" :class="{ on: f.part === p }" @click="f.part = p">{{ text }}</button>
        </div>
        <div v-if="f.part" style="font-size:13px;color:var(--mut);margin-top:6px">{{ partNote }}</div>
        <div class="two">
          <div><label>{{ f.part ? 'កាលបរិច្ឆេទ' : 'ពីថ្ងៃ' }}</label><input id="lvFrom" v-model="f.from" type="date"></div>
          <div :style="{ visibility: f.part ? 'hidden' : '' }"><label>ដល់ថ្ងៃ</label><input id="lvTo" v-model="f.to" type="date"></div>
        </div>
        <label>មូលហេតុ</label>
        <textarea id="lvReason" v-model="f.reason" placeholder="ឧ. ឈឺក្តៅខ្លួន"></textarea>
        <label>រូបភាពភ្ជាប់ (ឧ. លិខិតពេទ្យ) - ជម្រើស</label>
        <AttachPhoto v-model="f.photo" />
        <button id="lvBtn" class="btn" :disabled="busy" @click="submit">ផ្ញើសំណើ</button>
      </div>
    </RequestTabs>
  </section>
</template>
