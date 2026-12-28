<script setup>
import { s } from '../store.js';
</script>

<template>
  <section id="v-holidays" class="view on">
    <div class="card">
      <h3>🇰🇭 ថ្ងៃបុណ្យជាតិខាងមុខ</h3>
      <div>
        <div v-for="h in s.data.holidays" :key="h.date" class="item"><div><div class="a">{{ h.name }}</div><div class="b">{{ h.date }}</div></div><span class="badge b-wait">ឈប់</span></div>
        <div v-if="!s.data.holidays.length" class="empty">មិនទាន់មាន</div>
      </div>
    </div>
  </section>
</template>
