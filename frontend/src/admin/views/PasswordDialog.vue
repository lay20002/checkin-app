<script setup>
import Icon from '../Icon.vue';
import { onMounted, reactive, ref } from 'vue';
import { call } from '../../shared/api.js';
import { toast } from '../../shared/toast.js';
import { s } from '../store.js';

const f = reactive({ old: s.password.old || '', pw: '', pw2: '' }), busy = ref(false), first = ref(null);
const close = () => { s.password = null; };
onMounted(() => first.value.focus());
async function changePin() {
  const old = f.old.trim(), pw = f.pw.trim();
  if (!old || !pw) return toast('សូមបំពេញពាក្យសម្ងាត់ចាស់ និងថ្មី', 'err');
  if (pw.length < 6) return toast('ពាក្យសម្ងាត់ថ្មី ត្រូវមានយ៉ាងតិច ៦ តួ', 'err');
  if (pw !== f.pw2.trim()) return toast('ពាក្យសម្ងាត់ថ្មី ទាំងពីរ មិនដូចគ្នា', 'err');
  busy.value = true;
  try {
    await call('adminChangePassword', s.token, old, pw);
    toast('✔ បានប្តូរពាក្យសម្ងាត់ហើយ', 'ok');
    close();
  } catch (e) { toast(e.message, 'err'); }
  busy.value = false;
}
</script>

<template>
  <div id="pinModal" class="psm" @click.self="close"><div class="psbox">
    <h3 style="margin:0 0 12px"><Icon name="key" /> ប្តូរពាក្យសម្ងាត់</h3>
    <div v-if="s.password.must" style="background:#fef3c7;color:#92400e;border-radius:10px;padding:8px 10px;font-size:13px;margin-bottom:10px">សូមប្តូរពាក្យសម្ងាត់ថ្មី មុនពេលប្រើ</div>
    <label style="display:block;margin-bottom:10px;font-size:14px">ពាក្យសម្ងាត់ចាស់<input id="cpOld" ref="first" v-model="f.old" type="password" autocomplete="new-password" style="width:100%;margin-top:4px"></label>
    <label style="display:block;margin-bottom:10px;font-size:14px">ពាក្យសម្ងាត់ថ្មី (យ៉ាងតិច ៦ តួ)<input id="cpNew" v-model="f.pw" type="password" autocomplete="new-password" style="width:100%;margin-top:4px"></label>
    <label style="display:block;margin-bottom:6px;font-size:14px">វាយពាក្យសម្ងាត់ថ្មី ម្តងទៀត<input id="cpNew2" v-model="f.pw2" type="password" autocomplete="new-password" style="width:100%;margin-top:4px"></label>
    <div style="font-size:12px;color:#46526E"><Icon name="info" /> គណនីនីមួយៗមានពាក្យសម្ងាត់ផ្ទាល់ខ្លួន</div>
    <div class="bar" style="margin:14px 0 0"><button class="btn" id="cpBtn" :disabled="busy" @click="changePin"><Icon name="save" /> ប្តូរ</button><button class="btn ghost" @click="close">បោះបង់</button></div>
  </div></div>
</template>
