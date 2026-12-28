<script setup>
import Icon from './Icon.vue';
import { s } from './store.js';
</script>

<template>
  <div class="psm"><div class="psbox">
    <h3 style="margin-top:0"><Icon name="shield" /> គណនី Admin ថ្មី</h3>
    <div class="r"><span>ឈ្មោះ</span><b>{{ s.newAdmin.name }}</b></div>
    <div class="r"><span>username</span><b>{{ s.newAdmin.adminUser }}</b></div>
    <div class="r tot"><span>ពាក្យសម្ងាត់បណ្តោះអាសន្ន</span><b>{{ s.newAdmin.adminPw }}</b></div>
    <p style="font-size:13px;color:#5A6478">ប្រាប់ទៅគាត់ផ្ទាល់។ ពេលចូលលើកដំបូង គាត់ត្រូវប្តូរពាក្យសម្ងាត់ថ្មី។ សារនេះបង្ហាញតែម្តង។</p>
    <button class="btn wide" @click="s.newAdmin = null">យល់ព្រម</button>
  </div></div>
</template>
