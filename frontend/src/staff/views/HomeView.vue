<script setup>
import { computed, onUnmounted, ref } from 'vue';
import { button, go, mainAction, missedUnseen, s, unseen, unseenOf } from '../store.js';

const now = ref(new Date()), timer = setInterval(() => { now.value = new Date(); }, 1000);
onUnmounted(() => clearInterval(timer));
const clock = computed(() => now.value.toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' }));
const date = computed(() => now.value.toLocaleDateString('km-KH', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' }));

const menu = computed(() => {
  const d = s.data;
  return [
    { v: 'attend', icon: '🗓️', bg: '#e8eefc', name: 'វត្តមាន', small: 'Check-in / Check-out' },
    { v: 'leave', icon: '📝', bg: '#ede9fe', name: 'សុំច្បាប់', small: d.staff.onProbation ? '⏳ កំពុងសាកល្បង' : `AL នៅសល់ ${d.balance.left} ថ្ងៃ`, n: unseenOf('leave') },
    { v: 'late', icon: '⏰', bg: '#fef3c7', name: 'មកយឺត', small: 'ជូនដំណឹង HR', n: unseenOf('late') },
    { v: 'fix', icon: '🚪', bg: '#ffe4e6', name: 'ភ្លេច Check-out', small: 'ស្នើកែម៉ោងចេញ', n: missedUnseen.value + unseenOf('fix') },
    { v: 'result', icon: '🔔', bg: '#dcfce7', name: 'ដំណឹងអនុញ្ញាត', small: 'លទ្ធផលសំណើរបស់ខ្ញុំ', n: unseen.value.length },
    d.flexOff && { v: 'off', icon: '🌙', bg: '#e0e7ff', name: 'ថ្ងៃឈប់', small: 'ស្នើថ្ងៃឈប់ · មើលអ្នកណាឈប់ថ្ងៃណា', n: unseenOf('off') },
    { v: 'holidays', icon: '🇰🇭', bg: '#fee2e2', name: 'ថ្ងៃបុណ្យជាតិ', small: 'តាមច្បាប់ក្រសួង' },
    d.managerOf.length && { v: 'team', icon: '✅', bg: '#dcfce7', name: 'អនុញ្ញាតសំណើក្រុម', small: 'Manager · ' + d.managerOf.join(', '), n: s.team.pending.length, tag: true },
    d.isHr && { v: 'hr', icon: '🧾', bg: '#e0e7ff', name: 'HR អនុញ្ញាតសំណើ', small: 'បន្ទាប់ពី Manager អនុញ្ញាតរួច', n: s.hr.pending.length, tag: true },
  ].filter(Boolean);
});
</script>

<template>
  <section id="v-home" class="view on">
    <div class="banner">
      <div class="hi">សួស្តី, {{ s.staff.name }} 👋</div>
      <div class="clock">{{ clock }}</div>
      <div class="date">{{ date }}</div>
      <div class="chips"><span class="chip">ចូល <b>{{ s.data.today.in || '--:--' }}</b></span><span class="chip">ចេញ <b>{{ s.data.today.out || '--:--' }}</b></span></div>
      <button id="homeBtn" class="hbtn" :class="button.kind" :disabled="s.busy" @click="mainAction">{{ button.text }}</button>
      <div v-if="s.data.holidayToday" class="hol">🎉 ថ្ងៃនេះឈប់សម្រាក: {{ s.data.holidayToday }}</div>
    </div>
    <div class="menu">
      <button v-for="m in menu" :id="'m-' + m.v" :key="m.v" class="mrow" @click="go(m.v)">
        <span class="mi" :style="{ background: m.bg }">{{ m.icon }}</span>
        <span class="mt">{{ m.name }}<small>{{ m.small }}</small></span>
        <span v-if="m.n" :class="m.tag ? 'tag' : 'fixn'">{{ m.n }}</span>
        <span class="go">›</span>
      </button>
    </div>
  </section>
</template>
