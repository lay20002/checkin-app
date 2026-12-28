<script setup>
import Icon from '../Icon.vue';
import { ref } from 'vue';
import { call } from '../../shared/api.js';
import { BACKEND, COMPANY, COMPANY_EN, LOGO } from '../../shared/config.js';
import LangButton from '../../shared/LangButton.vue';
import { toast } from '../../shared/toast.js';
import { openSession } from '../store.js';

const user = ref(''), pw = ref('');
const tab = ref('in'), busy = ref(false), pwBox = ref(null);

async function doLogin() {
  if (!user.value.trim() || !pw.value) return toast('សូមបញ្ចូលឈ្មោះអ្នកប្រើ និងពាក្យសម្ងាត់', 'err');
  busy.value = true;
  try {
    const r = await call('adminSignIn', user.value.trim(), pw.value);
    await openSession(r.token, pw.value);
  } catch (e) { toast(e.message, 'err'); }
  busy.value = false;
}
</script>

<template>
  <div id="loginView" class="login"><LangButton class="langfix" />
    <div class="card">
      <img :src="LOGO" alt="logo" style="width:110px">
      <h2 style="margin:6px 0 2px"><Icon name="lock" /> BM Attendance</h2>
      <p style="color:#46526E;margin:0 0 16px">{{ COMPANY }} · {{ COMPANY_EN }}</p>
      <div class="lgtabs"><button v-for="[t, label] in [['in', 'ចូល'], ['fp', 'ភ្លេចពាក្យសម្ងាត់']]" :id="'lg-' + t" :key="t" :class="{ on: tab === t }" @click="tab = t">{{ label }}</button></div>
      <div v-if="tab === 'in'">
        <input id="lgUser" v-model="user" placeholder="ឈ្មោះអ្នកប្រើ (username)" autocomplete="off" autocapitalize="none" style="width:100%;margin-bottom:10px" @keydown.enter="pwBox.focus()">
        <input id="pin" ref="pwBox" v-model="pw" type="password" autocomplete="new-password" placeholder="ពាក្យសម្ងាត់" style="width:100%" @keydown.enter="doLogin">
        <button class="btn wide" id="pinBtn" :disabled="busy" @click="doLogin">ចូល</button>
        <div v-if="BACKEND !== 'java'" style="font-size:12px;color:#46526E;margin-top:10px">លើកដំបូង: ឈ្មោះ <b>admin</b> + PIN Admin ចាស់</div>
      </div>
      <div v-else style="text-align:left;font-size:14px;line-height:1.7">
        <Icon name="key" /> <b>ភ្លេចពាក្យសម្ងាត់?</b><br>
        សូមប្រាប់ Admin ធំ ឲ្យចូល <b><Icon name="users" /> គណនី Admin</b> → ចុច <b><Icon name="refresh" /> Reset</b> លើឈ្មោះអ្នក។ អ្នកនឹងទទួលពាក្យសម្ងាត់បណ្តោះអាសន្ន ហើយត្រូវប្តូរថ្មីពេលចូល។<br>
        <span v-if="BACKEND === 'java'" style="color:#46526E">Admin ធំភ្លេចពាក្យសម្ងាត់: មើលក្នុង README</span>
        <span v-else style="color:#46526E">Admin ធំភ្លេចពាក្យសម្ងាត់: បើក Apps Script → រើស function <b>resetAdminPin</b> → ចុច Run</span>
      </div>
    </div>
  </div>
</template>
