<script setup>
import { computed } from 'vue';
import { hm, money } from '../shared/format.js';

const props = defineProps({ x: Object, month: String, unsaved: Boolean });
defineEmits(['close']);
const lines = computed(() => {
  const x = props.x;
  return [
    ['ប្រាក់ខែគោល', x.salary], ['ប្រាក់ឧបត្ថម្ភ', x.allowance], ['ប្រាក់រង្វាន់/OT', x.bonus],
    x.th13 && ['ប្រាក់ខែទី ១៣', x.th13],
    x.absentDed && [`កាត់អវត្តមាន (${x.absent} ថ្ងៃ)`, x.absentDed, true],
    x.lateDed && [`កាត់មកយឺត (${hm(x.lateMin)})`, x.lateDed, true],
    ['ប្រាក់ខែសរុប (Gross)', x.gross],
    x.nssf && ['NSSF សោធននិវត្តន៍' + (x.nssfKhr ? ' 2%' : ''), x.nssf, true],
    x.tax && ['ពន្ធលើប្រាក់បៀវត្ស' + (x.taxKhr ? ` (${Number(x.taxKhr).toLocaleString()}៛)` : ''), x.tax, true],
    ['កាត់ផ្សេងៗ', x.other, true],
  ].filter(Boolean);
});
</script>

<template>
  <div id="psModal" class="psm" @click.self="$emit('close')"><div class="psbox">
    <div v-if="unsaved" class="unsaved">មានការកែ មិនទាន់រក្សាទុក</div>
    <div style="text-align:center;margin-bottom:10px"><b style="color:var(--pri)">Payslip ខែ {{ month }}</b><div style="font-size:18px;font-weight:700;margin-top:4px">{{ x.name }}</div><small style="color:#46526E">{{ x.id }}{{ x.role ? ' · ' + x.role : '' }}</small></div>
    <div v-for="[label, n, minus] in lines" :key="label" class="r" :class="{ neg: minus }"><span>{{ label }}</span><b>{{ minus ? '- ' : '' }}{{ money(n) }}</b></div>
    <div class="r tot"><span>ប្រាក់ខែទទួល</span><b>{{ money(x.net) }}</b></div>
    <div style="text-align:right;color:#46526E;font-size:13px">≈ {{ Number(x.netKhr).toLocaleString() }}៛ (1$ = {{ x.rate }}៛)</div>
    <button class="btn ghost" style="width:100%;margin-top:14px" @click="$emit('close')">បិទ</button>
  </div></div>
</template>
