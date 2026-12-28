<script setup>
import Icon from '../Icon.vue';
import { reactive, ref } from 'vue';
import { call } from '../../shared/api.js';
import { safeUrl } from '../../shared/format.js';
import { toast } from '../../shared/toast.js';
import GroupTabs from '../GroupTabs.vue';
import RequestHead from '../RequestHead.vue';
import { loadRequests, s } from '../store.js';

const note = reactive({}), busy = ref('');
async function decide(id, yes) {
  busy.value = id;
  toast('កំពុងរក្សាទុក...', 'info', true);
  try {
    toast('✔ ' + (await call('adminDecide', s.token, id, yes, note[id] || '')), 'ok');
    loadRequests();
  } catch (e) { toast(e.message, 'err'); }
  busy.value = '';
}
</script>

<template>
  <section id="v-req" class="view on">
    <div class="hd2"><h2>សំណើ</h2></div>
    <div class="card"><h3><Icon name="clock" /> រង់ចាំការសម្រេច</h3><div id="pending">
      <GroupTabs v-if="s.requests.pending.length" v-slot="{ r }" :rows="s.requests.pending">
        <div :key="r.id" class="req">
          <div class="hd"><RequestHead :r="r" /><span class="badge b-wait">រង់ចាំ</span></div>
          <div class="reason"><Icon name="chat" /> {{ r.reason }}</div>
          <div v-if="r.balance" class="m">{{ r.balance.type || 'ច្បាប់ប្រចាំឆ្នាំ' }}នៅសល់: <b>{{ r.balance.left }}</b> / {{ r.balance.quota }} ថ្ងៃ</div>
          <a v-if="r.photo" class="photo" target="_blank" :href="safeUrl(r.photo)"><Icon name="clip" /> មើលរូបភ្ជាប់</a>
          <textarea v-model="note[r.id]" placeholder="កំណត់សម្គាល់ (ជម្រើស)"></textarea>
          <div class="acts"><button class="btn ok" :disabled="busy === r.id" @click="decide(r.id, true)"><Icon name="check" /> អនុញ្ញាត</button><button class="btn no" :disabled="busy === r.id" @click="decide(r.id, false)"><Icon name="x" /> មិនអនុញ្ញាត</button></div>
        </div>
      </GroupTabs>
      <div v-else class="empty"><Icon name="party" /> គ្មានសំណើរង់ចាំទេ</div>
    </div></div>
    <div class="card"><details><summary><Icon name="file" /> បានសម្រេចរួច</summary><div id="recent">
      <GroupTabs v-if="s.requests.recent.length" v-slot="{ r }" :rows="s.requests.recent">
        <div :key="r.id" class="req">
          <div class="hd"><RequestHead :r="r" /><span class="badge" :class="r.status === 'អនុញ្ញាត' ? 'b-ok' : 'b-no'">{{ r.status }}</span></div>
          <div class="m" style="margin-top:6px"><Icon name="chat" /> {{ r.reason }}{{ r.decided ? ' · សម្រេច ' + r.decided : '' }}</div>
          <a v-if="r.photo" class="photo" target="_blank" :href="safeUrl(r.photo)"><Icon name="clip" /> រូបភ្ជាប់</a>
        </div>
      </GroupTabs>
      <div v-else class="empty">មិនទាន់មាន</div>
    </div></details></div>
  </section>
</template>
