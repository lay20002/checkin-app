<script setup>
import { computed, onUnmounted, ref } from 'vue';
import { toast } from '../shared/toast.js';
import { cancelOff, NO, OK } from './store.js';
import { badgeClass, longDate, title, when } from './text.js';

const props = defineProps({ r: Object });
const kind = computed(() => (props.r.status === OK ? 'ok' : props.r.status === NO ? 'no' : 'wait'));
const leaveWhen = (r) => longDate(r.from) + (r.to && r.to !== r.from ? ' → ' + longDate(r.to) : '') +
  ` | ${r.time === 'AM' ? 'ព្រឹក' : r.time === 'PM' ? 'ល្ងាច' : 'ពេញមួយថ្ងៃ'}` + (r.days ? ` · ${r.days} ថ្ងៃ` : '');

// Two taps to cancel, so a slip of the finger does nothing
const sure = ref(false), busy = ref(false);
let timer;
async function cancel() {
  if (!sure.value) {
    sure.value = true;
    timer = setTimeout(() => { sure.value = false; }, 4000);
    return;
  }
  busy.value = true;
  try { await cancelOff(props.r.id); } catch (e) { busy.value = false; toast(e.message, 'err'); }
}
onUnmounted(() => clearTimeout(timer));
</script>

<template>
  <div v-if="r.kind === 'សុំច្បាប់'" class="lvitem">
    <span class="lvic" :class="kind">{{ { ok: '✓', no: '✕', wait: '↻' }[kind] }}</span>
    <div>
      <div class="a">{{ leaveWhen(r) }}</div>
      <div class="b">🗂 {{ r.type || 'ច្បាប់' }}{{ r.reason ? ' · ' + r.reason : '' }}{{ r.photo ? ' 📎' : '' }}</div>
      <div class="st" :class="kind">{{ r.status }}</div>
    </div>
  </div>
  <div v-else class="item">
    <div><div class="a">{{ title(r) }}{{ r.photo ? ' 📎' : '' }}</div><div class="b">{{ when(r) }}</div></div>
    <span v-if="r.cancelled" class="badge b-no">បានបោះបង់</span>
    <span v-else class="badge" :class="badgeClass(r.status)">{{ r.status }}</span>
    <button v-if="r.canCancel" class="rbtn" style="margin-left:8px;background:#fee2e2;color:#991b1b" :disabled="busy" @click="cancel">{{ sure ? 'ចុចម្តងទៀតដើម្បីបោះបង់' : '✕ បោះបង់' }}</button>
  </div>
</template>
