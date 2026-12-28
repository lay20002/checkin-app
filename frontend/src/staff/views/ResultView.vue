<script setup>
import { decided, OK, resultKey, s } from '../store.js';

const NAMES = { 'សុំច្បាប់': ['📝', 'ច្បាប់'], 'មកយឺត': ['⏰', 'មកយឺត'], 'ភ្លេចចេញ': ['🚪', 'កែម៉ោងចេញ'], 'ថ្ងៃឈប់': ['🌙', 'ថ្ងៃឈប់'] };
const name = (r) => `${NAMES[r.kind][0]} ${(r.kind === 'សុំច្បាប់' && r.type) || NAMES[r.kind][1]}`;
const isNew = (r) => s.fresh.includes(resultKey(r));
</script>

<template>
  <section id="v-result" class="view on">
    <div class="card">
      <h3>🔔 ដំណឹងអនុញ្ញាត</h3>
      <div>
        <div v-for="r in decided" :key="r.id" class="item">
          <div><div class="a">{{ name(r) + (isNew(r) ? ' ' : '') }}<template v-if="isNew(r)"><span class="badge b-late">ថ្មី</span></template></div><div class="b">{{ r.from }}</div></div>
          <span class="badge" :class="r.status === OK ? 'b-ok' : 'b-no'">{{ r.status === OK ? '✅ បានអនុញ្ញាត' : '❌ មិនអនុញ្ញាត' }}</span>
        </div>
        <div v-if="!decided.length" class="empty">មិនទាន់មាន</div>
      </div>
    </div>
  </section>
</template>
