<script setup>
import { computed } from 'vue';

const props = defineProps({ name: String });
const COLORS = ['#6366f1', '#d97706', '#0d9488', '#2f5bb0', '#7c3aed', '#64748b'];
const text = computed(() => (props.name || '?').trim());
</script>

<template><div class="av" :style="{ background: COLORS[(text.charCodeAt(0) + text.length) % COLORS.length] }">{{ text.charAt(0) }}</div></template>
