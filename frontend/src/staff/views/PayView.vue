<script setup>
/** Not kept alive: leaving this screen throws the salary away and asks for the PIN again. */
import { computed, ref } from 'vue';
import { hm, money } from '../../shared/format.js';
import { toast } from '../../shared/toast.js';
import { loadPayslips } from '../store.js';

const pin = ref(''), busy = ref(false), slips = ref(null), picked = ref(0);
async function open() {
  if (!pin.value.trim()) return toast('សូមវាយ PIN', 'err');
  busy.value = true;
  try { slips.value = await loadPayslips(pin.value.trim()); picked.value = 0; pin.value = ''; } catch (e) { toast(e.message, 'err'); }
  busy.value = false;
}
const x = computed(() => slips.value?.[picked.value]);
const lines = computed(() => {
  const p = x.value;
  return [
    ['ប្រាក់ខែគោល', p.salary], ['ប្រាក់ឧបត្ថម្ភ', p.allowance], ['ប្រាក់រង្វាន់/OT', p.bonus],
    p.th13 && ['ប្រាក់ខែទី ១៣', p.th13],
    p.absentDed && [`កាត់អវត្តមាន (${p.absent} ថ្ងៃ)`, p.absentDed, true],
    p.lateDed && [`កាត់មកយឺត (${hm(p.lateMin)})`, p.lateDed, true],
    ['ប្រាក់ខែសរុប', p.gross],
    p.nssf && ['NSSF សោធននិវត្តន៍', p.nssf, true],
    p.tax && ['ពន្ធលើប្រាក់បៀវត្ស', p.tax, true],
    ['កាត់ផ្សេងៗ', p.other, true],
  ].filter(Boolean);
});
</script>

<template>
  <section id="v-pay" class="view on">
    <div v-if="!slips" class="card">
      <h3>🔒 Payslip ប្រាក់ខែ</h3>
      <p style="color:var(--mut);font-size:14px;margin:0 0 10px">សូមវាយ PIN Payslip ដែល HR បានឲ្យអ្នក។ មានតែអ្នកទេដែលមើលឃើញប្រាក់ខែរបស់អ្នក។</p>
      <input id="payPin" v-model="pin" type="password" autocomplete="new-password" inputmode="numeric" maxlength="6" placeholder="PIN 4-6 ខ្ទង់" @keydown.enter="open">
      <button id="payBtn" class="btn" style="margin-top:12px" :disabled="busy" @click="open">បើកមើល</button>
    </div>
    <template v-else>
      <div class="card">
        <h3>💰 Payslip របស់ខ្ញុំ</h3>
        <div>
          <button v-for="(p, i) in slips" :key="p.month" class="mrow" @click="picked = i"><span class="mi" style="background:#dcfce7">💵</span><span class="mt">ខែ {{ p.month }}<small>ទទួលបាន {{ money(p.net) }}</small></span><span class="go">›</span></button>
          <div v-if="!slips.length" class="empty">មិនទាន់មាន Payslip</div>
        </div>
      </div>
      <div v-if="x" id="payDetail" class="card">
        <h3>Payslip ខែ {{ x.month }}</h3>
        <div v-for="[label, n, minus] in lines" :key="label" class="srow"><span>{{ label }}</span><b :style="{ color: minus ? '#dc2626' : 'inherit' }">{{ minus ? '- ' : '' }}{{ money(n) }}</b></div>
        <div class="srow tot"><span>ប្រាក់ខែទទួល</span><b style="color:#16a34a">{{ money(x.net) }}</b></div>
        <div style="text-align:right;color:var(--mut);font-size:13px">≈ {{ Number(x.netKhr).toLocaleString() }}៛</div>
      </div>
    </template>
  </section>
</template>
