<script setup>
import { ref } from 'vue';
import { COMPANY, COMPANY_EN, LOGO, page } from '../../shared/config.js';
import LangButton from '../../shared/LangButton.vue';
import { toast } from '../../shared/toast.js';
import { login } from '../store.js';

const id = ref(''), pin = ref('');
const busy = ref(false), pinBox = ref(null);

async function submit() {
  if (!id.value.trim()) return toast('សូមបញ្ចូល Staff ID', 'err');
  if (page.loginPin && !pin.value.trim()) return toast('សូមបញ្ចូល PIN', 'err');
  busy.value = true;
  try { await login(id.value.trim(), pin.value.trim()); } catch (e) { toast(e.message, 'err'); }
  busy.value = false;
}
</script>

<template>
  <div id="loginView" class="login">
    <LangButton class="langfix" />
    <div class="card">
      <div class="logo"><img :src="LOGO" alt="logo" style="width:120px"></div>
      <h2>{{ COMPANY }}</h2>
      <p style="color:#b08a1e;font-weight:600;letter-spacing:.5px;margin-bottom:6px">{{ COMPANY_EN }}</p>
      <p>បញ្ចូល Staff ID ឬឈ្មោះ ដើម្បីចាប់ផ្តើម</p>
      <input id="sid" v-model="id" placeholder="ឧ. S001" autocomplete="off" @keydown.enter="pinBox ? pinBox.focus() : submit()">
      <input v-if="page.loginPin" id="pinIn" ref="pinBox" v-model="pin" type="password" autocomplete="new-password" inputmode="numeric" maxlength="6" placeholder="PIN (4-6 ខ្ទង់)" style="margin-top:10px" @keydown.enter="submit">
      <button id="loginBtn" class="btn" :disabled="busy" @click="submit">ចូល</button>
    </div>
  </div>
</template>
