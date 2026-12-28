<script setup>
import { computed } from 'vue';

const props = defineProps({ r: Object });
const title = computed(() => {
  const r = props.r;
  if (r.kind === 'ភ្លេចចេញ') return 'កែម៉ោងចេញ ' + r.time;
  if (r.kind === 'សុំច្បាប់') return r.type || r.kind;
  return r.kind === 'ថ្ងៃឈប់' ? r.kind : 'មកយឺត ម៉ោង ' + r.time;
});
const when = computed(() => {
  const r = props.r, part = r.kind === 'សុំច្បាប់' ? { AM: ' (ព្រឹក)', PM: ' (ល្ងាច)' }[r.time] || '' : '';
  return r.from + (r.to && r.to !== r.from ? ' → ' + r.to : '') + (r.days ? ` · ${r.days} ថ្ងៃ` : '') + part;
});
</script>

<template>
  <div><div class="t">{{ r.name }} · {{ title }}</div><div class="m">{{ when }} · ផ្ញើ {{ r.sent }}</div></div>
</template>
