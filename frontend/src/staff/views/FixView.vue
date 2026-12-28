<script setup>
import { reactive, ref } from 'vue';
import { toast } from '../../shared/toast.js';
import RequestTabs from '../RequestTabs.vue';
import { s, sendRequest } from '../store.js';

const time = reactive({}), reason = reactive({}), busy = ref(''); // by date
async function send(date) {
  if (!time[date]) return toast('សូមជ្រើសម៉ោងចេញ', 'err');
  busy.value = date;
  await sendRequest('fixout', { date, time: time[date], reason: reason[date] || '' });
  busy.value = '';
}
</script>

<template>
  <section id="v-fix" class="view on">
    <RequestTabs view="fix">
      <div class="card"><h3>🚪 ភ្លេច Check-out</h3><div style="color:var(--mut);font-size:12px">ដាក់ម៉ោងដែលអ្នកចេញ រួចផ្ញើសុំកែ (Manager → HR)</div></div>
      <div v-for="m in s.data.missOut" :key="m.date" class="card" style="margin-bottom:10px;padding:14px 16px">
        <b>🚪 {{ m.date }} អ្នកភ្លេច Check-out</b>
        <div style="font-size:13px;color:var(--mut)">ចូល {{ m.in }}។ ដាក់ម៉ោងដែលអ្នកចេញ រួចផ្ញើសុំកែ</div>
        <div style="display:flex;gap:8px;margin-top:8px">
          <input v-model="time[m.date]" type="time" style="flex:1;padding:10px 12px">
          <button class="rbtn" style="background:#e0e7ff;color:#1e3a8a" :disabled="busy === m.date" @click="send(m.date)">ផ្ញើសុំកែ</button>
        </div>
        <input v-model="reason[m.date]" type="text" maxlength="200" placeholder="មូលហេតុ (ជម្រើស)" style="margin-top:8px;padding:10px 12px">
      </div>
      <div v-if="!s.data.missOut.length" class="card"><div class="empty">✅ អ្នកមិនភ្លេច Check-out ទេ</div></div>
    </RequestTabs>
  </section>
</template>
