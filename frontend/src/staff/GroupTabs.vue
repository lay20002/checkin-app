<script setup>
/** Requests split by kind, one kind on the screen at a time. */
import { computed, ref } from 'vue';

const props = defineProps({ rows: Array });
const GROUPS = [['សុំច្បាប់', '📝', 'ច្បាប់'], ['មកយឺត', '⏰', 'មកយឺត'], ['ភ្លេចចេញ', '🚪', 'Check-out'], ['ថ្ងៃឈប់', '🌙', 'ថ្ងៃឈប់']];
const lists = computed(() => GROUPS.map((g) => props.rows.filter((r) => r.kind === g[0])));
const picked = ref(null);
const on = computed(() => picked.value ?? Math.max(0, lists.value.findIndex((l) => l.length)));
</script>

<template>
  <div class="pg">
    <div class="ptabs">
      <button v-for="(g, i) in GROUPS" :key="g[0]" type="button" :class="{ on: i === on }" @click="picked = i"><i>{{ g[1] }}</i><span>{{ g[2] }}</span><b>{{ lists[i].length }}</b></button>
    </div>
    <!-- v-show keeps a half-written note when you look at another kind -->
    <div v-for="(l, i) in lists" v-show="i === on" :key="i" class="pane">
      <slot v-for="r in l" :r="r" />
      <div v-if="!l.length" class="none">—</div>
    </div>
  </div>
</template>
