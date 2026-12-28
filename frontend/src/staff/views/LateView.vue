<script setup>
import { reactive, ref } from 'vue';
import { ymd } from '../../shared/dates.js';
import AttachPhoto from '../AttachPhoto.vue';
import RequestTabs from '../RequestTabs.vue';
import { sendRequest } from '../store.js';

const f = reactive({ date: ymd(), time: '', reason: '', photo: '' }), busy = ref(false);
async function submit() {
  busy.value = true;
  if (await sendRequest('late', { ...f })) Object.assign(f, { time: '', reason: '', photo: '' });
  busy.value = false;
}
</script>

<template>
  <section id="v-late" class="view on">
    <RequestTabs view="late">
      <div class="card">
        <h3>⏰ ជូនដំណឹងមកយឺត</h3>
        <div class="two">
          <div><label>ថ្ងៃ</label><input id="ltDate" v-model="f.date" type="date"></div>
          <div><label>នឹងមកដល់ម៉ោង</label><input id="ltTime" v-model="f.time" type="time"></div>
        </div>
        <label>មូលហេតុ</label>
        <textarea id="ltReason" v-model="f.reason" placeholder="ឧ. ស្ទះចរាចរណ៍"></textarea>
        <label>រូបភាពភ្ជាប់ - ជម្រើស</label>
        <AttachPhoto v-model="f.photo" />
        <button id="ltBtn" class="btn" :disabled="busy" @click="submit">ផ្ញើ</button>
      </div>
    </RequestTabs>
  </section>
</template>
