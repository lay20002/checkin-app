<script setup>
import { isPhoto } from '../shared/format.js';

defineProps({ p: Object, i: Number });
const COLORS = ['#6366f1', '#ec4899', '#14b8a6', '#f59e0b', '#8b5cf6', '#0ea5e9', '#ef4444', '#22c55e'];
</script>

<template>
  <div class="av" :style="{ overflow: 'hidden', background: COLORS[i % COLORS.length] }"><img v-if="isPhoto(p.photo)" :src="p.photo" alt="" style="width:100%;height:100%;object-fit:cover"><template v-else>{{ (p.name || '?').charAt(0) }}</template></div>
</template>
