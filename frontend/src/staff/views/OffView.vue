<script setup>
import { reactive, ref } from 'vue';
import { dow, WEEKDAYS } from '../../shared/dates.js';
import RequestTabs from '../RequestTabs.vue';
import { s, sendRequest } from '../store.js';
import { badgeClass } from '../text.js';

const f = reactive({ date: '', reason: '' }), busy = ref(false);
async function submit() {
  busy.value = true;
  if (await sendRequest('off', { ...f })) Object.assign(f, { date: '', reason: '' });
  busy.value = false;
}
</script>

<template>
  <section id="v-off" class="view on">
    <RequestTabs view="off" :more="[['👥 អ្នកណាឈប់']]">
      <div class="card">
        <h3>🌙 ស្នើថ្ងៃឈប់</h3>
        <div style="font-size:13px;color:var(--mut)">ឈប់បាន ១ ថ្ងៃក្នុងមួយសប្តាហ៍ (ច័ន្ទ-អាទិត្យ)។ ត្រូវឲ្យ Manager អនុញ្ញាត</div>
        <label>ថ្ងៃឈប់</label><input id="ofDate" v-model="f.date" type="date">
        <label>មូលហេតុ - ជម្រើស</label>
        <textarea id="ofReason" v-model="f.reason"></textarea>
        <button id="ofBtn" class="btn" :disabled="busy" @click="submit">ផ្ញើសំណើ</button>
      </div>
    </RequestTabs>
    <div v-if="s.pane.off === 3" class="card">
      <h3>👥 អ្នកណាឈប់ថ្ងៃណា</h3>
      <div>
        <template v-for="(r, i) in s.data.offList" :key="i">
          <div v-if="r.date !== s.data.offList[i - 1]?.date" style="font-weight:700;margin:12px 0 2px">📅 {{ WEEKDAYS[dow(r.date)] }} {{ r.date }}</div>
          <div class="item"><div><div class="a">{{ r.name }}{{ r.me ? ' ⭐' : '' }}</div></div><span class="badge" :class="badgeClass(r.status)">{{ r.status }}</span></div>
        </template>
        <div v-if="!s.data.offList.length" class="empty">មិនទាន់មាន</div>
      </div>
    </div>
  </section>
</template>
